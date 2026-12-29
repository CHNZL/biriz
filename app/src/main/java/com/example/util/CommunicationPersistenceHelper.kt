package com.example.util

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.R
import com.example.data.model.Announcement
import com.example.data.model.AnnouncementPoll
import com.example.data.model.AnnouncementTargetType
import com.example.data.model.BirizNotification
import com.example.data.model.ChatMessage
import com.example.data.model.MessageStatus
import com.example.data.model.NotificationType
import com.example.data.model.PollOption
import com.example.data.model.Student
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

object CommunicationPersistenceHelper {

    private const val TAG = "CommunicationPersistence"
    private const val PREFS_NAME = "biriz_communication_storage"
    private const val KEY_ANNOUNCEMENTS_PREFIX = "announcements_"
    private const val KEY_DELETED_ANNOUNCEMENT_IDS_PREFIX = "deleted_announcements_"
    private const val KEY_LOCAL_ANN_READ_RECEIPTS_PREFIX = "local_ann_read_receipts_"
    private const val COLL_ANNOUNCEMENT_RECEIPTS = "announcement_receipts"
    private const val KEY_CHAT_MESSAGES_PREFIX = "chat_messages_"
    private const val KEY_NOTIFICATIONS_PREFIX = "notifications_"
    private const val KEY_NOTIFICATION_READ_STATE_PREFIX = "notif_read_sync_state_"
    private const val KEY_NOTIF_READ_STATE_FETCH_AT_PREFIX = "notif_read_sync_fetch_at_"
    private const val KEY_CHAT_CLEAR_FETCH_AT_PREFIX = "chat_clear_fetch_at_"
    private const val KEY_FONT_OFFSET = "key_communication_font_offset"
    private const val KEY_PARENT_FONT_OFFSET = "key_parent_communication_font_offset"
    private val syncScope = CoroutineScope(Dispatchers.IO)
    private val deletedAnnouncementIdsByClass = ConcurrentHashMap<String, MutableSet<String>>()
    private val dispatchedReadMessageKeys: MutableSet<String> =
        java.util.Collections.synchronizedSet(mutableSetOf())
    private val chatRecoveryAttemptedClasses: MutableSet<String> =
        java.util.Collections.synchronizedSet(mutableSetOf())
    private val notificationReadSyncDebounceJobs = ConcurrentHashMap<String, Job>()
    private val lastSyncedNotificationReadState = ConcurrentHashMap<String, NotificationReadSyncState>()
    private val lastChatClearFetchAtMs = ConcurrentHashMap<String, Long>()
    private val lastNotifReadStateFetchAtMs = ConcurrentHashMap<String, Long>()
    private const val NOTIFICATION_READ_SYNC_DEBOUNCE_MS = 2_500L
    const val CHAT_CLEAR_SYNC_TTL_MS = 15L * 60_000L
    const val NOTIF_READ_SYNC_TTL_MS = 15L * 60_000L
    private const val LIVE_CHAT_WINDOW_LIMIT = 40L
    const val LIVE_PARENT_CHAT_WINDOW_LIMIT = 15L
    const val OLDER_PARENT_CHAT_PAGE_SIZE = 30L
    const val LIVE_ANNOUNCEMENTS_WINDOW_LIMIT = 5L
    const val OLDER_ANNOUNCEMENTS_PAGE_SIZE = 5L
    const val EXPIRED_CHAT_CLEANUP_INTERVAL_MS = 6L * 60L * 60_000L
    private const val KEY_EXPIRED_CHAT_CLEANUP_AT_PREFIX = "expired_chat_cleanup_at_"
    private const val PARENT_CHAT_ORDER_INDEX_SCOPE = "messages_student_ts_idx"

    private fun getFirestore(context: Context): FirebaseFirestore? {
        return try {
            FirestoreProvider.get(context)
        } catch (_: Exception) {
            null
        }
    }

