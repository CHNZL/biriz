package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.StarRewardRecord
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

import androidx.annotation.Keep
import com.google.firebase.firestore.DocumentSnapshot
import java.util.Calendar
import java.util.Locale

@Keep
data class StudentStarSummary(
    val studentId: String = "",
    val totalStars: Int = 0,
    val totalRecords: Int = 0,
    val categoryTotals: Map<String, Int> = emptyMap(),
    val recentStars: List<StarRewardRecord> = emptyList(),
    val recentAppliedIds: List<String> = emptyList(),
    val weekKey: String = "",
    val thisWeekStars: Int = 0,
    val monthKey: String = "",
    val thisMonthStars: Int = 0,
    val updatedAt: Long = 0L,
    val initializedByTeacher: Boolean = false
)

/**
 * Yıldızlar Sınıfı kalıcı veri saklama ve bulut senkronizasyon yöneticisi
 * - Yerel (SharedPreferences): Anında tepki, internetsiz çalışma, sıfır gecikme
 * - Bulut (Firebase Firestore): Cihazlar arası senkronizasyon, veli/öğrenci paylaşımı, kalıcı yedek
 * - Öğrenci Başına 1 Belgelik Özet (`student_star_summaries/{studentId}`): Veli cihazları yüzlerce
 *   yıldız kaydını taramak yerine tek belge üzerinden toplam, kategori dağılımı, hafta/ay özeti ve son 5 yıldızı okur.
 * - Kota / Çevrimdışı Çıkış Kuyruğu (Outbox): Kota dolduğunda veya bağlantı koptuğunda verilen
 *   yıldızları yerelde güvenle kuyruklar ve bağlantı/kota açılınca buluta otomatik eşitler.
 */
object StarRewardPersistenceHelper {
    private const val TAG = "StarRewardPersistence"
    private const val PREFS_NAME = "biriz_star_rewards_prefs"
    private const val KEY_RECORDS_PREFIX = "star_records_"
    private const val KEY_PENDING_SYNC_PREFIX = "star_pending_sync_"
    private const val KEY_MANUALLY_DELETED_IDS_PREFIX = "star_manually_deleted_ids_"
    private const val MAX_MANUALLY_DELETED_IDS = 250
    private const val KEY_STAR_SUMMARY_PREFIX = "star_summary_"
    private const val KEY_STAR_SUMMARY_SYNCED_SIG_PREFIX = "star_summary_synced_sig_"
    private const val KEY_STAR_SUMMARY_VERIFIED_AT_PREFIX = "star_summary_verified_at_"
    private const val KEY_STUDENT_SUMMARY_PREFIX = "student_star_summary_"
    private const val KEY_STUDENT_SYNCED_SIG_PREFIX = "student_summary_synced_sig_"
    private const val KEY_STARS_FULL_SYNC_AT_PREFIX = "stars_full_sync_at_"
    private const val KEY_STARS_DELTA_WATERMARK_PREFIX = "stars_delta_watermark_"
    private const val META_COLLECTION = "meta"
    private const val META_STARS_SUMMARY_DOC = "stars_summary"
    const val STUDENT_STAR_SUMMARIES_COLLECTION = "student_star_summaries"
    const val MAX_RECENT_PARENT_STARS = 5
    const val MAX_EXTRA_APPLIED_STAR_IDS = 10
    private const val SUMMARY_SYNC_DEBOUNCE_MS = 1_200L
    private const val BULK_SUMMARY_SYNC_DEBOUNCE_MS = 12_000L
    private const val BULK_INCREMENT_THRESHOLD = 3
    const val SUMMARY_BOOTSTRAP_TTL_MS = 24L * 60L * 60_000L
    const val FULL_STARS_RECONCILE_INTERVAL_MS = 7L * 24L * 60L * 60_000L
    const val DELTA_STARS_OVERLAP_MS = 24L * 60L * 60_000L
    const val DOMAIN_STARS = "stars"
    private val outboxLock = Any()
    private val syncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val migratedStarReuploadAttemptedClasses: MutableSet<String> =
        java.util.Collections.synchronizedSet(mutableSetOf())
    private val starSummaryDebounceJobs = ConcurrentHashMap<String, Job>()
    private val pendingClassSummaryStudentTargets = ConcurrentHashMap<String, MutableSet<String>>()
    private val pendingClassSummaryFullOverwrite = ConcurrentHashMap<String, Boolean>()
    private val lastSyncedStarSummarySignatureByClass = ConcurrentHashMap<String, String>()
    private val studentSummaryDebounceJobs = ConcurrentHashMap<String, Job>()
    private val pendingStudentSummaryTargets = ConcurrentHashMap<String, MutableSet<String>>()
    private val lastSyncedStudentSummarySignature = ConcurrentHashMap<String, String>()
    private val liveCloudStarsSyncedClasses = ConcurrentHashMap<String, Boolean>()
    private val activeTeacherStarsListenerClasses = ConcurrentHashMap<String, Boolean>()
    private val appliedLegacyDeltaRecordIds: MutableSet<String> =
        java.util.Collections.synchronizedSet(mutableSetOf())