    private val timeFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("HH:mm", Locale("tr", "TR"))
    }
    private val dateFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale("tr", "TR"))
    }
    private val compactDateTimeFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr", "TR"))
    }

    fun loadFontOffset(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_FONT_OFFSET, 0)
    }

    fun saveFontOffset(context: Context, offset: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_FONT_OFFSET, offset).apply()
    }

    fun loadParentFontOffset(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getInt(KEY_PARENT_FONT_OFFSET, 0).coerceIn(-2, 6)
    }

    fun saveParentFontOffset(context: Context, offset: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_PARENT_FONT_OFFSET, offset.coerceIn(-2, 6)).apply()
    }

    fun formatTime(timestamp: Long): String = (timeFormat.get() ?: SimpleDateFormat("HH:mm", Locale("tr", "TR"))).format(Date(timestamp))
    fun formatDateTime(timestamp: Long): String = (dateFormat.get() ?: SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale("tr", "TR"))).format(Date(timestamp))
    fun formatCompactDateTime(timestamp: Long): String = (compactDateTimeFormat.get() ?: SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr", "TR"))).format(Date(timestamp))

    private fun getDeletedIdsForClass(context: Context, classId: String): Set<String> {
        val key = classId.ifBlank { "default" }
        val existing = deletedAnnouncementIdsByClass[key]
        if (existing != null) {
            return synchronized(existing) { existing.toSet() }
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getStringSet(KEY_DELETED_ANNOUNCEMENT_IDS_PREFIX + key, emptySet()) ?: emptySet()
        val set = java.util.Collections.synchronizedSet(raw.toMutableSet())
        deletedAnnouncementIdsByClass[key] = set
        return synchronized(set) { set.toSet() }
    }

    fun markAnnouncementDeleted(context: Context, classId: String, announcementId: String) {
        if (announcementId.isBlank()) return
        val key = classId.ifBlank { "default" }
        val set = deletedAnnouncementIdsByClass.getOrPut(key) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getStringSet(KEY_DELETED_ANNOUNCEMENT_IDS_PREFIX + key, emptySet()) ?: emptySet()
            java.util.Collections.synchronizedSet(raw.toMutableSet())
        }
        val snapshotCopy = synchronized(set) {
            set.add(announcementId)
            // Bellek/prefs şişmesini önlemek için son 200 silinen ID'yi tut
            if (set.size > 200) {
                val trimmed = set.toList().takeLast(200)
                set.clear()
                set.addAll(trimmed)
            }
            set.toSet()
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_DELETED_ANNOUNCEMENT_IDS_PREFIX + key, snapshotCopy)
            .apply()
    }

    fun unmarkAnnouncementDeleted(context: Context, classId: String, announcementId: String) {
        if (announcementId.isBlank()) return
        val key = classId.ifBlank { "default" }
        val set = deletedAnnouncementIdsByClass[key] ?: return
        val changed = synchronized(set) { set.remove(announcementId) }
        if (changed) {
            val snapshotCopy = synchronized(set) { set.toSet() }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putStringSet(KEY_DELETED_ANNOUNCEMENT_IDS_PREFIX + key, snapshotCopy)
                .apply()
        }
    }

    /**
     * Sınıfa ait duyuruları yükler; sadece gerçek duyuruları getirir, sahte/örnek veya silinmiş verileri getirmez.
     */
    fun loadAnnouncements(context: Context, classId: String, students: List<Student>): List<Announcement> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawJson = if (classId.isNotBlank() && classId != "default") {
            prefs.getString(KEY_ANNOUNCEMENTS_PREFIX + classId, null)
        } else {
            prefs.getString(KEY_ANNOUNCEMENTS_PREFIX + "default", null)
        }
        val deletedIds = getDeletedIdsForClass(context, classId)

        if (!rawJson.isNullOrBlank()) {
            try {
                val list = mutableListOf<Announcement>()
                val jsonArray = JSONArray(rawJson)
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    val ann = parseAnnouncementJson(obj)
                    // Örnek / sahte tohum duyuruları ve silinen duyuruları filtrele
                    if (ann.id != "ann_1" && ann.id != "ann_2" && ann.id !in deletedIds) {
                        list.add(ann)
                    }
                }
                return list
            } catch (_: Exception) {
            }
        }

        return emptyList()
    }

    /**
     * Sınıfa ait duyuruları yalnızca yerel önbelleğe kaydeder.
     */
    fun saveAnnouncementsLocalOnly(context: Context, classId: String, announcements: List<Announcement>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonArray = JSONArray()
        for (announcement in announcements) {
            jsonArray.put(serializeAnnouncementJson(announcement))
        }
        val jsonStr = jsonArray.toString()
        val storageKey = if (classId.isNotBlank() && classId != "default") {
            KEY_ANNOUNCEMENTS_PREFIX + classId
        } else {
            KEY_ANNOUNCEMENTS_PREFIX + "default"
        }
        prefs.edit().putString(storageKey, jsonStr).apply()
    }

    /**
     * Sınıfa ait duyuruları kaydeder ve buluta senkronize eder.
     */
    fun saveAnnouncements(context: Context, classId: String, announcements: List<Announcement>) {
        saveAnnouncementsLocalOnly(context, classId, announcements)
        for (announcement in announcements) {
            uploadAnnouncementToFirestore(context, classId, announcement)
        }
    }

    /**
     * Tek bir duyuruyu Firestore'a canlı yükler.
     */
    fun uploadAnnouncementToFirestore(context: Context, classId: String, announcement: Announcement) {
        if (classId.isBlank() || classId == "default") return
        if (announcement.id in getDeletedIdsForClass(context, classId)) return
        val db = getFirestore(context) ?: return
        syncScope.launch {
            try {
                val json = serializeAnnouncementJson(announcement.copy(classId = classId)).toString()
                val data = mapOf(
                    "id" to announcement.id,
                    "classId" to classId,
                    "title" to announcement.title,
                    "createdAt" to announcement.createdAt,
                    "json" to json,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("classrooms").document(classId)
                    .collection("announcements").document(announcement.id)
                    .set(data, SetOptions.merge())
                    .await()
                ClassActivityPulseHelper.markActivity(context, classId, ActivityPulseDomain.ANNOUNCEMENTS)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to upload announcement to Firestore", e)
            }
        }
    }

    /**
     * Anket oyunu Firestore üzerinde atomik işlemle (mevcut oyları ezmeden, silinen duyuruyu diriltmeden ve tek oy kilidini koruyarak) kaydeder.
     */
    fun recordPollVoteInFirestore(
        context: Context,
        classId: String,
        announcementId: String,
        optionId: String,
        voterLabel: String,
        voterAliases: Set<String>,
        voterAccountKeys: Set<String> = emptySet(),
        fallbackAnnouncement: Announcement,
        activeStudent: Student? = null,
        onResult: (accepted: Boolean, authoritativeAnnouncement: Announcement?) -> Unit = { _, _ -> }
    ) {
        if (classId.isBlank() || classId == "default") return
        val db = getFirestore(context) ?: return
        val docRef = db.collection("classrooms").document(classId)
            .collection("announcements").document(announcementId)
        syncScope.launch {
            try {
                val txOutcome = db.runTransaction { tx ->
                    val snap = tx.get(docRef)
                    // Öğretmen duyuruyu sildiyse kesinlikle yeniden oluşturma
                    if (!snap.exists()) return@runTransaction (false to null)
                    val raw = snap.getString("json") ?: return@runTransaction (false to null)
                    val baseAnn = try {
                        parseAnnouncementJson(JSONObject(raw))
                    } catch (_: Exception) {
                        return@runTransaction (false to null)
                    }

                    val currentPoll = baseAnn.poll ?: return@runTransaction (false to baseAnn.copy(classId = classId))
                    val updatedPoll = AnnouncementIdentityHelper.applySingleVote(
                        poll = currentPoll,
                        optionId = optionId,
                        voterLabel = voterLabel,
                        voterAliases = voterAliases,
                        voterAccountKeys = voterAccountKeys,
                        activeStudent = activeStudent
                    ) ?: return@runTransaction (false to baseAnn.copy(classId = classId))

                    val mergedAnn = baseAnn.copy(classId = classId, poll = updatedPoll)
                    val data = mapOf(
                        "id" to mergedAnn.id,
                        "classId" to classId,
                        "title" to mergedAnn.title,
                        "createdAt" to mergedAnn.createdAt,
                        "json" to serializeAnnouncementJson(mergedAnn).toString(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    tx.set(docRef, data, SetOptions.merge())
                    true to mergedAnn
                }.await()
                onResult(txOutcome.first, txOutcome.second)
            } catch (e: Exception) {
                Log.e(TAG, "Failed transactionally recording poll vote", e)
            }
        }
    }

    /**
     * Firestore map alan adı için nokta/özel karakter içermeyen deterministik güvenli anahtar üretir.
     */
    fun buildAnnouncementReceiptFieldKey(readerLabel: String): String {
        val normalized = readerLabel.trim().lowercase(Locale("tr", "TR"))
        val digest = try {
            java.security.MessageDigest.getInstance("SHA-256")
                .digest(normalized.toByteArray(Charsets.UTF_8))
                .take(10)
                .joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            normalized.hashCode().toUInt().toString(16)
        }
        return "r_$digest"
    }

    /**
     * Ayrı `announcement_receipts` koleksiyonundan (veya yerel cihaz önbelleğinden) gelen
     * okundu kayıtlarını duyuru listesiyle kayıpsız birleştirir.
     */
    fun mergeAnnouncementReadReceipts(
        announcements: List<Announcement>,
        externalReceiptsByAnnId: Map<String, Map<String, Long>>
    ): List<Announcement> {
        if (announcements.isEmpty() || externalReceiptsByAnnId.isEmpty()) return announcements
        return announcements.map { ann ->
            val extra = externalReceiptsByAnnId[ann.id]
            if (extra.isNullOrEmpty()) {
                ann
            } else {
                val minValidTs = if (ann.isEdited && ann.updatedAt > 0L) ann.updatedAt else 0L
                val merged = LinkedHashMap<String, Long>(ann.readReceipts)
                extra.forEach { (label, ts) ->
                    if (label.isNotBlank() && ts > 0L && ts >= minValidTs) {
                        val existing = merged[label]
                        if (existing == null || ts < existing) {
                            merged[label] = ts
                        }
                    }
                }
                if (merged == ann.readReceipts) ann else ann.copy(readReceipts = merged)
            }
        }
    }

    fun saveLocalAnnouncementReadReceipt(
        context: Context,
        classId: String,
        announcementId: String,
        readerLabel: String,
        readTimestamp: Long
    ) {
        if (classId.isBlank() || announcementId.isBlank() || readerLabel.isBlank()) return
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val key = "$KEY_LOCAL_ANN_READ_RECEIPTS_PREFIX$classId"
            val root = try {
                JSONObject(prefs.getString(key, null) ?: "{}")
            } catch (_: Exception) {
                JSONObject()
            }
            val annObj = root.optJSONObject(announcementId) ?: JSONObject()
            val existingTs = annObj.optLong(readerLabel, 0L)
            if (readTimestamp > existingTs) {
                annObj.put(readerLabel, readTimestamp)
                root.put(announcementId, annObj)
                if (root.length() > 80) {
                    val removeCount = root.length() - 80
                    val iter = root.keys()
                    val toRemove = mutableListOf<String>()
                    while (iter.hasNext() && toRemove.size < removeCount) {
                        val k = iter.next()
                        if (k != announcementId) toRemove.add(k)
                    }
                    toRemove.forEach { root.remove(it) }
                }
                prefs.edit().putString(key, root.toString()).apply()
            }
        } catch (_: Exception) {
        }
    }

    fun loadLocalAnnouncementReadReceipts(
        context: Context,
        classId: String
    ): Map<String, Map<String, Long>> {
        if (classId.isBlank()) return emptyMap()
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("$KEY_LOCAL_ANN_READ_RECEIPTS_PREFIX$classId", null)
            ?: return emptyMap()
        return try {
            val root = JSONObject(raw)
            val result = LinkedHashMap<String, Map<String, Long>>()
            val annKeys = root.keys()
            while (annKeys.hasNext()) {
                val annId = annKeys.next()
                val annObj = root.optJSONObject(annId) ?: continue
                val map = LinkedHashMap<String, Long>()
                val labelKeys = annObj.keys()
                while (labelKeys.hasNext()) {
                    val label = labelKeys.next()
                    val ts = annObj.optLong(label, 0L)
                    if (label.isNotBlank() && ts > 0L) {
                        map[label] = ts
                    }
                }
                if (map.isNotEmpty()) {
                    result[annId] = map
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun clearLocalAnnouncementReadReceiptsForAnnouncement(
        context: Context,
        classId: String,
        announcementId: String
    ) {
        if (classId.isBlank() || announcementId.isBlank()) return
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val key = "$KEY_LOCAL_ANN_READ_RECEIPTS_PREFIX$classId"
            val raw = prefs.getString(key, null) ?: return
            val root = JSONObject(raw)
            if (root.has(announcementId)) {
                root.remove(announcementId)
                prefs.edit().putString(key, root.toString()).apply()
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Duyuru okundu bilgisini ortak `announcements/{id}` belgesine yazmak yerine
     * yalnızca öğretmenin dinlediği ayrı `announcement_receipts/{id}` belgesine yazar (0x veli fan-out).
     */
    fun recordAnnouncementReadInFirestore(
        context: Context,
        classId: String,
        announcementId: String,
        readerLabel: String,
        readTimestamp: Long,
        fallbackAnnouncement: Announcement
    ) {
        val appCtx = context.applicationContext ?: context
        saveLocalAnnouncementReadReceipt(appCtx, classId, announcementId, readerLabel, readTimestamp)
        if (classId.isBlank() || classId == "default" || announcementId.isBlank() || readerLabel.isBlank()) return
        val db = getFirestore(appCtx) ?: return
        val safeKey = buildAnnouncementReceiptFieldKey(readerLabel)
        val receiptRef = db.collection("classrooms").document(classId)
            .collection(COLL_ANNOUNCEMENT_RECEIPTS).document(announcementId)
        val payload = mapOf(
            "announcementId" to announcementId,
            "classId" to classId,
            "updatedAt" to System.currentTimeMillis(),
            "entries" to mapOf(
                safeKey to mapOf(
                    "label" to readerLabel,
                    "ts" to readTimestamp
                )
            )
        )
        syncScope.launch {
            try {
                receiptRef.set(payload, SetOptions.merge()).await()
            } catch (e: Exception) {
                Log.e(TAG, "Failed recording announcement read receipt", e)
            }
        }
    }

    /**
     * Duyuru düzenlendiğinde veya silindiğinde ayrı okundu kayıtlarını da temizler.
     */
    fun clearAnnouncementReadReceiptsInFirestore(
        context: Context,
        classId: String,
        announcementId: String
    ) {
        val appCtx = context.applicationContext ?: context
        clearLocalAnnouncementReadReceiptsForAnnouncement(appCtx, classId, announcementId)
        if (classId.isBlank() || classId == "default" || announcementId.isBlank()) return
        val db = getFirestore(appCtx) ?: return
        syncScope.launch {
            try {
                db.collection("classrooms").document(classId)
                    .collection(COLL_ANNOUNCEMENT_RECEIPTS).document(announcementId)
                    .delete()
                    .await()
            } catch (e: Exception) {
                Log.w(TAG, "Failed clearing announcement read receipts for $announcementId: ${e.message}")
            }
        }
    }

    /**
     * Yalnızca öğretmen rolü için ayrı `announcement_receipts` koleksiyonunu canlı dinler.
     * Veliler bu koleksiyonu hiç dinlemediği için okundu bildirimleri veli kotası tüketmez.
     */
    fun observeFirestoreAnnouncementReadReceiptsForTeacher(
        context: Context,
        classId: String,
        limitCount: Long = LIVE_ANNOUNCEMENTS_WINDOW_LIMIT,
        onUpdate: (Map<String, Map<String, Long>>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val db = getFirestore(context) ?: return null
        val safeLimit = limitCount.coerceIn(5L, 30L)
        return FirestoreListenerHub.subscribe<Map<String, Map<String, Long>>>(
            key = "announcement_receipts:$classId:$safeLimit",
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                try {
                    db.collection("classrooms").document(classId)
                        .collection(COLL_ANNOUNCEMENT_RECEIPTS)
                        .orderBy("updatedAt", Query.Direction.DESCENDING)
                        .limit(safeLimit)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null || snapshot == null) {
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded("announcement_receipts:$classId")
                                }
                                return@addSnapshotListener
                            }
                            try {
                                val byAnn = LinkedHashMap<String, Map<String, Long>>()
                                for (doc in snapshot.documents) {
                                    val annId = doc.getString("announcementId")?.takeIf { it.isNotBlank() } ?: doc.id
                                    val rawEntries = doc.get("entries") as? Map<*, *> ?: continue
                                    val receipts = LinkedHashMap<String, Long>()
                                    rawEntries.values.forEach { rawVal ->
                                        val entryMap = rawVal as? Map<*, *> ?: return@forEach
                                        val label = (entryMap["label"] as? String)?.trim().orEmpty()
                                        val ts = when (val rawTs = entryMap["ts"]) {
                                            is Number -> rawTs.toLong()
                                            is String -> rawTs.trim().toLongOrNull() ?: 0L
                                            else -> 0L
                                        }
                                        if (label.isNotBlank() && ts > 0L) {
                                            receipts[label] = ts
                                        }
                                    }
                                    if (receipts.isNotEmpty()) {
                                        byAnn[annId] = receipts
                                    }
                                }
                                dispatch(byAnn)
                            } catch (e: Exception) {
                                Log.e(TAG, "Failed parsing announcement_receipts snapshot", e)
                            }
                        }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed subscribing to announcement_receipts", e)
                    null
                }
            },
            onUpdate = onUpdate
        )
    }

    /**
     * Duyuruyu Firestore'dan kalıcı olarak siler ve yerel önbellekte silindi olarak işaretler.
     */
    fun deleteAnnouncementFromFirestore(context: Context, classId: String, announcementId: String) {
        markAnnouncementDeleted(context, classId, announcementId)
        clearAnnouncementReadReceiptsInFirestore(context, classId, announcementId)
        if (classId.isBlank() || classId == "default") return
        val db = getFirestore(context) ?: return
        syncScope.launch {
            try {
                db.collection("classrooms").document(classId)
                    .collection("announcements").document(announcementId)
                    .delete()
                    .await()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete announcement from Firestore", e)
            }
        }
    }

    /**
     * Firestore üzerinden sınıfa ait duyuruları gerçek zamanlı dinler.
     * Bulut (Firestore) tek doğruluk kaynağıdır; boş veya silinmiş duyuruları yerel önbellekten asla geri yüklemez.
     */
    fun observeFirestoreAnnouncements(
        context: Context,
        classId: String,
        limitCount: Long = LIVE_ANNOUNCEMENTS_WINDOW_LIMIT,
        onUpdate: (List<Announcement>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        val safeLimit = limitCount.coerceIn(5L, 30L)
        val hubKey = "announcements:$classId:$safeLimit"
        return FirestoreListenerHub.subscribe(
            key = hubKey,
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                try {
                    db.collection("classrooms").document(classId)
                        .collection("announcements")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(safeLimit)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null || snapshot == null) {
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, hubKey)
                                }
                                if (error != null) {
                                    FirestoreListenerHub.reportUpstreamError(hubKey, error)
                                }
                                return@addSnapshotListener
                            }
                            try {
                                val deletedIds = getDeletedIdsForClass(appCtx, classId)
                                val isServerConfirmed = !snapshot.metadata.isFromCache && !snapshot.metadata.hasPendingWrites()
                                val list = mutableListOf<Announcement>()
                                for (doc in snapshot.documents) {
                                    val jsonStr = doc.getString("json")
                                    if (!jsonStr.isNullOrBlank()) {
                                        try {
                                            val ann = parseAnnouncementJson(JSONObject(jsonStr))
                                            if (ann.id == "ann_1" || ann.id == "ann_2") continue
                                            if (ann.id in deletedIds) {
                                                // Öğretmenin sildiği duyuru eşzamanlı yazma nedeniyle sunucuda kaldıysa tekrar sil
                                                if (isServerConfirmed) {
                                                    doc.reference.delete()
                                                }
                                                continue
                                            }
                                            list.add(ann)
                                        } catch (_: Exception) {}
                                    }
                                }
                                list.sortByDescending { it.createdAt }
                                val localReceipts = loadLocalAnnouncementReadReceipts(appCtx, classId)
                                val mergedList = mergeAnnouncementReadReceipts(list, localReceipts)
                                val isFromCache = snapshot.metadata.isFromCache
                                if (!isFromCache || mergedList.isNotEmpty()) {
                                    val cachedLocal = loadAnnouncements(appCtx, classId, emptyList())
                                    val mergedForLocal = mergeAnnouncementsWindowPreservingOlder(
                                        liveWindow = mergedList,
                                        cachedLocal = cachedLocal,
                                        deletedIds = deletedIds,
                                        queryLimit = safeLimit.toInt(),
                                        rawCloudDocCount = snapshot.documents.size,
                                        isFromCache = isFromCache
                                    )
                                    saveAnnouncementsLocalOnly(appCtx, classId, mergedForLocal)
                                }
                                dispatch(mergedList)
                            } catch (e: Exception) {
                                Log.e(TAG, "Failed parsing announcements snapshot", e)
                            }
                        }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to register announcements snapshot listener", e)
                    null
                }
            },
            onUpdate = onUpdate
        )
    }

    /**
     * Canlı 5 duyuruluk sunucu penceresi geldiğinde:
     * - Sunucu `< queryLimit` ham belge döndürdüyse tüm sınıf duyuruları gelmiş demektir; silinenler temizlenir.
     * - Sunucu `>= queryLimit` belge döndürdüyse (daha eski duyurular varsa), pencere tabanının
     *   (`windowFloorCreatedAt`) altında kalan ve daha önce "Daha eski duyuruları yükle" ile
     *   önbelleğe alınmış duyurular silinmez; yalnızca canlı pencere içindeki silmeler uygulanır.
     */
    fun mergeAnnouncementsWindowPreservingOlder(
        liveWindow: List<Announcement>,
        cachedLocal: List<Announcement>,
        deletedIds: Set<String> = emptySet(),
        queryLimit: Int = LIVE_ANNOUNCEMENTS_WINDOW_LIMIT.toInt(),
        rawCloudDocCount: Int = liveWindow.size,
        isFromCache: Boolean = false
    ): List<Announcement> {
        val byId = LinkedHashMap<String, Announcement>()
        liveWindow.forEach { ann ->
            if (ann.id.isNotBlank() && ann.id !in deletedIds) {
                byId[ann.id] = ann
            }
        }
        val mayHaveMoreOlder = isFromCache || (queryLimit > 0 && rawCloudDocCount >= queryLimit)
        if (!mayHaveMoreOlder) {
            return byId.values.sortedByDescending { it.createdAt }
        }
        val windowFloorCreatedAt = liveWindow.minOfOrNull { it.createdAt }
        cachedLocal.forEach { ann ->
            if (ann.id.isBlank() || ann.id in deletedIds || byId.containsKey(ann.id)) {
                return@forEach
            }
            val isOlderThanLiveWindow = isFromCache ||
                windowFloorCreatedAt == null ||
                ann.createdAt < windowFloorCreatedAt
            if (isOlderThanLiveWindow) {
                byId[ann.id] = ann
            }
        }
        return byId.values.sortedByDescending { it.createdAt }
    }

    /**
     * Canlı 5 duyuru ile isteğe bağlı olarak yüklenen daha eski duyuruları birleştirir.
     * Canlı akışta gelen güncel sürüm aynı kimlikteki eski kopyanın üzerine yazılır.
     */
    fun mergeLiveAndOlderAnnouncements(
        liveAnnouncements: List<Announcement>,
        olderAnnouncements: List<Announcement>,
        deletedIds: Set<String> = emptySet()
    ): List<Announcement> {
        val byId = LinkedHashMap<String, Announcement>()
        liveAnnouncements.forEach { ann ->
            if (ann.id.isNotBlank() && ann.id !in deletedIds) {
                byId[ann.id] = ann
            }
        }
        olderAnnouncements.forEach { ann ->
            if (ann.id.isNotBlank() && ann.id !in deletedIds && !byId.containsKey(ann.id)) {
                byId[ann.id] = ann
            }
        }
        return byId.values.sortedByDescending { it.createdAt }
    }

    /**
     * "Daha eski duyuruları yükle" tıklandığında tek seferlik sorguyla sıradaki 5 duyuruyu getirir.
     * Öğretmen rolündeyse yalnızca yeni yüklenen bu 5 duyurunun okunma raporlarını doğrudan belge ID ile çeker.
     */
    fun loadOlderAnnouncementsPage(
        context: Context,
        classId: String,
        beforeCreatedAt: Long,
        pageSize: Long = OLDER_ANNOUNCEMENTS_PAGE_SIZE,
        fetchTeacherReceipts: Boolean = false,
        onResult: (
            olderAnnouncements: List<Announcement>,
            olderReceipts: Map<String, Map<String, Long>>,
            hasMore: Boolean
        ) -> Unit
    ) {
        if (classId.isBlank() || classId == "default" || beforeCreatedAt <= 0L) {
            onResult(emptyList(), emptyMap(), false)
            return
        }
        val appCtx = context.applicationContext ?: context
        val db = getFirestore(appCtx)
        if (db == null) {
            onResult(emptyList(), emptyMap(), false)
            return
        }
        val safePageSize = pageSize.coerceIn(1L, 15L)
        syncScope.launch {
            try {
                val deletedIds = getDeletedIdsForClass(appCtx, classId)
                val snap = db.collection("classrooms").document(classId)
                    .collection("announcements")
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .startAfter(beforeCreatedAt)
                    .limit(safePageSize + 1)
                    .get()
                    .await()

                val parsed = mutableListOf<Announcement>()
                for (doc in snap.documents) {
                    val jsonStr = doc.getString("json")
                    if (!jsonStr.isNullOrBlank()) {
                        try {
                            val ann = parseAnnouncementJson(JSONObject(jsonStr))
                            if (ann.id == "ann_1" || ann.id == "ann_2" || ann.id in deletedIds) continue
                            parsed.add(ann)
                        } catch (_: Exception) {}
                    }
                }
                parsed.sortByDescending { it.createdAt }
                val hasMore = snap.documents.size > safePageSize || parsed.size > safePageSize
                val pageRaw = parsed.take(safePageSize.toInt())
                val localReceipts = loadLocalAnnouncementReadReceipts(appCtx, classId)

                val teacherReceiptsMap = LinkedHashMap<String, Map<String, Long>>()
                if (fetchTeacherReceipts && pageRaw.isNotEmpty()) {
                    val receiptsCol = db.collection("classrooms").document(classId)
                        .collection(COLL_ANNOUNCEMENT_RECEIPTS)
                    pageRaw.forEach { ann ->
                        try {
                            val rDoc = receiptsCol.document(ann.id).get().await()
                            if (rDoc.exists()) {
                                val rawEntries = rDoc.get("entries") as? Map<*, *>
                                if (rawEntries != null) {
                                    val receipts = LinkedHashMap<String, Long>()
                                    rawEntries.values.forEach { rawVal ->
                                        val entryMap = rawVal as? Map<*, *> ?: return@forEach
                                        val label = (entryMap["label"] as? String)?.trim().orEmpty()
                                        val ts = when (val rawTs = entryMap["ts"]) {
                                            is Number -> rawTs.toLong()
                                            is String -> rawTs.trim().toLongOrNull() ?: 0L
                                            else -> 0L
                                        }
                                        if (label.isNotBlank() && ts > 0L) {
                                            receipts[label] = ts
                                        }
                                    }
                                    if (receipts.isNotEmpty()) {
                                        teacherReceiptsMap[ann.id] = receipts
                                    }
                                }
                            }
                        } catch (_: Exception) {}
                    }
                }

                var mergedPage = mergeAnnouncementReadReceipts(pageRaw, localReceipts)
                if (teacherReceiptsMap.isNotEmpty()) {
                    mergedPage = mergeAnnouncementReadReceipts(mergedPage, teacherReceiptsMap)
                }
                onResult(mergedPage, teacherReceiptsMap, hasMore)
            } catch (e: Exception) {
                if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "announcements_load_older:$classId")
                }
                Log.w(TAG, "loadOlderAnnouncementsPage failed: ${e.message}")
                onResult(emptyList(), emptyMap(), false)
            }
        }
    }

    private val SAMPLE_MESSAGE_IDS = setOf("msg_1", "msg_2", "msg_3", "msg_4", "msg_5")
    private const val KEY_NOTIFIED_MESSAGE_IDS_PREFIX = "notified_msg_ids_"
    private const val KEY_CHAT_CLEAR_TIMESTAMPS_PREFIX = "chat_clear_ts_"
    private const val KEY_ACTIVITY_BASELINE_PREFIX = "activity_baseline_ts_"
    private const val KEY_SEEN_ACTIVITY_EVENTS_PREFIX = "seen_activity_events_"

    fun isSampleChatMessage(msg: ChatMessage): Boolean {
        return msg.id in SAMPLE_MESSAGE_IDS || msg.studentId.startsWith("student_test_")
    }

    /**
     * Sınıfa ait sohbet mesajlarını yükler; sadece gerçek mesajları getirir.
     */
    fun loadChatMessages(
        context: Context,
        classId: String,
        students: List<Student>,
        allowDefaultFallback: Boolean = true
    ): List<ChatMessage> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val rawJson = (if (classId.isNotBlank()) prefs.getString(KEY_CHAT_MESSAGES_PREFIX + classId, null) else null)
            ?: if (allowDefaultFallback) prefs.getString(KEY_CHAT_MESSAGES_PREFIX + "default", null) else null

        if (!rawJson.isNullOrBlank()) {
            try {
                val list = mutableListOf<ChatMessage>()
                val jsonArray = JSONArray(rawJson)
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    val msg = parseChatMessageJson(obj)
                    if (!isSampleChatMessage(msg)) {
                        list.add(msg)
                    }
                }
                return list.sortedBy { it.timestamp }
            } catch (_: Exception) {
            }
        }

        return emptyList()
    }

    /**
     * Sohbet mesajlarını yalnızca yerel önbelleğe (SharedPreferences) hızlıca kaydeder.
     */
    fun saveChatMessagesLocal(context: Context, classId: String, messages: List<ChatMessage>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonArray = JSONArray()
        for (msg in messages) {
            jsonArray.put(serializeChatMessageJson(msg))
        }
        val str = jsonArray.toString()
        val editor = prefs.edit()
        if (classId.isNotBlank()) {
            editor.putString(KEY_CHAT_MESSAGES_PREFIX + classId, str)
        }
        editor.putString(KEY_CHAT_MESSAGES_PREFIX + "default", str)
        editor.apply()
    }

    /**
     * Sohbet mesajlarını kaydeder ve buluta yükler.
     */
    fun saveChatMessages(context: Context, classId: String, messages: List<ChatMessage>) {
        saveChatMessagesLocal(context, classId, messages)
        messages.lastOrNull()?.let { latest ->
            uploadChatMessageToFirestore(context, classId, latest)
        }
    }

    /**
     * Tek bir sohbet mesajını Firestore'a canlı yükler ve teslim durumunu günceller.
     */
    fun uploadChatMessageToFirestore(
        context: Context,
        classId: String,
        message: ChatMessage,
        onFailure: ((Exception) -> Unit)? = null
    ) {
        if (classId.isBlank() || classId == "default") {
            onFailure?.invoke(IllegalStateException("Aktif sınıf bulunamadı"))
            return
        }
        val db = getFirestore(context)
        if (db == null) {
            onFailure?.invoke(IllegalStateException("Firestore bağlantısı kurulamadı"))
            return
        }
        syncScope.launch {
            try {
                val now = System.currentTimeMillis()
                val isPendingScheduled = message.isPendingScheduled(now)
                val deliveredMessage = when {
                    isPendingScheduled -> message.copy(
                        classId = classId,
                        status = MessageStatus.SENT,
                        deliveredAt = null
                    )
                    message.status == MessageStatus.SENT -> message.copy(
                        classId = classId,
                        status = MessageStatus.DELIVERED,
                        deliveredAt = message.deliveredAt ?: now
                    )
                    else -> message.copy(
                        classId = classId,
                        deliveredAt = message.deliveredAt ?: message.timestamp
                    )
                }
                val json = serializeChatMessageJson(deliveredMessage).toString()
                val data = hashMapOf<String, Any?>(
                    "id" to deliveredMessage.id,
                    "classId" to classId,
                    "studentId" to deliveredMessage.studentId,
                    "parentEmail" to deliveredMessage.parentEmail,
                    "isFromTeacher" to deliveredMessage.isFromTeacher,
                    "timestamp" to deliveredMessage.timestamp,
                    "status" to deliveredMessage.status.name,
                    "deliveredAt" to deliveredMessage.deliveredAt,
                    "readAt" to deliveredMessage.readAt,
                    "scheduledFor" to deliveredMessage.scheduledFor,
                    "expireAt" to Timestamp(Date(deliveredMessage.expiresAtMillis())),
                    "json" to json,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("classrooms").document(classId)
                    .collection("messages").document(deliveredMessage.id)
                    .set(data, SetOptions.merge())
                    .addOnSuccessListener {
                        ClassActivityPulseHelper.markActivity(context, classId, ActivityPulseDomain.MESSAGES)
                    }
                    .addOnFailureListener { e ->
                        Log.e(TAG, "Failed to upload chat message ${deliveredMessage.id}", e)
                        onFailure?.invoke(e)
                    }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to upload chat message to Firestore", e)
                onFailure?.invoke(e)
            }
        }
    }

    /**
     * Toplu gönderilen sohbet mesajlarını Firestore WriteBatch ile toplu yükler (500'lü gruplar halinde).
     */
    fun uploadChatMessagesBatchToFirestore(
        context: Context,
        classId: String,
        messages: List<ChatMessage>,
        onFailure: ((Exception) -> Unit)? = null
    ) {
        if (messages.isEmpty()) return
        if (classId.isBlank() || classId == "default") {
            onFailure?.invoke(IllegalStateException("Aktif sınıf bulunamadı"))
            return
        }
        val db = getFirestore(context)
        if (db == null) {
            onFailure?.invoke(IllegalStateException("Firestore bağlantısı kurulamadı"))
            return
        }
        syncScope.launch {
            try {
                val now = System.currentTimeMillis()
                val collectionRef = db.collection("classrooms").document(classId).collection("messages")
                messages.chunked(450).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { message ->
                        val isPendingScheduled = message.isPendingScheduled(now)
                        val deliveredMessage = when {
                            isPendingScheduled -> message.copy(
                                classId = classId,
                                status = MessageStatus.SENT,
                                deliveredAt = null
                            )
                            message.status == MessageStatus.SENT -> message.copy(
                                classId = classId,
                                status = MessageStatus.DELIVERED,
                                deliveredAt = message.deliveredAt ?: now
                            )
                            else -> message.copy(
                                classId = classId,
                                deliveredAt = message.deliveredAt ?: message.timestamp
                            )
                        }
                        val json = serializeChatMessageJson(deliveredMessage).toString()
                        val data = hashMapOf<String, Any?>(
                            "id" to deliveredMessage.id,
                            "classId" to classId,
                            "studentId" to deliveredMessage.studentId,
                            "parentEmail" to deliveredMessage.parentEmail,
                            "isFromTeacher" to deliveredMessage.isFromTeacher,
                            "timestamp" to deliveredMessage.timestamp,
                            "status" to deliveredMessage.status.name,
                            "deliveredAt" to deliveredMessage.deliveredAt,
                            "readAt" to deliveredMessage.readAt,
                            "scheduledFor" to deliveredMessage.scheduledFor,
                            "expireAt" to Timestamp(Date(deliveredMessage.expiresAtMillis())),
                            "json" to json,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        batch.set(collectionRef.document(deliveredMessage.id), data, SetOptions.merge())
                    }
                    batch.commit().addOnFailureListener { e ->
                        Log.e(TAG, "Failed to batch upload bulk chat messages", e)
                        onFailure?.invoke(e)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to batch upload chat messages to Firestore", e)
                onFailure?.invoke(e)
            }
        }
    }

    /**
     * İki yönlü okundu durumlarını Firestore'a işler (yalnızca durumu READ olan mesajları yazar).
     */
    fun markChatMessagesReadInFirestore(context: Context, classId: String, readMessages: List<ChatMessage>) {
        if (classId.isBlank() || classId == "default" || readMessages.isEmpty()) return
        val db = getFirestore(context) ?: return
        val pendingMessages = readMessages.filter { msg ->
            msg.id.isNotBlank() && dispatchedReadMessageKeys.add("$classId|${msg.id}")
        }
        if (pendingMessages.isEmpty()) return

        syncScope.launch {
            try {
                val now = System.currentTimeMillis()
                val colRef = db.collection("classrooms").document(classId).collection("messages")
                pendingMessages.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { msg ->
                        val readMsg = msg.copy(
                            classId = classId,
                            status = MessageStatus.READ,
                            deliveredAt = msg.deliveredAt ?: msg.timestamp,
                            readAt = msg.readAt ?: now
                        )
                        val data = hashMapOf<String, Any?>(
                            "id" to readMsg.id,
                            "classId" to classId,
                            "studentId" to readMsg.studentId,
                            "parentEmail" to readMsg.parentEmail,
                            "isFromTeacher" to readMsg.isFromTeacher,
                            "timestamp" to readMsg.timestamp,
                            "status" to MessageStatus.READ.name,
                            "deliveredAt" to readMsg.deliveredAt,
                            "readAt" to readMsg.readAt,
                            "expireAt" to Timestamp(Date(readMsg.expiresAtMillis())),
                            "json" to serializeChatMessageJson(readMsg).toString(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        batch.set(colRef.document(readMsg.id), data, SetOptions.merge())
                    }
                    batch.commit().await()
                }
                synchronized(dispatchedReadMessageKeys) {
                    if (dispatchedReadMessageKeys.size > 1200) {
                        val keep = dispatchedReadMessageKeys.toList().takeLast(600)
                        dispatchedReadMessageKeys.clear()
                        dispatchedReadMessageKeys.addAll(keep)
                    }
                }
            } catch (e: Exception) {
                pendingMessages.forEach { dispatchedReadMessageKeys.remove("$classId|${it.id}") }
                Log.e(TAG, "Failed to mark chat messages read in Firestore", e)
            }
        }
    }

    /**
     * Tek dokunuşla emoji tepkisini Firestore'daki ilgili katılımcı anahtarına atomik olarak yazar.
     * Kaldırılan tepki "" olarak yazılır, böylece diğer katılımcıların tepkileri ezilmez.
     */
    fun updateChatMessageReactionInFirestore(
        context: Context,
        classId: String,
        messageId: String,
        participantKey: String,
        emojiOrEmpty: String
    ) {
        if (classId.isBlank() || classId == "default" || messageId.isBlank()) return
        val db = getFirestore(context) ?: return
        syncScope.launch {
            try {
                val patch = mapOf<String, Any>(
                    "reactions" to mapOf(participantKey to emojiOrEmpty),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("classrooms").document(classId)
                    .collection("messages").document(messageId)
                    .set(patch, SetOptions.merge())
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update chat reaction in Firestore", e)
            }
        }
    }

    /**
     * Henüz alıcıya ulaşmamış zamanlanmış mesaj iptal edildiğinde/silindiğinde Firestore belgesini temizler.
     */
    fun deleteChatMessageFromFirestore(
        context: Context,
        classId: String,
        messageId: String
    ) {
        if (classId.isBlank() || classId == "default" || messageId.isBlank()) return
        val db = getFirestore(context) ?: return
        syncScope.launch {
            try {
                db.collection("classrooms").document(classId)
                    .collection("messages").document(messageId)
                    .delete()
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete scheduled chat message from Firestore", e)
            }
        }
    }

    private fun parseChatMessageDocument(
        doc: com.google.firebase.firestore.DocumentSnapshot
    ): ChatMessage? {
        val jsonStr = doc.getString("json")
        if (jsonStr.isNullOrBlank()) return null
        return try {
            val msg = parseChatMessageJson(JSONObject(jsonStr))
            val statusOverride = doc.getString("status")?.let {
                try { MessageStatus.valueOf(it) } catch (_: Exception) { null }
            }
            val hiddenForTeacherOverride = doc.getBoolean("hiddenForTeacher")
            val hiddenForParentsOverride = (doc.get("hiddenForParents") as? List<*>)
                ?.mapNotNull { it?.toString() }
            val deletedForEveryoneOverride = doc.getBoolean("isDeletedForEveryone")
            val deliveredAtOverride = if (doc.contains("deliveredAt")) {
                doc.getLong("deliveredAt")?.takeIf { it > 0L }
            } else {
                msg.deliveredAt
            }
            val readAtOverride = if (doc.contains("readAt")) {
                doc.getLong("readAt")?.takeIf { it > 0L }
            } else {
                msg.readAt
            }
            val scheduledForOverride = if (doc.contains("scheduledFor")) {
                doc.getLong("scheduledFor")?.takeIf { it > 0L }
            } else {
                msg.scheduledFor
            }
            val timestampOverride = doc.getLong("timestamp")?.takeIf { it > 0L } ?: msg.timestamp
            val reactionsOverride = (doc.get("reactions") as? Map<*, *>)?.let { rawMap ->
                rawMap.entries.mapNotNull { (k, v) ->
                    val keyStr = k?.toString()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val valStr = v?.toString()?.trim().orEmpty()
                    if (valStr.isNotBlank()) keyStr to valStr else null
                }.toMap()
            } ?: msg.reactions

            val mergedHiddenParents = if (hiddenForParentsOverride != null) {
                (msg.hiddenForParentEmails + hiddenForParentsOverride).distinct()
            } else {
                msg.hiddenForParentEmails
            }
            val resolvedDeleted = deletedForEveryoneOverride ?: msg.isDeletedForEveryone
            val resolved = msg.copy(
                timestamp = timestampOverride,
                status = statusOverride ?: msg.status,
                text = if (resolvedDeleted) "" else msg.text,
                hiddenForTeacher = hiddenForTeacherOverride ?: msg.hiddenForTeacher,
                hiddenForParentEmails = mergedHiddenParents,
                isDeletedForEveryone = resolvedDeleted,
                reactions = reactionsOverride,
                deliveredAt = deliveredAtOverride,
                readAt = readAtOverride,
                scheduledFor = scheduledForOverride
            )
            if (!isSampleChatMessage(resolved)) resolved else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Firestore üzerinden sınıfa ait sohbet mesajlarını gerçek zamanlı dinler (Öğretmen görünümü).
     * Veli öğretmenine, öğretmen veliye mesaj yazdığı anda ekranda anlık belirir.
     */
    fun observeFirestoreChatMessages(
        context: Context,
        classId: String,
        onUpdate: (List<ChatMessage>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        return FirestoreListenerHub.subscribe(
            key = "messages:$classId",
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                try {
                    db.collection("classrooms").document(classId)
                        .collection("messages")
                        .orderBy("timestamp", Query.Direction.DESCENDING)
                        .limit(LIVE_CHAT_WINDOW_LIMIT)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null || snapshot == null) {
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "messages:$classId")
                                }
                                if (error != null) {
                                    Log.e(TAG, "Chat messages snapshot error", error)
                                    FirestoreListenerHub.reportUpstreamError("messages:$classId", error)
                                }
                                return@addSnapshotListener
                            }
                            try {
                                val list = mutableListOf<ChatMessage>()
                                for (doc in snapshot.documents) {
                                    parseChatMessageDocument(doc)?.let { list.add(it) }
                                }
                                val isFromCache = snapshot.metadata.isFromCache
                                if (isFromCache && list.isEmpty()) {
                                    val localMessages = loadChatMessages(appCtx, classId, emptyList(), allowDefaultFallback = false)
                                    if (localMessages.isNotEmpty()) {
                                        dispatch(localMessages)
                                        return@addSnapshotListener
                                    }
                                }
                                val isLocalParentRole = appCtx
                                    .getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
                                    .getString("key_saved_role", "")
                                    ?.equals(com.example.data.model.UserRole.PARENT.code, ignoreCase = true) == true
                                if (list.isEmpty() && !isFromCache && !isLocalParentRole &&
                                    chatRecoveryAttemptedClasses.add(classId)
                                ) {
                                    val localMessages = loadChatMessages(appCtx, classId, emptyList(), allowDefaultFallback = false)
                                    if (localMessages.isNotEmpty()) {
                                        uploadChatMessagesBatchToFirestore(appCtx, classId, localMessages)
                                        dispatch(localMessages)
                                        return@addSnapshotListener
                                    }
                                }
                                val activeList = filterNonExpiredChatMessages(list)
                                activeList.sortedBy { it.timestamp }.let { sortedActive ->
                                    if (!isFromCache || sortedActive.isNotEmpty()) {
                                        saveChatMessagesLocal(appCtx, classId, sortedActive)
                                    }
                                    if (!isFromCache && !isLocalParentRole) {
                                        purgeExpiredChatMessagesForTeacher(appCtx, classId, list)
                                    }
                                    dispatch(sortedActive)
                                }
                            } catch (e: Exception) {
                                Log.e(TAG, "Failed parsing chat messages snapshot", e)
                            }
                        }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to register chat messages snapshot listener", e)
                    null
                }
            },
            onUpdate = onUpdate
        )
    }

    fun filterNonExpiredChatMessages(
        messages: List<ChatMessage>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ChatMessage> {
        return messages.filterNot { it.isExpired24h(nowMillis) }
    }

    fun shouldRunExpiredChatCleanup(
        lastRunAtMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (lastRunAtMs <= 0L) return true
        return (nowMs - lastRunAtMs) >= EXPIRED_CHAT_CLEANUP_INTERVAL_MS
    }

    fun buildTeacherClearedSystemMessage(
        classId: String,
        student: Student,
        teacherName: String,
        nowMs: Long = System.currentTimeMillis()
    ): ChatMessage {
        val resolvedParentName = student.parentName?.takeIf { it.isNotBlank() }
            ?: student.allLinkedParents.firstOrNull()?.name?.takeIf { it.isNotBlank() }
            ?: "Veli"
        return ChatMessage(
            id = ChatMessage.buildTeacherClearedNoticeId(student.id),
            classId = classId,
            studentId = student.id,
            studentNumber = student.studentNumber,
            studentName = student.fullName,
            parentName = resolvedParentName,
            parentEmail = "",
            isFromTeacher = true,
            senderName = teacherName.ifBlank { "Sınıf Öğretmeni" },
            text = ChatMessage.TEACHER_CLEARED_NOTICE_TEXT,
            timestamp = nowMs,
            status = MessageStatus.READ,
            deliveredAt = nowMs,
            readAt = nowMs
        )
    }

    /**
     * 24 saati dolmuş mesajları öğretmen cihazından 6 saatte en fazla 1 kez Firestore'dan kalıcı olarak siler.
     * Ek okuma maliyeti üretmeden halihazırda öğretmen akışına düşen süresi dolmuş belgeleri temizler.
     */
    fun purgeExpiredChatMessagesForTeacher(
        context: Context,
        classId: String,
        observedMessages: List<ChatMessage>
    ) {
        if (classId.isBlank() || classId == "default") return
        val appCtx = context.applicationContext ?: context
        val isLocalParentRole = appCtx
            .getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
            .getString("key_saved_role", "")
            ?.equals(com.example.data.model.UserRole.PARENT.code, ignoreCase = true) == true
        if (isLocalParentRole) return

        val now = System.currentTimeMillis()
        val expiredIds = observedMessages
            .filter { it.id.isNotBlank() && it.isExpired24h(now) }
            .map { it.id }
            .distinct()
        if (expiredIds.isEmpty()) return

        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastRunAt = prefs.getLong("$KEY_EXPIRED_CHAT_CLEANUP_AT_PREFIX$classId", 0L)
        if (!shouldRunExpiredChatCleanup(lastRunAt, now)) return

        val db = getFirestore(appCtx) ?: return
        prefs.edit().putLong("$KEY_EXPIRED_CHAT_CLEANUP_AT_PREFIX$classId", now).apply()

        syncScope.launch {
            try {
                val colRef = db.collection("classrooms").document(classId).collection("messages")
                expiredIds.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { msgId -> batch.delete(colRef.document(msgId)) }
                    batch.commit().await()
                }
            } catch (e: Exception) {
                if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "messages_expire_cleanup:$classId")
                }
                Log.w(TAG, "Expired chat cleanup skipped/failed: ${e.message}")
            }
        }
    }

    /**
     * Öğretmenin seçtiği velilerin veya tüm sınıfın mesajlarını Firestore'dan KALICI olarak siler.
     * Silinen her sohbet için velinin görebileceği tek bir 24 saatlik sistem bilgi notu yazar:
     * "Bu sohbetin mesaj geçmişi öğretmeniniz tarafından temizlendi."
     */
    fun permanentlyClearChatsByTeacher(
        context: Context,
        classId: String,
        targetStudentIds: Set<String>,
        clearAll: Boolean,
        currentMessages: List<ChatMessage>,
        students: List<Student>,
        teacherName: String,
        onComplete: (deletedCount: Int, affectedStudents: Int) -> Unit = { _, _ -> },
        onFailure: (Exception) -> Unit = {}
    ) {
        if (classId.isBlank() || classId == "default") {
            onFailure(IllegalStateException("Aktif sınıf bulunamadı"))
            return
        }
        val appCtx = context.applicationContext ?: context
        val db = getFirestore(appCtx)
        if (db == null) {
            onFailure(IllegalStateException("Firestore bağlantısı kurulamadı"))
            return
        }

        val cleanTargetIds = targetStudentIds.map { it.trim() }.filter { it.isNotBlank() }.toSet()
        if (!clearAll && cleanTargetIds.isEmpty()) {
            onComplete(0, 0)
            return
        }

        syncScope.launch {
            try {
                val colRef = db.collection("classrooms").document(classId).collection("messages")
                val docIdsToDelete = linkedSetOf<String>()
                val affectedStudentIds = linkedSetOf<String>()

                // 1. Bellekteki bilinen mesajları topla
                currentMessages.forEach { msg ->
                    val matches = clearAll || msg.studentId in cleanTargetIds
                    if (matches && msg.id.isNotBlank()) {
                        docIdsToDelete.add(msg.id)
                        if (!msg.isTeacherClearedNotice() && msg.studentId.isNotBlank()) {
                            affectedStudentIds.add(msg.studentId)
                        }
                    }
                }

                // 2. Buluttaki (pencere dışında kalmış eski) belgeleri de yakala
                try {
                    if (clearAll) {
                        val snap = colRef.limit(500).get().await()
                        snap.documents.forEach { doc ->
                            docIdsToDelete.add(doc.id)
                            val sid = doc.getString("studentId")?.trim().orEmpty()
                            if (sid.isNotBlank() && !doc.id.startsWith(ChatMessage.SYSTEM_CLEARED_ID_PREFIX)) {
                                affectedStudentIds.add(sid)
                            }
                        }
                    } else {
                        cleanTargetIds.toList().chunked(10).forEach { idChunk ->
                            val snap = colRef.whereIn("studentId", idChunk).get().await()
                            snap.documents.forEach { doc ->
                                docIdsToDelete.add(doc.id)
                                val sid = doc.getString("studentId")?.trim().orEmpty()
                                if (sid.isNotBlank() && !doc.id.startsWith(ChatMessage.SYSTEM_CLEARED_ID_PREFIX)) {
                                    affectedStudentIds.add(sid)
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                        FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "messages_bulk_clear:$classId")
                    }
                    Log.w(TAG, "Cloud scan during bulk clear partial/fallback: ${e.message}")
                }

                // Hedeflenen öğrencilerde hiç mesaj yoksa bile kullanıcı açıkça seçtiyse bilgi notunu bırakma (sadece silinenlere yaz)
                val now = System.currentTimeMillis()
                val studentsById = students.associateBy { it.id }
                val noticeDocs = affectedStudentIds.mapNotNull { sid ->
                    val student = studentsById[sid] ?: return@mapNotNull null
                    buildTeacherClearedSystemMessage(
                        classId = classId,
                        student = student,
                        teacherName = teacherName,
                        nowMs = now
                    )
                }
                val noticeIds = noticeDocs.map { it.id }.toSet()
                val actualDeleteIds = docIdsToDelete.filterNot { it in noticeIds }

                // 3. Eski mesajları 400'lü batch halinde Firestore'dan kalıcı sil
                actualDeleteIds.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { docId -> batch.delete(colRef.document(docId)) }
                    batch.commit().await()
                }

                // 4. Etkilenen her öğrenci için tek 1 sistem bilgi notu yaz (24 saat TTL'li)
                noticeDocs.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { notice ->
                        val data = hashMapOf<String, Any?>(
                            "id" to notice.id,
                            "classId" to classId,
                            "studentId" to notice.studentId,
                            "parentEmail" to "",
                            "isFromTeacher" to true,
                            "timestamp" to notice.timestamp,
                            "status" to MessageStatus.READ.name,
                            "deliveredAt" to notice.timestamp,
                            "readAt" to notice.timestamp,
                            "scheduledFor" to null,
                            "expireAt" to Timestamp(Date(notice.expiresAtMillis())),
                            "isSystemClearedNotice" to true,
                            "json" to serializeChatMessageJson(notice).toString(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        batch.set(colRef.document(notice.id), data)
                    }
                    batch.commit().await()
                }

                ClassActivityPulseHelper.markActivity(appCtx, classId, ActivityPulseDomain.MESSAGES)
                onComplete(actualDeleteIds.size, affectedStudentIds.size)
            } catch (e: Exception) {
                if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "messages_bulk_clear:$classId")
                }
                Log.e(TAG, "Failed to permanently clear chats by teacher", e)
                onFailure(e)
            }
        }
    }

    /**
     * Veli rolü için yalnızca kendi bağlı öğrencilerine ait SON 40 sohbet mesajını gerçek zamanlı dinler.
     * - Bileşik indeks (studentId + timestamp DESC) mevcutsa sunucu tarafında doğrudan `.limit(40)` uygular.
     * - Firestore Enterprise ortamında indeks henüz tanımlanmamışsa hata vermez; otomatik 12 saatlik backoff ile
     *   indekssiz `whereIn("studentId")` sorgusuna geçerek son 40 (ve 24 saat içindeki) mesajı kesintisiz sunar.
     */
    fun observeFirestoreChatMessagesForStudents(
        context: Context,
        classId: String,
        studentIds: Collection<String>,
        limitCount: Long = LIVE_PARENT_CHAT_WINDOW_LIMIT,
        onUpdate: (List<ChatMessage>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val cleanIds = studentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        if (cleanIds.isEmpty()) return null
        if (cleanIds.size > 10) {
            return observeFirestoreChatMessages(context, classId, onUpdate)
        }
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        val safeLimit = limitCount.coerceIn(10L, LIVE_CHAT_WINDOW_LIMIT)
        val scopedKey = "messages_students:$classId:${cleanIds.joinToString(",")}:$safeLimit"
        val scopedSet = cleanIds.toSet()

        return FirestoreListenerHub.subscribe(
            key = scopedKey,
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                var activeReg: ListenerRegistration? = null
                var disposed = false

                fun handleSnapshot(snapshot: com.google.firebase.firestore.QuerySnapshot) {
                    try {
                        val allParsed = snapshot.documents
                            .mapNotNull { parseChatMessageDocument(it) }
                            .distinctBy { it.id }
                        val activeScoped = filterNonExpiredChatMessages(allParsed)
                            .sortedByDescending { it.timestamp }
                            .take(safeLimit.toInt())
                            .sortedBy { it.timestamp }
                        val isFromCache = snapshot.metadata.isFromCache
                        if (isFromCache && activeScoped.isEmpty()) {
                            val cachedScoped = filterNonExpiredChatMessages(
                                loadChatMessages(appCtx, classId, emptyList(), allowDefaultFallback = false)
                                    .filter { it.studentId in scopedSet }
                            ).sortedByDescending { it.timestamp }
                                .take(safeLimit.toInt())
                                .sortedBy { it.timestamp }
                            if (cachedScoped.isNotEmpty()) {
                                dispatch(cachedScoped)
                                return
                            }
                        }
                        val mergedLocal = filterNonExpiredChatMessages(
                            (loadChatMessages(appCtx, classId, emptyList(), allowDefaultFallback = false)
                                .filterNot { it.studentId in scopedSet } + activeScoped)
                                .distinctBy { it.id }
                        ).sortedBy { it.timestamp }
                        if (!isFromCache || activeScoped.isNotEmpty()) {
                            saveChatMessagesLocal(appCtx, classId, mergedLocal)
                        }
                        dispatch(activeScoped)
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed parsing scoped chat messages snapshot", e)
                    }
                }

                fun attachUnorderedFallback() {
                    if (disposed) return
                    activeReg?.remove()
                    val fallbackLimit = (safeLimit * 2L).coerceIn(25L, 40L)
                    activeReg = try {
                        db.collection("classrooms").document(classId)
                            .collection("messages")
                            .whereIn("studentId", cleanIds)
                            .limit(fallbackLimit)
                            .addSnapshotListener { snapshot, error ->
                                if (error != null || snapshot == null) {
                                    if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                        FirestoreQuotaGuard.recordQuotaExceeded(appCtx, scopedKey)
                                    }
                                    if (error != null) {
                                        Log.e(TAG, "Fallback scoped chat messages snapshot error", error)
                                        FirestoreListenerHub.reportUpstreamError(scopedKey, error)
                                    }
                                    return@addSnapshotListener
                                }
                                handleSnapshot(snapshot)
                            }
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to register fallback scoped chat listener", e)
                        null
                    }
                }

                val skipOrderedIndex = FirestoreQuotaGuard.shouldSkipCollectionGroupQuery(
                    appCtx,
                    PARENT_CHAT_ORDER_INDEX_SCOPE
                )
                if (skipOrderedIndex) {
                    attachUnorderedFallback()
                } else {
                    activeReg = try {
                        db.collection("classrooms").document(classId)
                            .collection("messages")
                            .whereIn("studentId", cleanIds)
                            .orderBy("timestamp", Query.Direction.DESCENDING)
                            .limit(safeLimit)
                            .addSnapshotListener { snapshot, error ->
                                if (error != null || snapshot == null) {
                                    if (FirestoreQuotaGuard.isMissingIndexError(error)) {
                                        FirestoreQuotaGuard.recordMissingCollectionGroupIndex(
                                            appCtx,
                                            PARENT_CHAT_ORDER_INDEX_SCOPE
                                        )
                                        Log.i(TAG, "messages(studentId, timestamp) composite index not yet present; switching seamlessly to fallback listener")
                                        attachUnorderedFallback()
                                        return@addSnapshotListener
                                    }
                                    if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                        FirestoreQuotaGuard.recordQuotaExceeded(appCtx, scopedKey)
                                    }
                                    if (error != null) {
                                        Log.e(TAG, "Scoped chat messages snapshot error", error)
                                        FirestoreListenerHub.reportUpstreamError(scopedKey, error)
                                    }
                                    return@addSnapshotListener
                                }
                                handleSnapshot(snapshot)
                            }
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to register ordered scoped chat listener", e)
                        attachUnorderedFallback()
                        activeReg
                    }
                }

                ListenerRegistration {
                    disposed = true
                    activeReg?.remove()
                    activeReg = null
                }
            },
            onUpdate = onUpdate
        )
    }

    /**
     * Veli "Eski mesajları yükle" butonuna bastığında yalnızca isteğe bağlı tek seferlik sorguyla
     * 24 saat penceresi içindeki daha eski mesajları getirir (sayfa boyutu: 40).
     */
    fun loadOlderChatMessagesForStudents(
        context: Context,
        classId: String,
        studentIds: Collection<String>,
        beforeTimestamp: Long,
        pageSize: Long = OLDER_PARENT_CHAT_PAGE_SIZE,
        onResult: (olderMessages: List<ChatMessage>, hasMore: Boolean) -> Unit
    ) {
        if (classId.isBlank() || classId == "default" || beforeTimestamp <= 0L) {
            onResult(emptyList(), false)
            return
        }
        val cleanIds = studentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(10)
        if (cleanIds.isEmpty()) {
            onResult(emptyList(), false)
            return
        }
        val appCtx = context.applicationContext ?: context
        val db = getFirestore(appCtx)
        if (db == null) {
            onResult(emptyList(), false)
            return
        }
        val safePageSize = pageSize.coerceIn(10L, 60L)
        syncScope.launch {
            try {
                val colRef = db.collection("classrooms").document(classId).collection("messages")
                val skipOrderedIndex = FirestoreQuotaGuard.shouldSkipCollectionGroupQuery(
                    appCtx,
                    PARENT_CHAT_ORDER_INDEX_SCOPE
                )
                val fetched: List<ChatMessage> = if (!skipOrderedIndex) {
                    try {
                        val snap = colRef
                            .whereIn("studentId", cleanIds)
                            .orderBy("timestamp", Query.Direction.DESCENDING)
                            .startAfter(beforeTimestamp)
                            .limit(safePageSize + 1)
                            .get()
                            .await()
                        snap.documents.mapNotNull { parseChatMessageDocument(it) }
                    } catch (e: Exception) {
                        if (FirestoreQuotaGuard.isMissingIndexError(e)) {
                            FirestoreQuotaGuard.recordMissingCollectionGroupIndex(
                                appCtx,
                                PARENT_CHAT_ORDER_INDEX_SCOPE
                            )
                            val snap = colRef.whereIn("studentId", cleanIds).get().await()
                            snap.documents
                                .mapNotNull { parseChatMessageDocument(it) }
                                .filter { it.timestamp < beforeTimestamp }
                                .sortedByDescending { it.timestamp }
                        } else {
                            throw e
                        }
                    }
                } else {
                    val snap = colRef.whereIn("studentId", cleanIds).get().await()
                    snap.documents
                        .mapNotNull { parseChatMessageDocument(it) }
                        .filter { it.timestamp < beforeTimestamp }
                        .sortedByDescending { it.timestamp }
                }

                val nonExpired = filterNonExpiredChatMessages(fetched)
                    .distinctBy { it.id }
                    .sortedByDescending { it.timestamp }
                val hasMore = nonExpired.size > safePageSize
                val page = nonExpired.take(safePageSize.toInt()).sortedBy { it.timestamp }
                onResult(page, hasMore)
            } catch (e: Exception) {
                if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "messages_load_older:$classId")
                }
                Log.w(TAG, "loadOlderChatMessagesForStudents failed: ${e.message}")
                onResult(emptyList(), false)
            }
        }
    }

    /**
     * WhatsApp "Benden Sil": Seçilen mesajları yalnızca ilgili kullanıcı (öğretmen veya belirli veli) için gizler.
     * Karşı tarafın mesaj geçmişine ve belgedeki diğer kullanıcılara dokunmaz.
     */
    fun hideChatMessagesForUserInFirestore(
        context: Context,
        classId: String,
        messageIds: Set<String>,
        viewerIsTeacher: Boolean,
        parentKey: String
    ) {
        if (classId.isBlank() || classId == "default" || messageIds.isEmpty()) return
        val db = getFirestore(context) ?: return
        syncScope.launch {
            try {
                messageIds.forEach { msgId ->
                    val patch = if (viewerIsTeacher) {
                        mapOf<String, Any>(
                            "hiddenForTeacher" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    } else {
                        mapOf<String, Any>(
                            "hiddenForParents" to FieldValue.arrayUnion(parentKey),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    }
                    db.collection("classrooms").document(classId)
                        .collection("messages").document(msgId)
                        .set(patch, SetOptions.merge())
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to hide messages for user in Firestore", e)
            }
        }
    }

    /**
     * WhatsApp "Herkesten Sil": Kullanıcının kendi gönderdiği mesajı her iki tarafta "Bu mesaj silindi" olarak işaretler.
     */
    fun deleteChatMessagesForEveryoneInFirestore(
        context: Context,
        classId: String,
        messageIds: Set<String>
    ) {
        if (classId.isBlank() || classId == "default" || messageIds.isEmpty()) return
        val db = getFirestore(context) ?: return
        syncScope.launch {
            try {
                messageIds.forEach { msgId ->
                    val patch = mapOf<String, Any>(
                        "isDeletedForEveryone" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    db.collection("classrooms").document(classId)
                        .collection("messages").document(msgId)
                        .set(patch, SetOptions.merge())
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to delete messages for everyone in Firestore", e)
            }
        }
    }

    fun loadChatClearTimestamps(context: Context, classId: String, viewerDocKey: String): Map<String, Long> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "${KEY_CHAT_CLEAR_TIMESTAMPS_PREFIX}${classId}_$viewerDocKey"
        val raw = prefs.getString(key, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, Long>()
            val iter = obj.keys()
            while (iter.hasNext()) {
                val k = iter.next()
                result[k] = obj.optLong(k, 0L)
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun saveChatClearTimestampsLocal(
        context: Context,
        classId: String,
        viewerDocKey: String,
        clearMap: Map<String, Long>
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "${KEY_CHAT_CLEAR_TIMESTAMPS_PREFIX}${classId}_$viewerDocKey"
        val obj = JSONObject()
        clearMap.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(key, obj.toString()).apply()
    }

    fun updateChatClearTimestampsInFirestore(
        context: Context,
        classId: String,
        viewerDocKey: String,
        clearMap: Map<String, Long>
    ) {
        if (classId.isBlank() || classId == "default") return
        val db = getFirestore(context) ?: return
        syncScope.launch {
            try {
                val data = mapOf(
                    "clearedBeforeByKey" to clearMap,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                db.collection("classrooms").document(classId)
                    .collection("chat_clear_state").document(viewerDocKey)
                    .set(data, SetOptions.merge())
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update chat clear state in Firestore", e)
            }
        }
    }

    /**
     * Sohbet temizleme zaman damgalarını kalıcı snapshot listener açmadan tek seferlik
     * TTL önbellekli `.get()` ile eşitler (aynı cihazdaki temizlemeler zaten anında yerelde saklanır).
     */
    suspend fun fetchChatClearTimestampsFromFirestoreIfStale(
        context: Context,
        classId: String,
        viewerDocKey: String,
        ttlMs: Long = CHAT_CLEAR_SYNC_TTL_MS,
        force: Boolean = false
    ): Map<String, Long> {
        val appCtx = context.applicationContext ?: context
        val local = loadChatClearTimestamps(appCtx, classId, viewerDocKey)
        if (classId.isBlank() || classId == "default") return local
        val cacheKey = "$classId|$viewerDocKey"
        val prefs = try {
            appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        } catch (_: Exception) {
            null
        }
        val now = System.currentTimeMillis()
        val persistedLastAt = prefs?.getLong("$KEY_CHAT_CLEAR_FETCH_AT_PREFIX$cacheKey", 0L) ?: 0L
        val lastAt = maxOf(lastChatClearFetchAtMs[cacheKey] ?: 0L, persistedLastAt)
        if (!force && lastAt > 0L && (now - lastAt) < ttlMs) {
            lastChatClearFetchAtMs[cacheKey] = lastAt
            return local
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return local
        val db = getFirestore(appCtx) ?: return local
        return try {
            val snapshot = db.collection("classrooms").document(classId)
                .collection("chat_clear_state").document(viewerDocKey)
                .get()
                .await()
            val syncedAt = System.currentTimeMillis()
            lastChatClearFetchAtMs[cacheKey] = syncedAt
            prefs?.edit()?.putLong("$KEY_CHAT_CLEAR_FETCH_AT_PREFIX$cacheKey", syncedAt)?.apply()
            if (snapshot == null || !snapshot.exists()) return local
            @Suppress("UNCHECKED_CAST")
            val remoteRaw = snapshot.get("clearedBeforeByKey") as? Map<*, *> ?: emptyMap<Any?, Any?>()
            val merged = local.toMutableMap()
            remoteRaw.forEach { (k, v) ->
                val keyStr = k?.toString()
                val ts = (v as? Number)?.toLong()
                if (!keyStr.isNullOrBlank() && ts != null) {
                    merged[keyStr] = maxOf(merged[keyStr] ?: 0L, ts)
                }
            }
            saveChatClearTimestampsLocal(appCtx, classId, viewerDocKey, merged)
            merged
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "chat_clear_state:$cacheKey")
            } else {
                Log.w(TAG, "Failed one-shot fetching chat clear state", e)
            }
            local
        }
    }

    fun observeFirestoreChatClearTimestamps(
        context: Context,
        classId: String,
        viewerDocKey: String,
        onUpdate: (Map<String, Long>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        val hubKey = "chat_clear_state:$classId:$viewerDocKey"
        return FirestoreListenerHub.subscribe<Map<String, Long>>(
            key = hubKey,
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                try {
                    db.collection("classrooms").document(classId)
                        .collection("chat_clear_state").document(viewerDocKey)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(hubKey)
                                }
                                return@addSnapshotListener
                            }
                            if (snapshot == null || !snapshot.exists()) return@addSnapshotListener
                            try {
                                @Suppress("UNCHECKED_CAST")
                                val remoteRaw = snapshot.get("clearedBeforeByKey") as? Map<*, *> ?: emptyMap<Any?, Any?>()
                                val local = loadChatClearTimestamps(appCtx, classId, viewerDocKey)
                                val merged = local.toMutableMap()
                                remoteRaw.forEach { (k, v) ->
                                    val keyStr = k?.toString()
                                    val ts = (v as? Number)?.toLong()
                                    if (!keyStr.isNullOrBlank() && ts != null) {
                                        merged[keyStr] = maxOf(merged[keyStr] ?: 0L, ts)
                                    }
                                }
                                saveChatClearTimestampsLocal(appCtx, classId, viewerDocKey, merged)
                                dispatch(merged)
                            } catch (e: Exception) {
                                Log.e(TAG, "Failed parsing chat clear state snapshot", e)
                            }
                        }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed registering chat clear state listener", e)
                    null
                }
            },
            onUpdate = onUpdate
        )
    }

    fun loadNotifiedMessageIds(context: Context, classId: String): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_NOTIFIED_MESSAGE_IDS_PREFIX + classId, null) ?: return emptySet()
        return raw.split(",").filter { it.isNotBlank() }.toSet()
    }

    fun saveNotifiedMessageIds(context: Context, classId: String, ids: Set<String>) {
        val trimmed = if (ids.size > 400) ids.toList().takeLast(400) else ids.toList()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_NOTIFIED_MESSAGE_IDS_PREFIX + classId, trimmed.joinToString(",")).apply()
    }

    // --- ÇOKLU CİHAZ BİLDİRİM OKUNDU / TEMİZLENDİ EŞİTLEMESİ (FIRESTORE + YEREL) ---

    fun hasSavedActivityNotificationState(
        context: Context,
        classId: String,
        viewerKey: String
    ): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val scopedSuffix = if (viewerKey.isBlank()) classId else "${classId}_$viewerKey"
        return prefs.contains(KEY_ACTIVITY_BASELINE_PREFIX + scopedSuffix) ||
            prefs.contains(KEY_SEEN_ACTIVITY_EVENTS_PREFIX + scopedSuffix)
    }

    fun loadNotificationReadSyncState(
        context: Context,
        classId: String,
        viewerDocKey: String
    ): NotificationReadSyncState {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val safeViewer = viewerDocKey.ifBlank { "default" }
        val raw = prefs.getString("${KEY_NOTIFICATION_READ_STATE_PREFIX}${classId}_$safeViewer", null)
            ?: return NotificationReadSyncState()
        return try {
            val obj = JSONObject(raw)
            NotificationReadSyncState(
                readAllBeforeMs = obj.optLong("readAllBeforeMs", 0L),
                baselineMs = obj.optLong("baselineMs", 0L),
                readNotificationIds = parseJsonStringSet(obj.optJSONArray("readNotificationIds")),
                seenEventKeys = parseJsonStringSet(obj.optJSONArray("seenEventKeys")),
                dismissedMessageIds = parseJsonStringSet(obj.optJSONArray("dismissedMessageIds"))
            )
        } catch (_: Exception) {
            NotificationReadSyncState()
        }
    }

    fun saveNotificationReadSyncStateLocal(
        context: Context,
        classId: String,
        viewerDocKey: String,
        state: NotificationReadSyncState
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val safeViewer = viewerDocKey.ifBlank { "default" }
        val obj = JSONObject().apply {
            put("readAllBeforeMs", state.readAllBeforeMs)
            put("baselineMs", state.baselineMs)
            put("readNotificationIds", JSONArray(state.readNotificationIds.toList()))
            put("seenEventKeys", JSONArray(state.seenEventKeys.toList()))
            put("dismissedMessageIds", JSONArray(state.dismissedMessageIds.toList()))
        }
        prefs.edit().putString("${KEY_NOTIFICATION_READ_STATE_PREFIX}${classId}_$safeViewer", obj.toString()).apply()
    }

    private fun parseJsonStringSet(arr: JSONArray?): Set<String> {
        if (arr == null) return emptySet()
        val result = LinkedHashSet<String>()
        for (i in 0 until arr.length()) {
            val v = arr.optString(i, "").trim()
            if (v.isNotBlank()) result.add(v)
        }
        return result
    }

    private fun parseFirestoreStringSet(raw: Any?): Set<String> {
        val list = raw as? List<*> ?: return emptySet()
        val result = LinkedHashSet<String>()
        list.forEach { item ->
            val v = item?.toString()?.trim().orEmpty()
            if (v.isNotBlank()) result.add(v)
        }
        return result
    }

    private fun parseNotificationReadSyncDoc(data: Map<String, Any>?): NotificationReadSyncState {
        if (data == null) return NotificationReadSyncState()
        return NotificationReadSyncState(
            readAllBeforeMs = (data["readAllBeforeMs"] as? Number)?.toLong() ?: 0L,
            baselineMs = (data["baselineMs"] as? Number)?.toLong() ?: 0L,
            readNotificationIds = parseFirestoreStringSet(data["readNotificationIds"]),
            seenEventKeys = parseFirestoreStringSet(data["seenEventKeys"]),
            dismissedMessageIds = parseFirestoreStringSet(data["dismissedMessageIds"])
        )
    }

    private const val KEY_NOTIF_READ_STATE_REMOTE_EXISTS_PREFIX = "notif_read_sync_remote_exists_"

    private fun saveNotificationReadRemoteExists(
        context: Context,
        cacheKey: String,
        exists: Boolean
    ) {
        try {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("$KEY_NOTIF_READ_STATE_REMOTE_EXISTS_PREFIX$cacheKey", exists)
                .apply()
        } catch (_: Exception) {
        }
    }

    private fun hasCachedNotificationReadRemoteExists(
        context: Context,
        cacheKey: String
    ): Boolean {
        if (lastSyncedNotificationReadState.containsKey(cacheKey)) return true
        return try {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean("$KEY_NOTIF_READ_STATE_REMOTE_EXISTS_PREFIX$cacheKey", false)
        } catch (_: Exception) {
            false
        }
    }

    private fun buildNotificationReadSyncPayload(state: NotificationReadSyncState): Map<String, Any> {
        val compact = NotificationLifecycleHelper.compactForCloudStorage(state)
        return mapOf(
            "readAllBeforeMs" to compact.readAllBeforeMs,
            "baselineMs" to compact.baselineMs,
            "readNotificationIds" to compact.readNotificationIds.toList(),
            "seenEventKeys" to compact.seenEventKeys.toList(),
            "dismissedMessageIds" to compact.dismissedMessageIds.toList(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    fun updateNotificationReadSyncStateInFirestore(
        context: Context,
        classId: String,
        viewerDocKey: String,
        state: NotificationReadSyncState
    ) {
        val safeViewer = viewerDocKey.ifBlank { "default" }
        val compactState = NotificationLifecycleHelper.compactForCloudStorage(state)
        saveNotificationReadSyncStateLocal(context, classId, safeViewer, compactState)
        if (classId.isBlank() || classId == "default") return
        val syncKey = "$classId|$safeViewer"
        if (lastSyncedNotificationReadState[syncKey] == compactState) return
        val db = getFirestore(context) ?: return
        val appCtx = context.applicationContext ?: context

        // Ardışık hızlı bildirim tıklamalarında çakışan Firestore yazma fırtınasını önle
        notificationReadSyncDebounceJobs[syncKey]?.cancel()
        notificationReadSyncDebounceJobs[syncKey] = syncScope.launch {
            delay(NOTIFICATION_READ_SYNC_DEBOUNCE_MS)
            if (FirestoreQuotaGuard.isForegroundCoolingDown()) return@launch
            val knownRemote = lastSyncedNotificationReadState[syncKey]
            if (knownRemote == compactState) return@launch
            val docRef = db.collection("classrooms").document(classId)
                .collection("notification_read_state").document(safeViewer)
            try {
                val finalMerged = if (knownRemote != null) {
                    val merged = NotificationLifecycleHelper.mergeReadSyncState(compactState, knownRemote)
                    val knownWasCompact = knownRemote == NotificationLifecycleHelper.compactForCloudStorage(knownRemote)
                    if (merged == knownRemote && knownWasCompact) {
                        return@launch
                    }
                    // Eski/şişkin artık alanları temizlemek için tam belge olarak kompakt yaz (merge kullanma)
                    docRef.set(buildNotificationReadSyncPayload(merged)).await()
                    merged
                } else {
                    db.runTransaction { tx ->
                        val existingSnap = tx.get(docRef)
                        val remote = if (existingSnap.exists()) {
                            parseNotificationReadSyncDoc(existingSnap.data)
                        } else {
                            NotificationReadSyncState()
                        }
                        val merged = NotificationLifecycleHelper.mergeReadSyncState(compactState, remote)
                        val remoteWasCompact = remote == NotificationLifecycleHelper.compactForCloudStorage(remote)
                        val hasUnexpectedLegacyFields = existingSnap.exists() &&
                            (existingSnap.data?.keys?.any {
                                it !in setOf(
                                    "readAllBeforeMs",
                                    "baselineMs",
                                    "readNotificationIds",
                                    "seenEventKeys",
                                    "dismissedMessageIds",
                                    "updatedAt"
                                )
                            } == true)
                        if (existingSnap.exists() && merged == remote && remoteWasCompact && !hasUnexpectedLegacyFields) {
                            return@runTransaction merged
                        }
                        tx.set(docRef, buildNotificationReadSyncPayload(merged))
                        merged
                    }.await()
                }
                lastSyncedNotificationReadState[syncKey] = finalMerged
                saveNotificationReadRemoteExists(appCtx, syncKey, true)
                saveNotificationReadSyncStateLocal(appCtx, classId, safeViewer, finalMerged)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "Communication.updateNotificationReadSyncState")
                    return@launch
                }
                // Çevrimdışıysa Firestore yerel kuyruğuna yazarak yeniden bağlantıda eşitlenmesini sağla
                try {
                    docRef.set(buildNotificationReadSyncPayload(compactState))
                } catch (fallbackErr: Exception) {
                    Log.w(TAG, "Failed to update notification read sync state in Firestore", fallbackErr)
                }
            }
        }
    }

    private suspend fun fetchNotificationReadSyncStateResultFromFirestore(
        db: FirebaseFirestore,
        context: Context,
        classId: String,
        viewerDocKey: String
    ): Triple<Boolean, Boolean, NotificationReadSyncState> {
        val safeViewer = viewerDocKey.ifBlank { "default" }
        val appCtx = context.applicationContext ?: context
        val local = loadNotificationReadSyncState(appCtx, classId, safeViewer)
        if (classId.isBlank() || classId == "default") return Triple(false, false, local)
        val cacheKey = "$classId|$safeViewer"
        return try {
            val doc = db.collection("classrooms").document(classId)
                .collection("notification_read_state").document(safeViewer)
                .get()
                .await()
            if (!doc.exists()) {
                saveNotificationReadRemoteExists(appCtx, cacheKey, false)
                Triple(true, false, local)
            } else {
                val remote = parseNotificationReadSyncDoc(doc.data)
                lastSyncedNotificationReadState[cacheKey] = remote
                saveNotificationReadRemoteExists(appCtx, cacheKey, true)
                val merged = NotificationLifecycleHelper.mergeReadSyncState(local, remote)
                saveNotificationReadSyncStateLocal(appCtx, classId, safeViewer, merged)
                Triple(true, true, merged)
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "notification_read_state:$cacheKey")
            } else {
                Log.w(TAG, "Failed fetching notification read sync state from Firestore", e)
            }
            Triple(false, hasCachedNotificationReadRemoteExists(appCtx, cacheKey), local)
        }
    }

    suspend fun fetchNotificationReadSyncStateFromFirestore(
        db: FirebaseFirestore,
        context: Context,
        classId: String,
        viewerDocKey: String
    ): Pair<Boolean, NotificationReadSyncState> {
        val (_, existsInCloud, state) = fetchNotificationReadSyncStateResultFromFirestore(
            db = db,
            context = context,
            classId = classId,
            viewerDocKey = viewerDocKey
        )
        return existsInCloud to state
    }

    /**
     * Bildirim okundu eşitleme durumunu kalıcı snapshot listener açmadan tek seferlik
     * TTL önbellekli `.get()` ile eşitler (aynı cihazdaki okundu işaretlemelerinde yankı okuması üretmez).
     */
    suspend fun fetchNotificationReadSyncStateIfStale(
        context: Context,
        classId: String,
        viewerDocKey: String,
        ttlMs: Long = NOTIF_READ_SYNC_TTL_MS,
        force: Boolean = false
    ): Triple<Boolean, Boolean, NotificationReadSyncState> {
        val safeViewer = viewerDocKey.ifBlank { "default" }
        val appCtx = context.applicationContext ?: context
        val local = loadNotificationReadSyncState(appCtx, classId, safeViewer)
        if (classId.isBlank() || classId == "default") {
            return Triple(false, false, local)
        }
        val cacheKey = "$classId|$safeViewer"
        val now = System.currentTimeMillis()
        val prefs = try {
            appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        } catch (_: Exception) {
            null
        }
        val persistedLastAt = prefs?.getLong("$KEY_NOTIF_READ_STATE_FETCH_AT_PREFIX$cacheKey", 0L) ?: 0L
        val lastAt = maxOf(lastNotifReadStateFetchAtMs[cacheKey] ?: 0L, persistedLastAt)
        val cachedRemoteExists = hasCachedNotificationReadRemoteExists(appCtx, cacheKey)
        if (!force && lastAt > 0L && now >= lastAt && (now - lastAt) < ttlMs) {
            lastNotifReadStateFetchAtMs[cacheKey] = lastAt
            return Triple(false, cachedRemoteExists, local)
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return Triple(false, cachedRemoteExists, local)
        }
        val db = getFirestore(appCtx) ?: return Triple(false, cachedRemoteExists, local)
        val (succeeded, existsInCloud, merged) = fetchNotificationReadSyncStateResultFromFirestore(
            db = db,
            context = appCtx,
            classId = classId,
            viewerDocKey = safeViewer
        )
        if (succeeded) {
            val syncedNow = System.currentTimeMillis()
            lastNotifReadStateFetchAtMs[cacheKey] = syncedNow
            prefs?.edit()?.putLong("$KEY_NOTIF_READ_STATE_FETCH_AT_PREFIX$cacheKey", syncedNow)?.apply()
        }
        return Triple(succeeded, existsInCloud, merged)
    }

    fun observeFirestoreNotificationReadSyncState(
        context: Context,
        classId: String,
        viewerDocKey: String,
        onUpdate: (existsInCloud: Boolean, mergedState: NotificationReadSyncState) -> Unit
    ): ListenerRegistration? {
        val safeViewer = viewerDocKey.ifBlank { "default" }
        if (classId.isBlank() || classId == "default") return null
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        val hubKey = "notif_read_state:$classId:$safeViewer"
        return FirestoreListenerHub.subscribe<Pair<Boolean, NotificationReadSyncState>>(
            key = hubKey,
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                try {
                    db.collection("classrooms").document(classId)
                        .collection("notification_read_state").document(safeViewer)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, hubKey)
                                }
                                FirestoreListenerHub.reportUpstreamError(hubKey, error)
                                return@addSnapshotListener
                            }
                            if (snapshot == null) return@addSnapshotListener
                            try {
                                val local = loadNotificationReadSyncState(appCtx, classId, safeViewer)
                                if (!snapshot.exists()) {
                                    // Yeni cihazda yerel önbellek boşken sunucunun gerçek yanıtını bekle
                                    if (snapshot.metadata.isFromCache) return@addSnapshotListener
                                    dispatch(false to local)
                                    return@addSnapshotListener
                                }
                                val remote = parseNotificationReadSyncDoc(snapshot.data)
                                if (!snapshot.metadata.isFromCache) {
                                    lastSyncedNotificationReadState["$classId|$safeViewer"] = remote
                                }
                                val merged = NotificationLifecycleHelper.mergeReadSyncState(local, remote)
                                saveNotificationReadSyncStateLocal(appCtx, classId, safeViewer, merged)
                                dispatch(true to merged)
                            } catch (e: Exception) {
                                Log.e(TAG, "Failed parsing notification read sync snapshot", e)
                            }
                        }
                } catch (e: Exception) {
                    Log.e(TAG, "Failed registering notification read sync listener", e)
                    null
                }
            },
            onUpdate = { (existsInCloud, merged) ->
                onUpdate(existsInCloud, merged)
            }
        )
    }

    /**
     * Belirli sınıf + rol/kullanıcı (viewerKey) için etkinlik bildirim taban zamanını ve görülen olay anahtarlarını yükler.
     * İlk kurulumda varsayılan taban zamanını hemen kalıcı hale getirir ki eski kayıtlar yığılmasın, sonraki olaylar yakalansın.
     */
    fun loadActivityNotificationState(
        context: Context,
        classId: String,
        viewerKey: String,
        defaultBaselineMs: Long = System.currentTimeMillis() - 5 * 60_000L
    ): Pair<Long, Set<String>> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val scopedSuffix = if (viewerKey.isBlank()) classId else "${classId}_$viewerKey"
        val baselinePrefKey = KEY_ACTIVITY_BASELINE_PREFIX + scopedSuffix
        val seenPrefKey = KEY_SEEN_ACTIVITY_EVENTS_PREFIX + scopedSuffix

        val savedBaseline = if (prefs.contains(baselinePrefKey)) {
            prefs.getLong(baselinePrefKey, defaultBaselineMs)
        } else {
            prefs.edit().putLong(baselinePrefKey, defaultBaselineMs).apply()
            defaultBaselineMs
        }

        val rawSeen = prefs.getString(seenPrefKey, null)
        val seenSet = if (rawSeen.isNullOrBlank()) {
            emptySet()
        } else {
            try {
                val arr = JSONArray(rawSeen)
                buildSet {
                    for (i in 0 until arr.length()) {
                        val value = arr.optString(i, "")
                        if (value.isNotBlank()) add(value)
                    }
                }
            } catch (_: Exception) {
                emptySet()
            }
        }
        return savedBaseline to seenSet
    }

    fun saveActivityNotificationState(
        context: Context,
        classId: String,
        viewerKey: String,
        baselineMs: Long,
        seenKeys: Set<String>
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val scopedSuffix = if (viewerKey.isBlank()) classId else "${classId}_$viewerKey"
        val trimmed = if (seenKeys.size > 1500) seenKeys.toList().takeLast(1500) else seenKeys.toList()
        val arr = JSONArray()
        trimmed.forEach { arr.put(it) }
        prefs.edit()
            .putLong(KEY_ACTIVITY_BASELINE_PREFIX + scopedSuffix, baselineMs)
            .putString(KEY_SEEN_ACTIVITY_EVENTS_PREFIX + scopedSuffix, arr.toString())
            .apply()
    }

    /**
     * Bildirimleri rol/kullanıcıya özel yükler; eski sürüm anahtarından yalnızca öğretmen görünümü için geçiş yapar.
     */
    fun loadNotifications(
        context: Context,
        classId: String,
        viewerKey: String = ""
    ): List<BirizNotification> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val scopedKey = if (viewerKey.isNotBlank()) {
            "${KEY_NOTIFICATIONS_PREFIX}${classId}_$viewerKey"
        } else {
            KEY_NOTIFICATIONS_PREFIX + classId
        }
        val rawJson = prefs.getString(scopedKey, null)
            ?: if (viewerKey == "teacher" || viewerKey.isBlank()) {
                prefs.getString(KEY_NOTIFICATIONS_PREFIX + classId, null)
            } else null

        if (!rawJson.isNullOrBlank()) {
            try {
                val list = mutableListOf<BirizNotification>()
                val jsonArray = JSONArray(rawJson)
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    val id = obj.getString("id")
                    // Örnek / sahte bildirimleri filtrele
                    if (id != "notif_1" && id != "notif_2" && id != "notif_3") {
                        val parsedType = try {
                            NotificationType.valueOf(obj.optString("type", "ANNOUNCEMENT"))
                        } catch (_: Exception) {
                            NotificationType.ANNOUNCEMENT
                        }
                        list.add(
                            BirizNotification(
                                id = id,
                                title = obj.getString("title"),
                                message = obj.getString("message"),
                                timestamp = obj.getLong("timestamp"),
                                type = parsedType,
                                targetSubPageName = obj.optString("targetSubPageName", "ILETISIM_DUYURULAR"),
                                targetId = if (obj.has("targetId")) obj.getString("targetId") else null,
                                isRead = obj.optBoolean("isRead", false)
                            )
                        )
                    }
                }
                return list
            } catch (_: Exception) {
            }
        }

        return emptyList()
    }

    /**
     * Bildirimleri rol/kullanıcıya özel kaydeder.
     */
    fun saveNotifications(
        context: Context,
        classId: String,
        notifications: List<BirizNotification>,
        viewerKey: String = ""
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonArray = JSONArray()
        for (item in notifications) {
            val obj = JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("message", item.message)
                put("timestamp", item.timestamp)
                put("type", item.type.name)
                put("targetSubPageName", item.targetSubPageName)
                if (item.targetId != null) put("targetId", item.targetId)
                put("isRead", item.isRead)
            }
            jsonArray.put(obj)
        }
        val storageKey = if (viewerKey.isNotBlank()) {
            "${KEY_NOTIFICATIONS_PREFIX}${classId}_$viewerKey"
        } else {
            KEY_NOTIFICATIONS_PREFIX + classId
        }
        prefs.edit().putString(storageKey, jsonArray.toString()).apply()
    }

    /**
     * WhatsApp / Sosyal Medya için formatlı duyuru metni üretir.
     */
    fun generateAnnouncementWhatsAppShareText(
        announcement: Announcement,
        className: String,
        teacherName: String
    ): String {
        val sb = StringBuilder()
        sb.append("📢 *BİRİZ SINIF DUYURUSU*\n")
        sb.append("🏫 *$className - $teacherName*\n")
        sb.append("🗓 ${formatDateTime(announcement.createdAt)}\n")
        if (announcement.isEdited) {
            sb.append("✏️ _(Duyuru güncellendi)_\n")
        }
        sb.append("━━━━━━━━━━━━━━━━━━━━\n\n")
        sb.append("📌 *${announcement.title}*\n\n")
        sb.append("${announcement.content}\n\n")

        announcement.poll?.let { poll ->
            sb.append("━━━━━━━━━━━━━━━━━━━━\n")
            sb.append("📊 *ANKET: ${poll.question}*\n")
            poll.options.forEachIndexed { index, option ->
                val percent = if (poll.totalVotes > 0) (option.voteCount * 100 / poll.totalVotes) else 0
                sb.append("${index + 1}. ${option.text} — %$percent (${option.voteCount} Oy)\n")
            }
            sb.append("\n_Velilerimiz BİRİZ Veli Portalından anket oyunu verebilir._\n")
        }

        sb.append("━━━━━━━━━━━━━━━━━━━━\n")
        sb.append("BİRİZ İlkokul Eğitim & Sınıf Ekosistemi ✨")
        return sb.toString()
    }

    /**
     * Android Share Intent başlatır.
     */
    fun shareText(context: Context, text: String, title: String = "Duyuruyu Paylaş") {
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, text)
            type = "text/plain"
        }
        val shareIntent = Intent.createChooser(sendIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(shareIntent)
    }

    // --- JSON SERİALİZASYON YARDIMCILARI ---

    private fun serializeAnnouncementJson(item: Announcement): JSONObject {
        val obj = JSONObject()
        obj.put("id", item.id)
        obj.put("classId", item.classId)
        obj.put("title", item.title)
        obj.put("content", item.content)
        obj.put("targetType", item.targetType.name)
        obj.put("createdAt", item.createdAt)
        obj.put("updatedAt", item.updatedAt)
        obj.put("isEdited", item.isEdited)

        val targetStudentIdsArr = JSONArray()
        item.targetStudentIds.forEach { targetStudentIdsArr.put(it) }
        obj.put("targetStudentIds", targetStudentIdsArr)

        val targetStudentNamesArr = JSONArray()
        item.targetStudentNames.forEach { targetStudentNamesArr.put(it) }
        obj.put("targetStudentNames", targetStudentNamesArr)

        val deliveredParentsArr = JSONArray()
        item.deliveredToParentNames.forEach { deliveredParentsArr.put(it) }
        obj.put("deliveredToParentNames", deliveredParentsArr)

        val readReceiptsObj = JSONObject()
        item.readReceipts.forEach { (parent, ts) -> readReceiptsObj.put(parent, ts) }
        obj.put("readReceipts", readReceiptsObj)

        item.poll?.let { poll ->
            val pollObj = JSONObject()
            pollObj.put("id", poll.id)
            pollObj.put("question", poll.question)

            val optionsArr = JSONArray()
            poll.options.forEach { opt ->
                val optObj = JSONObject()
                optObj.put("id", opt.id)
                optObj.put("text", opt.text)
                val votersArr = JSONArray()
                opt.voterParentNames.forEach { votersArr.put(it) }
                optObj.put("voterParentNames", votersArr)
                val voterIdsArr = JSONArray()
                opt.voterIds.forEach { voterIdsArr.put(it) }
                optObj.put("voterIds", voterIdsArr)
                optionsArr.put(optObj)
            }
            pollObj.put("options", optionsArr)
            obj.put("poll", pollObj)
        }

        return obj
    }

    internal fun parseAnnouncementJson(obj: JSONObject): Announcement {
        val targetStudentIds = mutableListOf<String>()
        val targetStudentIdsArr = obj.optJSONArray("targetStudentIds")
        if (targetStudentIdsArr != null) {
            for (i in 0 until targetStudentIdsArr.length()) {
                targetStudentIds.add(targetStudentIdsArr.getString(i))
            }
        }

        val targetStudentNames = mutableListOf<String>()
        val targetStudentNamesArr = obj.optJSONArray("targetStudentNames")
        if (targetStudentNamesArr != null) {
            for (i in 0 until targetStudentNamesArr.length()) {
                targetStudentNames.add(targetStudentNamesArr.getString(i))
            }
        }

        val deliveredParents = mutableListOf<String>()
        val deliveredArr = obj.optJSONArray("deliveredToParentNames")
        if (deliveredArr != null) {
            for (i in 0 until deliveredArr.length()) {
                deliveredParents.add(deliveredArr.getString(i))
            }
        }

        val readReceipts = mutableMapOf<String, Long>()
        val readReceiptsObj = obj.optJSONObject("readReceipts")
        if (readReceiptsObj != null) {
            val keys = readReceiptsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                readReceipts[k] = readReceiptsObj.getLong(k)
            }
        }

        var poll: AnnouncementPoll? = null
        val pollObj = obj.optJSONObject("poll")
        if (pollObj != null) {
            val optList = mutableListOf<PollOption>()
            val optArr = pollObj.optJSONArray("options")
            if (optArr != null) {
                for (i in 0 until optArr.length()) {
                    val o = optArr.getJSONObject(i)
                    val voters = mutableListOf<String>()
                    val vArr = o.optJSONArray("voterParentNames")
                    if (vArr != null) {
                        for (j in 0 until vArr.length()) {
                            voters.add(vArr.getString(j))
                        }
                    }
                    val voterIds = mutableListOf<String>()
                    val vIdsArr = o.optJSONArray("voterIds")
                    if (vIdsArr != null) {
                        for (j in 0 until vIdsArr.length()) {
                            voterIds.add(vIdsArr.getString(j))
                        }
                    }
                    optList.add(
                        PollOption(
                            id = o.getString("id"),
                            text = o.getString("text"),
                            voterParentNames = voters,
                            voterIds = voterIds
                        )
                    )
                }
            }
            poll = AnnouncementPoll(
                id = pollObj.getString("id"),
                question = pollObj.getString("question"),
                options = optList
            )
        }

        return Announcement(
            id = obj.getString("id"),
            classId = obj.getString("classId"),
            title = obj.getString("title"),
            content = obj.getString("content"),
            targetType = AnnouncementTargetType.valueOf(obj.optString("targetType", "ALL_CLASS")),
            targetStudentIds = targetStudentIds,
            targetStudentNames = targetStudentNames,
            poll = poll,
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
            isEdited = obj.optBoolean("isEdited", false),
            deliveredToParentNames = deliveredParents,
            readReceipts = readReceipts
        )
    }

    internal fun serializeChatMessageJson(msg: ChatMessage): JSONObject {
        return JSONObject().apply {
            put("id", msg.id)
            put("classId", msg.classId)
            put("studentId", msg.studentId)
            put("studentNumber", msg.studentNumber)
            put("studentName", msg.studentName)
            put("parentName", msg.parentName)
            put("parentEmail", msg.parentEmail)
            put("isFromTeacher", msg.isFromTeacher)
            put("senderName", msg.senderName)
            put("text", msg.text)
            put("timestamp", msg.timestamp)
            put("status", msg.status.name)
            put("hiddenForTeacher", msg.hiddenForTeacher)
            val hiddenArr = JSONArray()
            msg.hiddenForParentEmails.forEach { hiddenArr.put(it) }
            put("hiddenForParentEmails", hiddenArr)
            put("isDeletedForEveryone", msg.isDeletedForEveryone)
            if (!msg.replyToMessageId.isNullOrBlank()) put("replyToMessageId", msg.replyToMessageId)
            if (!msg.replyToSenderName.isNullOrBlank()) put("replyToSenderName", msg.replyToSenderName)
            if (!msg.replyToText.isNullOrBlank()) put("replyToText", msg.replyToText)
            if (msg.replyToIsFromTeacher != null) put("replyToIsFromTeacher", msg.replyToIsFromTeacher)
            val reactionsObj = JSONObject()
            msg.activeReactions().forEach { (k, v) -> reactionsObj.put(k, v) }
            put("reactions", reactionsObj)
            if (msg.deliveredAt != null) put("deliveredAt", msg.deliveredAt)
            if (msg.readAt != null) put("readAt", msg.readAt)
            if (msg.scheduledFor != null) put("scheduledFor", msg.scheduledFor)
        }
    }

    internal fun parseChatMessageJson(obj: JSONObject): ChatMessage {
        val hiddenParents = mutableListOf<String>()
        val hiddenArr = obj.optJSONArray("hiddenForParentEmails")
        if (hiddenArr != null) {
            for (i in 0 until hiddenArr.length()) {
                val value = hiddenArr.optString(i, "")
                if (value.isNotBlank()) hiddenParents.add(value)
            }
        }
        val reactionsMap = mutableMapOf<String, String>()
        val reactionsObj = obj.optJSONObject("reactions")
        if (reactionsObj != null) {
            val keys = reactionsObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = reactionsObj.optString(k, "").trim()
                if (k.isNotBlank() && v.isNotBlank()) {
                    reactionsMap[k] = v
                }
            }
        }
        val deletedForAll = obj.optBoolean("isDeletedForEveryone", false)
        val replyId = obj.optString("replyToMessageId", "").takeIf { it.isNotBlank() }
        val replySender = obj.optString("replyToSenderName", "").takeIf { it.isNotBlank() }
        val replyText = obj.optString("replyToText", "").takeIf { it.isNotBlank() }
        val replyIsTeacher = if (obj.has("replyToIsFromTeacher") && !obj.isNull("replyToIsFromTeacher")) {
            obj.optBoolean("replyToIsFromTeacher")
        } else null
        val deliveredAt = obj.optLong("deliveredAt", 0L).takeIf { it > 0L }
        val readAt = obj.optLong("readAt", 0L).takeIf { it > 0L }
        val scheduledFor = obj.optLong("scheduledFor", 0L).takeIf { it > 0L }

        return ChatMessage(
            id = obj.getString("id"),
            classId = obj.getString("classId"),
            studentId = obj.getString("studentId"),
            studentNumber = obj.getString("studentNumber"),
            studentName = obj.getString("studentName"),
            parentName = obj.getString("parentName"),
            parentEmail = obj.optString("parentEmail", ""),
            isFromTeacher = obj.getBoolean("isFromTeacher"),
            senderName = obj.getString("senderName"),
            text = if (deletedForAll) "" else obj.getString("text"),
            timestamp = obj.getLong("timestamp"),
            status = MessageStatus.valueOf(obj.optString("status", "READ")),
            hiddenForTeacher = obj.optBoolean("hiddenForTeacher", false),
            hiddenForParentEmails = hiddenParents,
            isDeletedForEveryone = deletedForAll,
            replyToMessageId = replyId,
            replyToSenderName = replySender,
            replyToText = replyText,
            replyToIsFromTeacher = replyIsTeacher,
            reactions = reactionsMap,
            deliveredAt = deliveredAt,
            readAt = readAt,
            scheduledFor = scheduledFor
        )
    }
}