    private fun hasVerifiedBootstrapForClass(context: Context, classId: String): Boolean {
        if (classId.isBlank() || classId == "default") return false
        return try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            maxOf(
                prefs.getLong("$KEY_STAR_SUMMARY_VERIFIED_AT_PREFIX$classId", 0L),
                prefs.getLong("${KEY_STAR_SUMMARY_VERIFIED_AT_PREFIX}v2_$classId", 0L)
            ) > 0L
        } catch (_: Exception) {
            false
        }
    }

    internal fun getConfirmedClassStarSummarySignature(context: Context, classId: String): String? {
        if (classId.isBlank() || classId == "default") return null
        lastSyncedStarSummarySignatureByClass[classId]?.let { return it }
        return try {
            val persisted = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString("$KEY_STAR_SUMMARY_SYNCED_SIG_PREFIX$classId", null)
                ?.takeIf { it.isNotBlank() }
            if (persisted != null) {
                lastSyncedStarSummarySignatureByClass[classId] = persisted
            }
            persisted
        } catch (_: Exception) {
            null
        }
    }

    internal fun saveConfirmedClassStarSummarySignature(context: Context, classId: String, signature: String) {
        if (classId.isBlank() || classId == "default" || signature.isBlank()) return
        lastSyncedStarSummarySignatureByClass[classId] = signature
        try {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("$KEY_STAR_SUMMARY_SYNCED_SIG_PREFIX$classId", signature)
                .apply()
        } catch (_: Exception) {
        }
    }

    internal fun getConfirmedStudentSummarySignature(context: Context, classId: String, studentId: String): String? {
        if (classId.isBlank() || classId == "default" || studentId.isBlank()) return null
        val sigKey = "$classId:$studentId"
        lastSyncedStudentSummarySignature[sigKey]?.let { return it }
        return try {
            val persisted = context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString("${KEY_STUDENT_SYNCED_SIG_PREFIX}${classId}_$studentId", null)
                ?.takeIf { it.isNotBlank() }
            if (persisted != null) {
                lastSyncedStudentSummarySignature[sigKey] = persisted
            }
            persisted
        } catch (_: Exception) {
            null
        }
    }

    internal fun saveConfirmedStudentSummarySignature(
        context: Context,
        classId: String,
        studentId: String,
        signature: String
    ) {
        if (classId.isBlank() || classId == "default" || studentId.isBlank() || signature.isBlank()) return
        lastSyncedStudentSummarySignature["$classId:$studentId"] = signature
        try {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("${KEY_STUDENT_SYNCED_SIG_PREFIX}${classId}_$studentId", signature)
                .apply()
        } catch (_: Exception) {
        }
    }

    fun isLiveCloudStarsSynced(classId: String): Boolean {
        return classId.isNotBlank() &&
            liveCloudStarsSyncedClasses[classId] == true &&
            activeTeacherStarsListenerClasses[classId] == true
    }

    fun hasAuthoritativeFullStarCache(
        isParentRole: Boolean,
        isLiveCloudSynced: Boolean
    ): Boolean = !isParentRole && isLiveCloudSynced

    fun hasAuthoritativeFullStarCacheForClass(
        context: Context,
        classId: String
    ): Boolean {
        return hasAuthoritativeFullStarCache(
            isParentRole = isLocalParentRole(context),
            isLiveCloudSynced = isLiveCloudStarsSynced(classId)
        )
    }

    private fun invalidateTeacherFullSyncState(context: Context, classId: String) {
        if (classId.isBlank() || classId == "default") return
        liveCloudStarsSyncedClasses[classId] = false
        activeTeacherStarsListenerClasses[classId] = false
        try {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove("$KEY_STARS_FULL_SYNC_AT_PREFIX$classId")
                .apply()
        } catch (_: Exception) {
        }
    }

    /**
     * Yerel önbellekte doğrulanmış bir tam sınıf yıldız yedeği varsa (son 7 gün içinde),
     * her ekran açılışında binlerce belge okumak yerine yalnızca son 24 saatlik delta
     * penceresini (`whereGreaterThan("timestamp", deltaSinceMs)`) dinlemek için eşik zamanı hesaplar.
     * Tam senkronizasyon gerekiyorsa `null` döner.
     */
    fun computeDeltaStarsSinceMs(
        hasLocalCache: Boolean,
        lastFullSyncAtMs: Long,
        watermarkMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Long? {
        if (!hasLocalCache || lastFullSyncAtMs <= 0L || watermarkMs <= 0L) return null
        if (nowMs < lastFullSyncAtMs) return null
        if ((nowMs - lastFullSyncAtMs) >= FULL_STARS_RECONCILE_INTERVAL_MS) return null
        return (watermarkMs - DELTA_STARS_OVERLAP_MS).coerceAtLeast(1L)
    }

    /**
     * Delta (`timestamp > deltaSinceMs`) bulut anlık görüntüsünü yerel önbellek ve bekleyen outbox
     * ile veri kaybetmeden birleştirir.
     */
    fun mergeDeltaCloudStars(
        localRecords: List<StarRewardRecord>,
        outboxRecords: List<StarRewardRecord>,
        deltaCloudRecords: List<StarRewardRecord>,
        deltaSinceMs: Long,
        isFromCache: Boolean,
        manuallyDeletedIds: Set<String> = emptySet()
    ): Pair<List<StarRewardRecord>, Set<String>> {
        val cloudIds = deltaCloudRecords.map { it.id }.toSet()
        val confirmedOutboxIds = if (!isFromCache) {
            outboxRecords.filter { it.id in cloudIds }.map { it.id }.toSet()
        } else {
            emptySet()
        }
        val unconfirmedOutbox = outboxRecords.filterNot { it.id in cloudIds }

        val preservedLocal = if (!isFromCache) {
            // Delta penceresi dışındaki eski yerel kayıtları koru; pencere içindekiler buluttan güncel gelir
            localRecords.filter { it.timestamp <= deltaSinceMs && it.id !in cloudIds }
        } else {
            localRecords.filter { it.id !in cloudIds }
        }

        val merged = (unconfirmedOutbox + deltaCloudRecords + preservedLocal)
            .filterNot { it.id in manuallyDeletedIds }
            .distinctBy { it.id }
            .sortedByDescending { it.timestamp }
        return merged to confirmedOutboxIds
    }

    private fun loadStarsFullSyncAtMs(context: Context, classId: String): Long {
        if (classId.isBlank() || classId == "default") return 0L
        return try {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong("$KEY_STARS_FULL_SYNC_AT_PREFIX$classId", 0L)
        } catch (_: Exception) {
            0L
        }
    }

    private fun loadStarsDeltaWatermarkMs(context: Context, classId: String): Long {
        if (classId.isBlank() || classId == "default") return 0L
        return try {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong("$KEY_STARS_DELTA_WATERMARK_PREFIX$classId", 0L)
        } catch (_: Exception) {
            0L
        }
    }

    private fun saveStarsSyncMetadata(
        context: Context,
        classId: String,
        fullSyncAtMs: Long? = null,
        watermarkMs: Long? = null
    ) {
        if (classId.isBlank() || classId == "default") return
        try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val editor = prefs.edit()
            if (fullSyncAtMs != null && fullSyncAtMs > 0L) {
                editor.putLong("$KEY_STARS_FULL_SYNC_AT_PREFIX$classId", fullSyncAtMs)
            }
            if (watermarkMs != null && watermarkMs > 0L) {
                val prev = prefs.getLong("$KEY_STARS_DELTA_WATERMARK_PREFIX$classId", 0L)
                if (watermarkMs > prev) {
                    editor.putLong("$KEY_STARS_DELTA_WATERMARK_PREFIX$classId", watermarkMs)
                }
            }
            editor.apply()
        } catch (_: Exception) {
        }
    }

    fun loadManuallyDeletedStarIds(context: Context, classId: String): Set<String> {
        if (classId.isBlank() || classId == "default") return emptySet()
        return try {
            val appCtx = context.applicationContext ?: context
            val raw = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString("$KEY_MANUALLY_DELETED_IDS_PREFIX$classId", null)
                ?: return emptySet()
            val arr = JSONArray(raw)
            val out = LinkedHashSet<String>()
            for (i in 0 until arr.length()) {
                val id = arr.optString(i, "").trim()
                if (id.isNotBlank()) out.add(id)
            }
            out
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun recordManuallyDeletedStarIds(context: Context, classId: String, ids: Collection<String>) {
        if (classId.isBlank() || classId == "default" || ids.isEmpty()) return
        val cleanedNew = ids.map { it.trim() }.filter { it.isNotBlank() }
        if (cleanedNew.isEmpty()) return
        synchronized(outboxLock) {
            try {
                val appCtx = context.applicationContext ?: context
                val existing = loadManuallyDeletedStarIds(appCtx, classId).toMutableList()
                val newSet = cleanedNew.toSet()
                existing.removeAll { it in newSet }
                existing.addAll(cleanedNew)
                val trimmed = if (existing.size > MAX_MANUALLY_DELETED_IDS) {
                    existing.takeLast(MAX_MANUALLY_DELETED_IDS)
                } else {
                    existing
                }
                val arr = JSONArray()
                trimmed.forEach { arr.put(it) }
                appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString("$KEY_MANUALLY_DELETED_IDS_PREFIX$classId", arr.toString())
                    .apply()
            } catch (_: Exception) {
            }
        }
    }

    fun buildStarRecordFirestoreMap(classId: String, record: StarRewardRecord): Map<String, Any> {
        return mapOf(
            "classId" to classId,
            "studentId" to record.studentId,
            "studentName" to record.studentName,
            "studentNumber" to record.studentNumber,
            "categoryId" to record.categoryId,
            "categoryName" to record.categoryName,
            "starCount" to record.starCount,
            "note" to record.note,
            "isLuckyBonus" to record.isLuckyBonus,
            "timestamp" to record.timestamp,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    private fun isLocalParentRole(context: Context): Boolean {
        return try {
            context.applicationContext
                .getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
                .getString("key_saved_role", "")
                ?.equals(com.example.data.model.UserRole.PARENT.code, ignoreCase = true) == true
        } catch (_: Exception) {
            false
        }
    }

    fun buildStudentTotalsMap(records: List<StarRewardRecord>): Map<String, Int> {
        if (records.isEmpty()) return emptyMap()
        val totals = LinkedHashMap<String, Int>()
        records.forEach { rec ->
            val sid = rec.studentId.trim()
            if (sid.isNotBlank() && com.example.data.model.GiftEventEngine.isValidStarDelta(rec.id, rec.categoryId, rec.starCount)) {
                totals[sid] = (totals[sid] ?: 0) + rec.starCount
            }
        }
        totals.keys.toList().forEach { sid ->
            totals[sid] = (totals[sid] ?: 0).coerceAtLeast(0)
        }
        return totals
    }

    fun computeTotalsSignature(totals: Map<String, Int>): String {
        if (totals.isEmpty()) return "empty"
        return totals.entries
            .sortedBy { it.key }
            .joinToString("|") { "${it.key}=${it.value}" }
    }

    fun serializeTotalsJson(totals: Map<String, Int>): String {
        val obj = JSONObject()
        totals.entries.sortedBy { it.key }.forEach { (sid, total) ->
            if (sid.isNotBlank() && total >= 0) {
                obj.put(sid, total)
            }
        }
        return obj.toString()
    }

    fun parseTotalsFromJson(jsonStr: String?): Map<String, Int> {
        if (jsonStr.isNullOrBlank()) return emptyMap()
        return try {
            val obj = JSONObject(jsonStr)
            val result = LinkedHashMap<String, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next().trim()
                if (key.isNotBlank()) {
                    val value = obj.optInt(key, 0)
                    if (value >= 0) result[key] = value
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun parseTotalsFromMap(raw: Map<*, *>?): Map<String, Int> {
        if (raw == null || raw.isEmpty()) return emptyMap()
        val result = LinkedHashMap<String, Int>()
        raw.forEach { (k, v) ->
            val key = k?.toString()?.trim().orEmpty()
            val num = when (v) {
                is Number -> v.toInt()
                is String -> v.trim().toIntOrNull()
                else -> null
            }
            if (key.isNotBlank() && num != null && num >= 0) {
                result[key] = num
            }
        }
        return result
    }

    fun loadClassStarTotalsSummary(context: Context, classId: String): Map<String, Int> {
        if (classId.isBlank()) return emptyMap()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString("$KEY_STAR_SUMMARY_PREFIX$classId", null)
        return parseTotalsFromJson(raw)
    }

    private fun saveClassStarTotalsSummaryLocal(context: Context, classId: String, totals: Map<String, Int>) {
        if (classId.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString("$KEY_STAR_SUMMARY_PREFIX$classId", serializeTotalsJson(totals)).apply()
    }

    /**
     * Öğretmen cihazından sınıf yıldız toplamlarını tek bir özet belgeye
     * (`classrooms/{classId}/meta/stars_summary`) yazar.
     * - [changedStudentIds] verildiyse ve belge sunucuda zaten oluşturulduysa, yalnızca değişen
     *   öğrencilerin `totals.<sid>` alanlarını kısmi `update` ile günceller; böylece eşzamanlı
     *   Günün Soruları / Doğum Günü kazanan diğer öğrencilerin toplamları ASLA ezilmez!
     * - [changedStudentIds] == null (tam sunucu senkronizasyonu veya sıfırlama) ise tam belgeyi yazar.
     */
    private fun scheduleClassStarsSummarySync(
        context: Context,
        classId: String,
        allRecords: List<StarRewardRecord>,
        changedStudentIds: Set<String>? = null
    ) {
        if (classId.isBlank() || classId == "default") return
        val appCtx = context.applicationContext ?: context
        if (isLocalParentRole(appCtx)) return

        val totals = buildStudentTotalsMap(allRecords)
        val prevLocalTotals = loadClassStarTotalsSummary(appCtx, classId)
        val prevLocalSignature = computeTotalsSignature(prevLocalTotals)
        saveClassStarTotalsSummaryLocal(appCtx, classId, totals)
        val signature = computeTotalsSignature(totals)
        val confirmedSig = getConfirmedClassStarSummarySignature(appCtx, classId)
        if (confirmedSig == signature) return
        if (confirmedSig == null && prevLocalSignature == signature && totals.isNotEmpty() && hasVerifiedBootstrapForClass(appCtx, classId)) {
            saveConfirmedClassStarSummarySignature(appCtx, classId, signature)
            return
        }

        val cleanChanged = changedStudentIds
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() && !it.contains('.') }
            ?.toSet()
        if (cleanChanged == null) {
            pendingClassSummaryFullOverwrite[classId] = true
        } else if (cleanChanged.isNotEmpty()) {
            val bucket = pendingClassSummaryStudentTargets.computeIfAbsent(classId) {
                java.util.Collections.synchronizedSet(mutableSetOf())
            }
            synchronized(bucket) { bucket.addAll(cleanChanged) }
        }

        val useBulkDebounce = cleanChanged == null ||
            (pendingClassSummaryStudentTargets[classId]?.let { synchronized(it) { it.size } } ?: 0) > BULK_INCREMENT_THRESHOLD
        starSummaryDebounceJobs[classId]?.cancel()
        starSummaryDebounceJobs[classId] = syncScope.launch {
            delay(if (useBulkDebounce) BULK_SUMMARY_SYNC_DEBOUNCE_MS else SUMMARY_SYNC_DEBOUNCE_MS)
            val forceFull = pendingClassSummaryFullOverwrite.remove(classId) == true
            val targetedIds = pendingClassSummaryStudentTargets[classId]?.let { bucket ->
                synchronized(bucket) {
                    val copy = bucket.toSet()
                    bucket.clear()
                    copy
                }
            }.orEmpty()
            val latestAll = loadStarRecords(appCtx, classId).ifEmpty { allRecords }
            val latestTotals = buildStudentTotalsMap(latestAll)
            val latestSignature = computeTotalsSignature(latestTotals)
            if (getConfirmedClassStarSummarySignature(appCtx, classId) == latestSignature) return@launch
            val db = getFirestore(appCtx) ?: return@launch
            val docRef = db.collection("classrooms").document(classId)
                .collection(META_COLLECTION).document(META_STARS_SUMMARY_DOC)

            val fullPayload = mapOf(
                "initializedByTeacher" to true,
                "studentSummariesReady" to true,
                "schemaVersion" to 2,
                "classId" to classId,
                "totals" to latestTotals,
                "totalRecords" to latestAll.size,
                "updatedAt" to System.currentTimeMillis()
            )

            val verifiedAt = try {
                val p = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                maxOf(
                    p.getLong("$KEY_STAR_SUMMARY_VERIFIED_AT_PREFIX$classId", 0L),
                    p.getLong("${KEY_STAR_SUMMARY_VERIFIED_AT_PREFIX}v2_$classId", 0L)
                )
            } catch (_: Exception) { 0L }

            val canUseTargetedUpdate = !forceFull && targetedIds.isNotEmpty() && verifiedAt > 0L
            if (canUseTargetedUpdate) {
                val partialUpdates = LinkedHashMap<String, Any>()
                targetedIds.forEach { sid ->
                    partialUpdates["totals.$sid"] = latestTotals[sid] ?: 0
                }
                partialUpdates["updatedAt"] = System.currentTimeMillis()
                try {
                    docRef.update(partialUpdates).await()
                    saveConfirmedClassStarSummarySignature(appCtx, classId, latestSignature)
                    return@launch
                } catch (updateErr: Exception) {
                    if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(updateErr)) {
                        com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(
                            appCtx,
                            "stars_summary:$classId",
                            classId,
                            DOMAIN_STARS
                        )
                        handleFirestoreError(updateErr, OperationType.WRITE, docRef.path)
                        return@launch
                    }
                    // Belge sunucuda henüz yoksa aşağıdaki tam yazıma güvenli düşüş yap
                }
            }

            docRef.set(fullPayload)
                .addOnSuccessListener {
                    saveConfirmedClassStarSummarySignature(appCtx, classId, latestSignature)
                    try {
                        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                            .edit()
                            .putLong("$KEY_STAR_SUMMARY_VERIFIED_AT_PREFIX$classId", System.currentTimeMillis())
                            .apply()
                    } catch (_: Exception) {}
                }
                .addOnFailureListener { e ->
                    if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                        com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(
                            appCtx,
                            "stars_summary:$classId",
                            classId,
                            DOMAIN_STARS
                        )
                    }
                    handleFirestoreError(e, OperationType.WRITE, docRef.path)
                }
        }
    }

    // ---- Öğrenci Başına 1 Belgelik Yıldız Özeti (Toplam + Kategori Dağılımı + Hafta/Ay + Son 5 Yıldız) ----

    fun computeWeekKey(timeMs: Long): String {
        val cal = Calendar.getInstance(Locale("tr", "TR")).apply {
            firstDayOfWeek = Calendar.MONDAY
            minimalDaysInFirstWeek = 4
            timeInMillis = timeMs
        }
        val weekYear = try {
            cal.weekYear
        } catch (_: Throwable) {
            cal.get(Calendar.YEAR)
        }
        val week = cal.get(Calendar.WEEK_OF_YEAR)
        return String.format(Locale.US, "%04d-W%02d", weekYear, week)
    }

    fun computeMonthKey(timeMs: Long): String {
        val cal = Calendar.getInstance(Locale("tr", "TR")).apply {
            timeInMillis = timeMs
        }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun effectiveThisWeekStars(
        summary: StudentStarSummary?,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        if (summary == null || summary.thisWeekStars <= 0) return 0
        return if (summary.weekKey == computeWeekKey(nowMs)) summary.thisWeekStars else 0
    }

    fun effectiveThisMonthStars(
        summary: StudentStarSummary?,
        nowMs: Long = System.currentTimeMillis()
    ): Int {
        if (summary == null || summary.thisMonthStars <= 0) return 0
        return if (summary.monthKey == computeMonthKey(nowMs)) summary.thisMonthStars else 0
    }

    fun buildStudentStarSummary(
        classId: String,
        studentId: String,
        recordsForStudent: List<StarRewardRecord>,
        nowMs: Long = System.currentTimeMillis(),
        initializedByTeacher: Boolean = true
    ): StudentStarSummary {
        val cleanStudentId = studentId.trim()
        val valid = recordsForStudent
            .filter {
                it.studentId.trim() == cleanStudentId &&
                    it.id.isNotBlank() &&
                    com.example.data.model.GiftEventEngine.isValidStarDelta(it.id, it.categoryId, it.starCount)
            }
            .distinctBy { it.id }
            .sortedByDescending { it.timestamp }

        val weekKey = computeWeekKey(nowMs)
        val monthKey = computeMonthKey(nowMs)
        var totalStars = 0
        var weekStars = 0
        var monthStars = 0
        val rawCats = LinkedHashMap<String, Int>()

        valid.forEach { rec ->
            totalStars += rec.starCount
            if (rec.starCount > 0) {
                val catLabel = rec.categoryName.trim().ifBlank { "Genel" }
                rawCats[catLabel] = (rawCats[catLabel] ?: 0) + rec.starCount
                if (computeWeekKey(rec.timestamp) == weekKey) {
                    weekStars += rec.starCount
                }
                if (computeMonthKey(rec.timestamp) == monthKey) {
                    monthStars += rec.starCount
                }
            }
        }

        val sortedCats = LinkedHashMap<String, Int>()
        rawCats.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .forEach { sortedCats[it.key] = it.value }

        val recentTop = valid.take(MAX_RECENT_PARENT_STARS).map {
            if (it.classId.isBlank()) it.copy(classId = classId) else it
        }
        val extraAppliedIds = valid.drop(MAX_RECENT_PARENT_STARS)
            .take(MAX_EXTRA_APPLIED_STAR_IDS)
            .map { it.id }

        return StudentStarSummary(
            studentId = cleanStudentId,
            totalStars = totalStars.coerceAtLeast(0),
            totalRecords = valid.size,
            categoryTotals = sortedCats,
            recentStars = recentTop,
            recentAppliedIds = extraAppliedIds,
            weekKey = weekKey,
            thisWeekStars = weekStars,
            monthKey = monthKey,
            thisMonthStars = monthStars,
            updatedAt = nowMs,
            initializedByTeacher = initializedByTeacher
        )
    }

    /**
     * Veli cihazında (ör. Günün Soruları ödülü veya arkadaş doğum günü hediyesi) eklenen yıldız
     * hareketlerini mevcut özet belgeye çift işlemeyi önleyerek (idempotent) yansıtır.
     * Hem son 5 kaydı (`recentStars`) hem de önceki 20 kaydın kimliklerini (`recentAppliedIds`)
     * kontrol ederek 5'ten fazla ardışık yıldız hareketinde dahi çift sayımı engeller.
     */
    fun applyIdempotentStarDeltaToSummary(
        existing: StudentStarSummary,
        newRecords: List<StarRewardRecord>,
        nowMs: Long = System.currentTimeMillis()
    ): StudentStarSummary {
        val cleanSid = existing.studentId.trim()
        if (cleanSid.isBlank() || newRecords.isEmpty()) return existing
        val existingIds = buildSet {
            existing.recentStars.forEach { if (it.id.isNotBlank()) add(it.id.trim()) }
            existing.recentAppliedIds.forEach { if (it.isNotBlank()) add(it.trim()) }
        }
        val toApply = newRecords
            .filter {
                it.studentId.trim() == cleanSid &&
                    it.id.isNotBlank() &&
                    com.example.data.model.GiftEventEngine.isValidStarDelta(it.id, it.categoryId, it.starCount)
            }
            .distinctBy { it.id.trim() }
            .filterNot { it.id.trim() in existingIds }
        if (toApply.isEmpty()) return existing

        val curWeekKey = computeWeekKey(nowMs)
        val curMonthKey = computeMonthKey(nowMs)
        var weekStars = if (existing.weekKey == curWeekKey) existing.thisWeekStars else 0
        var monthStars = if (existing.monthKey == curMonthKey) existing.thisMonthStars else 0
        var totalStars = existing.totalStars
        var totalRecords = existing.totalRecords
        val mutableCats = LinkedHashMap<String, Int>(existing.categoryTotals)

        toApply.forEach { rec ->
            totalStars += rec.starCount
            totalRecords += 1
            if (rec.starCount > 0) {
                val catLabel = rec.categoryName.trim().ifBlank { "Genel" }
                mutableCats[catLabel] = (mutableCats[catLabel] ?: 0) + rec.starCount
                if (computeWeekKey(rec.timestamp) == curWeekKey) {
                    weekStars += rec.starCount
                }
                if (computeMonthKey(rec.timestamp) == curMonthKey) {
                    monthStars += rec.starCount
                }
            }
        }

        val sortedCats = LinkedHashMap<String, Int>()
        mutableCats.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .forEach { sortedCats[it.key] = it.value }

        val allRecentCandidates = (toApply + existing.recentStars)
            .distinctBy { it.id.trim() }
            .sortedByDescending { it.timestamp }
        val mergedRecent = allRecentCandidates.take(MAX_RECENT_PARENT_STARS)
        val mergedRecentIds = mergedRecent.map { it.id.trim() }.toSet()
        val overflowRecentIds = allRecentCandidates.drop(MAX_RECENT_PARENT_STARS).map { it.id.trim() }
        val updatedExtraAppliedIds = (overflowRecentIds + existing.recentAppliedIds.map { it.trim() })
            .filter { it.isNotBlank() && it !in mergedRecentIds }
            .distinct()
            .take(MAX_EXTRA_APPLIED_STAR_IDS)

        return existing.copy(
            totalStars = totalStars.coerceAtLeast(0),
            totalRecords = totalRecords,
            categoryTotals = sortedCats,
            recentStars = mergedRecent,
            recentAppliedIds = updatedExtraAppliedIds,
            weekKey = curWeekKey,
            thisWeekStars = weekStars,
            monthKey = curMonthKey,
            thisMonthStars = monthStars,
            updatedAt = nowMs
        )
    }

    fun computeStudentSummarySignature(
        summary: StudentStarSummary,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val catsPart = summary.categoryTotals.entries
            .sortedBy { it.key }
            .joinToString(",") { "${it.key}=${it.value}" }
        val recentPart = summary.recentStars.joinToString(",") {
            "${it.id}:${it.starCount}:${it.timestamp}:${it.note.trim().take(32).hashCode()}"
        }
        val effWeek = effectiveThisWeekStars(summary, nowMs)
        val effMonth = effectiveThisMonthStars(summary, nowMs)
        val weekPart = if (effWeek > 0) "${computeWeekKey(nowMs)}:$effWeek" else "w0"
        val monthPart = if (effMonth > 0) "${computeMonthKey(nowMs)}:$effMonth" else "m0"
        return "${summary.studentId}|${summary.totalStars}|${summary.totalRecords}|" +
            "$weekPart|$monthPart|$catsPart|$recentPart"
    }

    fun serializeStudentStarSummaryJson(summary: StudentStarSummary): String {
        val root = JSONObject().apply {
            put("studentId", summary.studentId)
            put("totalStars", summary.totalStars)
            put("totalRecords", summary.totalRecords)
            put("weekKey", summary.weekKey)
            put("thisWeekStars", summary.thisWeekStars)
            put("monthKey", summary.monthKey)
            put("thisMonthStars", summary.thisMonthStars)
            put("updatedAt", summary.updatedAt)
            put("initializedByTeacher", summary.initializedByTeacher)
            val catsObj = JSONObject()
            summary.categoryTotals.forEach { (k, v) -> if (k.isNotBlank() && v > 0) catsObj.put(k, v) }
            put("categoryTotals", catsObj)
            val recentArr = JSONArray()
            summary.recentStars.take(MAX_RECENT_PARENT_STARS).forEach { rec ->
                recentArr.put(serializeStarRecord(rec))
            }
            put("recentStars", recentArr)
            if (summary.recentAppliedIds.isNotEmpty()) {
                val extraArr = JSONArray()
                summary.recentAppliedIds.take(MAX_EXTRA_APPLIED_STAR_IDS).forEach { id ->
                    if (id.isNotBlank()) extraArr.put(id.trim())
                }
                put("recentAppliedIds", extraArr)
            }
        }
        return root.toString()
    }

    fun parseStudentStarSummaryJson(jsonStr: String?, classId: String): StudentStarSummary? {
        if (jsonStr.isNullOrBlank()) return null
        return try {
            val obj = JSONObject(jsonStr)
            val sid = obj.optString("studentId", "").trim()
            if (sid.isBlank()) return null
            val catsObj = obj.optJSONObject("categoryTotals")
            val cats = LinkedHashMap<String, Int>()
            if (catsObj != null) {
                val keys = catsObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next().trim()
                    val v = catsObj.optInt(k, 0)
                    if (k.isNotBlank() && v > 0) cats[k] = v
                }
            }
            val recentArr = obj.optJSONArray("recentStars")
            val recent = mutableListOf<StarRewardRecord>()
            if (recentArr != null) {
                for (i in 0 until recentArr.length()) {
                    val rObj = recentArr.optJSONObject(i) ?: continue
                    deserializeStarRecord(rObj, classId)?.let { recent.add(it) }
                }
            }
            val extraArr = obj.optJSONArray("recentAppliedIds")
            val extraIds = mutableListOf<String>()
            if (extraArr != null) {
                for (i in 0 until extraArr.length()) {
                    val id = extraArr.optString(i, "").trim()
                    if (id.isNotBlank()) extraIds.add(id)
                }
            }
            StudentStarSummary(
                studentId = sid,
                totalStars = obj.optInt("totalStars", 0).coerceAtLeast(0),
                totalRecords = obj.optInt("totalRecords", recent.size).coerceAtLeast(0),
                categoryTotals = cats,
                recentStars = recent.distinctBy { it.id }.sortedByDescending { it.timestamp }.take(MAX_RECENT_PARENT_STARS),
                recentAppliedIds = extraIds.distinct().take(MAX_EXTRA_APPLIED_STAR_IDS),
                weekKey = obj.optString("weekKey", ""),
                thisWeekStars = obj.optInt("thisWeekStars", 0).coerceAtLeast(0),
                monthKey = obj.optString("monthKey", ""),
                thisMonthStars = obj.optInt("thisMonthStars", 0).coerceAtLeast(0),
                updatedAt = obj.optLong("updatedAt", 0L),
                initializedByTeacher = obj.optBoolean("initializedByTeacher", false)
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * `student_star_summaries/{studentId}` belgesinin 1 KiB (1 Write Unit) hedefine yaklaşması için
     * yinelenen alanları (`classId`, `studentName`, `studentNumber`, varsayılan `isLuckyBonus=false`,
     * boş `note`) atlayan kompakt son-5 kaydı JSON serileştiricisi.
     * Eski APK'lardaki `deserializeStarRecord` yalnızca `id`, `studentId`, `categoryId`, `starCount`
     * alanlarını zorunlu tuttuğu için %100 geriye dönük uyumludur.
     */
    internal fun buildCompactStarRecordMapForSummary(record: StarRewardRecord): Map<String, Any> {
        val map = LinkedHashMap<String, Any>(8)
        map["id"] = record.id
        map["studentId"] = record.studentId
        map["categoryId"] = record.categoryId
        if (record.categoryName.isNotBlank()) map["categoryName"] = record.categoryName
        map["starCount"] = record.starCount
        val trimmedNote = record.note.trim()
        if (trimmedNote.isNotBlank()) map["note"] = trimmedNote.take(32)
        if (record.isLuckyBonus) map["isLuckyBonus"] = true
        map["timestamp"] = record.timestamp
        return map
    }

    internal fun serializeCompactStarRecordForSummary(record: StarRewardRecord): JSONObject {
        return JSONObject().apply {
            buildCompactStarRecordMapForSummary(record).forEach { (k, v) -> put(k, v) }
        }
    }

    internal fun buildStudentStarSummaryFirestoreMap(
        classId: String,
        summary: StudentStarSummary
    ): Map<String, Any> {
        val recentArr = JSONArray()
        summary.recentStars.take(MAX_RECENT_PARENT_STARS).forEach { rec ->
            recentArr.put(serializeCompactStarRecordForSummary(rec))
        }
        val payload = LinkedHashMap<String, Any>(14)
        payload["initializedByTeacher"] = true
        payload["schemaVersion"] = 1
        payload["classId"] = classId
        payload["studentId"] = summary.studentId
        payload["totalStars"] = summary.totalStars
        payload["totalRecords"] = summary.totalRecords
        if (summary.categoryTotals.isNotEmpty()) {
            payload["categoryTotals"] = summary.categoryTotals
        }
        if (recentArr.length() > 0) {
            payload["recentStarsJson"] = recentArr.toString()
        }
        if (summary.recentAppliedIds.isNotEmpty()) {
            payload["recentAppliedIds"] = summary.recentAppliedIds.take(MAX_EXTRA_APPLIED_STAR_IDS)
        }
        if (summary.thisWeekStars > 0 && summary.weekKey.isNotBlank()) {
            payload["weekKey"] = summary.weekKey
            payload["thisWeekStars"] = summary.thisWeekStars
        }
        if (summary.thisMonthStars > 0 && summary.monthKey.isNotBlank()) {
            payload["monthKey"] = summary.monthKey
            payload["thisMonthStars"] = summary.thisMonthStars
        }
        payload["updatedAt"] = summary.updatedAt
        return payload
    }

    fun parseStudentStarSummaryFromDoc(
        doc: DocumentSnapshot,
        classId: String
    ): StudentStarSummary? {
        if (!doc.exists()) return null
        val sid = doc.getString("studentId")?.trim()?.takeIf { it.isNotBlank() } ?: doc.id
        val initialized = doc.getBoolean("initializedByTeacher") == true
        val totalStars = (doc.getLong("totalStars") ?: 0L).toInt().coerceAtLeast(0)
        val totalRecords = (doc.getLong("totalRecords") ?: 0L).toInt().coerceAtLeast(0)
        val rawCats = parseTotalsFromMap(doc.get("categoryTotals") as? Map<*, *>)
            .filterValues { it > 0 }
        val sortedCats = LinkedHashMap<String, Int>()
        rawCats.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .forEach { sortedCats[it.key] = it.value }

        val recent = mutableListOf<StarRewardRecord>()
        val recentJson = doc.getString("recentStarsJson")
        if (!recentJson.isNullOrBlank()) {
            try {
                val arr = JSONArray(recentJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    deserializeStarRecord(obj, classId)?.let { recent.add(it) }
                }
            } catch (_: Exception) {
            }
        }
        val extraIds = (doc.get("recentAppliedIds") as? List<*>)
            ?.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
            ?.distinct()
            ?.take(MAX_EXTRA_APPLIED_STAR_IDS)
            .orEmpty()
        return StudentStarSummary(
            studentId = sid,
            totalStars = totalStars,
            totalRecords = totalRecords,
            categoryTotals = sortedCats,
            recentStars = recent.distinctBy { it.id }.sortedByDescending { it.timestamp }.take(MAX_RECENT_PARENT_STARS),
            recentAppliedIds = extraIds,
            weekKey = doc.getString("weekKey").orEmpty(),
            thisWeekStars = (doc.getLong("thisWeekStars") ?: 0L).toInt().coerceAtLeast(0),
            monthKey = doc.getString("monthKey").orEmpty(),
            thisMonthStars = (doc.getLong("thisMonthStars") ?: 0L).toInt().coerceAtLeast(0),
            updatedAt = doc.getLong("updatedAt") ?: 0L,
            initializedByTeacher = initialized
        )
    }

    fun loadStudentStarSummary(context: Context, classId: String, studentId: String): StudentStarSummary? {
        if (classId.isBlank() || studentId.isBlank()) return null
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString("${KEY_STUDENT_SUMMARY_PREFIX}${classId}_$studentId", null)
        return parseStudentStarSummaryJson(raw, classId)
    }

    fun saveStudentStarSummaryLocal(context: Context, classId: String, summary: StudentStarSummary) {
        if (classId.isBlank() || summary.studentId.isBlank()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString("${KEY_STUDENT_SUMMARY_PREFIX}${classId}_${summary.studentId}", serializeStudentStarSummaryJson(summary))
            .apply()
    }

    /**
     * Öğretmen cihazından `student_star_summaries/{studentId}` yazılmadan önce,
     * öğretmenin henüz yerel önbelleğine ulaşmamış ama velinin eşzamanlı olarak
     * (Günün Soruları, Hediye Etkinliği, Doğum Günü) sunucu özetine yazdığı kayıtları korur.
     * - Öğretmen tarafından bilinçli silinen kayıtlar (`manuallyDeletedIds`) geri eklenmez.
     * - Böylece öğretmenin yazdığı özet velinin yeni kazandığı yıldızları ASLA aşağı çekip
     *   sonra tekrar yükseltmez ("yıldız düştü kalktı" dalgalanmasını kökten engeller).
     */
    internal fun reconcileTeacherSummaryWithServerSummary(
        teacherSummary: StudentStarSummary,
        teacherRecordIdsForStudent: Set<String>,
        serverSummary: StudentStarSummary?,
        manuallyDeletedIds: Set<String>,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<StudentStarSummary, List<StarRewardRecord>> {
        if (serverSummary == null || !serverSummary.initializedByTeacher) {
            return teacherSummary to emptyList()
        }
        val knownTeacherIds = teacherRecordIdsForStudent.map { it.trim() }.filter { it.isNotBlank() }.toSet()
        val deletedIds = manuallyDeletedIds.map { it.trim() }.filter { it.isNotBlank() }.toSet()
        val unseenServerRecords = serverSummary.recentStars.filter { rec ->
            val cleanId = rec.id.trim()
            cleanId.isNotBlank() &&
                rec.starCount != 0 &&
                cleanId !in knownTeacherIds &&
                cleanId !in deletedIds
        }
        if (unseenServerRecords.isEmpty()) {
            return teacherSummary to emptyList()
        }
        val merged = applyIdempotentStarDeltaToSummary(
            existing = teacherSummary,
            newRecords = unseenServerRecords,
            nowMs = nowMs
        )
        return merged to unseenServerRecords
    }

    /**
     * Öğretmen cihazından yalnızca değişen öğrencilerin 1 belgelik yıldız özetlerini
     * (`classrooms/{classId}/student_star_summaries/{studentId}`) çakışma korumalı biçimde günceller.
     */
    private fun scheduleStudentStarSummariesSync(
        context: Context,
        classId: String,
        allRecords: List<StarRewardRecord>,
        targetStudentIds: Set<String>? = null,
        allowForceOverwrite: Boolean = false
    ) {
        if (classId.isBlank() || classId == "default") return
        val appCtx = context.applicationContext ?: context
        if (isLocalParentRole(appCtx)) return

        val candidateIds = buildSet {
            if (targetStudentIds != null) {
                targetStudentIds.forEach { if (it.isNotBlank()) add(it.trim()) }
            } else {
                allRecords.forEach { if (it.studentId.isNotBlank()) add(it.studentId.trim()) }
            }
        }
        if (candidateIds.isEmpty()) return

        val pendingSet = pendingStudentSummaryTargets.computeIfAbsent(classId) {
            java.util.Collections.synchronizedSet(mutableSetOf())
        }
        val pendingCount = synchronized(pendingSet) {
            pendingSet.addAll(candidateIds)
            pendingSet.size
        }

        studentSummaryDebounceJobs[classId]?.cancel()
        studentSummaryDebounceJobs[classId] = syncScope.launch {
            delay(if (pendingCount > BULK_INCREMENT_THRESHOLD) BULK_SUMMARY_SYNC_DEBOUNCE_MS else SUMMARY_SYNC_DEBOUNCE_MS)
            val idsToSync = synchronized(pendingSet) {
                val copy = pendingSet.toSet()
                pendingSet.clear()
                copy
            }
            if (idsToSync.isEmpty()) return@launch
            val latestAll = if (allowForceOverwrite && allRecords.isEmpty()) {
                emptyList()
            } else {
                loadStarRecords(appCtx, classId).ifEmpty { allRecords }
            }
            val byStudent = latestAll.groupBy { it.studentId.trim() }
            val nowMs = System.currentTimeMillis()
            val hasBootstrap = hasVerifiedBootstrapForClass(appCtx, classId)
            val toWrite = mutableListOf<Triple<StudentStarSummary, String, Set<String>>>()
            idsToSync.forEach { sid ->
                val prevLocalSummary = loadStudentStarSummary(appCtx, classId, sid)
                val studentRecords = byStudent[sid].orEmpty()
                val summary = buildStudentStarSummary(
                    classId = classId,
                    studentId = sid,
                    recordsForStudent = studentRecords,
                    nowMs = nowMs,
                    initializedByTeacher = true
                )
                val sig = computeStudentSummarySignature(summary, nowMs)
                val confirmedSig = getConfirmedStudentSummarySignature(appCtx, classId, sid)
                val prevLocalSig = prevLocalSummary
                    ?.takeIf { it.initializedByTeacher }
                    ?.let { computeStudentSummarySignature(it, nowMs) }
                saveStudentStarSummaryLocal(appCtx, classId, summary)
                if (!allowForceOverwrite && confirmedSig == null && hasBootstrap && prevLocalSig == sig) {
                    saveConfirmedStudentSummarySignature(appCtx, classId, sid, sig)
                } else if (allowForceOverwrite || confirmedSig != sig) {
                    val recIds = studentRecords.map { it.id.trim() }.filter { it.isNotBlank() }.toSet()
                    toWrite.add(Triple(summary, sig, recIds))
                }
            }
            if (toWrite.isEmpty()) return@launch

            val db = getFirestore(appCtx) ?: return@launch
            val collRef = db.collection("classrooms").document(classId)
                .collection(STUDENT_STAR_SUMMARIES_COLLECTION)

            if (allowForceOverwrite) {
                toWrite.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { (summary, _, _) ->
                        batch.set(
                            collRef.document(summary.studentId),
                            buildStudentStarSummaryFirestoreMap(classId, summary)
                        )
                    }
                    batch.commit()
                        .addOnSuccessListener {
                            chunk.forEach { (summary, sig, _) ->
                                saveConfirmedStudentSummarySignature(appCtx, classId, summary.studentId, sig)
                            }
                        }
                        .addOnFailureListener { e ->
                            if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                                com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(
                                    appCtx,
                                    "student_star_summaries:$classId",
                                    classId,
                                    DOMAIN_STARS
                                )
                            }
                            handleFirestoreError(e, OperationType.WRITE, collRef.path)
                        }
                }
                return@launch
            }

            val manuallyDeletedIds = loadManuallyDeletedStarIds(appCtx, classId)
            val discoveredUnseenRecords = mutableListOf<StarRewardRecord>()
            val reconciledTotalOverrides = LinkedHashMap<String, Int>()

            if (toWrite.size <= 6) {
                // Hedefli 1-6 öğrenci güncellemesinde atomik işlem:
                // Sunucudaki eşzamanlı veli yıldızlarını korur; sunucu zaten aynıysa 0 yazma birimi harcar.
                for ((summary, _, teacherIds) in toWrite) {
                    val docRef = collRef.document(summary.studentId)
                    try {
                        val txOutcome = db.runTransaction { tx ->
                            val snap = tx.get(docRef)
                            val serverSummary = if (snap.exists()) {
                                parseStudentStarSummaryFromDoc(snap, classId)
                            } else {
                                null
                            }
                            val (reconciled, unseen) = reconcileTeacherSummaryWithServerSummary(
                                teacherSummary = summary,
                                teacherRecordIdsForStudent = teacherIds,
                                serverSummary = serverSummary,
                                manuallyDeletedIds = manuallyDeletedIds,
                                nowMs = nowMs
                            )
                            val reconciledSig = computeStudentSummarySignature(reconciled, nowMs)
                            val serverSig = serverSummary
                                ?.takeIf { it.initializedByTeacher }
                                ?.let { computeStudentSummarySignature(it, nowMs) }
                            if (serverSig != reconciledSig) {
                                tx.set(docRef, buildStudentStarSummaryFirestoreMap(classId, reconciled))
                            }
                            Triple(reconciled, reconciledSig, unseen)
                        }.await()
                        val (reconciled, reconciledSig, unseen) = txOutcome
                        saveStudentStarSummaryLocal(appCtx, classId, reconciled)
                        saveConfirmedStudentSummarySignature(appCtx, classId, reconciled.studentId, reconciledSig)
                        if (unseen.isNotEmpty()) {
                            discoveredUnseenRecords.addAll(unseen)
                            if (reconciled.totalStars != summary.totalStars) {
                                reconciledTotalOverrides[reconciled.studentId] = reconciled.totalStars
                            }
                        }
                    } catch (e: Exception) {
                        if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                            com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(
                                appCtx,
                                "student_star_summaries:$classId",
                                classId,
                                DOMAIN_STARS
                            )
                            handleFirestoreError(e, OperationType.WRITE, docRef.path)
                            break
                        }
                        handleFirestoreError(e, OperationType.WRITE, docRef.path)
                    }
                }
            } else {
                // Toplu sınıf güncellemesinde tek sorguyla mevcut sunucu özetlerini çek,
                // eşzamanlı veli yıldızlarını birleştir ve YALNIZCA gerçekten değişenleri yaz.
                val existingServerBySid = try {
                    collRef.get().await().documents.mapNotNull { doc ->
                        parseStudentStarSummaryFromDoc(doc, classId)?.let { it.studentId to it }
                    }.toMap()
                } catch (e: Exception) {
                    if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                        com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(
                            appCtx,
                            "student_star_summaries:$classId",
                            classId,
                            DOMAIN_STARS
                        )
                        return@launch
                    }
                    emptyMap()
                }

                val actuallyChanged = mutableListOf<Pair<StudentStarSummary, String>>()
                toWrite.forEach { (summary, _, teacherIds) ->
                    val serverSummary = existingServerBySid[summary.studentId]
                    val (reconciled, unseen) = reconcileTeacherSummaryWithServerSummary(
                        teacherSummary = summary,
                        teacherRecordIdsForStudent = teacherIds,
                        serverSummary = serverSummary,
                        manuallyDeletedIds = manuallyDeletedIds,
                        nowMs = nowMs
                    )
                    val reconciledSig = computeStudentSummarySignature(reconciled, nowMs)
                    val serverSig = serverSummary
                        ?.takeIf { it.initializedByTeacher }
                        ?.let { computeStudentSummarySignature(it, nowMs) }
                    saveStudentStarSummaryLocal(appCtx, classId, reconciled)
                    if (unseen.isNotEmpty()) {
                        discoveredUnseenRecords.addAll(unseen)
                        if (reconciled.totalStars != summary.totalStars) {
                            reconciledTotalOverrides[reconciled.studentId] = reconciled.totalStars
                        }
                    }
                    if (serverSig == reconciledSig) {
                        saveConfirmedStudentSummarySignature(appCtx, classId, reconciled.studentId, reconciledSig)
                    } else {
                        actuallyChanged.add(reconciled to reconciledSig)
                    }
                }

                actuallyChanged.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { (summary, _) ->
                        batch.set(
                            collRef.document(summary.studentId),
                            buildStudentStarSummaryFirestoreMap(classId, summary)
                        )
                    }
                    batch.commit()
                        .addOnSuccessListener {
                            chunk.forEach { (summary, sig) ->
                                saveConfirmedStudentSummarySignature(appCtx, classId, summary.studentId, sig)
                            }
                        }
                        .addOnFailureListener { e ->
                            if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                                com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(
                                    appCtx,
                                    "student_star_summaries:$classId",
                                    classId,
                                    DOMAIN_STARS
                                )
                            }
                            handleFirestoreError(e, OperationType.WRITE, collRef.path)
                        }
                }
            }

            // Eşzamanlı veli kayıtları yakalandıysa yerel önbelleği ve meta/stars_summary toplamını eşitle
            // (triggerSummarySync=false ile kendi kendini tekrar tetikleyen özet döngüsünü önle!)
            if (discoveredUnseenRecords.isNotEmpty()) {
                mergeExistingCloudStarRecordsLocally(
                    context = appCtx,
                    classId = classId,
                    cloudRecords = discoveredUnseenRecords,
                    triggerSummarySync = false
                )
                if (reconciledTotalOverrides.isNotEmpty()) {
                    try {
                        val metaRef = db.collection("classrooms").document(classId)
                            .collection(META_COLLECTION).document(META_STARS_SUMMARY_DOC)
                        val partial = LinkedHashMap<String, Any>()
                        reconciledTotalOverrides.forEach { (sid, total) ->
                            if (sid.isNotBlank() && !sid.contains('.')) {
                                partial["totals.$sid"] = total
                            }
                        }
                        if (partial.isNotEmpty()) {
                            partial["updatedAt"] = System.currentTimeMillis()
                            metaRef.update(partial).await()
                        }
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    fun shouldRunStarsSummaryBootstrap(
        lastVerifiedAtMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (lastVerifiedAtMs <= 0L) return true
        if (nowMs < lastVerifiedAtMs) return true
        return (nowMs - lastVerifiedAtMs) >= SUMMARY_BOOTSTRAP_TTL_MS
    }

    /**
     * Öğretmen uygulamayı ilk açtığında (Yıldızlar sekmesine girmese dahi, 24 saatte en fazla 1 kez)
     * hem `meta/stars_summary` hem de her öğrencinin 1 belgelik `student_star_summaries/{studentId}`
     * özet belgesinin sunucuda hazır olmasını sağlar.
     * - Belgeler zaten hazırsa yalnızca 1 okuma yapar ve 24 saat boyunca tekrar sorgulamaz.
     * - Henüz oluşturulmadıysa sunucudaki yıldızlardan doğru toplam/kategori/son-5 özetlerini
     *   tek toplu batch yazımıyla oluşturur; böylece tüm veliler yıldızlar için yalnızca 1 belge okur.
     */
    suspend fun ensureClassStarsSummaryBootstrappedForTeacher(
        context: Context,
        classId: String,
        knownStudentIds: Collection<String> = emptyList()
    ): Boolean {
        if (classId.isBlank() || classId == "default") return false
        val appCtx = context.applicationContext ?: context
        if (isLocalParentRole(appCtx)) return false
        if (com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) return false

        val prefs = try {
            appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        } catch (_: Exception) {
            null
        }
        val verifiedKey = "${KEY_STAR_SUMMARY_VERIFIED_AT_PREFIX}v2_$classId"
        val nowMs = System.currentTimeMillis()
        val lastVerifiedAt = prefs?.getLong(verifiedKey, 0L) ?: 0L
        if (!shouldRunStarsSummaryBootstrap(lastVerifiedAt, nowMs)) return true

        val db = getFirestore(appCtx) ?: return false
        val summaryRef = db.collection("classrooms").document(classId)
            .collection(META_COLLECTION).document(META_STARS_SUMMARY_DOC)
        return try {
            val summarySnap = summaryRef.get().await()
            val alreadyInitialized = summarySnap.exists() &&
                summarySnap.getBoolean("initializedByTeacher") == true &&
                summarySnap.getBoolean("studentSummariesReady") == true
            if (alreadyInitialized) {
                val parsedTotals = parseTotalsFromMap(summarySnap.get("totals") as? Map<*, *>)
                if (parsedTotals.isNotEmpty()) {
                    saveClassStarTotalsSummaryLocal(appCtx, classId, parsedTotals)
                }
                prefs?.edit()?.putLong(verifiedKey, nowMs)?.apply()
                return true
            }

            // Sunucu SSOT üzerinden yıldız özetlerini tek seferlik derle (boş yerel önbellekle üzerine yazma!)
            val starsSnap = db.collection("classrooms").document(classId)
                .collection("stars")
                .get(com.google.firebase.firestore.Source.SERVER)
                .await()
            val serverRecords = starsSnap.documents.mapNotNull { doc ->
                val sId = doc.getString("studentId")?.trim()
                val catId = doc.getString("categoryId") ?: ""
                val count = (doc.getLong("starCount") ?: 0L).toInt()
                if (sId.isNullOrBlank() || !com.example.data.model.GiftEventEngine.isValidStarDelta(doc.id, catId, count)) {
                    return@mapNotNull null
                }
                StarRewardRecord(
                    id = doc.id,
                    classId = classId,
                    studentId = sId,
                    studentName = doc.getString("studentName") ?: "",
                    studentNumber = doc.getString("studentNumber") ?: "",
                    categoryId = catId,
                    categoryName = doc.getString("categoryName") ?: "",
                    starCount = count,
                    note = doc.getString("note") ?: "",
                    isLuckyBonus = doc.getBoolean("isLuckyBonus") ?: false,
                    timestamp = doc.getLong("timestamp") ?: nowMs
                )
            }
            val totals = buildStudentTotalsMap(serverRecords)
            val signature = computeTotalsSignature(totals)
            val byStudent = serverRecords.groupBy { it.studentId.trim() }
            val allStudentIds = buildSet {
                knownStudentIds.forEach { if (it.isNotBlank()) add(it.trim()) }
                byStudent.keys.forEach { if (it.isNotBlank()) add(it) }
            }

            val summariesColl = db.collection("classrooms").document(classId)
                .collection(STUDENT_STAR_SUMMARIES_COLLECTION)
            val builtSummaries = allStudentIds.map { sid ->
                buildStudentStarSummary(
                    classId = classId,
                    studentId = sid,
                    recordsForStudent = byStudent[sid].orEmpty(),
                    nowMs = nowMs,
                    initializedByTeacher = true
                )
            }

            // Tek toplu batch (veya >390 öğrenci varsa chunk) ile hem öğrenci özetlerini hem sınıf özetini yaz
            builtSummaries.chunked(390).forEachIndexed { idx, chunk ->
                val batch = db.batch()
                chunk.forEach { summary ->
                    batch.set(
                        summariesColl.document(summary.studentId),
                        buildStudentStarSummaryFirestoreMap(classId, summary)
                    )
                }
                if (idx == 0) {
                    val classPayload = mapOf(
                        "initializedByTeacher" to true,
                        "studentSummariesReady" to true,
                        "schemaVersion" to 2,
                        "classId" to classId,
                        "totals" to totals,
                        "totalRecords" to serverRecords.size,
                        "updatedAt" to System.currentTimeMillis()
                    )
                    batch.set(summaryRef, classPayload)
                }
                batch.commit().await()
            }
            if (builtSummaries.isEmpty()) {
                val classPayload = mapOf(
                    "initializedByTeacher" to true,
                    "studentSummariesReady" to true,
                    "schemaVersion" to 2,
                    "classId" to classId,
                    "totals" to totals,
                    "totalRecords" to serverRecords.size,
                    "updatedAt" to System.currentTimeMillis()
                )
                summaryRef.set(classPayload).await()
            }

            builtSummaries.forEach { summary ->
                saveStudentStarSummaryLocal(appCtx, classId, summary)
                saveConfirmedStudentSummarySignature(
                    appCtx,
                    classId,
                    summary.studentId,
                    computeStudentSummarySignature(summary, nowMs)
                )
            }
            if (serverRecords.isNotEmpty()) {
                val sortedServer = serverRecords.sortedByDescending { it.timestamp }
                saveStarRecords(appCtx, classId, sortedServer)
                saveStarsSyncMetadata(
                    context = appCtx,
                    classId = classId,
                    fullSyncAtMs = System.currentTimeMillis(),
                    watermarkMs = sortedServer.maxOfOrNull { it.timestamp } ?: System.currentTimeMillis()
                )
            }
            saveClassStarTotalsSummaryLocal(appCtx, classId, totals)
            saveConfirmedClassStarSummarySignature(appCtx, classId, signature)
            prefs?.edit()?.putLong(verifiedKey, System.currentTimeMillis())?.apply()
            true
        } catch (e: Exception) {
            if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(
                    appCtx,
                    "stars_summary_bootstrap:$classId",
                    classId,
                    DOMAIN_STARS
                )
            } else {
                handleFirestoreError(e, OperationType.WRITE, summaryRef.path)
            }
            false
        }
    }

    /**
     * Veli cihazından (örn. Günün Soruları ödülü) veya öğretmen cihazından tam yıldız listesi
     * henüz canlı senkronlanmadan (örn. Kitaplık / Turnuva ödülü) yıldız eklendiğinde:
     * 1) `student_star_summaries/{sid}` belgesini idempotent transaction ile günceller.
     * 2) Transaction sonucu kesinleşen `updated.totalStars` değerini `meta/stars_summary`
     *    belgesine (`totals.<sid>`) mutlak değer olarak yazar (tekrar denemede çift sayım olmaz
     *    ve sınıf arkadaşlarının son Günün Soruları puanları asla ezilmez).
     * 3) Eski sınıflarda `student_star_summaries` henüz yoksa tekil kayıt korumalı atomik artış uygular.
     */
    private fun applyAtomicStarSummaryDeltaIfExists(
        context: Context,
        classId: String,
        newRecords: List<StarRewardRecord>,
        alreadySyncedStudentSummaries: Map<String, StudentStarSummary> = emptyMap()
    ) {
        if (classId.isBlank() || classId == "default" || (newRecords.isEmpty() && alreadySyncedStudentSummaries.isEmpty())) return
        val appCtx = context.applicationContext ?: context
        syncScope.launch {
            applyAtomicStarSummaryDeltaSuspend(
                context = appCtx,
                classId = classId,
                newRecords = newRecords,
                alreadySyncedStudentSummaries = alreadySyncedStudentSummaries
            )
        }
    }

    internal fun shouldUseBulkSummaryBatchIncrement(
        targetStudentCount: Int,
        explicitBulkFlag: Boolean
    ): Boolean = explicitBulkFlag || targetStudentCount > BULK_INCREMENT_THRESHOLD

    /**
     * Veli/öğretmen yıldız eklemelerinde `student_star_summaries/{sid}` ve `meta/stars_summary`
     * özetlerini güvenilir (1 geçici yeniden denemeli) ve atomik olarak günceller.
     * - Toplu dağıtımda (ör. Yılbaşı hediye paylaşımı, >3 öğrenci veya [useBatchIncrementForBulk] = true)
     *   sıralı N adet `runTransaction` yerine **0 okumalı tek `WriteBatch` + `FieldValue.increment`**
     *   kullanarak işlem çakışması ve yeniden deneme kota patlamasını tamamen ortadan kaldırır.
     * - [alreadySyncedStudentSummaries] içinde bulunan öğrenciler için `student_star_summaries/{sid}`
     *   zaten aynı transaction içinde yazıldığından ikinci kez TX açmaz; yalnızca `meta/stars_summary`
     *   toplamını günceller.
     */
    private suspend fun applyAtomicStarSummaryDeltaSuspend(
        context: Context,
        classId: String,
        newRecords: List<StarRewardRecord>,
        alreadySyncedStudentSummaries: Map<String, StudentStarSummary> = emptyMap(),
        useBatchIncrementForBulk: Boolean = false
    ) {
        if (classId.isBlank() || classId == "default") return
        val appCtx = context.applicationContext ?: context
        val byStudent = newRecords.groupBy { it.studentId.trim() }.filterKeys { it.isNotBlank() }
        val allTargetSids = (byStudent.keys + alreadySyncedStudentSummaries.keys.map { it.trim() })
            .filter { it.isNotBlank() }
            .distinct()
        if (allTargetSids.isEmpty()) return

        val db = getFirestore(appCtx) ?: return
        val metaDocRef = db.collection("classrooms").document(classId)
            .collection(META_COLLECTION).document(META_STARS_SUMMARY_DOC)
        val nowMs = System.currentTimeMillis()
        val metaUpdates = LinkedHashMap<String, Any>()
        val unSyncedTargets = allTargetSids.filter { alreadySyncedStudentSummaries[it] == null && byStudent[it].orEmpty().isNotEmpty() }
        val useBulkBatchIncrement = shouldUseBulkSummaryBatchIncrement(unSyncedTargets.size, useBatchIncrementForBulk)

        if (useBulkBatchIncrement) {
            if (com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) return
            // Önceden senkronlanmış öğrenciler (varsa)
            allTargetSids.forEach { sid ->
                val preSynced = alreadySyncedStudentSummaries[sid] ?: return@forEach
                saveStudentStarSummaryLocal(appCtx, classId, preSynced)
                saveConfirmedStudentSummarySignature(appCtx, classId, sid, computeStudentSummarySignature(preSynced, nowMs))
                val localClassTotals = loadClassStarTotalsSummary(appCtx, classId).toMutableMap()
                if (localClassTotals.isNotEmpty()) {
                    localClassTotals[sid] = preSynced.totalStars
                    saveClassStarTotalsSummaryLocal(appCtx, classId, localClassTotals)
                }
                if (!sid.contains('.')) {
                    metaUpdates["totals.$sid"] = preSynced.totalStars
                }
            }

            // Yerel önbellekleri anında güncelle ve tek WriteBatch yüklerini hazırla (0 TX okuması, 0 retry!)
            val localClassTotals = loadClassStarTotalsSummary(appCtx, classId).toMutableMap()
            val pendingBatchEntries = mutableListOf<Pair<String, Map<String, Any>>>()
            unSyncedTargets.forEach { sid ->
                val recs = byStudent[sid].orEmpty()
                val validRecs = recs.filter {
                    it.id.isNotBlank() &&
                        com.example.data.model.GiftEventEngine.isValidStarDelta(it.id, it.categoryId, it.starCount)
                }.distinctBy { it.id.trim() }
                if (validRecs.isEmpty()) return@forEach

                val localExisting = loadStudentStarSummary(appCtx, classId, sid)
                if (localExisting != null) {
                    val localUpdated = applyIdempotentStarDeltaToSummary(localExisting, validRecs, nowMs)
                    saveStudentStarSummaryLocal(appCtx, classId, localUpdated)
                    if (localClassTotals.isNotEmpty()) {
                        localClassTotals[sid] = localUpdated.totalStars
                    }
                }

                val deltaStars = validRecs.sumOf { it.starCount }
                val catDeltas = LinkedHashMap<String, Int>()
                validRecs.forEach { rec ->
                    if (rec.starCount > 0) {
                        val catLabel = rec.categoryName.trim().ifBlank { "Genel" }
                        catDeltas[catLabel] = (catDeltas[catLabel] ?: 0) + rec.starCount
                    }
                }
                val summaryPatch = LinkedHashMap<String, Any>(5)
                if (deltaStars != 0) {
                    summaryPatch["totalStars"] = FieldValue.increment(deltaStars.toLong())
                }
                summaryPatch["totalRecords"] = FieldValue.increment(validRecs.size.toLong())
                if (catDeltas.isNotEmpty()) {
                    summaryPatch["categoryTotals"] = catDeltas.mapValues { FieldValue.increment(it.value.toLong()) }
                }
                summaryPatch["updatedAt"] = nowMs
                pendingBatchEntries.add(sid to summaryPatch)

                if (deltaStars != 0 && !sid.contains('.')) {
                    metaUpdates["totals.$sid"] = FieldValue.increment(deltaStars.toLong())
                }
            }
            if (localClassTotals.isNotEmpty()) {
                saveClassStarTotalsSummaryLocal(appCtx, classId, localClassTotals)
            }

            val summariesColl = db.collection("classrooms").document(classId)
                .collection(STUDENT_STAR_SUMMARIES_COLLECTION)
            for (chunk in pendingBatchEntries.chunked(400)) {
                try {
                    val batch = db.batch()
                    chunk.forEach { (sid, patch) ->
                        batch.set(summariesColl.document(sid), patch, SetOptions.merge())
                    }
                    batch.commit().await()
                } catch (e: Exception) {
                    if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                        com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(
                            appCtx,
                            "Stars.bulkSummaryIncrement:$classId",
                            classId,
                            DOMAIN_STARS
                        )
                        return
                    }
                    Log.w(TAG, "Bulk summary increment batch error for $classId: ${e.message}")
                    break
                }
            }

            if (metaUpdates.isNotEmpty()) {
                metaUpdates["updatedAt"] = System.currentTimeMillis()
                try {
                    metaDocRef.update(metaUpdates).await()
                } catch (e: Exception) {
                    if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                        com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(
                            appCtx,
                            "Stars.bulkMetaIncrement:$classId",
                            classId,
                            DOMAIN_STARS
                        )
                    }
                }
            }
            return
        }

        for (sid in allTargetSids) {
            val preSynced = alreadySyncedStudentSummaries[sid]
            if (preSynced != null) {
                saveStudentStarSummaryLocal(appCtx, classId, preSynced)
                saveConfirmedStudentSummarySignature(appCtx, classId, sid, computeStudentSummarySignature(preSynced, nowMs))
                val localClassTotals = loadClassStarTotalsSummary(appCtx, classId).toMutableMap()
                if (localClassTotals.isNotEmpty()) {
                    localClassTotals[sid] = preSynced.totalStars
                    saveClassStarTotalsSummaryLocal(appCtx, classId, localClassTotals)
                }
                if (!sid.contains('.')) {
                    metaUpdates["totals.$sid"] = preSynced.totalStars
                }
                continue
            }

            val recs = byStudent[sid].orEmpty()
            if (recs.isEmpty()) continue

            // Yerel önbellekleri anında güncelle (ekran tepkisi 0 ms)
            val localExisting = loadStudentStarSummary(appCtx, classId, sid)
            if (localExisting != null) {
                val localUpdated = applyIdempotentStarDeltaToSummary(localExisting, recs, nowMs)
                saveStudentStarSummaryLocal(appCtx, classId, localUpdated)
                val localClassTotals = loadClassStarTotalsSummary(appCtx, classId).toMutableMap()
                if (localClassTotals.isNotEmpty()) {
                    localClassTotals[sid] = localUpdated.totalStars
                    saveClassStarTotalsSummaryLocal(appCtx, classId, localClassTotals)
                }
            }

            val studentSummaryRef = db.collection("classrooms").document(classId)
                .collection(STUDENT_STAR_SUMMARIES_COLLECTION).document(sid)

            var updatedSummary: StudentStarSummary? = null
            var txSucceeded = false
            for (attempt in 0..1) {
                try {
                    updatedSummary = db.runTransaction { tx ->
                        val snap = tx.get(studentSummaryRef)
                        val parsed = parseStudentStarSummaryFromDoc(snap, classId)
                        if (parsed != null && parsed.initializedByTeacher) {
                            val updated = applyIdempotentStarDeltaToSummary(parsed, recs, nowMs)
                            if (updated != parsed) {
                                tx.set(studentSummaryRef, buildStudentStarSummaryFirestoreMap(classId, updated))
                            }
                            updated
                        } else {
                            null
                        }
                    }.await()
                    txSucceeded = true
                    break
                } catch (e: Exception) {
                    if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                        com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(
                            appCtx,
                            "Stars.atomicSummaryDelta:$sid",
                            classId,
                            DOMAIN_STARS
                        )
                        break
                    }
                    if (attempt == 0) {
                        delay(400L)
                    }
                }
            }

            if (txSucceeded && updatedSummary != null) {
                saveStudentStarSummaryLocal(appCtx, classId, updatedSummary)
                saveConfirmedStudentSummarySignature(
                    appCtx,
                    classId,
                    sid,
                    computeStudentSummarySignature(updatedSummary, nowMs)
                )
                val localClassTotals = loadClassStarTotalsSummary(appCtx, classId).toMutableMap()
                if (localClassTotals.isNotEmpty()) {
                    localClassTotals[sid] = updatedSummary.totalStars
                    saveClassStarTotalsSummaryLocal(appCtx, classId, localClassTotals)
                }
                if (!sid.contains('.')) {
                    metaUpdates["totals.$sid"] = updatedSummary.totalStars
                }
            } else if (txSucceeded && !sid.contains('.')) {
                // Eski sürüm sınıfta student_star_summaries yoksa tekil kayıt korumalı atomik artış
                val freshRecs = recs.filter { rec ->
                    rec.id.isNotBlank() && appliedLegacyDeltaRecordIds.add("$classId:${rec.id}")
                }
                val delta = freshRecs.sumOf { it.starCount }
                if (delta != 0) {
                    metaUpdates["totals.$sid"] = FieldValue.increment(delta.toLong())
                }
            }
        }

        if (metaUpdates.isNotEmpty()) {
            metaUpdates["updatedAt"] = System.currentTimeMillis()
            try {
                metaDocRef.update(metaUpdates).await()
            } catch (_: Exception) {
                // Eski sürüm sınıfında meta/stars_summary henüz yoksa sessizce yoksayılır.
            }
        }
    }

    private fun getFirestore(context: Context): FirebaseFirestore? {
        return try {
            com.example.util.FirestoreProvider.get(context)
        } catch (_: Exception) {
            null
        }
    }

    fun loadStarRecords(context: Context, classId: String): List<StarRewardRecord> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonStr = prefs.getString("$KEY_RECORDS_PREFIX$classId", null) ?: return emptyList()

        return try {
            val jsonArray = JSONArray(jsonStr)
            val list = mutableListOf<StarRewardRecord>()
            var hadCorrupt = false
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val id = obj.optString("id", "").trim()
                val studentId = obj.optString("studentId", "").trim()
                val catId = obj.optString("categoryId", "")
                val starCount = obj.optInt("starCount", 1)
                if (id.isBlank() || studentId.isBlank() || !com.example.data.model.GiftEventEngine.isValidStarDelta(id, catId, starCount)) {
                    hadCorrupt = true
                    continue
                }
                list.add(
                    StarRewardRecord(
                        id = id,
                        classId = obj.optString("classId", classId),
                        studentId = studentId,
                        studentName = obj.optString("studentName", ""),
                        studentNumber = obj.optString("studentNumber", ""),
                        categoryId = catId,
                        categoryName = obj.optString("categoryName", ""),
                        starCount = starCount,
                        note = obj.optString("note", ""),
                        isLuckyBonus = obj.optBoolean("isLuckyBonus", false),
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
            val cleaned = list.distinctBy { it.id }.sortedByDescending { it.timestamp }
            if (hadCorrupt || cleaned.size != list.size) {
                saveStarRecords(context, classId, cleaned)
            }
            cleaned
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun hasSyncedStarCache(context: Context, classId: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.contains("$KEY_RECORDS_PREFIX$classId")
    }

    fun saveStarRecords(context: Context, classId: String, records: List<StarRewardRecord>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonArray = JSONArray()
        records.forEach { record ->
            val obj = JSONObject().apply {
                put("id", record.id)
                put("classId", record.classId)
                put("studentId", record.studentId)
                put("studentName", record.studentName)
                put("studentNumber", record.studentNumber)
                put("categoryId", record.categoryId)
                put("categoryName", record.categoryName)
                put("starCount", record.starCount)
                put("note", record.note)
                put("isLuckyBonus", record.isLuckyBonus)
                put("timestamp", record.timestamp)
            }
            jsonArray.put(obj)
        }
        prefs.edit().putString("$KEY_RECORDS_PREFIX$classId", jsonArray.toString()).apply()
        try {
            com.example.util.SmartBoardHelper.notifyDataChanged(context, classId)
        } catch (_: Exception) {}
    }

    private fun serializeStarRecord(record: StarRewardRecord): JSONObject {
        return JSONObject().apply {
            put("id", record.id)
            put("classId", record.classId)
            put("studentId", record.studentId)
            put("studentName", record.studentName)
            put("studentNumber", record.studentNumber)
            put("categoryId", record.categoryId)
            put("categoryName", record.categoryName)
            put("starCount", record.starCount)
            put("note", record.note)
            put("isLuckyBonus", record.isLuckyBonus)
            put("timestamp", record.timestamp)
        }
    }

    private fun deserializeStarRecord(obj: JSONObject, fallbackClassId: String): StarRewardRecord? {
        val id = obj.optString("id", "").trim()
        val sId = obj.optString("studentId", "").trim()
        val catId = obj.optString("categoryId", "")
        val count = obj.optInt("starCount", 0)
        if (id.isBlank() || sId.isBlank() || !com.example.data.model.GiftEventEngine.isValidStarDelta(id, catId, count)) return null
        return StarRewardRecord(
            id = id,
            classId = obj.optString("classId", fallbackClassId).ifBlank { fallbackClassId },
            studentId = sId,
            studentName = obj.optString("studentName", ""),
            studentNumber = obj.optString("studentNumber", ""),
            categoryId = catId,
            categoryName = obj.optString("categoryName", ""),
            starCount = count,
            note = obj.optString("note", ""),
            isLuckyBonus = obj.optBoolean("isLuckyBonus", false),
            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
        )
    }

    fun loadPendingOutbox(context: Context, classId: String): List<StarRewardRecord> {
        if (classId.isBlank() || classId == "default") return emptyList()
        return synchronized(outboxLock) {
            try {
                val appCtx = context.applicationContext ?: context
                val raw = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString("$KEY_PENDING_SYNC_PREFIX$classId", null)
                    ?: return@synchronized emptyList()
                val arr = JSONArray(raw)
                val out = mutableListOf<StarRewardRecord>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    deserializeStarRecord(obj, classId)?.let { out.add(it) }
                }
                out.distinctBy { it.id }.sortedByDescending { it.timestamp }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    private fun savePendingOutbox(context: Context, classId: String, records: List<StarRewardRecord>) {
        if (classId.isBlank() || classId == "default") return
        synchronized(outboxLock) {
            try {
                val appCtx = context.applicationContext ?: context
                val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val cleaned = records.distinctBy { it.id }.sortedByDescending { it.timestamp }
                if (cleaned.isEmpty()) {
                    prefs.edit().remove("$KEY_PENDING_SYNC_PREFIX$classId").apply()
                } else {
                    val arr = JSONArray()
                    cleaned.forEach { arr.put(serializeStarRecord(it)) }
                    prefs.edit().putString("$KEY_PENDING_SYNC_PREFIX$classId", arr.toString()).apply()
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun enqueuePendingOutbox(context: Context, classId: String, records: List<StarRewardRecord>) {
        if (classId.isBlank() || classId == "default" || records.isEmpty()) return
        synchronized(outboxLock) {
            val current = loadPendingOutbox(context, classId).toMutableList()
            val newIds = records.map { it.id }.toSet()
            current.removeAll { it.id in newIds }
            current.addAll(0, records)
            savePendingOutbox(context, classId, current)
        }
    }

    private fun removePendingOutboxIds(context: Context, classId: String, ids: Set<String>) {
        if (classId.isBlank() || classId == "default" || ids.isEmpty()) return
        synchronized(outboxLock) {
            val current = loadPendingOutbox(context, classId)
            if (current.isEmpty()) return
            val remaining = current.filterNot { it.id in ids }
            if (remaining.size != current.size) {
                savePendingOutbox(context, classId, remaining)
            }
        }
    }

    fun getPendingOutboxCount(context: Context, classId: String): Int {
        return loadPendingOutbox(context, classId).size
    }

    /**
     * Sunucudan gelen yıldız listesini yerel bekleyen çıkış kuyruğu (outbox) ile güvenli biçimde birleştirir.
     * - Çevrimdışı/kota anında boş önbellek gelirse yerel kayıtları ve bekleyen yıldızları korur.
     * - Sunucu onaylı (isFromCache == false) anlık görüntüde görünmüş outbox kayıtlarını "onaylandı" olarak döner.
     * - Sunucuda henüz görünmeyen bekleyen yıldızları eski snapshot'ların ezmesini engeller.
     */
    fun mergeCloudStarsWithOutbox(
        localRecords: List<StarRewardRecord>,
        outboxRecords: List<StarRewardRecord>,
        cloudRecords: List<StarRewardRecord>,
        isFromCache: Boolean,
        scopedStudentIds: Set<String>? = null
    ): Pair<List<StarRewardRecord>, Set<String>> {
        val scopedOutbox = if (scopedStudentIds.isNullOrEmpty()) {
            outboxRecords
        } else {
            outboxRecords.filter { it.studentId in scopedStudentIds }
        }
        val scopedLocal = if (scopedStudentIds.isNullOrEmpty()) {
            localRecords
        } else {
            localRecords.filter { it.studentId in scopedStudentIds }
        }

        if (isFromCache && cloudRecords.isEmpty()) {
            val preserved = (scopedOutbox + scopedLocal)
                .distinctBy { it.id }
                .sortedByDescending { it.timestamp }
            return preserved to emptySet()
        }

        val cloudIds = cloudRecords.map { it.id }.toSet()
        val confirmedOutboxIds = if (!isFromCache) {
            scopedOutbox.filter { it.id in cloudIds }.map { it.id }.toSet()
        } else {
            emptySet()
        }
        val unconfirmedOutbox = scopedOutbox.filterNot { it.id in cloudIds }
        val merged = (unconfirmedOutbox + cloudRecords)
            .distinctBy { it.id }
            .sortedByDescending { it.timestamp }
        return merged to confirmedOutboxIds
    }

    fun addStarRecord(context: Context, classId: String, record: StarRewardRecord): List<StarRewardRecord> {
        val current = loadStarRecords(context, classId).toMutableList()
        current.removeAll { it.id == record.id }
        current.add(0, record)
        current.sortByDescending { it.timestamp }
        saveStarRecords(context, classId, current)
        enqueuePendingOutbox(context, classId, listOf(record))

        // Asynchronously persist to Firebase Firestore
        syncScope.launch {
            uploadRecordToFirestore(context, classId, record)
        }
        val hasAuthoritativeFullStars = hasAuthoritativeFullStarCacheForClass(context, classId)
        if (!hasAuthoritativeFullStars) {
            applyAtomicStarSummaryDeltaIfExists(context, classId, listOf(record))
        } else {
            val changed = setOf(record.studentId.trim()).filter { it.isNotBlank() }.toSet()
            scheduleClassStarsSummarySync(context, classId, current, changedStudentIds = changed)
            scheduleStudentStarSummariesSync(context, classId, current, changed)
        }
        if (classId.isNotBlank() && classId != "default" && record.starCount > 0 && record.studentId.isNotBlank()) {
            com.example.util.CloudflarePushRelayHelper.notifyPush(
                classId = classId,
                targetRole = "parent",
                targetStudentIds = listOf(record.studentId),
                title = "Yeni Yıldız Kazandı! ⭐",
                body = "${record.studentName} (${record.categoryName}): +${record.starCount} yıldız${if (record.note.isNotBlank()) " — ${record.note.take(80)}" else ""}",
                type = com.example.data.model.NotificationType.STAR_REWARD,
                notifId = "star_${record.id}",
                targetSubPage = "STARS",
                targetId = record.studentId
            )
        }
        return current
    }

    fun addStarRecords(context: Context, classId: String, newRecords: List<StarRewardRecord>): List<StarRewardRecord> {
        if (newRecords.isEmpty()) return loadStarRecords(context, classId)
        val current = loadStarRecords(context, classId).toMutableList()
        val newIds = newRecords.map { it.id }.toSet()
        current.removeAll { newIds.contains(it.id) }
        current.addAll(0, newRecords)
        current.sortByDescending { it.timestamp }
        saveStarRecords(context, classId, current)
        enqueuePendingOutbox(context, classId, newRecords)

        // Asynchronously persist batch to Firebase Firestore
        syncScope.launch {
            uploadRecordsBatchToFirestore(context, classId, newRecords)
        }
        val affectedStudentIds = newRecords.map { it.studentId.trim() }.filter { it.isNotBlank() }.toSet()
        val hasAuthoritativeFullStars = hasAuthoritativeFullStarCacheForClass(context, classId)
        if (!hasAuthoritativeFullStars) {
            applyAtomicStarSummaryDeltaIfExists(context, classId, newRecords)
        } else {
            scheduleClassStarsSummarySync(context, classId, current, changedStudentIds = affectedStudentIds)
            scheduleStudentStarSummariesSync(context, classId, current, affectedStudentIds)
        }
        return current
    }

    /**
     * Atomik bir Firestore transaction içinde `stars` koleksiyonuna zaten yazılmış olan kayıtları
     * yerel önbelleğe ekler, outbox'tan temizler ve öğrenci/sınıf yıldız özetlerini günceller.
     */
    fun recordUploadedStarRecordsLocallyAndSyncSummaries(
        context: Context,
        classId: String,
        uploadedRecords: List<StarRewardRecord>,
        alreadySyncedStudentSummaries: Map<String, StudentStarSummary> = emptyMap()
    ): List<StarRewardRecord> {
        if (uploadedRecords.isEmpty() && alreadySyncedStudentSummaries.isEmpty()) return loadStarRecords(context, classId)
        val appCtx = context.applicationContext ?: context
        val current = loadStarRecords(appCtx, classId).toMutableList()
        val newIds = uploadedRecords.map { it.id }.toSet()
        current.removeAll { it.id in newIds }
        current.addAll(0, uploadedRecords)
        current.sortByDescending { it.timestamp }
        saveStarRecords(appCtx, classId, current)
        removePendingOutboxIds(appCtx, classId, newIds)
        if (classId.isNotBlank() && classId != "default") {
            com.example.util.ClassActivityPulseHelper.markActivity(
                appCtx,
                classId,
                com.example.util.ActivityPulseDomain.STARS
            )
        }
        val affectedStudentIds = uploadedRecords.map { it.studentId.trim() }.filter { it.isNotBlank() }.toSet()
        val hasAuthoritativeFullStars = hasAuthoritativeFullStarCacheForClass(appCtx, classId)
        if (!hasAuthoritativeFullStars) {
            applyAtomicStarSummaryDeltaIfExists(appCtx, classId, uploadedRecords, alreadySyncedStudentSummaries)
        } else {
            scheduleClassStarsSummarySync(appCtx, classId, current, changedStudentIds = affectedStudentIds)
            val remainingSummaryTargets = affectedStudentIds - alreadySyncedStudentSummaries.keys
            if (remainingSummaryTargets.isNotEmpty()) {
                scheduleStudentStarSummariesSync(appCtx, classId, current, remainingSummaryTargets)
            }
        }
        return current
    }

    /**
     * `recordUploadedStarRecordsLocallyAndSyncSummaries` işleminin özet güncellemesini `NonCancellable`
     * bağlamda bekleterek (velinin ekranı hemen kapatması halinde dahi) bulut özetlerinin güncellenmesini garanti eder.
     */
    suspend fun recordUploadedStarRecordsLocallyAndSyncSummariesAwait(
        context: Context,
        classId: String,
        uploadedRecords: List<StarRewardRecord>,
        alreadySyncedStudentSummaries: Map<String, StudentStarSummary> = emptyMap(),
        skipActivityPulse: Boolean = false
    ): List<StarRewardRecord> {
        if (uploadedRecords.isEmpty() && alreadySyncedStudentSummaries.isEmpty()) return loadStarRecords(context, classId)
        val appCtx = context.applicationContext ?: context
        val current = loadStarRecords(appCtx, classId).toMutableList()
        val newIds = uploadedRecords.map { it.id }.toSet()
        current.removeAll { it.id in newIds }
        current.addAll(0, uploadedRecords)
        current.sortByDescending { it.timestamp }
        saveStarRecords(appCtx, classId, current)
        removePendingOutboxIds(appCtx, classId, newIds)
        if (!skipActivityPulse && classId.isNotBlank() && classId != "default") {
            com.example.util.ClassActivityPulseHelper.markActivity(
                appCtx,
                classId,
                com.example.util.ActivityPulseDomain.STARS
            )
        }
        val affectedStudentIds = uploadedRecords.map { it.studentId.trim() }.filter { it.isNotBlank() }.toSet()
        val hasAuthoritativeFullStars = hasAuthoritativeFullStarCacheForClass(appCtx, classId)
        if (!hasAuthoritativeFullStars) {
            withContext(NonCancellable) {
                applyAtomicStarSummaryDeltaSuspend(
                    context = appCtx,
                    classId = classId,
                    newRecords = uploadedRecords,
                    alreadySyncedStudentSummaries = alreadySyncedStudentSummaries
                )
            }
        } else {
            scheduleClassStarsSummarySync(appCtx, classId, current, changedStudentIds = affectedStudentIds)
            val remainingSummaryTargets = affectedStudentIds - alreadySyncedStudentSummaries.keys
            if (remainingSummaryTargets.isNotEmpty()) {
                scheduleStudentStarSummariesSync(appCtx, classId, current, remainingSummaryTargets)
            }
        }
        return current
    }

    data class StarBatchUploadResult(
        val success: Boolean,
        val uploadedCount: Int = 0,
        val errorMessage: String? = null
    )

    /**
     * Bulutta zaten mevcut olduğu doğrulanan yıldız kayıtlarını outbox'a eklemeden
     * yerel önbelleğe birleştirir ve yalnızca aktif öğretmen dinleyicisi varsa ilgili özetleri güncel tutar.
     */
    fun mergeExistingCloudStarRecordsLocally(
        context: Context,
        classId: String,
        cloudRecords: List<StarRewardRecord>,
        triggerSummarySync: Boolean = true
    ): List<StarRewardRecord> {
        if (cloudRecords.isEmpty()) return loadStarRecords(context, classId)
        val appCtx = context.applicationContext ?: context
        val current = loadStarRecords(appCtx, classId).toMutableList()
        val newIds = cloudRecords.map { it.id }.toSet()
        current.removeAll { it.id in newIds }
        current.addAll(0, cloudRecords)
        current.sortByDescending { it.timestamp }
        saveStarRecords(appCtx, classId, current)
        removePendingOutboxIds(appCtx, classId, newIds)
        if (triggerSummarySync && hasAuthoritativeFullStarCacheForClass(appCtx, classId)) {
            val affectedIds = cloudRecords.map { it.studentId.trim() }.filter { it.isNotBlank() }.toSet()
            scheduleClassStarsSummarySync(appCtx, classId, current, changedStudentIds = affectedIds)
            scheduleStudentStarSummariesSync(appCtx, classId, current, affectedIds)
        }
        return current
    }

    /**
     * Bulut onayı (ör. Günün Soruları tek-öğrenci create-only yazımı) beklenirken yıldızları
     * yalnızca yerel listede gösterir; henüz buluta veya özet belgesine yazmaz.
     */
    fun addStarRecordsLocalOnly(
        context: Context,
        classId: String,
        newRecords: List<StarRewardRecord>
    ): List<StarRewardRecord> {
        if (newRecords.isEmpty()) return loadStarRecords(context, classId)
        val appCtx = context.applicationContext ?: context
        val current = loadStarRecords(appCtx, classId).toMutableList()
        val newIds = newRecords.map { it.id }.toSet()
        current.removeAll { it.id in newIds }
        current.addAll(0, newRecords)
        current.sortByDescending { it.timestamp }
        saveStarRecords(appCtx, classId, current)
        return current
    }

    /**
     * Başka bir cihazın zaten tamamladığı görevde çevrimdışı geçici oluşturulan yerel yıldızları temizler.
     */
    fun purgeLocalStarRecordsByIds(
        context: Context,
        classId: String,
        recordIds: Set<String>
    ): List<StarRewardRecord> {
        if (recordIds.isEmpty()) return loadStarRecords(context, classId)
        val appCtx = context.applicationContext ?: context
        val current = loadStarRecords(appCtx, classId).filterNot { it.id in recordIds }
        saveStarRecords(appCtx, classId, current)
        removePendingOutboxIds(appCtx, classId, recordIds)
        return current
    }

    /**
     * Yıldız kayıtlarını yerelde güvenle saklar ve Firestore batch yazımının gerçekten tamamlanmasını
     * `await()` ile bekler. Çevrimdışı veya geçici hata durumunda kayıtlar outbox'ta korunur.
     */
    suspend fun addStarRecordsAndAwait(
        context: Context,
        classId: String,
        newRecords: List<StarRewardRecord>,
        useBatchIncrementForBulk: Boolean = false,
        skipActivityPulse: Boolean = false
    ): Boolean {
        return addStarRecordsAndAwaitResult(
            context = context,
            classId = classId,
            newRecords = newRecords,
            useBatchIncrementForBulk = useBatchIncrementForBulk,
            skipActivityPulse = skipActivityPulse
        ).success
    }

    suspend fun addStarRecordsAndAwaitResult(
        context: Context,
        classId: String,
        newRecords: List<StarRewardRecord>,
        useBatchIncrementForBulk: Boolean = false,
        skipActivityPulse: Boolean = false
    ): StarBatchUploadResult {
        if (newRecords.isEmpty()) return StarBatchUploadResult(success = true, uploadedCount = 0)
        val appCtx = context.applicationContext ?: context
        val current = loadStarRecords(appCtx, classId).toMutableList()
        val newIds = newRecords.map { it.id }.toSet()
        current.removeAll { it.id in newIds }
        current.addAll(0, newRecords)
        current.sortByDescending { it.timestamp }
        saveStarRecords(appCtx, classId, current)
        enqueuePendingOutbox(appCtx, classId, newRecords)

        if (classId.isBlank() || classId == "default") {
            return StarBatchUploadResult(success = true, uploadedCount = newRecords.size)
        }
        val db = getFirestore(appCtx)
            ?: return StarBatchUploadResult(
                success = false,
                uploadedCount = 0,
                errorMessage = "Bulut veritabanı bağlantısı başlatılamadı."
            )

        return withContext(NonCancellable) {
            var allSucceeded = true
            var errorMessage: String? = null
            val uploadedSuccessfully = mutableListOf<StarRewardRecord>()
            for (chunk in newRecords.chunked(400)) {
                val chunkIds = chunk.map { it.id }.toSet()
                try {
                    val batch = db.batch()
                    chunk.forEach { record ->
                        val docRef = db.collection("classrooms").document(classId)
                            .collection("stars").document(record.id)
                        batch.set(docRef, buildStarRecordFirestoreMap(classId, record))
                    }
                    batch.commit().await()
                    removePendingOutboxIds(appCtx, classId, chunkIds)
                    uploadedSuccessfully.addAll(chunk)
                } catch (e: Exception) {
                    allSucceeded = false
                    if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                        com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(
                            appCtx,
                            "Stars.uploadBatchAwait",
                            classId,
                            DOMAIN_STARS
                        )
                        errorMessage = com.example.util.FirestoreQuotaGuard.QUOTA_USER_MESSAGE
                    } else {
                        errorMessage = e.localizedMessage?.take(120) ?: "Buluta yazma hatası oluştu."
                    }
                    handleFirestoreError(e, OperationType.WRITE, "classrooms/$classId/stars/batch")
                    break
                }
            }

            if (uploadedSuccessfully.isNotEmpty()) {
                if (!skipActivityPulse) {
                    com.example.util.ClassActivityPulseHelper.markActivity(
                        appCtx,
                        classId,
                        com.example.util.ActivityPulseDomain.STARS
                    )
                }
                val affectedIds = uploadedSuccessfully.map { it.studentId.trim() }.filter { it.isNotBlank() }.toSet()
                val hasAuthoritativeFullStars = hasAuthoritativeFullStarCacheForClass(appCtx, classId)
                if (!hasAuthoritativeFullStars) {
                    applyAtomicStarSummaryDeltaSuspend(
                        context = appCtx,
                        classId = classId,
                        newRecords = uploadedSuccessfully,
                        useBatchIncrementForBulk = useBatchIncrementForBulk
                    )
                } else {
                    scheduleClassStarsSummarySync(appCtx, classId, current, changedStudentIds = affectedIds)
                    scheduleStudentStarSummariesSync(appCtx, classId, current, affectedIds)
                }
            }
            StarBatchUploadResult(
                success = allSucceeded,
                uploadedCount = uploadedSuccessfully.size,
                errorMessage = errorMessage
            )
        }
    }

    fun deleteStarRecord(context: Context, classId: String, recordId: String): List<StarRewardRecord> {
        val appCtx = context.applicationContext ?: context
        val previous = loadStarRecords(appCtx, classId)
        val affectedStudentIds = previous.filter { it.id == recordId }.map { it.studentId.trim() }.filter { it.isNotBlank() }.toSet()
        val current = previous.filter { it.id != recordId }
        saveStarRecords(appCtx, classId, current)
        removePendingOutboxIds(appCtx, classId, setOf(recordId))
        recordManuallyDeletedStarIds(appCtx, classId, listOf(recordId))

        val isParentRole = isLocalParentRole(appCtx)
        val hasFullAuthoritative = hasAuthoritativeFullStarCache(
            isParentRole = isParentRole,
            isLiveCloudSynced = isLiveCloudStarsSynced(classId)
        )
        if (hasFullAuthoritative) {
            syncScope.launch {
                deleteRecordFromFirestoreSuspend(appCtx, classId, recordId)
            }
            scheduleClassStarsSummarySync(appCtx, classId, current, changedStudentIds = affectedStudentIds)
            if (affectedStudentIds.isNotEmpty()) {
                scheduleStudentStarSummariesSync(appCtx, classId, current, affectedStudentIds)
            }
        } else {
            syncScope.launch {
                val deleted = deleteRecordFromFirestoreSuspend(appCtx, classId, recordId)
                if (deleted && !isParentRole && affectedStudentIds.isNotEmpty()) {
                    reconcileDeletedStarSummariesFromServer(appCtx, classId, affectedStudentIds)
                }
            }
        }
        return current
    }

    fun deleteRecordsByIds(
        context: Context,
        classId: String,
        recordIds: Set<String>,
        trackManualDeletion: Boolean = true
    ): List<StarRewardRecord> {
        if (recordIds.isEmpty()) return loadStarRecords(context, classId)
        val appCtx = context.applicationContext ?: context
        val previous = loadStarRecords(appCtx, classId)
        val affectedStudentIds = previous.filter { recordIds.contains(it.id) }.map { it.studentId.trim() }.filter { it.isNotBlank() }.toSet()
        val current = previous.filter { !recordIds.contains(it.id) }
        saveStarRecords(appCtx, classId, current)
        removePendingOutboxIds(appCtx, classId, recordIds)
        if (trackManualDeletion) {
            recordManuallyDeletedStarIds(appCtx, classId, recordIds)
        }

        val isParentRole = isLocalParentRole(appCtx)
        val hasFullAuthoritative = hasAuthoritativeFullStarCache(
            isParentRole = isParentRole,
            isLiveCloudSynced = isLiveCloudStarsSynced(classId)
        )
        if (hasFullAuthoritative) {
            syncScope.launch {
                deleteRecordIdsBatchFromFirestoreSuspend(appCtx, classId, recordIds)
            }
            scheduleClassStarsSummarySync(appCtx, classId, current, changedStudentIds = affectedStudentIds)
            if (affectedStudentIds.isNotEmpty()) {
                scheduleStudentStarSummariesSync(appCtx, classId, current, affectedStudentIds)
            }
        } else {
            syncScope.launch {
                val deleted = deleteRecordIdsBatchFromFirestoreSuspend(appCtx, classId, recordIds)
                if (deleted && !isParentRole && affectedStudentIds.isNotEmpty()) {
                    reconcileDeletedStarSummariesFromServer(appCtx, classId, affectedStudentIds)
                }
            }
        }
        return current
    }

    /**
     * Belirli bir kategoriye (örn. "cat_kitap_kurdu") ait tüm yıldız kayıtlarını hem yerelden hem Firestore'dan siler.
     */
    fun deleteRecordsByCategory(context: Context, classId: String, categoryId: String): Int {
        val appCtx = context.applicationContext ?: context
        val current = loadStarRecords(appCtx, classId)
        val toRemove = current.filter { it.categoryId == categoryId }
        val removedStars = toRemove.sumOf { it.starCount }
        val affectedStudentIds = toRemove.map { it.studentId.trim() }.filter { it.isNotBlank() }.toSet()
        val remaining = current.filter { it.categoryId != categoryId }
        val isParentRole = isLocalParentRole(appCtx)
        val hasFullAuthoritative = hasAuthoritativeFullStarCache(
            isParentRole = isParentRole,
            isLiveCloudSynced = isLiveCloudStarsSynced(classId)
        )
        if (remaining.size != current.size) {
            saveStarRecords(appCtx, classId, remaining)
            if (hasFullAuthoritative) {
                scheduleClassStarsSummarySync(appCtx, classId, remaining, changedStudentIds = affectedStudentIds)
                if (affectedStudentIds.isNotEmpty()) {
                    scheduleStudentStarSummariesSync(appCtx, classId, remaining, affectedStudentIds)
                }
            }
        }

        syncScope.launch {
            if (classId.isBlank() || classId == "default") return@launch
            val db = getFirestore(appCtx) ?: return@launch
            val collRef = db.collection("classrooms").document(classId).collection("stars")
            try {
                val snapshot = collRef.whereEqualTo("categoryId", categoryId).get().await()
                val serverAffectedStudents = LinkedHashSet<String>(affectedStudentIds)
                if (snapshot != null && !snapshot.isEmpty) {
                    snapshot.documents.forEach { doc ->
                        doc.getString("studentId")?.trim()?.takeIf { it.isNotBlank() }?.let {
                            serverAffectedStudents.add(it)
                        }
                    }
                    for (chunk in snapshot.documents.chunked(400)) {
                        val batch = db.batch()
                        chunk.forEach { doc -> batch.delete(doc.reference) }
                        batch.commit().await()
                    }
                }
                if (!hasFullAuthoritative && !isParentRole && serverAffectedStudents.isNotEmpty()) {
                    reconcileDeletedStarSummariesFromServer(appCtx, classId, serverAffectedStudents)
                }
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, collRef.path)
            }
        }
        return removedStars
    }

    fun clearAllRecords(context: Context, classId: String): List<StarRewardRecord> {
        com.example.util.WebDataMigrationHelper.onExplicitStarsClear(context, classId)
        val previousStudentIds = buildSet {
            loadStarRecords(context, classId).forEach { if (it.studentId.isNotBlank()) add(it.studentId.trim()) }
            loadClassStarTotalsSummary(context, classId).keys.forEach { if (it.isNotBlank()) add(it.trim()) }
        }
        saveStarRecords(context, classId, emptyList())
        savePendingOutbox(context, classId, emptyList())
        scheduleClassStarsSummarySync(context, classId, emptyList())
        if (previousStudentIds.isNotEmpty()) {
            scheduleStudentStarSummariesSync(
                context = context,
                classId = classId,
                allRecords = emptyList(),
                targetStudentIds = previousStudentIds,
                allowForceOverwrite = true
            )
        }

        syncScope.launch {
            if (classId.isBlank() || classId == "default") return@launch
            val db = getFirestore(context) ?: return@launch
            val collRef = db.collection("classrooms").document(classId).collection("stars")
            collRef.get()
                .addOnSuccessListener { snapshot ->
                    if (snapshot != null && !snapshot.isEmpty) {
                        snapshot.documents.chunked(400).forEach { chunk ->
                            val batch = db.batch()
                            chunk.forEach { doc ->
                                batch.delete(doc.reference)
                            }
                            batch.commit().addOnFailureListener { e ->
                                handleFirestoreError(e, OperationType.DELETE, collRef.path)
                            }
                        }
                    }
                }
                .addOnFailureListener { e ->
                    handleFirestoreError(e, OperationType.LIST, collRef.path)
                }
        }
        return emptyList()
    }

    /**
     * Sınıftan ayrılmış öğrencilere, bozuk/eksik alanlara veya artık var olmayan okuma/turnuva kayıtlarına ait
     * yetim/hatalı yıldızları yerelden ve Firestore'dan otomatik temizler.
     */
    fun cleanupStaleAndOrphanedStarRecords(
        context: Context,
        classId: String,
        validStudentIds: Set<String> = emptySet(),
        validTournamentNames: Set<String>? = null,
        readingRecordsSynced: Boolean = false,
        validReadingRecords: List<com.example.data.model.ReadingRecord> = emptyList()
    ): Int {
        if (classId.isBlank() || classId == "default") return 0
        val current = loadStarRecords(context, classId)
        if (current.isEmpty()) return 0

        val idsToRemove = mutableSetOf<String>()
        current.forEach { sr ->
            val isCorrupt = sr.id.isBlank() ||
                sr.studentId.isBlank() ||
                !com.example.data.model.GiftEventEngine.isValidStarDelta(sr.id, sr.categoryId, sr.starCount)
            val isInvalidStudent = validStudentIds.isNotEmpty() && sr.studentId !in validStudentIds

            val isOrphanTournamentStar = if (validTournamentNames != null &&
                (sr.note.startsWith("Turnuva Ödülü: [") || sr.note.startsWith("Turnuva Katılım Ödülü: ["))
            ) {
                val startIdx = sr.note.indexOf('[')
                val endIdx = sr.note.indexOf(']', startIdx + 1)
                if (startIdx != -1 && endIdx > startIdx) {
                    val tName = sr.note.substring(startIdx + 1, endIdx)
                    tName !in validTournamentNames
                } else {
                    validTournamentNames.isEmpty()
                }
            } else false

            val isOrphanReadingStar = if (readingRecordsSynced && sr.categoryId == "cat_kitap_kurdu") {
                validReadingRecords.none { rec ->
                    rec.studentId == sr.studentId &&
                        (sr.note.contains(rec.bookName, ignoreCase = true) || kotlin.math.abs(sr.timestamp - rec.endDate) < 60000L)
                }
            } else false

            if (isCorrupt || isInvalidStudent || isOrphanTournamentStar || isOrphanReadingStar) {
                idsToRemove.add(sr.id)
            }
        }

        if (idsToRemove.isNotEmpty()) {
            deleteRecordsByIds(context, classId, idsToRemove, trackManualDeletion = false)
        }
        return idsToRemove.size
    }

    fun getStudentTotalStars(records: List<StarRewardRecord>, studentId: String): Int {
        return records.filter { it.studentId == studentId }.sumOf { it.starCount }
    }

    /**
     * Firebase Firestore gerçek zamanlı senkronizasyon dinleyicisi (Delta Watermark + Firestore SSOT)
     * - İlk tam senkronizasyondan sonra 7 gün boyunca tüm koleksiyonu (binlerce belge) tekrar okumak
     *   yerine yalnızca son 24 saatlik delta penceresini (`whereGreaterThan("timestamp", deltaSinceMs)`)
     *   dinleyerek kota tüketimini %98+ azaltır.
     */
    fun observeFirestoreStars(
        context: Context,
        classId: String,
        onUpdate: (List<StarRewardRecord>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        val path = "classrooms/$classId/stars"
        return com.example.util.FirestoreListenerHub.subscribe(
            key = "stars:$classId",
            keepAliveMs = com.example.util.FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                try {
                    val initialLocal = loadStarRecords(appCtx, classId)
                    val isParentRoleAtStart = isLocalParentRole(appCtx)
                    val deltaSinceMs = if (!isParentRoleAtStart) {
                        computeDeltaStarsSinceMs(
                            hasLocalCache = initialLocal.isNotEmpty(),
                            lastFullSyncAtMs = loadStarsFullSyncAtMs(appCtx, classId),
                            watermarkMs = loadStarsDeltaWatermarkMs(appCtx, classId),
                            nowMs = System.currentTimeMillis()
                        )
                    } else {
                        null
                    }
                    val baseColl = db.collection("classrooms").document(classId).collection("stars")
                    val query = if (deltaSinceMs != null) {
                        baseColl.whereGreaterThan("timestamp", deltaSinceMs)
                    } else {
                        baseColl
                    }
                    if (!isParentRoleAtStart) {
                        activeTeacherStarsListenerClasses[classId] = true
                    }
                    val upstreamReg = query.addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(
                                        appCtx,
                                        "Stars.observe",
                                        classId,
                                        DOMAIN_STARS
                                    )
                                }
                                com.example.util.FirestoreListenerHub.reportUpstreamError("stars:$classId", error)
                                handleFirestoreError(error, OperationType.LIST, path)
                                return@addSnapshotListener
                            }
                            if (snapshot != null) {
                                val invalidDocIds = mutableSetOf<String>()
                                val cloudRecords = snapshot.documents.mapNotNull { doc ->
                                    val sId = doc.getString("studentId")?.trim()
                                    val sName = doc.getString("studentName") ?: ""
                                    val sNum = doc.getString("studentNumber") ?: ""
                                    val catId = doc.getString("categoryId") ?: ""
                                    val catName = doc.getString("categoryName") ?: ""
                                    val count = (doc.getLong("starCount") ?: 0L).toInt()
                                    val note = doc.getString("note") ?: ""
                                    val isLucky = doc.getBoolean("isLuckyBonus") ?: false
                                    val ts = doc.getLong("timestamp") ?: System.currentTimeMillis()

                                    if (sId.isNullOrBlank() || !com.example.data.model.GiftEventEngine.isValidStarDelta(doc.id, catId, count)) {
                                        invalidDocIds.add(doc.id)
                                        return@mapNotNull null
                                    }

                                    StarRewardRecord(
                                        id = doc.id,
                                        classId = classId,
                                        studentId = sId,
                                        studentName = sName,
                                        studentNumber = sNum,
                                        categoryId = catId,
                                        categoryName = catName,
                                        starCount = count,
                                        note = note,
                                        isLuckyBonus = isLucky,
                                        timestamp = ts
                                    )
                                }.sortedByDescending { it.timestamp }

                                val isFromCache = snapshot.metadata.isFromCache
                                val isLocalParentRole = appCtx
                                    .getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
                                    .getString("key_saved_role", "")
                                    ?.equals(com.example.data.model.UserRole.PARENT.code, ignoreCase = true) == true

                                if (invalidDocIds.isNotEmpty() && !isFromCache && !isLocalParentRole) {
                                    syncScope.launch {
                                        deleteRecordIdsBatchFromFirestore(appCtx, classId, invalidDocIds)
                                    }
                                }

                                val localRecords = loadStarRecords(appCtx, classId)
                                val outboxRecords = loadPendingOutbox(appCtx, classId)

                                if (deltaSinceMs == null && cloudRecords.isEmpty()) {
                                    val preserveMigrated = com.example.util.WebDataMigrationHelper.shouldPreserveLocalMigratedStars(appCtx, classId)
                                    if (isFromCache || preserveMigrated) {
                                        val preserved = (outboxRecords + localRecords)
                                            .distinctBy { it.id }
                                            .sortedByDescending { it.timestamp }
                                        if (preserved.isNotEmpty()) {
                                            if (!isFromCache && !isLocalParentRole && preserveMigrated &&
                                                migratedStarReuploadAttemptedClasses.add(classId)
                                            ) {
                                                syncScope.launch {
                                                    uploadRecordsBatchToFirestore(appCtx, classId, preserved)
                                                }
                                            }
                                            dispatch(preserved)
                                            return@addSnapshotListener
                                        }
                                    }
                                }

                                val (mergedRecords, confirmedOutboxIds) = if (deltaSinceMs != null) {
                                    mergeDeltaCloudStars(
                                        localRecords = localRecords,
                                        outboxRecords = outboxRecords,
                                        deltaCloudRecords = cloudRecords,
                                        deltaSinceMs = deltaSinceMs,
                                        isFromCache = isFromCache,
                                        manuallyDeletedIds = loadManuallyDeletedStarIds(appCtx, classId)
                                    )
                                } else {
                                    mergeCloudStarsWithOutbox(
                                        localRecords = localRecords,
                                        outboxRecords = outboxRecords,
                                        cloudRecords = cloudRecords,
                                        isFromCache = isFromCache,
                                        scopedStudentIds = null
                                    )
                                }
                                if (confirmedOutboxIds.isNotEmpty()) {
                                    removePendingOutboxIds(appCtx, classId, confirmedOutboxIds)
                                }

                                // Firestore SSOT + bekleyen yerel outbox koruması
                                if (!isFromCache || mergedRecords.isNotEmpty()) {
                                    saveStarRecords(appCtx, classId, mergedRecords)
                                }
                                if (!isFromCache && !isLocalParentRole) {
                                    val nowMs = System.currentTimeMillis()
                                    val rawMaxTs = mergedRecords.maxOfOrNull { it.timestamp } ?: nowMs
                                    // İleri saatli cihazların delta eşiğini geleceğe taşımasını engelle
                                    val clampedMaxTs = minOf(rawMaxTs, nowMs)
                                    saveStarsSyncMetadata(
                                        context = appCtx,
                                        classId = classId,
                                        fullSyncAtMs = if (deltaSinceMs == null) nowMs else null,
                                        watermarkMs = clampedMaxTs
                                    )
                                    liveCloudStarsSyncedClasses[classId] = true
                                    activeTeacherStarsListenerClasses[classId] = true
                                    if (deltaSinceMs != null) {
                                        val deltaAffectedStudentIds = cloudRecords
                                            .map { it.studentId.trim() }
                                            .filter { it.isNotBlank() }
                                            .toSet()
                                        if (deltaAffectedStudentIds.isNotEmpty()) {
                                            scheduleClassStarsSummarySync(
                                                appCtx,
                                                classId,
                                                mergedRecords,
                                                changedStudentIds = deltaAffectedStudentIds
                                            )
                                            scheduleStudentStarSummariesSync(
                                                appCtx,
                                                classId,
                                                mergedRecords,
                                                targetStudentIds = deltaAffectedStudentIds
                                            )
                                        }
                                    } else {
                                        scheduleClassStarsSummarySync(appCtx, classId, mergedRecords, changedStudentIds = null)
                                        scheduleStudentStarSummariesSync(appCtx, classId, mergedRecords)
                                    }
                                    if (getPendingOutboxCount(appCtx, classId) == 0) {
                                        com.example.util.FirestoreQuotaGuard.clearDomainRecovery(appCtx, classId, DOMAIN_STARS)
                                    }
                                }
                                dispatch(mergedRecords)
                            }
                        }
                    ListenerRegistration {
                        upstreamReg.remove()
                        activeTeacherStarsListenerClasses[classId] = false
                    }
                } catch (e: Exception) {
                    activeTeacherStarsListenerClasses[classId] = false
                    handleFirestoreError(e, OperationType.LIST, path)
                    null
                }
            },
            onUpdate = onUpdate
        )
    }

    /**
     * Veli rolünün Yıldızlar (İlk 10 Sıralaması) sekmesi için TEK BELGELİK sınıf özetini dinler
     * (`classrooms/{classId}/meta/stars_summary` -> 1 Firestore okuması).
     * Öğretmen henüz yeni APK'yı açmadıysa (özet belge sunucuda yoksa) geriye dönük uyumluluk
     * için otomatik olarak tam koleksiyon dinleyicisine düşer.
     */
    fun observeFirestoreStarsSummaryForParent(
        context: Context,
        classId: String,
        onSummaryUpdate: (Map<String, Int>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        if (com.example.util.FirestoreListenerHub.hasWarmCachedValue("stars:$classId")) {
            return observeFirestoreStars(context, classId) { full ->
                onSummaryUpdate(buildStudentTotalsMap(full))
            }
        }
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        val path = "classrooms/$classId/$META_COLLECTION/$META_STARS_SUMMARY_DOC"
        return com.example.util.FirestoreListenerHub.subscribe<Map<String, Int>>(
            key = "stars_summary:$classId",
            keepAliveMs = com.example.util.FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                var fallbackReg: ListenerRegistration? = null
                val fallbackLock = Any()
                try {
                    val docReg = db.collection("classrooms").document(classId)
                        .collection(META_COLLECTION).document(META_STARS_SUMMARY_DOC)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null || snapshot == null) {
                                if (error != null) {
                                    if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                        com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(
                                            appCtx,
                                            "Stars.observeSummary",
                                            classId,
                                            DOMAIN_STARS
                                        )
                                    }
                                    com.example.util.FirestoreListenerHub.reportUpstreamError("stars_summary:$classId", error)
                                    handleFirestoreError(error, OperationType.GET, path)
                                }
                                return@addSnapshotListener
                            }
                            val isFromCache = snapshot.metadata.isFromCache
                            val initialized = snapshot.exists() && snapshot.getBoolean("initializedByTeacher") == true
                            if (initialized) {
                                synchronized(fallbackLock) {
                                    fallbackReg?.remove()
                                    fallbackReg = null
                                }
                                val totals = parseTotalsFromMap(snapshot.get("totals") as? Map<*, *>)
                                saveClassStarTotalsSummaryLocal(appCtx, classId, totals)
                                dispatch(totals)
                            } else if (!isFromCache) {
                                // Eski öğretmen sürümü henüz özet belgeyi oluşturmadıysa geriye dönük yedek kanal
                                synchronized(fallbackLock) {
                                    if (fallbackReg == null) {
                                        fallbackReg = observeFirestoreStars(appCtx, classId) { fullRecords ->
                                            val computed = buildStudentTotalsMap(fullRecords)
                                            saveClassStarTotalsSummaryLocal(appCtx, classId, computed)
                                            dispatch(computed)
                                        }
                                    }
                                }
                            }
                        }
                    ListenerRegistration {
                        docReg.remove()
                        synchronized(fallbackLock) {
                            fallbackReg?.remove()
                            fallbackReg = null
                        }
                    }
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.GET, path)
                    null
                }
            },
            onUpdate = onSummaryUpdate
        )
    }

    /**
     * Veli rolü için bağlı öğrencilerin her biri için TEK BELGELİK yıldız özetini dinler
     * (`classrooms/{classId}/student_star_summaries/{studentId}` -> çocuk başına 1 okuma).
     * - Toplam yıldız, kategori bazlı toplamlar, hafta/ay özeti ve son 5 yıldızı tek belgeden getirir.
     * - Öğretmen henüz yeni APK'yı açmadıysa (belge sunucuda yoksa) geriye dönük uyumluluk için
     *   otomatik olarak `observeFirestoreStarsForStudents` yedek kanalına düşüp aynı özeti derler.
     * - Hem `BirizViewModel` hem `ParentPortalSubScreen` aynı `FirestoreListenerHub` kanalını paylaşır.
     */
    fun observeStudentStarSummariesForParent(
        context: Context,
        classId: String,
        studentIds: Collection<String>,
        onUpdate: (Map<String, StudentStarSummary>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val cleanIds = studentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        if (cleanIds.isEmpty()) return null
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        val hubKey = "student_star_summaries:$classId:${cleanIds.joinToString(",")}"

        return com.example.util.FirestoreListenerHub.subscribe<Map<String, StudentStarSummary>>(
            key = hubKey,
            keepAliveMs = com.example.util.FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                val stateLock = Any()
                val summariesById = LinkedHashMap<String, StudentStarSummary>()
                val docRegs = mutableListOf<ListenerRegistration>()
                val fallbackRegs = mutableMapOf<String, ListenerRegistration>()

                // Başlangıçta yerel önbellekten hızlı yükle (ekran kırpışmasını önle)
                cleanIds.forEach { sid ->
                    loadStudentStarSummary(appCtx, classId, sid)?.let { cached ->
                        summariesById[sid] = cached
                    }
                }

                fun publishCurrent() {
                    val snapshotCopy = synchronized(stateLock) { LinkedHashMap(summariesById) }
                    if (snapshotCopy.isNotEmpty()) {
                        dispatch(snapshotCopy)
                    }
                }

                try {
                    cleanIds.forEach { sid ->
                        val docPath = "classrooms/$classId/$STUDENT_STAR_SUMMARIES_COLLECTION/$sid"
                        val reg = db.collection("classrooms").document(classId)
                            .collection(STUDENT_STAR_SUMMARIES_COLLECTION).document(sid)
                            .addSnapshotListener { snapshot, error ->
                                if (error != null || snapshot == null) {
                                    if (error != null) {
                                        if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                            com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(
                                                appCtx,
                                                hubKey,
                                                classId,
                                                DOMAIN_STARS
                                            )
                                        }
                                        com.example.util.FirestoreListenerHub.reportUpstreamError(hubKey, error)
                                        handleFirestoreError(error, OperationType.GET, docPath)
                                    }
                                    return@addSnapshotListener
                                }

                                val isFromCache = snapshot.metadata.isFromCache
                                val parsed = parseStudentStarSummaryFromDoc(snapshot, classId)
                                val initialized = parsed != null && parsed.initializedByTeacher

                                if (initialized && parsed != null) {
                                    synchronized(stateLock) {
                                        fallbackRegs.remove(sid)?.remove()
                                    }
                                    val outboxForStudent = loadPendingOutbox(appCtx, classId)
                                        .filter { it.studentId.trim() == sid }
                                    val serverKnownIds = buildSet {
                                        parsed.recentStars.forEach { if (it.id.isNotBlank()) add(it.id.trim()) }
                                        parsed.recentAppliedIds.forEach { if (it.isNotBlank()) add(it.trim()) }
                                    }
                                    if (!isFromCache && outboxForStudent.isNotEmpty()) {
                                        val confirmedIds = outboxForStudent
                                            .filter { it.id.trim() in serverKnownIds }
                                            .map { it.id }
                                            .toSet()
                                        if (confirmedIds.isNotEmpty()) {
                                            removePendingOutboxIds(appCtx, classId, confirmedIds)
                                        }
                                    }
                                    val unconfirmedOutbox = outboxForStudent.filterNot { it.id.trim() in serverKnownIds }
                                    val effectiveSummary = if (unconfirmedOutbox.isNotEmpty()) {
                                        applyIdempotentStarDeltaToSummary(parsed, unconfirmedOutbox)
                                    } else {
                                        parsed
                                    }
                                    saveStudentStarSummaryLocal(appCtx, classId, effectiveSummary)
                                    if (!isFromCache && getPendingOutboxCount(appCtx, classId) == 0) {
                                        com.example.util.FirestoreQuotaGuard.clearDomainRecovery(appCtx, classId, DOMAIN_STARS)
                                    }
                                    synchronized(stateLock) {
                                        summariesById[sid] = effectiveSummary
                                    }
                                    publishCurrent()
                                } else if (!isFromCache) {
                                    // Öğretmen henüz yeni APK'yı açmadıysa geriye dönük uyumlu yedek dinleyici
                                    val needFallback = synchronized(stateLock) {
                                        !fallbackRegs.containsKey(sid)
                                    }
                                    if (needFallback) {
                                        val fb = observeFirestoreStarsForStudents(appCtx, classId, listOf(sid)) { scopedRecords ->
                                            val computed = buildStudentStarSummary(
                                                classId = classId,
                                                studentId = sid,
                                                recordsForStudent = scopedRecords,
                                                initializedByTeacher = false
                                            )
                                            saveStudentStarSummaryLocal(appCtx, classId, computed)
                                            synchronized(stateLock) {
                                                summariesById[sid] = computed
                                            }
                                            publishCurrent()
                                        }
                                        if (fb != null) {
                                            synchronized(stateLock) {
                                                fallbackRegs[sid] = fb
                                            }
                                        }
                                    }
                                } else {
                                    // Çevrimdışı / boş önbellek anında yerel özeti koru
                                    val cached = loadStudentStarSummary(appCtx, classId, sid)
                                    if (cached != null) {
                                        synchronized(stateLock) {
                                            summariesById[sid] = cached
                                        }
                                        publishCurrent()
                                    }
                                }
                            }
                        docRegs.add(reg)
                    }

                    ListenerRegistration {
                        docRegs.forEach { it.remove() }
                        synchronized(stateLock) {
                            fallbackRegs.values.forEach { it.remove() }
                            fallbackRegs.clear()
                        }
                    }
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.GET, "classrooms/$classId/$STUDENT_STAR_SUMMARIES_COLLECTION")
                    null
                }
            },
            onUpdate = onUpdate
        )
    }

    /**
     * Veli rolü için yalnızca kendi bağlı öğrencilerinin yıldız kayıtlarını dinler.
     * Tek alanlı yerleşik studentId indeksiyle tüm sınıf yerine yalnızca ~10-25 belge okur.
     */
    fun observeFirestoreStarsForStudents(
        context: Context,
        classId: String,
        studentIds: Collection<String>,
        onUpdate: (List<StarRewardRecord>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val cleanIds = studentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        if (cleanIds.isEmpty() || cleanIds.size > 10) {
            return observeFirestoreStars(context, classId, onUpdate)
        }
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        val path = "classrooms/$classId/stars"
        val scopedKey = "stars_students:$classId:${cleanIds.joinToString(",")}"
        return com.example.util.FirestoreListenerHub.subscribe(
            key = scopedKey,
            keepAliveMs = com.example.util.FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                try {
                    db.collection("classrooms").document(classId).collection("stars")
                        .whereIn("studentId", cleanIds)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(
                                        appCtx,
                                        scopedKey,
                                        classId,
                                        DOMAIN_STARS
                                    )
                                }
                                com.example.util.FirestoreListenerHub.reportUpstreamError(scopedKey, error)
                                handleFirestoreError(error, OperationType.LIST, path)
                                return@addSnapshotListener
                            }
                            if (snapshot != null) {
                                val scopedRecords = snapshot.documents.mapNotNull { doc ->
                                    val sId = doc.getString("studentId")?.trim()
                                    val catId = doc.getString("categoryId") ?: ""
                                    val count = (doc.getLong("starCount") ?: 0L).toInt()
                                    if (sId.isNullOrBlank() || !com.example.data.model.GiftEventEngine.isValidStarDelta(doc.id, catId, count)) {
                                        return@mapNotNull null
                                    }
                                    StarRewardRecord(
                                        id = doc.id,
                                        classId = classId,
                                        studentId = sId,
                                        studentName = doc.getString("studentName") ?: "",
                                        studentNumber = doc.getString("studentNumber") ?: "",
                                        categoryId = catId,
                                        categoryName = doc.getString("categoryName") ?: "",
                                        starCount = count,
                                        note = doc.getString("note") ?: "",
                                        isLuckyBonus = doc.getBoolean("isLuckyBonus") ?: false,
                                        timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
                                    )
                                }.sortedByDescending { it.timestamp }

                                val isFromCache = snapshot.metadata.isFromCache
                                val scopedSet = cleanIds.toSet()
                                val allLocal = loadStarRecords(appCtx, classId)
                                val outboxRecords = loadPendingOutbox(appCtx, classId)
                                val (mergedScoped, confirmedOutboxIds) = mergeCloudStarsWithOutbox(
                                    localRecords = allLocal,
                                    outboxRecords = outboxRecords,
                                    cloudRecords = scopedRecords,
                                    isFromCache = isFromCache,
                                    scopedStudentIds = scopedSet
                                )
                                if (confirmedOutboxIds.isNotEmpty()) {
                                    removePendingOutboxIds(appCtx, classId, confirmedOutboxIds)
                                }
                                if (isFromCache && scopedRecords.isEmpty() && mergedScoped.isNotEmpty()) {
                                    dispatch(mergedScoped)
                                    return@addSnapshotListener
                                }

                                // Yerel önbellekteki diğer öğrencileri silmeden yalnızca bu öğrencilerin kayıtlarını güncelle
                                val mergedLocal = (
                                    allLocal.filterNot { it.studentId in scopedSet } + mergedScoped
                                    ).distinctBy { it.id }.sortedByDescending { it.timestamp }
                                if (!isFromCache || mergedScoped.isNotEmpty()) {
                                    invalidateTeacherFullSyncState(appCtx, classId)
                                    saveStarRecords(appCtx, classId, mergedLocal)
                                }
                                if (!isFromCache && getPendingOutboxCount(appCtx, classId) == 0) {
                                    com.example.util.FirestoreQuotaGuard.clearDomainRecovery(appCtx, classId, DOMAIN_STARS)
                                }
                                dispatch(mergedScoped)
                            }
                        }
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.LIST, path)
                    null
                }
            },
            onUpdate = onUpdate
        )
    }

    private fun uploadRecordToFirestore(context: Context, classId: String, record: StarRewardRecord) {
        if (classId.isBlank() || classId == "default") return
        val appCtx = context.applicationContext ?: context
        val db = getFirestore(appCtx) ?: return
        val docRef = db.collection("classrooms").document(classId).collection("stars").document(record.id)
        val payload = buildStarRecordFirestoreMap(classId, record)
        docRef.set(payload)
            .addOnSuccessListener {
                removePendingOutboxIds(appCtx, classId, setOf(record.id))
                com.example.util.ClassActivityPulseHelper.markActivity(
                    appCtx,
                    classId,
                    com.example.util.ActivityPulseDomain.STARS
                )
            }
            .addOnFailureListener { e ->
                if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                    com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(
                        appCtx,
                        "Stars.uploadRecord",
                        classId,
                        DOMAIN_STARS
                    )
                }
                handleFirestoreError(e, OperationType.CREATE, docRef.path)
            }
    }

    fun uploadRecordsBatchToFirestore(context: Context, classId: String, records: List<StarRewardRecord>) {
        if (classId.isBlank() || classId == "default" || records.isEmpty()) return
        val appCtx = context.applicationContext ?: context
        val db = getFirestore(appCtx) ?: return
        records.chunked(400).forEach { chunk ->
            val batch = db.batch()
            val chunkIds = chunk.map { it.id }.toSet()
            chunk.forEach { record ->
                val docRef = db.collection("classrooms").document(classId).collection("stars").document(record.id)
                batch.set(docRef, buildStarRecordFirestoreMap(classId, record))
            }
            batch.commit()
                .addOnSuccessListener {
                    removePendingOutboxIds(appCtx, classId, chunkIds)
                    com.example.util.ClassActivityPulseHelper.markActivity(
                        appCtx,
                        classId,
                        com.example.util.ActivityPulseDomain.STARS
                    )
                }
                .addOnFailureListener { e ->
                    if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                        com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(
                            appCtx,
                            "Stars.uploadBatch",
                            classId,
                            DOMAIN_STARS
                        )
                    }
                    handleFirestoreError(e, OperationType.WRITE, "classrooms/$classId/stars/batch")
                }
        }
    }

    /**
     * Kota doluluğu veya çevrimdışı kesinti nedeniyle buluta ulaşamamış yıldız ödüllerini
     * Firestore'a tekrar gönderir ve hata nedeniyle durmuş yıldız dinleyicilerini canlandırır.
     */
    suspend fun flushPendingSyncToFirestore(
        context: Context,
        classId: String,
        force: Boolean = false
    ): Int {
        if (classId.isBlank() || classId == "default") return 0
        val appCtx = context.applicationContext ?: context
        com.example.util.FirestoreQuotaGuard.hydrateFromPrefs(appCtx)
        val pending = loadPendingOutbox(appCtx, classId)
        val needsRecovery = com.example.util.FirestoreQuotaGuard.hasDomainNeedsRecovery(appCtx, classId, DOMAIN_STARS)
        if (pending.isEmpty() && !needsRecovery) return 0
        if (!com.example.util.FirestoreQuotaGuard.shouldAttemptAutoRecovery(
                context = appCtx,
                classId = classId,
                domain = DOMAIN_STARS,
                force = force
            )
        ) {
            return 0
        }
        com.example.util.FirestoreQuotaGuard.markRecoveryAttempted(appCtx, classId, DOMAIN_STARS)

        val db = getFirestore(appCtx) ?: return 0
        var flushedCount = 0
        var hitQuota = false

        if (pending.isNotEmpty()) {
            for (chunk in pending.chunked(400)) {
                try {
                    val batch = db.batch()
                    val chunkIds = chunk.map { it.id }.toSet()
                    chunk.forEach { record ->
                        val docRef = db.collection("classrooms").document(classId).collection("stars").document(record.id)
                        batch.set(docRef, buildStarRecordFirestoreMap(classId, record))
                    }
                    batch.commit().await()
                    removePendingOutboxIds(appCtx, classId, chunkIds)
                    flushedCount += chunk.size
                } catch (e: Exception) {
                    if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                        com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(
                            appCtx,
                            "Stars.flushOutbox",
                            classId,
                            DOMAIN_STARS
                        )
                        hitQuota = true
                        break
                    }
                    Log.w(TAG, "Failed flushing pending star outbox chunk", e)
                }
            }
            if (flushedCount > 0) {
                com.example.util.ClassActivityPulseHelper.markActivity(
                    appCtx,
                    classId,
                    com.example.util.ActivityPulseDomain.STARS
                )
                val latestAll = loadStarRecords(appCtx, classId)
                val flushedRecords = pending.take(flushedCount)
                val flushedStudentIds = flushedRecords.map { it.studentId.trim() }.filter { it.isNotBlank() }.toSet()
                val hasAuthoritativeFullStars = hasAuthoritativeFullStarCacheForClass(appCtx, classId)
                if (!hasAuthoritativeFullStars) {
                    applyAtomicStarSummaryDeltaSuspend(appCtx, classId, flushedRecords)
                } else {
                    scheduleClassStarsSummarySync(appCtx, classId, latestAll, changedStudentIds = flushedStudentIds)
                    scheduleStudentStarSummariesSync(appCtx, classId, latestAll, flushedStudentIds)
                }
            }
        }

        if (!hitQuota && getPendingOutboxCount(appCtx, classId) == 0) {
            com.example.util.FirestoreQuotaGuard.clearDomainRecovery(appCtx, classId, DOMAIN_STARS)
            com.example.util.FirestoreListenerHub.retryErroredChannels(force = force)
        }
        return flushedCount
    }

    private suspend fun deleteRecordFromFirestoreSuspend(
        context: Context,
        classId: String,
        recordId: String
    ): Boolean {
        if (classId.isBlank() || classId == "default" || recordId.isBlank()) return false
        val db = getFirestore(context) ?: return false
        val docRef = db.collection("classrooms").document(classId).collection("stars").document(recordId)
        return try {
            docRef.delete().await()
            true
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            false
        }
    }

    private suspend fun deleteRecordIdsBatchFromFirestoreSuspend(
        context: Context,
        classId: String,
        recordIds: Set<String>
    ): Boolean {
        if (classId.isBlank() || classId == "default" || recordIds.isEmpty()) return false
        val db = getFirestore(context) ?: return false
        val collRef = db.collection("classrooms").document(classId).collection("stars")
        return try {
            for (chunk in recordIds.filter { it.isNotBlank() }.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { id -> batch.delete(collRef.document(id)) }
                batch.commit().await()
            }
            true
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, collRef.path)
            false
        }
    }

    private fun deleteRecordIdsBatchFromFirestore(context: Context, classId: String, recordIds: Set<String>) {
        if (classId.isBlank() || classId == "default" || recordIds.isEmpty()) return
        val db = getFirestore(context) ?: return
        val collRef = db.collection("classrooms").document(classId).collection("stars")
        recordIds.filter { it.isNotBlank() }.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { id ->
                batch.delete(collRef.document(id))
            }
            batch.commit()
                .addOnFailureListener { e ->
                    handleFirestoreError(e, OperationType.DELETE, collRef.path)
                }
        }
    }

    /**
     * Tam yıldız koleksiyonu bu cihazda henüz senkronlanmamışken yapılan silme işlemlerinde
     * diğer öğrencilerin `meta/stars_summary` toplamlarını ezmeden yalnızca etkilenen öğrencilerin
     * özetlerini `Source.SERVER` üzerinden yeniden hesaplar.
     */
    private suspend fun reconcileDeletedStarSummariesFromServer(
        context: Context,
        classId: String,
        affectedStudentIds: Set<String>
    ) {
        if (classId.isBlank() || classId == "default" || affectedStudentIds.isEmpty()) return
        val appCtx = context.applicationContext ?: context
        if (isLocalParentRole(appCtx)) return
        if (com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) return
        val db = getFirestore(appCtx) ?: return
        val collRef = db.collection("classrooms").document(classId).collection("stars")
        val studentSummColl = db.collection("classrooms").document(classId)
            .collection(STUDENT_STAR_SUMMARIES_COLLECTION)
        val metaDocRef = db.collection("classrooms").document(classId)
            .collection(META_COLLECTION).document(META_STARS_SUMMARY_DOC)
        val nowMs = System.currentTimeMillis()
        val updatedTotals = LinkedHashMap<String, Int>()

        for (rawSid in affectedStudentIds) {
            val sid = rawSid.trim()
            if (sid.isBlank()) continue
            try {
                val snap = collRef.whereEqualTo("studentId", sid)
                    .get(com.google.firebase.firestore.Source.SERVER)
                    .await()
                val serverRecords = snap.documents.mapNotNull { doc ->
                    val sId = doc.getString("studentId")?.trim()
                    val catId = doc.getString("categoryId") ?: ""
                    val count = (doc.getLong("starCount") ?: 0L).toInt()
                    if (sId.isNullOrBlank() || !com.example.data.model.GiftEventEngine.isValidStarDelta(doc.id, catId, count)) {
                        return@mapNotNull null
                    }
                    StarRewardRecord(
                        id = doc.id,
                        classId = classId,
                        studentId = sId,
                        studentName = doc.getString("studentName") ?: "",
                        studentNumber = doc.getString("studentNumber") ?: "",
                        categoryId = catId,
                        categoryName = doc.getString("categoryName") ?: "",
                        starCount = count,
                        note = doc.getString("note") ?: "",
                        isLuckyBonus = doc.getBoolean("isLuckyBonus") ?: false,
                        timestamp = doc.getLong("timestamp") ?: nowMs
                    )
                }.sortedByDescending { it.timestamp }

                val summary = buildStudentStarSummary(
                    classId = classId,
                    studentId = sid,
                    recordsForStudent = serverRecords,
                    nowMs = nowMs,
                    initializedByTeacher = true
                )
                studentSummColl.document(sid)
                    .set(buildStudentStarSummaryFirestoreMap(classId, summary))
                    .await()
                saveStudentStarSummaryLocal(appCtx, classId, summary)
                saveConfirmedStudentSummarySignature(appCtx, classId, sid, computeStudentSummarySignature(summary, nowMs))
                updatedTotals[sid] = summary.totalStars
            } catch (e: Exception) {
                if (com.example.util.FirestoreQuotaGuard.isQuotaExceededError(e)) {
                    com.example.util.FirestoreQuotaGuard.recordQuotaExceeded(
                        appCtx,
                        "Stars.reconcileDeletedSummary",
                        classId,
                        DOMAIN_STARS
                    )
                    break
                }
            }
        }

        if (updatedTotals.isNotEmpty()) {
            val localTotals = loadClassStarTotalsSummary(appCtx, classId).toMutableMap()
            if (localTotals.isNotEmpty()) {
                updatedTotals.forEach { (sid, total) -> localTotals[sid] = total }
                saveClassStarTotalsSummaryLocal(appCtx, classId, localTotals)
            }
            val updates = LinkedHashMap<String, Any>()
            updatedTotals.forEach { (sid, total) ->
                if (!sid.contains('.')) {
                    updates["totals.$sid"] = total
                }
            }
            if (updates.isNotEmpty()) {
                updates["updatedAt"] = System.currentTimeMillis()
                try {
                    metaDocRef.update(updates).await()
                } catch (_: Exception) {
                }
            }
        }
    }
}
