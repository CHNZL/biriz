package com.example.util

import android.content.Context
import android.util.Log
import com.example.data.model.ActiveAssignment
import com.example.data.model.Book
import com.example.data.model.ReadingRecord
import com.example.data.model.StarRewardRecord
import com.example.data.model.Student
import com.example.data.model.StudentReadingSummary
import com.example.data.repository.StarRewardPersistenceHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Akıllı Sınıf Kitaplığı & Okuma Takip Kalıcı Veri ve İş Mantığı Yöneticisi (Firestore SSOT)
 */
object LibraryPersistenceHelper {
    private const val TAG = "LibraryPersistence"
    private const val PREFS_NAME = "biriz_library_prefs"
    private const val KEY_BOOKS_PREFIX = "lib_books_"
    private const val KEY_RECORDS_PREFIX = "lib_records_"
    private const val KEY_USER_ADDED_IDS_PREFIX = "lib_user_book_ids_"
    private const val KEY_PENDING_BOOK_SYNC_PREFIX = "lib_pending_book_sync_"
    private const val KEY_PENDING_RECORD_SYNC_PREFIX = "lib_pending_record_sync_"
    private const val KEY_READING_SUMMARY_COUNT_PREFIX = "lib_reading_summary_count_"
    private const val KEY_STUDENT_READING_SUMMARY_PREFIX = "lib_student_reading_summary_"
    private const val KEY_READING_SUMMARY_VERIFIED_AT_PREFIX = "lib_reading_summary_verified_at_"
    private const val KEY_READING_FULL_SYNC_AT_PREFIX = "lib_reading_full_sync_at_"
    private const val KEY_READING_DELTA_WATERMARK_PREFIX = "lib_reading_delta_wm_"
    private const val KEY_RECORDS_TEACHER_FULL_PREFIX = "lib_records_teacher_full_"
    private const val META_COLLECTION = "meta"
    private const val META_LIBRARY_CATALOG_DOC = "library_catalog"
    private const val META_READING_SUMMARY_DOC = "reading_summary"
    private const val STUDENT_READING_SUMMARIES_COLLECTION = "student_reading_summaries"
    private const val CATALOG_SUMMARY_SYNC_DEBOUNCE_MS = 1_200L
    private const val READING_SUMMARY_BOOTSTRAP_TTL_MS = 24L * 60L * 60L * 1000L
    const val READING_FULL_RECONCILE_INTERVAL_MS = 7L * 24L * 60L * 60L * 1000L
    const val READING_DELTA_OVERLAP_MS = 60_000L
    const val MAX_CATALOG_SUMMARY_BYTES = 750_000
    const val MAX_RECENT_PARENT_READING_RECORDS = 5
    const val PARENT_BOOKS_CATALOG_TTL_MS = 30L * 60_000L
    private val syncScope = CoroutineScope(Dispatchers.IO)
    private val prefsLock = Any()
    private val migratedBooksReuploadAttemptedClasses: MutableSet<String> =
        java.util.Collections.synchronizedSet(mutableSetOf())
    private val migratedRecordsReuploadAttemptedClasses: MutableSet<String> =
        java.util.Collections.synchronizedSet(mutableSetOf())
    private val catalogSummaryDebounceJobs = ConcurrentHashMap<String, Job>()
    private val lastSyncedCatalogSignatureByClass = ConcurrentHashMap<String, String>()
    private val readingSummaryDebounceJobs = ConcurrentHashMap<String, Job>()
    private val lastSyncedReadingSummarySignatureByClass = ConcurrentHashMap<String, String>()
    private val studentReadingSummaryDebounceJobs = ConcurrentHashMap<String, Job>()
    private val pendingStudentReadingSummaryTargets = ConcurrentHashMap<String, MutableSet<String>>()
    private val lastSyncedStudentReadingSummarySignature = ConcurrentHashMap<String, String>()
    private val liveCloudBooksSyncedClasses = ConcurrentHashMap<String, Boolean>()
    private val liveCloudReadingSyncedClasses = ConcurrentHashMap<String, Boolean>()
    private val lastParentBooksCatalogFetchAtMs = ConcurrentHashMap<String, Long>()

    fun isLiveCloudBooksSynced(classId: String): Boolean {
        return classId.isNotBlank() && liveCloudBooksSyncedClasses[classId] == true
    }

    fun isLiveCloudReadingSynced(classId: String): Boolean {
        return classId.isNotBlank() && liveCloudReadingSyncedClasses[classId] == true
    }

    fun hasAuthoritativeFullReadingCache(
        isParentRole: Boolean,
        isLiveCloudSynced: Boolean,
        isTeacherFullScope: Boolean = true
    ): Boolean = !isParentRole && isLiveCloudSynced && isTeacherFullScope

    fun shouldPruneOrphanBookRecords(
        classId: String,
        isParentRole: Boolean,
        isLiveCloudBooksSynced: Boolean,
        hasPendingBookSync: Boolean = false
    ): Boolean {
        if (classId.isBlank() || classId == "default") return false
        if (isParentRole || hasPendingBookSync) return false
        return isLiveCloudBooksSynced
    }

    fun shouldPruneOrphanReadingStars(
        classId: String,
        isParentRole: Boolean,
        isLiveCloudReadingSynced: Boolean,
        isTeacherFullReadingScope: Boolean,
        hasPendingRecordSync: Boolean = false
    ): Boolean {
        if (classId.isBlank() || classId == "default") return false
        if (isParentRole || !isTeacherFullReadingScope || hasPendingRecordSync) return false
        return isLiveCloudReadingSynced
    }

    fun isTeacherFullReadingScope(context: Context, classId: String): Boolean {
        if (classId.isBlank() || classId == "default") return true
        return try {
            synchronized(prefsLock) {
                (context.applicationContext ?: context)
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getBoolean("$KEY_RECORDS_TEACHER_FULL_PREFIX$classId", true)
            }
        } catch (_: Exception) {
            true
        }
    }

    private fun setTeacherFullReadingScope(context: Context, classId: String, isTeacherFull: Boolean) {
        if (classId.isBlank() || classId == "default") return
        synchronized(prefsLock) {
            (context.applicationContext ?: context)
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("$KEY_RECORDS_TEACHER_FULL_PREFIX$classId", isTeacherFull)
                .apply()
        }
    }

    fun invalidateTeacherReadingFullSyncState(context: Context, classId: String) {
        if (classId.isBlank() || classId == "default") return
        liveCloudReadingSyncedClasses[classId] = false
        synchronized(prefsLock) {
            (context.applicationContext ?: context)
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("$KEY_RECORDS_TEACHER_FULL_PREFIX$classId", false)
                .remove("$KEY_READING_FULL_SYNC_AT_PREFIX$classId")
                .apply()
        }
    }

    private fun safeCurrentTeacherUid(): String {
        return try {
            Firebase.auth.currentUser?.uid ?: ""
        } catch (_: Throwable) {
            ""
        }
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

    fun serializeBooksCatalogSummaryJson(books: List<Book>): String {
        val normalized = books
            .map { normalizeBookState(it) }
            .distinctBy { it.id }
            .sortedBy { it.registrationNo }
        val array = JSONArray()
        normalized.forEach { book ->
            array.put(serializeBook(book, userCreated = true))
        }
        return array.toString()
    }

    fun parseBooksCatalogSummaryJson(jsonStr: String?): List<Book> {
        if (jsonStr.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(jsonStr)
            val result = mutableListOf<Book>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                try {
                    val book = deserializeBook(obj, defaultRegNo = i + 1)
                    if (book.name.isNotBlank() && book.pageCount > 0) {
                        result.add(normalizeBookState(book))
                    }
                } catch (_: Exception) {
                }
            }
            result.distinctBy { it.id }.sortedBy { it.registrationNo }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun isCatalogSummaryWithinLimit(jsonStr: String): Boolean {
        return jsonStr.toByteArray(Charsets.UTF_8).size <= MAX_CATALOG_SUMMARY_BYTES
    }

    fun computeCatalogSummarySignature(books: List<Book>): String {
        if (books.isEmpty()) return "empty"
        return books
            .distinctBy { it.id }
            .sortedBy { it.id }
            .joinToString("|") { b ->
                val assignSig = b.activeAssignments
                    .sortedBy { it.studentId }
                    .joinToString(",") { "${it.studentId}:${it.assignmentDate}" }
                "${b.id}#${b.registrationNo}#${b.name}#${b.author}#${b.pageCount}#${b.status}#$assignSig"
            }
    }

    /**
     * Öğretmen cihazından sınıf kitaplığını tek bir özet belgeye
     * (`classrooms/{classId}/meta/library_catalog`) yazar. Veliler Kitaplık sekmesini açtığında
     * yüzlerce kitap belgesi yerine yalnızca bu 1 belgeyi okur.
     */
    private fun scheduleBooksCatalogSummarySync(
        context: Context,
        classId: String,
        books: List<Book>
    ) {
        if (classId.isBlank() || classId == "default") return
        val appCtx = context.applicationContext ?: context
        if (isLocalParentRole(appCtx)) return

        val normalized = books
            .map { normalizeBookState(it) }
            .distinctBy { it.id }
            .sortedBy { it.registrationNo }
        val signature = computeCatalogSummarySignature(normalized)
        if (lastSyncedCatalogSignatureByClass[classId] == signature) return

        catalogSummaryDebounceJobs[classId]?.cancel()
        catalogSummaryDebounceJobs[classId] = syncScope.launch {
            delay(CATALOG_SUMMARY_SYNC_DEBOUNCE_MS)
            if (lastSyncedCatalogSignatureByClass[classId] == signature) return@launch
            val db = getFirestore(appCtx) ?: return@launch
            val docRef = db.collection("classrooms").document(classId)
                .collection(META_COLLECTION).document(META_LIBRARY_CATALOG_DOC)
            val booksJson = serializeBooksCatalogSummaryJson(normalized)
            val withinLimit = isCatalogSummaryWithinLimit(booksJson)
            val payload = if (withinLimit) {
                mapOf(
                    "initializedByTeacher" to true,
                    "schemaVersion" to 1,
                    "overflow" to false,
                    "classId" to classId,
                    "bookCount" to normalized.size,
                    "booksJson" to booksJson,
                    "updatedAt" to System.currentTimeMillis()
                )
            } else {
                mapOf(
                    "initializedByTeacher" to false,
                    "schemaVersion" to 1,
                    "overflow" to true,
                    "classId" to classId,
                    "bookCount" to normalized.size,
                    "updatedAt" to System.currentTimeMillis()
                )
            }
            docRef.set(payload)
                .addOnSuccessListener {
                    lastSyncedCatalogSignatureByClass[classId] = signature
                }
                .addOnFailureListener { e ->
                    if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                        FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "library_catalog_summary:$classId", classId, "library_books")
                    }
                    Log.w(TAG, "Kitaplık katalog özeti yazılamadı ($classId): ${e.message}")
                }
        }
    }

    fun loadReadingSummaryCount(context: Context, classId: String): Int {
        if (classId.isBlank()) return 0
        val cachedCount = synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getInt("$KEY_READING_SUMMARY_COUNT_PREFIX$classId", -1)
        }
        return if (cachedCount >= 0) cachedCount else loadReadingRecords(context, classId).size
    }

    private fun saveReadingSummaryCountLocal(context: Context, classId: String, count: Int) {
        if (classId.isBlank()) return
        synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt("$KEY_READING_SUMMARY_COUNT_PREFIX$classId", count.coerceAtLeast(0))
                .apply()
        }
    }

    /**
     * Öğretmen cihazından okuma geçmişi toplamlarını tek bir özet belgeye
     * (`classrooms/{classId}/meta/reading_summary`) yazar.
     * Öğretmen Ana Sayfa açılışında yüzlerce okuma belgesi yerine yalnızca bu 1 belge okunur.
     */
    private fun scheduleReadingSummarySync(
        context: Context,
        classId: String,
        records: List<ReadingRecord>
    ) {
        if (classId.isBlank() || classId == "default") return
        val appCtx = context.applicationContext ?: context
        if (isLocalParentRole(appCtx)) return

        val deduped = records.distinctBy { it.id }
        val totalCount = deduped.size
        val totalPages = deduped.sumOf { it.pageCount.coerceAtLeast(0) }
        saveReadingSummaryCountLocal(appCtx, classId, totalCount)
        val signature = "$totalCount:$totalPages"
        if (lastSyncedReadingSummarySignatureByClass[classId] == signature) return

        readingSummaryDebounceJobs[classId]?.cancel()
        readingSummaryDebounceJobs[classId] = syncScope.launch {
            delay(CATALOG_SUMMARY_SYNC_DEBOUNCE_MS)
            if (lastSyncedReadingSummarySignatureByClass[classId] == signature) return@launch
            val db = getFirestore(appCtx) ?: return@launch
            val docRef = db.collection("classrooms").document(classId)
                .collection(META_COLLECTION).document(META_READING_SUMMARY_DOC)
            val payload = mapOf(
                "initializedByTeacher" to true,
                "studentSummariesReady" to true,
                "schemaVersion" to 2,
                "classId" to classId,
                "totalCount" to totalCount,
                "totalPages" to totalPages,
                "updatedAt" to System.currentTimeMillis()
            )
            docRef.set(payload)
                .addOnSuccessListener {
                    lastSyncedReadingSummarySignatureByClass[classId] = signature
                }
                .addOnFailureListener { e ->
                    if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                        FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "reading_summary:$classId", classId, "reading_records")
                    }
                    Log.w(TAG, "Okuma özet belgesi yazılamadı ($classId): ${e.message}")
                }
        }
    }

    /**
     * Bir öğrencinin tüm okuma kayıtlarından tek belgelik veli okuma özetini derler:
     * - Toplam kitap, toplam sayfa, toplam okuma yıldızı (%100 doğru),
     * - Okuduğu kitap ID/ad sayaçları (Sınıf Kitaplığı "Okundu ✓" ve tekrar okuma uyarıları için),
     * - En yeni 5 okuma kaydı (`MAX_RECENT_PARENT_READING_RECORDS = 5`).
     */
    fun buildStudentReadingSummary(
        studentId: String,
        recordsForStudent: List<ReadingRecord>,
        nowMs: Long = System.currentTimeMillis(),
        initializedByTeacher: Boolean = true
    ): StudentReadingSummary {
        val cleanSid = studentId.trim()
        val deduped = recordsForStudent
            .filter { it.studentId.trim() == cleanSid && it.bookName.isNotBlank() }
            .distinctBy { it.id }

        val idCounts = LinkedHashMap<String, Int>()
        val nameCounts = LinkedHashMap<String, Int>()
        var totalPages = 0
        var totalStars = 0

        deduped.forEach { rec ->
            totalPages += rec.pageCount.coerceAtLeast(0)
            totalStars += rec.earnedStars.coerceAtLeast(0)
            val bId = rec.bookId.trim()
            if (bId.isNotEmpty()) {
                idCounts[bId] = (idCounts[bId] ?: 0) + 1
            }
            val upperName = TurkishTextHelper.toTurkishUpperCase(rec.bookName.trim())
            if (upperName.isNotEmpty()) {
                nameCounts[upperName] = (nameCounts[upperName] ?: 0) + 1
            }
        }

        val recent = deduped
            .sortedWith(
                compareByDescending<ReadingRecord> { maxOf(it.endDate, it.createdAt) }
                    .thenBy { it.bookName }
            )
            .take(MAX_RECENT_PARENT_READING_RECORDS)

        return StudentReadingSummary(
            studentId = cleanSid,
            totalBooksRead = deduped.size,
            totalPagesRead = totalPages,
            totalReadingStars = totalStars,
            readBookIdCounts = idCounts,
            readBookNameCounts = nameCounts,
            recentRecords = recent,
            updatedAt = nowMs,
            initializedByTeacher = initializedByTeacher
        )
    }

    fun computeStudentReadingSummarySignature(summary: StudentReadingSummary): String {
        val idPart = summary.readBookIdCounts.entries
            .sortedBy { it.key }
            .joinToString(",") { "${it.key}=${it.value}" }
        val namePart = summary.readBookNameCounts.entries
            .sortedBy { it.key }
            .joinToString(",") { "${it.key.hashCode()}=${it.value}" }
        val recentPart = summary.recentRecords.joinToString(",") {
            "${it.id}:${it.endDate}:${it.pageCount}:${it.earnedStars}"
        }
        return "${summary.studentId}|${summary.totalBooksRead}|${summary.totalPagesRead}|${summary.totalReadingStars}|$idPart|$namePart|$recentPart"
    }

    fun serializeStudentReadingSummaryJson(summary: StudentReadingSummary): String {
        val root = JSONObject().apply {
            put("studentId", summary.studentId)
            put("totalBooksRead", summary.totalBooksRead)
            put("totalPagesRead", summary.totalPagesRead)
            put("totalReadingStars", summary.totalReadingStars)
            put("updatedAt", summary.updatedAt)
            put("initializedByTeacher", summary.initializedByTeacher)
            val idObj = JSONObject()
            summary.readBookIdCounts.forEach { (k, v) -> if (k.isNotBlank() && v > 0) idObj.put(k, v) }
            put("readBookIdCounts", idObj)
            val nameObj = JSONObject()
            summary.readBookNameCounts.forEach { (k, v) -> if (k.isNotBlank() && v > 0) nameObj.put(k, v) }
            put("readBookNameCounts", nameObj)
            val recentArr = JSONArray()
            summary.recentRecords.take(MAX_RECENT_PARENT_READING_RECORDS).forEach { rec ->
                recentArr.put(serializeReadingRecord(rec))
            }
            put("recentRecords", recentArr)
        }
        return root.toString()
    }

    fun parseStudentReadingSummaryJson(jsonStr: String?): StudentReadingSummary? {
        if (jsonStr.isNullOrBlank()) return null
        return try {
            val obj = JSONObject(jsonStr)
            val sid = obj.optString("studentId", "").trim()
            if (sid.isBlank()) return null
            val idCounts = LinkedHashMap<String, Int>()
            obj.optJSONObject("readBookIdCounts")?.let { idObj ->
                val keys = idObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next().trim()
                    val v = idObj.optInt(k, 0)
                    if (k.isNotBlank() && v > 0) idCounts[k] = v
                }
            }
            val nameCounts = LinkedHashMap<String, Int>()
            obj.optJSONObject("readBookNameCounts")?.let { nameObj ->
                val keys = nameObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next().trim()
                    val v = nameObj.optInt(k, 0)
                    if (k.isNotBlank() && v > 0) nameCounts[k] = v
                }
            }
            val recent = mutableListOf<ReadingRecord>()
            obj.optJSONArray("recentRecords")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val rObj = arr.optJSONObject(i) ?: continue
                    try {
                        val rec = deserializeReadingRecord(rObj)
                        if (rec.bookName.isNotBlank() && rec.studentId.isNotBlank()) {
                            recent.add(rec)
                        }
                    } catch (_: Exception) {}
                }
            }
            StudentReadingSummary(
                studentId = sid,
                totalBooksRead = obj.optInt("totalBooksRead", recent.size).coerceAtLeast(0),
                totalPagesRead = obj.optInt("totalPagesRead", 0).coerceAtLeast(0),
                totalReadingStars = obj.optInt("totalReadingStars", 0).coerceAtLeast(0),
                readBookIdCounts = idCounts,
                readBookNameCounts = nameCounts,
                recentRecords = recent
                    .distinctBy { it.id }
                    .sortedByDescending { maxOf(it.endDate, it.createdAt) }
                    .take(MAX_RECENT_PARENT_READING_RECORDS),
                updatedAt = obj.optLong("updatedAt", 0L),
                initializedByTeacher = obj.optBoolean("initializedByTeacher", false)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun buildStudentReadingSummaryFirestoreMap(
        classId: String,
        summary: StudentReadingSummary
    ): Map<String, Any> {
        val recentArr = JSONArray()
        summary.recentRecords.take(MAX_RECENT_PARENT_READING_RECORDS).forEach { rec ->
            recentArr.put(serializeReadingRecord(rec))
        }
        val idCountsJson = JSONObject().apply {
            summary.readBookIdCounts.forEach { (k, v) -> if (k.isNotBlank() && v > 0) put(k, v) }
        }.toString()
        val nameCountsJson = JSONObject().apply {
            summary.readBookNameCounts.forEach { (k, v) -> if (k.isNotBlank() && v > 0) put(k, v) }
        }.toString()
        return mapOf(
            "initializedByTeacher" to true,
            "schemaVersion" to 1,
            "classId" to classId,
            "studentId" to summary.studentId,
            "totalBooksRead" to summary.totalBooksRead,
            "totalPagesRead" to summary.totalPagesRead,
            "totalReadingStars" to summary.totalReadingStars,
            "readBookIdCountsJson" to idCountsJson,
            "readBookNameCountsJson" to nameCountsJson,
            "recentRecordsJson" to recentArr.toString(),
            "updatedAt" to summary.updatedAt
        )
    }

    private fun parseIntMapFromJsonString(jsonStr: String?): Map<String, Int> {
        if (jsonStr.isNullOrBlank()) return emptyMap()
        return try {
            val obj = JSONObject(jsonStr)
            val result = LinkedHashMap<String, Int>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next().trim()
                val v = obj.optInt(k, 0)
                if (k.isNotBlank() && v > 0) result[k] = v
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun parseStudentReadingSummaryFromDoc(
        doc: com.google.firebase.firestore.DocumentSnapshot
    ): StudentReadingSummary? {
        if (!doc.exists()) return null
        val sid = safeDocString(doc, "studentId", doc.id).trim().ifBlank { doc.id }
        val initialized = safeDocBoolean(doc, "initializedByTeacher", false)
        val totalBooks = safeDocLong(doc, "totalBooksRead", 0L).toInt().coerceAtLeast(0)
        val totalPages = safeDocLong(doc, "totalPagesRead", 0L).toInt().coerceAtLeast(0)
        val totalStars = safeDocLong(doc, "totalReadingStars", 0L).toInt().coerceAtLeast(0)
        val idCounts = parseIntMapFromJsonString(safeDocString(doc, "readBookIdCountsJson", ""))
        val nameCounts = parseIntMapFromJsonString(safeDocString(doc, "readBookNameCountsJson", ""))
        val recent = mutableListOf<ReadingRecord>()
        val recentJson = safeDocString(doc, "recentRecordsJson", "")
        if (recentJson.isNotBlank()) {
            try {
                val arr = JSONArray(recentJson)
                for (i in 0 until arr.length()) {
                    val rObj = arr.optJSONObject(i) ?: continue
                    try {
                        val rec = deserializeReadingRecord(rObj)
                        if (rec.bookName.isNotBlank() && rec.studentId.isNotBlank()) {
                            recent.add(rec)
                        }
                    } catch (_: Exception) {}
                }
            } catch (_: Exception) {}
        }
        return StudentReadingSummary(
            studentId = sid,
            totalBooksRead = totalBooks,
            totalPagesRead = totalPages,
            totalReadingStars = totalStars,
            readBookIdCounts = idCounts,
            readBookNameCounts = nameCounts,
            recentRecords = recent
                .distinctBy { it.id }
                .sortedByDescending { maxOf(it.endDate, it.createdAt) }
                .take(MAX_RECENT_PARENT_READING_RECORDS),
            updatedAt = safeDocLong(doc, "updatedAt", 0L),
            initializedByTeacher = initialized
        )
    }

    fun loadStudentReadingSummary(context: Context, classId: String, studentId: String): StudentReadingSummary? {
        if (classId.isBlank() || studentId.isBlank()) return null
        val raw = synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString("${KEY_STUDENT_READING_SUMMARY_PREFIX}${classId}_${studentId.trim()}", null)
        }
        return parseStudentReadingSummaryJson(raw)
    }

    private fun saveStudentReadingSummaryLocal(
        context: Context,
        classId: String,
        summary: StudentReadingSummary
    ) {
        if (classId.isBlank() || summary.studentId.isBlank()) return
        val json = serializeStudentReadingSummaryJson(summary)
        synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("${KEY_STUDENT_READING_SUMMARY_PREFIX}${classId}_${summary.studentId.trim()}", json)
                .apply()
        }
    }

    /**
     * Canlı 1-belge özetindeki son 5 okuma kaydıyla velinin isteğe bağlı olarak yüklediği
     * tüm geçmiş kayıtlarını tekilleştirip en yeniden eskiye birleştirir.
     */
    fun mergeSummaryAndFullReadingRecords(
        summary: StudentReadingSummary?,
        fullLoadedRecords: List<ReadingRecord>
    ): List<ReadingRecord> {
        val mergedById = LinkedHashMap<String, ReadingRecord>()
        summary?.recentRecords.orEmpty().forEach { rec ->
            if (rec.id.isNotBlank()) mergedById[rec.id] = rec
        }
        fullLoadedRecords.forEach { rec ->
            if (rec.id.isNotBlank() && !mergedById.containsKey(rec.id)) {
                mergedById[rec.id] = rec
            }
        }
        return mergedById.values.sortedWith(
            compareByDescending<ReadingRecord> { maxOf(it.endDate, it.createdAt) }
                .thenBy { it.bookName }
        )
    }

    /**
     * Öğretmen cihazından yalnızca değişen öğrencilerin 1 belgelik okuma özetlerini
     * (`classrooms/{classId}/student_reading_summaries/{studentId}`) toplu batch ile günceller.
     */
    private fun scheduleStudentReadingSummariesSync(
        context: Context,
        classId: String,
        allRecords: List<ReadingRecord>,
        targetStudentIds: Set<String>? = null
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

        val pendingSet = pendingStudentReadingSummaryTargets.computeIfAbsent(classId) {
            java.util.Collections.synchronizedSet(mutableSetOf())
        }
        synchronized(pendingSet) {
            pendingSet.addAll(candidateIds)
        }

        studentReadingSummaryDebounceJobs[classId]?.cancel()
        studentReadingSummaryDebounceJobs[classId] = syncScope.launch {
            delay(CATALOG_SUMMARY_SYNC_DEBOUNCE_MS)
            val idsToSync = synchronized(pendingSet) {
                val copy = pendingSet.toSet()
                pendingSet.clear()
                copy
            }
            if (idsToSync.isEmpty()) return@launch
            val latestAll = loadReadingRecords(appCtx, classId).ifEmpty { allRecords }
            val byStudent = latestAll.groupBy { it.studentId.trim() }
            val nowMs = System.currentTimeMillis()
            val toWrite = mutableListOf<Pair<StudentReadingSummary, String>>()
            idsToSync.forEach { sid ->
                val summary = buildStudentReadingSummary(
                    studentId = sid,
                    recordsForStudent = byStudent[sid].orEmpty(),
                    nowMs = nowMs,
                    initializedByTeacher = true
                )
                saveStudentReadingSummaryLocal(appCtx, classId, summary)
                val sigKey = "$classId:$sid"
                val sig = computeStudentReadingSummarySignature(summary)
                if (lastSyncedStudentReadingSummarySignature[sigKey] != sig) {
                    toWrite.add(summary to sig)
                }
            }
            if (toWrite.isEmpty()) return@launch

            val db = getFirestore(appCtx) ?: return@launch
            val collRef = db.collection("classrooms").document(classId)
                .collection(STUDENT_READING_SUMMARIES_COLLECTION)
            toWrite.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (summary, _) ->
                    batch.set(
                        collRef.document(summary.studentId),
                        buildStudentReadingSummaryFirestoreMap(classId, summary)
                    )
                }
                batch.commit()
                    .addOnSuccessListener {
                        chunk.forEach { (summary, sig) ->
                            lastSyncedStudentReadingSummarySignature["$classId:${summary.studentId}"] = sig
                        }
                    }
                    .addOnFailureListener { e ->
                        if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                            FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "student_reading_summaries:$classId", classId, "reading_records")
                        }
                        Log.w(TAG, "Öğrenci okuma özetleri yazılamadı ($classId): ${e.message}")
                    }
            }
        }
    }

    fun shouldRunReadingSummaryBootstrap(
        lastVerifiedAtMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (lastVerifiedAtMs <= 0L) return true
        if (nowMs < lastVerifiedAtMs) return true
        return (nowMs - lastVerifiedAtMs) >= READING_SUMMARY_BOOTSTRAP_TTL_MS
    }

    /**
     * Öğretmen uygulamayı ilk açtığında (24 saatte en fazla 1 kez) her öğrencinin
     * `student_reading_summaries/{studentId}` 1-belgelik özetinin sunucuda hazır olmasını sağlar.
     * Hazırsa yalnızca 1 okuma yapar; hazır değilse sunucu `reading_records` kayıtlarından
     * tek seferlik toplu batch yazımıyla oluşturur.
     */
    suspend fun ensureReadingSummariesBootstrappedForTeacher(
        context: Context,
        classId: String,
        knownStudentIds: Collection<String> = emptyList()
    ): Boolean {
        if (classId.isBlank() || classId == "default") return false
        val appCtx = context.applicationContext ?: context
        if (isLocalParentRole(appCtx)) return false
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return false

        val prefs = try {
            appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        } catch (_: Exception) {
            null
        }
        val verifiedKey = "${KEY_READING_SUMMARY_VERIFIED_AT_PREFIX}v1_$classId"
        val nowMs = System.currentTimeMillis()
        val lastVerifiedAt = prefs?.getLong(verifiedKey, 0L) ?: 0L
        if (!shouldRunReadingSummaryBootstrap(lastVerifiedAt, nowMs)) return true

        val db = getFirestore(appCtx) ?: return false
        val summaryRef = db.collection("classrooms").document(classId)
            .collection(META_COLLECTION).document(META_READING_SUMMARY_DOC)
        return try {
            val summarySnap = summaryRef.get().await()
            val alreadyInitialized = summarySnap.exists() &&
                safeDocBoolean(summarySnap, "initializedByTeacher", false) &&
                safeDocBoolean(summarySnap, "studentSummariesReady", false)
            if (alreadyInitialized) {
                val totalCount = safeDocLong(summarySnap, "totalCount", 0L).toInt().coerceAtLeast(0)
                saveReadingSummaryCountLocal(appCtx, classId, totalCount)
                prefs?.edit()?.putLong(verifiedKey, nowMs)?.apply()
                return true
            }

            val recordsSnap = db.collection("classrooms").document(classId)
                .collection("reading_records")
                .get(com.google.firebase.firestore.Source.SERVER)
                .await()
            val serverRecords = recordsSnap.documents.mapNotNull { doc ->
                try {
                    val jsonStr = safeDocString(doc, "json", "")
                    if (jsonStr.isNotBlank()) {
                        val obj = JSONObject(jsonStr)
                        val docStudentNum = safeDocString(doc, "studentNumber", "")
                        val docTeacherUid = safeDocString(doc, "teacherUid", "")
                        deserializeReadingRecord(obj, fallbackId = doc.id).let { base ->
                            base.copy(
                                studentNumber = docStudentNum.ifBlank { base.studentNumber },
                                teacherUid = docTeacherUid.ifBlank { base.teacherUid }
                            )
                        }
                    } else {
                        ReadingRecord(
                            id = doc.id,
                            bookId = safeDocString(doc, "bookId", ""),
                            bookName = safeDocString(doc, "bookName", ""),
                            pageCount = safeDocLong(doc, "pageCount", 0L).toInt(),
                            studentId = safeDocString(doc, "studentId", ""),
                            studentName = safeDocString(doc, "studentName", ""),
                            studentNumber = safeDocString(doc, "studentNumber", ""),
                            startDate = safeDocLong(doc, "startDate", nowMs),
                            endDate = safeDocLong(doc, "endDate", nowMs),
                            earnedStars = safeDocLong(doc, "earnedStars", 1L).toInt()
                        )
                    }
                } catch (_: Exception) {
                    null
                }
            }.filter { it.bookName.isNotBlank() && it.studentId.isNotBlank() }
                .distinctBy { it.id }

            val byStudent = serverRecords.groupBy { it.studentId.trim() }
            val allStudentIds = buildSet {
                knownStudentIds.forEach { if (it.isNotBlank()) add(it.trim()) }
                byStudent.keys.forEach { if (it.isNotBlank()) add(it) }
            }

            val studentCollRef = db.collection("classrooms").document(classId)
                .collection(STUDENT_READING_SUMMARIES_COLLECTION)
            val studentSummaries = allStudentIds.map { sid ->
                buildStudentReadingSummary(
                    studentId = sid,
                    recordsForStudent = byStudent[sid].orEmpty(),
                    nowMs = nowMs,
                    initializedByTeacher = true
                )
            }
            studentSummaries.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { summary ->
                    batch.set(
                        studentCollRef.document(summary.studentId),
                        buildStudentReadingSummaryFirestoreMap(classId, summary)
                    )
                }
                batch.commit().await()
                chunk.forEach { summary ->
                    saveStudentReadingSummaryLocal(appCtx, classId, summary)
                    lastSyncedStudentReadingSummarySignature["$classId:${summary.studentId}"] =
                        computeStudentReadingSummarySignature(summary)
                }
            }

            val totalCount = serverRecords.size
            val totalPages = serverRecords.sumOf { it.pageCount.coerceAtLeast(0) }
            summaryRef.set(
                mapOf(
                    "initializedByTeacher" to true,
                    "studentSummariesReady" to true,
                    "schemaVersion" to 2,
                    "classId" to classId,
                    "totalCount" to totalCount,
                    "totalPages" to totalPages,
                    "updatedAt" to nowMs
                )
            ).await()
            saveReadingSummaryCountLocal(appCtx, classId, totalCount)
            lastSyncedReadingSummarySignatureByClass[classId] = "$totalCount:$totalPages"
            prefs?.edit()?.putLong(verifiedKey, nowMs)?.apply()
            true
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "reading_summary_bootstrap:$classId", classId, "reading_records")
            }
            Log.w(TAG, "Okuma özetleri ilk kurulumu tamamlanamadı ($classId): ${e.message}")
            false
        }
    }

    private fun safeOptString(obj: JSONObject, key: String, fallback: String = ""): String {
        if (!obj.has(key) || obj.isNull(key)) return fallback
        val raw = obj.optString(key, fallback)
        return if (raw.equals("null", ignoreCase = true)) fallback else raw
    }

    private fun safeDocString(doc: com.google.firebase.firestore.DocumentSnapshot, field: String, fallback: String = ""): String {
        return try {
            val v = doc.get(field)
            when (v) {
                is String -> v
                is Number, is Boolean -> v.toString()
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }

    private fun safeDocLong(doc: com.google.firebase.firestore.DocumentSnapshot, field: String, fallback: Long = 0L): Long {
        return try {
            when (val v = doc.get(field)) {
                is Number -> v.toLong()
                is String -> v.trim().toLongOrNull() ?: fallback
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }

    private fun safeDocBoolean(doc: com.google.firebase.firestore.DocumentSnapshot, field: String, fallback: Boolean = false): Boolean {
        return try {
            when (val v = doc.get(field)) {
                is Boolean -> v
                is String -> v.equals("true", ignoreCase = true)
                is Number -> v.toInt() != 0
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }

    /**
     * Önceki sürümlerde otomatik üretilmiş sanal/örnek kitap adları (Gerçek kitap adlarıyla çakışmaması için devre dışı)
     */
    private val LEGACY_SAMPLE_BOOK_NAMES_UPPER = emptySet<String>()

    private val LEGACY_SAMPLE_ID_PREFIXES = listOf(
        "sample_", "mock_", "default_", "seed_", "init_", "demo_", "test_",
        "book_1", "book_2", "book_3", "book_4", "book_5", "book_6", "book_7", "book_8", "book_9", "book_10"
    )

    private fun getFirestore(context: Context): FirebaseFirestore? {
        return try {
            FirestoreProvider.get(context)
        } catch (_: Exception) {
            null
        }
    }

    private fun getUserAddedBookIds(context: Context, classId: String): Set<String> {
        synchronized(prefsLock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val stored = prefs.getStringSet("$KEY_USER_ADDED_IDS_PREFIX$classId", null)
            return if (stored != null) HashSet(stored) else emptySet()
        }
    }

    private fun markBookAsUserAdded(context: Context, classId: String, bookId: String) {
        if (bookId.isBlank()) return
        markBooksAsUserAdded(context, classId, listOf(bookId))
    }

    fun markBooksAsUserAdded(context: Context, classId: String, bookIds: Collection<String>) {
        val validIds = bookIds.map { it.trim() }.filter { it.isNotEmpty() }
        if (validIds.isEmpty()) return
        synchronized(prefsLock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val stored = prefs.getStringSet("$KEY_USER_ADDED_IDS_PREFIX$classId", null)
            val current = if (stored != null) HashSet(stored) else HashSet()
            if (current.addAll(validIds)) {
                prefs.edit().putStringSet("$KEY_USER_ADDED_IDS_PREFIX$classId", current).apply()
            }
        }
    }

    private fun getPendingSyncIds(context: Context, keyPrefix: String, classId: String): Set<String> {
        if (classId.isBlank() || classId == "default") return emptySet()
        synchronized(prefsLock) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val stored = prefs.getStringSet("$keyPrefix$classId", null)
            return if (stored != null) HashSet(stored) else emptySet()
        }
    }

    private fun addPendingSyncIds(context: Context, keyPrefix: String, classId: String, ids: Collection<String>) {
        if (classId.isBlank() || classId == "default") return
        val clean = ids.map { it.trim() }.filter { it.isNotBlank() }
        if (clean.isEmpty()) return
        synchronized(prefsLock) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val stored = prefs.getStringSet("$keyPrefix$classId", null)
            val current = if (stored != null) HashSet(stored) else HashSet()
            if (current.addAll(clean)) {
                prefs.edit().putStringSet("$keyPrefix$classId", current).apply()
            }
        }
    }

    private fun removePendingSyncIds(context: Context, keyPrefix: String, classId: String, ids: Collection<String>) {
        if (classId.isBlank() || classId == "default") return
        val clean = ids.map { it.trim() }.filter { it.isNotBlank() }.toSet()
        if (clean.isEmpty()) return
        synchronized(prefsLock) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val stored = prefs.getStringSet("$keyPrefix$classId", null) ?: return
            val current = HashSet(stored)
            if (current.removeAll(clean)) {
                val editor = prefs.edit()
                if (current.isEmpty()) {
                    editor.remove("$keyPrefix$classId")
                } else {
                    editor.putStringSet("$keyPrefix$classId", current)
                }
                editor.apply()
            }
        }
    }

    /**
     * Bir kitabın sistem tarafından önceden eklenmiş sanal/örnek veya bozuk bir kayıt olup olmadığını tespit eder.
     */
    fun isVirtualOrCorruptBook(
        book: Book,
        explicitlyUserCreated: Boolean = false,
        knownUserIds: Set<String> = emptySet()
    ): Boolean {
        val trimmedName = book.name.trim()
        if (trimmedName.isBlank() || trimmedName.equals("Kitap", ignoreCase = true)) return true
        if (book.pageCount <= 0) return true
        val lowerId = book.id.lowercase()
        if (LEGACY_SAMPLE_ID_PREFIXES.any { lowerId == it || lowerId.startsWith(it) }) return true

        if (explicitlyUserCreated || knownUserIds.contains(book.id)) {
            return false
        }

        val upperName = TurkishTextHelper.toTurkishUpperCase(trimmedName)
        if (upperName in LEGACY_SAMPLE_BOOK_NAMES_UPPER) {
            return true
        }
        return false
    }

    /**
     * Kitap nesnesinin ödünç / raf durumunu iç tutarlılığa kavuşturur (Hayalet "Okunuyor" kayıtlarını temizler).
     */
    fun normalizeBookState(book: Book, validStudentIds: Set<String>? = null): Book {
        val cleanAssignments = book.activeAssignments
            .filter { a ->
                a.studentId.isNotBlank() &&
                    a.studentName.isNotBlank() &&
                    (validStudentIds == null || validStudentIds.isEmpty() || validStudentIds.contains(a.studentId))
            }
            .distinctBy { it.studentId }

        return if (cleanAssignments.isNotEmpty()) {
            val first = cleanAssignments.first()
            book.copy(
                name = book.name.trim(),
                author = book.author.trim(),
                status = "Okunuyor",
                activeAssignments = cleanAssignments,
                currentStudentId = first.studentId,
                currentStudentName = first.studentName,
                assignmentDate = first.assignmentDate
            )
        } else {
            book.copy(
                name = book.name.trim(),
                author = book.author.trim(),
                status = "Rafta",
                activeAssignments = emptyList(),
                currentStudentId = null,
                currentStudentName = null,
                assignmentDate = null
            )
        }
    }

    /**
     * Akıllı & Otomatik Demirbaş Numarası Bulucu
     * Mevcut kitapların registrationNo değerlerini inceler.
     * 1'den başlayarak ilk boşta olan en küçük sayıyı döndürür.
     */
    fun findNextAvailableRegistrationNo(books: List<Book>): Int {
        val existingNumbers = books.map { it.registrationNo }.filter { it > 0 }.toSet()
        var candidate = 1
        while (existingNumbers.contains(candidate)) {
            candidate++
        }
        return candidate
    }

    /**
     * Mükerrer Kitap Adı Kontrolü (Büyük/Küçük harf duyarsız Türkçe kontrol)
     */
    fun isDuplicateBookName(books: List<Book>, name: String, excludeBookId: String? = null): Boolean {
        val cleanName = TurkishTextHelper.toTurkishUpperCase(name.trim())
        if (cleanName.isBlank()) return false
        return books.any {
            it.id != excludeBookId && TurkishTextHelper.toTurkishUpperCase(it.name.trim()) == cleanName
        }
    }

    fun isBookNameDuplicate(books: List<Book>, name: String, excludeCurrentBookId: String? = null): Boolean {
        return isDuplicateBookName(books, name, excludeCurrentBookId)
    }

    /**
     * Sayfa Hacmine Göre Kitap Kurdu Yıldız Hesabı (Tavan Yuvarlama / Ceil):
     * Her 10 sayfaya 1 yıldız; 1-10 sayfa -> 1, 11-20 sayfa -> 2, 21-30 sayfa -> 3 vb.
     */
    fun calculateReadingStars(pageCount: Int): Int {
        if (pageCount <= 0) return 1
        return ((pageCount + 9) / 10).coerceAtLeast(1)
    }

    /**
     * Kitapları Yerel Hafızadan Yükle (Sanal/örnek ve mükerrer kitapları otomatik temizler)
     */
    fun loadBooks(context: Context, classId: String): List<Book> {
        val jsonStr = synchronized(prefsLock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.getString("$KEY_BOOKS_PREFIX$classId", null)
        }
        if (jsonStr.isNullOrBlank()) {
            return emptyList()
        }

        val knownUserIds = getUserAddedBookIds(context, classId)

        return try {
            val array = JSONArray(jsonStr)
            val rawList = mutableListOf<Pair<Book, Boolean>>()
            var hadCorruptItems = false
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i)
                if (obj == null) {
                    hadCorruptItems = true
                    continue
                }
                try {
                    val userCreated = obj.optBoolean("userCreated", false)
                    val book = deserializeBook(obj, defaultRegNo = i + 1)
                    rawList.add(book to userCreated)
                } catch (e: Exception) {
                    hadCorruptItems = true
                    Log.w(TAG, "Skipping corrupt cached book at index $i", e)
                }
            }

            val purgedBookIds = mutableSetOf<String>()
            val validList = mutableListOf<Book>()
            val seenNames = mutableSetOf<String>()
            val seenIds = mutableSetOf<String>()

            // Aktif ödüncü olan veya en son güncellenen gerçek kitaplara öncelik ver
            val sortedCandidates = rawList.sortedWith(
                compareByDescending<Pair<Book, Boolean>> { it.second || knownUserIds.contains(it.first.id) }
                    .thenByDescending { it.first.activeAssignments.isNotEmpty() }
                    .thenByDescending { it.first.updatedAt }
            )

            for ((book, userCreated) in sortedCandidates) {
                if (isVirtualOrCorruptBook(book, userCreated, knownUserIds)) {
                    purgedBookIds.add(book.id)
                    continue
                }
                val normName = TurkishTextHelper.toTurkishUpperCase(book.name.trim())
                if (!seenIds.add(book.id) || !seenNames.add(normName)) {
                    purgedBookIds.add(book.id)
                    continue
                }
                validList.add(normalizeBookState(book))
            }

            val finalSorted = validList.sortedBy { it.registrationNo }
            if (hadCorruptItems || purgedBookIds.isNotEmpty() || finalSorted.size != rawList.size) {
                saveBooksToLocalPrefsOnly(context, classId, finalSorted)
                if (classId.isNotBlank() && classId != "default" && purgedBookIds.isNotEmpty()) {
                    deleteBookDocsFromFirestore(context, classId, purgedBookIds)
                }
            }
            finalSorted
        } catch (e: Exception) {
            Log.e(TAG, "Corrupted local books cache for $classId, resetting cache cleanly", e)
            synchronized(prefsLock) {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .remove("$KEY_BOOKS_PREFIX$classId")
                    .apply()
            }
            emptyList()
        }
    }

    private fun saveBooksToLocalPrefsOnly(context: Context, classId: String, books: List<Book>) {
        val knownUserIds = getUserAddedBookIds(context, classId)
        val array = JSONArray()
        books.distinctBy { it.id }.forEach { book ->
            array.put(serializeBook(book, userCreated = knownUserIds.contains(book.id)))
        }
        synchronized(prefsLock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putString("$KEY_BOOKS_PREFIX$classId", array.toString()).apply()
        }
    }

    private fun saveRecordsToLocalPrefsOnly(context: Context, classId: String, records: List<ReadingRecord>) {
        val array = JSONArray()
        records.distinctBy { it.id }.forEach { r ->
            array.put(serializeReadingRecord(r))
        }
        synchronized(prefsLock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putString("$KEY_RECORDS_PREFIX$classId", array.toString()).apply()
        }
    }

    /**
     * Kitapları Yerel Hafızaya ve Firestore'a Kaydet
     */
    fun saveBooks(context: Context, classId: String, books: List<Book>) {
        val normalized = books.map { normalizeBookState(it) }.sortedBy { it.registrationNo }
        saveBooksToLocalPrefsOnly(context, classId, normalized)
        try {
            SmartBoardHelper.notifyDataChanged(context, classId)
        } catch (_: Exception) {}

        // Firestore bulut yedeklemesi
        syncScope.launch {
            uploadBooksToFirestore(context, classId, normalized)
        }
        scheduleBooksCatalogSummarySync(context, classId, normalized)
    }

    /**
     * Kitap listesini yerelde güncelleyip Firestore'a YALNIZCA değişen kitap(ları) yazar.
     * Tek kitap ekleme/ödünç/iade/onay işlemlerinde tüm sınıf kitaplığının (yüzlerce belge)
     * tekrar yazılmasını ve günlük Firestore yazma kotasının dolmasını önler.
     */
    private fun saveBooksDelta(
        context: Context,
        classId: String,
        allBooks: List<Book>,
        changedBooks: List<Book>
    ) {
        val normalizedAll = allBooks.map { normalizeBookState(it) }.sortedBy { it.registrationNo }
        saveBooksToLocalPrefsOnly(context, classId, normalizedAll)
        try {
            SmartBoardHelper.notifyDataChanged(context, classId)
        } catch (_: Exception) {}

        if (changedBooks.isNotEmpty()) {
            val normalizedChanged = changedBooks.map { normalizeBookState(it) }
            addPendingSyncIds(context, KEY_PENDING_BOOK_SYNC_PREFIX, classId, normalizedChanged.map { it.id })
            uploadBooksToFirestore(context, classId, normalizedChanged)
        }
        scheduleBooksCatalogSummarySync(context, classId, normalizedAll)
    }

    /**
     * Tamamlanan Okuma Geçmişi Kayıtlarını Yükle
     */
    fun loadReadingRecords(context: Context, classId: String): List<ReadingRecord> {
        val jsonStr = synchronized(prefsLock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.getString("$KEY_RECORDS_PREFIX$classId", null)
        } ?: return emptyList()

        return try {
            val knownUserIds = getUserAddedBookIds(context, classId)
            val array = JSONArray(jsonStr)
            val list = mutableListOf<ReadingRecord>()
            val removedIds = mutableSetOf<String>()
            var hadCorruptItems = false
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i)
                if (obj == null) {
                    hadCorruptItems = true
                    continue
                }
                val rec = try {
                    deserializeReadingRecord(obj)
                } catch (_: Exception) {
                    hadCorruptItems = true
                    continue
                }
                val upperBookName = TurkishTextHelper.toTurkishUpperCase(rec.bookName.trim())
                val isLegacySample = upperBookName in LEGACY_SAMPLE_BOOK_NAMES_UPPER && rec.bookId !in knownUserIds
                if (rec.id.isBlank() || rec.bookName.isBlank() || rec.studentId.isBlank() || isLegacySample) {
                    if (rec.id.isNotBlank()) removedIds.add(rec.id)
                    continue
                }
                list.add(rec)
            }
            val deduped = list.distinctBy { it.id }.sortedByDescending { it.endDate }
            if (hadCorruptItems || removedIds.isNotEmpty() || deduped.size != list.size) {
                saveRecordsToLocalPrefsOnly(context, classId, deduped)
                if (classId.isNotBlank() && classId != "default" && removedIds.isNotEmpty()) {
                    deleteRecordDocsFromFirestore(context, classId, removedIds)
                }
            }
            deduped
        } catch (e: Exception) {
            Log.e(TAG, "Corrupted local reading records cache for $classId, resetting cache cleanly", e)
            synchronized(prefsLock) {
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .remove("$KEY_RECORDS_PREFIX$classId")
                    .apply()
            }
            emptyList()
        }
    }

    /**
     * Okuma Geçmişi Kayıtlarını Kaydet
     */
    fun saveReadingRecords(context: Context, classId: String, records: List<ReadingRecord>) {
        val sorted = records.distinctBy { it.id }.sortedByDescending { it.endDate }
        saveRecordsToLocalPrefsOnly(context, classId, sorted)
        try {
            SmartBoardHelper.notifyDataChanged(context, classId)
        } catch (_: Exception) {}

        syncScope.launch {
            uploadRecordsToFirestore(context, classId, sorted)
        }
        scheduleReadingSummarySync(context, classId, sorted)
        scheduleStudentReadingSummariesSync(context, classId, sorted)
    }

    /**
     * Okuma geçmişini yerelde güncelleyip Firestore'a YALNIZCA yeni/değişen kayıt(ları) yazar.
     * Tam yetkili öğretmen önbelleği henüz senkronlanmadıysa özet belgeleri kısmi listeyle
     * üzerine yazmaz; yazım/silme sonrası yalnızca etkilenen öğrencileri sunucu SSOT'tan onarır.
     */
    private fun saveReadingRecordsDelta(
        context: Context,
        classId: String,
        allRecords: List<ReadingRecord>,
        changedRecords: List<ReadingRecord>,
        affectedStudentIds: Set<String>? = null,
        deletedRecordIds: Set<String> = emptySet(),
        summaryDeltaCount: Int = 0,
        summaryDeltaPages: Int = 0
    ) {
        val appCtx = context.applicationContext ?: context
        val sorted = allRecords.distinctBy { it.id }.sortedByDescending { it.endDate }
        saveRecordsToLocalPrefsOnly(appCtx, classId, sorted)
        try {
            SmartBoardHelper.notifyDataChanged(appCtx, classId)
        } catch (_: Exception) {}

        val isParentRole = isLocalParentRole(appCtx)
        val hasFullAuthoritative = hasAuthoritativeFullReadingCache(
            isParentRole = isParentRole,
            isLiveCloudSynced = isLiveCloudReadingSynced(classId),
            isTeacherFullScope = isTeacherFullReadingScope(appCtx, classId)
        )
        val studentTargets = affectedStudentIds?.takeIf { it.isNotEmpty() }
            ?: changedRecords.mapNotNull { it.studentId.trim().takeIf(String::isNotBlank) }.toSet().takeIf { it.isNotEmpty() }

        if (changedRecords.isNotEmpty()) {
            addPendingSyncIds(appCtx, KEY_PENDING_RECORD_SYNC_PREFIX, classId, changedRecords.map { it.id })
        }

        if (hasFullAuthoritative) {
            if (changedRecords.isNotEmpty()) {
                uploadRecordsToFirestore(appCtx, classId, changedRecords)
            }
            if (deletedRecordIds.isNotEmpty()) {
                deleteRecordDocsFromFirestore(appCtx, classId, deletedRecordIds)
            }
            scheduleReadingSummarySync(appCtx, classId, sorted)
            scheduleStudentReadingSummariesSync(appCtx, classId, sorted, studentTargets)
        } else {
            // Kısmi/soğuk önbellekte mevcut genel toplamı koru (sadece varsa delta kadar güncelle)
            if (summaryDeltaCount != 0) {
                val cachedCount = synchronized(prefsLock) {
                    appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .getInt("$KEY_READING_SUMMARY_COUNT_PREFIX$classId", -1)
                }
                if (cachedCount >= 0) {
                    saveReadingSummaryCountLocal(appCtx, classId, (cachedCount + summaryDeltaCount).coerceAtLeast(0))
                }
            }
            if (classId.isNotBlank() && classId != "default" && (changedRecords.isNotEmpty() || deletedRecordIds.isNotEmpty())) {
                syncScope.launch {
                    var uploadOk = true
                    var deleteOk = true
                    if (changedRecords.isNotEmpty()) {
                        uploadOk = uploadRecordsToFirestoreSuspend(appCtx, classId, changedRecords)
                    }
                    if (deletedRecordIds.isNotEmpty()) {
                        deleteOk = deleteRecordDocsFromFirestoreSuspend(appCtx, classId, deletedRecordIds)
                    }
                    if (!isParentRole && uploadOk && deleteOk) {
                        reconcileReadingSummariesAfterMutation(
                            appCtx = appCtx,
                            classId = classId,
                            affectedStudentIds = studentTargets.orEmpty(),
                            summaryDeltaCount = summaryDeltaCount,
                            summaryDeltaPages = summaryDeltaPages
                        )
                    }
                }
            }
        }
    }

    /**
     * Yeni Kitap Ekle (Öğretmen tarafından eklenen gerçek kitap olarak işaretlenir)
     */
    fun addBook(
        context: Context,
        classRoomId: String,
        name: String,
        author: String = "",
        pageCount: Int = 0,
        registrationNo: Int = 0,
        initialStudentId: String? = null,
        initialStudentName: String? = null,
        assignmentDate: String? = null
    ): Book {
        val books = loadBooks(context, classRoomId).toMutableList()
        val regNo = if (registrationNo > 0) registrationNo else findNextAvailableRegistrationNo(books)

        val assignDateMs = if (!assignmentDate.isNullOrBlank()) {
            try {
                java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale("tr")).parse(assignmentDate)?.time ?: System.currentTimeMillis()
            } catch (_: Exception) { System.currentTimeMillis() }
        } else System.currentTimeMillis()

        val assignments = mutableListOf<ActiveAssignment>()
        if (!initialStudentId.isNullOrBlank() && !initialStudentName.isNullOrBlank()) {
            assignments.add(
                ActiveAssignment(
                    studentId = initialStudentId,
                    studentName = initialStudentName,
                    assignmentDate = assignDateMs
                )
            )
        }

        val newBookId = UUID.randomUUID().toString()
        markBookAsUserAdded(context, classRoomId, newBookId)

        val newBook = normalizeBookState(
            Book(
                id = newBookId,
                registrationNo = regNo,
                name = name.trim(),
                author = author.trim(),
                pageCount = pageCount,
                status = if (assignments.isNotEmpty()) "Okunuyor" else "Rafta",
                activeAssignments = assignments,
                currentStudentId = initialStudentId,
                currentStudentName = initialStudentName,
                assignmentDate = if (assignments.isNotEmpty()) assignDateMs else null,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
        books.add(newBook)
        books.sortBy { it.registrationNo }
        saveBooksDelta(context, classRoomId, books, listOf(newBook))
        return newBook
    }

    /**
     * Kitap Güncelle
     */
    fun updateBook(context: Context, classRoomId: String, book: Book) {
        markBookAsUserAdded(context, classRoomId, book.id)
        val books = loadBooks(context, classRoomId).toMutableList()
        val idx = books.indexOfFirst { it.id == book.id }
        if (idx != -1) {
            val updated = normalizeBookState(book.copy(updatedAt = System.currentTimeMillis()))
            books[idx] = updated
            books.sortBy { it.registrationNo }
            saveBooksDelta(context, classRoomId, books, listOf(updated))
        }
    }

    data class BookDeletionSummary(
        val deletedBookName: String,
        val deletedRecordsCount: Int,
        val revokedStarsCount: Int,
        val affectedStudentsCount: Int
    )

    data class ReadingHistoryDeletionSummary(
        val deletedRecordsCount: Int,
        val revokedStarsCount: Int,
        val affectedStudentsCount: Int,
        val cancelledActiveLoansCount: Int = 0
    )

    data class LibraryCleanupReport(
        val removedBooksCount: Int,
        val removedRecordsCount: Int,
        val fixedGhostLoansCount: Int,
        val revokedStarsCount: Int,
        val resequencedBooksCount: Int = 0
    ) {
        val hasChanges: Boolean
            get() = removedBooksCount > 0 || removedRecordsCount > 0 || fixedGhostLoansCount > 0 || revokedStarsCount > 0 || resequencedBooksCount > 0
    }

    /**
     * Kitap Sil ve İlgili Okuma Geçmişi ile Kazanılan Yıldızları Temizle (Cascade / Kademeli Silme)
     */
    fun deleteBook(context: Context, classRoomId: String, bookId: String): BookDeletionSummary {
        val books = loadBooks(context, classRoomId).toMutableList()
        val book = books.firstOrNull { it.id == bookId }
        val bookName = book?.name ?: "Kitap"
        books.removeAll { it.id == bookId }
        saveBooksDelta(context, classRoomId, books, emptyList())

        // 2. Bu kitaba ait tüm tamamlanmış okuma kayıtlarını (ReadingRecord) bul ve sil
        val records = loadReadingRecords(context, classRoomId).toMutableList()
        val relatedRecords = records.filter {
            it.bookId == bookId || (book != null && it.bookName.trim().equals(bookName.trim(), ignoreCase = true))
        }
        val relatedRecordIds = relatedRecords.map { it.id }.toSet()
        val deletedRecordStudentIds = relatedRecords.mapNotNull { it.studentId.trim().takeIf(String::isNotBlank) }.toSet()
        val deletedPages = relatedRecords.sumOf { it.pageCount.coerceAtLeast(0) }
        records.removeAll { it.id in relatedRecordIds }
        saveReadingRecordsDelta(
            context = context,
            classId = classRoomId,
            allRecords = records,
            changedRecords = emptyList(),
            affectedStudentIds = deletedRecordStudentIds,
            deletedRecordIds = relatedRecordIds,
            summaryDeltaCount = -relatedRecords.size,
            summaryDeltaPages = -deletedPages
        )

        if (classRoomId.isNotBlank() && classRoomId != "default") {
            deleteBookDocsFromFirestore(context, classRoomId, setOf(bookId))
        }

        // 3. Yıldızlar Sınıfı kayıtlarından (StarRewardRecord) bu kitaba ait okuma yıldızlarını sil
        val starRecords = StarRewardPersistenceHelper.loadStarRecords(context, classRoomId)
        val starIdsToRemove = mutableSetOf<String>()
        var revokedStars = 0
        val affectedStudentIds = mutableSetOf<String>()

        relatedRecords.forEach { rec ->
            affectedStudentIds.add(rec.studentId)
            val stars = rec.earnedStars.coerceAtLeast(0)
            revokedStars += stars

            if (stars > 0) {
                val matchingStar = starRecords.firstOrNull { sr ->
                    !starIdsToRemove.contains(sr.id) &&
                    sr.studentId == rec.studentId &&
                    sr.categoryId == "cat_kitap_kurdu" &&
                    (sr.note.contains(bookName, ignoreCase = true) || Math.abs(sr.timestamp - rec.endDate) < 60000L)
                }
                if (matchingStar != null) {
                    starIdsToRemove.add(matchingStar.id)
                }
            }
        }

        starRecords.filter { sr ->
            !starIdsToRemove.contains(sr.id) &&
            sr.categoryId == "cat_kitap_kurdu" &&
            sr.note.contains(bookName, ignoreCase = true)
        }.forEach { sr ->
            starIdsToRemove.add(sr.id)
        }

        if (starIdsToRemove.isNotEmpty()) {
            StarRewardPersistenceHelper.deleteRecordsByIds(context, classRoomId, starIdsToRemove)
        }

        return BookDeletionSummary(
            deletedBookName = bookName,
            deletedRecordsCount = relatedRecords.size,
            revokedStarsCount = revokedStars,
            affectedStudentsCount = affectedStudentIds.size
        )
    }

    /**
     * Çoklu Kitap Silme (Öğretmenin seçtiği birden fazla kitabı ve bağlı kayıtlarını tek seferde temizler)
     */
    fun deleteBooksBatch(context: Context, classRoomId: String, bookIds: Set<String>): BookDeletionSummary {
        if (bookIds.isEmpty()) return BookDeletionSummary("", 0, 0, 0)
        var totalRecords = 0
        var totalStars = 0
        val affectedStudents = mutableSetOf<String>()
        var firstBookName = ""

        val currentRecords = loadReadingRecords(context, classRoomId)
        currentRecords.filter { it.bookId in bookIds }.forEach { affectedStudents.add(it.studentId) }

        bookIds.forEachIndexed { idx, id ->
            val summary = deleteBook(context, classRoomId, id)
            if (idx == 0) firstBookName = summary.deletedBookName
            totalRecords += summary.deletedRecordsCount
            totalStars += summary.revokedStarsCount
        }

        return BookDeletionSummary(
            deletedBookName = if (bookIds.size == 1) firstBookName else "${bookIds.size} Kitap",
            deletedRecordsCount = totalRecords,
            revokedStarsCount = totalStars,
            affectedStudentsCount = affectedStudents.size
        )
    }

    /**
     * Tüm Kitaplık Listesini Tek Seferde Kalıcı Olarak Sil (Kitaplar, Aktif Ödünçler, Okuma Kayıtları ve Kitap Kurdu Yıldızları)
     */
    fun deleteAllBooks(context: Context, classRoomId: String): BookDeletionSummary {
        val books = loadBooks(context, classRoomId)
        val records = loadReadingRecords(context, classRoomId)
        val starRecords = StarRewardPersistenceHelper.loadStarRecords(context, classRoomId)

        val readingStarIds = starRecords.filter { it.categoryId == "cat_kitap_kurdu" }.map { it.id }.toSet()
        val revokedStars = starRecords.filter { it.id in readingStarIds }.sumOf { it.starCount }
            .coerceAtLeast(records.sumOf { it.earnedStars.coerceAtLeast(0) })
        val affectedStudents = records.map { it.studentId }.toSet().size

        // 1. Yerel tercihleri sıfırla (boş dizi yazarak senkron durumunu koru)
        WebDataMigrationHelper.onExplicitLibraryClear(context, classRoomId)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("$KEY_BOOKS_PREFIX$classRoomId", "[]")
            .putString("$KEY_RECORDS_PREFIX$classRoomId", "[]")
            .putBoolean("$KEY_RECORDS_TEACHER_FULL_PREFIX$classRoomId", true)
            .remove("$KEY_USER_ADDED_IDS_PREFIX$classRoomId")
            .apply()
        liveCloudBooksSyncedClasses[classRoomId] = true
        liveCloudReadingSyncedClasses[classRoomId] = true

        // 2. İlgili Kitap Kurdu yıldızlarını yerelden ve Firestore'dan temizle
        if (readingStarIds.isNotEmpty()) {
            StarRewardPersistenceHelper.deleteRecordsByIds(context, classRoomId, readingStarIds)
        }
        StarRewardPersistenceHelper.deleteRecordsByCategory(context, classRoomId, "cat_kitap_kurdu")

        // 3. Firestore'daki tüm library_books ve reading_records belgelerini sorgulayarak topluca sil
        if (classRoomId.isNotBlank() && classRoomId != "default") {
            deleteAllCollectionDocsFromFirestore(context, classRoomId, "library_books", books.map { it.id }.toSet())
            deleteAllCollectionDocsFromFirestore(context, classRoomId, "reading_records", records.map { it.id }.toSet())
            scheduleBooksCatalogSummarySync(context, classRoomId, emptyList())
            scheduleReadingSummarySync(context, classRoomId, emptyList())
            val clearedStudentIds = records.mapNotNull { it.studentId.trim().takeIf(String::isNotBlank) }.toSet()
            if (clearedStudentIds.isNotEmpty()) {
                scheduleStudentReadingSummariesSync(context, classRoomId, emptyList(), clearedStudentIds)
            }
        }

        return BookDeletionSummary(
            deletedBookName = "${books.size} Kitap",
            deletedRecordsCount = records.size,
            revokedStarsCount = revokedStars,
            affectedStudentsCount = affectedStudents
        )
    }

    /**
     * Tüm Sınıfın Okuma Geçmişini Güvenlikli Olarak Sıfırla (Okuma Kayıtları + Kitap Kurdu Yıldızları)
     * Kitaplıktaki kitap envanteri korunur; isteğe bağlı olarak aktif ödünç kayıtları da rafa döndürülür.
     */
    fun deleteAllReadingRecords(
        context: Context,
        classRoomId: String,
        alsoCancelActiveLoans: Boolean = false
    ): ReadingHistoryDeletionSummary {
        val records = loadReadingRecords(context, classRoomId)
        val starRecords = StarRewardPersistenceHelper.loadStarRecords(context, classRoomId)
        val readingStarIds = starRecords.filter { it.categoryId == "cat_kitap_kurdu" }.map { it.id }.toSet()
        val revokedStars = starRecords.filter { it.id in readingStarIds }.sumOf { it.starCount }
            .coerceAtLeast(records.sumOf { it.earnedStars.coerceAtLeast(0) })
        val affectedStudents = records.map { it.studentId }.toSet().size

        // 1. Yerel okuma kayıtlarını sıfırla
        WebDataMigrationHelper.onExplicitReadingRecordsClear(context, classRoomId)
        saveRecordsToLocalPrefsOnly(context, classRoomId, emptyList())
        setTeacherFullReadingScope(context, classRoomId, true)
        liveCloudReadingSyncedClasses[classRoomId] = true

        // 2. Kitap Kurdu yıldızlarını yerelden ve Firestore'dan temizle
        if (readingStarIds.isNotEmpty()) {
            StarRewardPersistenceHelper.deleteRecordsByIds(context, classRoomId, readingStarIds)
        }
        StarRewardPersistenceHelper.deleteRecordsByCategory(context, classRoomId, "cat_kitap_kurdu")

        // 3. Firestore reading_records koleksiyonundaki tüm belgeleri temizle
        if (classRoomId.isNotBlank() && classRoomId != "default") {
            deleteAllCollectionDocsFromFirestore(context, classRoomId, "reading_records", records.map { it.id }.toSet())
            scheduleReadingSummarySync(context, classRoomId, emptyList())
            val clearedStudentIds = records.mapNotNull { it.studentId.trim().takeIf(String::isNotBlank) }.toSet()
            if (clearedStudentIds.isNotEmpty()) {
                scheduleStudentReadingSummariesSync(context, classRoomId, emptyList(), clearedStudentIds)
            }
        }

        // 4. İsteğe bağlı olarak aktif okunmakta olan ödünçleri rafa döndür
        var cancelledLoans = 0
        if (alsoCancelActiveLoans) {
            val currentBooks = loadBooks(context, classRoomId)
            val changedBooks = mutableListOf<Book>()
            val updatedBooks = currentBooks.map { book ->
                if (book.activeAssignments.isNotEmpty()) {
                    cancelledLoans += book.activeAssignments.size
                    normalizeBookState(
                        book.copy(
                            status = "Rafta",
                            activeAssignments = emptyList(),
                            currentStudentId = null,
                            currentStudentName = null,
                            assignmentDate = null,
                            updatedAt = System.currentTimeMillis()
                        )
                    ).also { changedBooks.add(it) }
                } else book
            }
            if (changedBooks.isNotEmpty()) {
                saveBooksDelta(context, classRoomId, updatedBooks, changedBooks)
            }
        }

        return ReadingHistoryDeletionSummary(
            deletedRecordsCount = records.size,
            revokedStarsCount = revokedStars,
            affectedStudentsCount = affectedStudents,
            cancelledActiveLoansCount = cancelledLoans
        )
    }

    /**
     * Kitaplıktaki eski, sahte/sanal, mükerrer kitapları, silinmiş öğrencilere ait askıda kalmış ödünçleri
     * ve karşılığı olmayan okuma kayıtlarını otomatik temizler ve senkronize eder.
     */
    fun cleanupStaleAndOrphanedLibraryData(
        context: Context,
        classId: String,
        validStudents: List<Student>,
        resequenceNumbers: Boolean = false
    ): LibraryCleanupReport {
        if (classId.isBlank() || classId == "default") {
            return LibraryCleanupReport(0, 0, 0, 0, 0)
        }

        val appCtx = context.applicationContext ?: context
        val validStudentIds = validStudents.map { it.id }.toSet()
        val knownUserIds = getUserAddedBookIds(appCtx, classId)
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val isParentRole = isLocalParentRole(appCtx)
        val hasPendingBookSync = getPendingSyncIds(appCtx, KEY_PENDING_BOOK_SYNC_PREFIX, classId).isNotEmpty()
        val hasPendingRecordSync = getPendingSyncIds(appCtx, KEY_PENDING_RECORD_SYNC_PREFIX, classId).isNotEmpty()
        val libraryAuthoritativeSynced = shouldPruneOrphanBookRecords(
            classId = classId,
            isParentRole = isParentRole,
            isLiveCloudBooksSynced = isLiveCloudBooksSynced(classId),
            hasPendingBookSync = hasPendingBookSync
        )
        val recordsAuthoritativeSynced = shouldPruneOrphanReadingStars(
            classId = classId,
            isParentRole = isParentRole,
            isLiveCloudReadingSynced = isLiveCloudReadingSynced(classId),
            isTeacherFullReadingScope = isTeacherFullReadingScope(appCtx, classId),
            hasPendingRecordSync = hasPendingRecordSync
        )

        // 1. Ham kitapları incele
        val rawBooksJson = prefs.getString("$KEY_BOOKS_PREFIX$classId", null)
        val rawBooks = mutableListOf<Pair<Book, Boolean>>()
        if (!rawBooksJson.isNullOrBlank()) {
            try {
                val arr = JSONArray(rawBooksJson)
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    rawBooks.add(deserializeBook(obj, i + 1) to obj.optBoolean("userCreated", false))
                }
            } catch (_: Exception) {}
        }

        var removedBooksCount = 0
        var fixedGhostLoansCount = 0
        var resequencedCount = 0
        val bookIdsToDeleteFromCloud = mutableSetOf<String>()
        val changedBookIds = mutableSetOf<String>()
        val keptBooks = mutableListOf<Book>()
        val seenNames = mutableSetOf<String>()

        val sortedCandidates = rawBooks.sortedWith(
            compareByDescending<Pair<Book, Boolean>> { it.second || knownUserIds.contains(it.first.id) }
                .thenByDescending { it.first.activeAssignments.isNotEmpty() }
                .thenByDescending { it.first.updatedAt }
        )

        for ((book, userCreated) in sortedCandidates) {
            if (isVirtualOrCorruptBook(book, userCreated, knownUserIds)) {
                removedBooksCount++
                bookIdsToDeleteFromCloud.add(book.id)
                continue
            }
            val normName = TurkishTextHelper.toTurkishUpperCase(book.name.trim())
            if (!seenNames.add(normName)) {
                removedBooksCount++
                bookIdsToDeleteFromCloud.add(book.id)
                continue
            }

            val normalized = normalizeBookState(book, if (validStudentIds.isNotEmpty()) validStudentIds else null)
            if (normalized.status != book.status ||
                normalized.activeAssignments.size != book.activeAssignments.size ||
                normalized.currentStudentId != book.currentStudentId
            ) {
                fixedGhostLoansCount++
                changedBookIds.add(normalized.id)
            }
            keptBooks.add(normalized)
        }

        var finalBooks = keptBooks.sortedBy { it.registrationNo }
        if (resequenceNumbers) {
            finalBooks = finalBooks.mapIndexed { index, b ->
                val targetNo = index + 1
                if (b.registrationNo != targetNo) {
                    resequencedCount++
                    changedBookIds.add(b.id)
                    b.copy(registrationNo = targetNo, updatedAt = System.currentTimeMillis())
                } else b
            }
        }

        // 2. Okuma kayıtlarını incele: Silinmiş kitaplara, sanal kitaplara veya silinmiş öğrencilere ait kayıtları temizle
        val validBookIds = finalBooks.map { it.id }.toSet()
        val validBookNamesUpper = finalBooks.map { TurkishTextHelper.toTurkishUpperCase(it.name.trim()) }.toSet()

        val rawRecords = loadReadingRecords(context, classId)
        val keptRecords = mutableListOf<ReadingRecord>()
        val changedRecords = mutableListOf<ReadingRecord>()
        val removedRecords = mutableListOf<ReadingRecord>()
        val recordIdsToDeleteFromCloud = mutableSetOf<String>()

        for (rec in rawRecords) {
            val upperBookName = TurkishTextHelper.toTurkishUpperCase(rec.bookName.trim())
            val isCorruptRecord = rec.id.isBlank() || rec.bookName.isBlank() || rec.studentId.isBlank()
            val isSampleBook = upperBookName in LEGACY_SAMPLE_BOOK_NAMES_UPPER && upperBookName !in validBookNamesUpper
            val isStudentInvalid = validStudentIds.isNotEmpty() && rec.studentId !in validStudentIds
            val isBookOrphaned = libraryAuthoritativeSynced &&
                rec.bookId !in validBookIds &&
                upperBookName !in validBookNamesUpper

            if (isCorruptRecord || isSampleBook || isStudentInvalid || isBookOrphaned) {
                removedRecords.add(rec)
                if (rec.id.isNotBlank()) recordIdsToDeleteFromCloud.add(rec.id)
            } else {
                // Öğrenci adını güncel sınıf listesinden senkronize et
                val matchedStudent = validStudents.firstOrNull { it.id == rec.studentId }
                val updatedRec = if (matchedStudent != null && (rec.studentName != matchedStudent.fullName || rec.studentNumber != matchedStudent.studentNumber)) {
                    rec.copy(studentName = matchedStudent.fullName, studentNumber = matchedStudent.studentNumber)
                        .also { changedRecords.add(it) }
                } else rec
                keptRecords.add(updatedRec)
            }
        }

        // 3. Silinen okuma kayıtlarına, sanal kitaplara veya karşılıksız kalan okuma işlemlerine ait Kitap Kurdu yıldızlarını temizle
        var revokedStarsCount = 0
        val starRecords = StarRewardPersistenceHelper.loadStarRecords(context, classId)
        if (starRecords.isNotEmpty()) {
            val starIdsToRemove = mutableSetOf<String>()

            removedRecords.forEach { rec ->
                val matching = starRecords.firstOrNull { sr ->
                    !starIdsToRemove.contains(sr.id) &&
                    sr.studentId == rec.studentId &&
                    sr.categoryId == "cat_kitap_kurdu" &&
                    (sr.note.contains(rec.bookName, ignoreCase = true) || kotlin.math.abs(sr.timestamp - rec.endDate) < 60000L)
                }
                if (matching != null) {
                    starIdsToRemove.add(matching.id)
                    revokedStarsCount += matching.starCount
                }
            }

            // Okuma geçmişi sunucu SSOT ile tam olarak senkronlandıysa ve hala karşılığı olmayan cat_kitap_kurdu yıldızları varsa temizle
            if (recordsAuthoritativeSynced) {
                starRecords.filter { sr ->
                    !starIdsToRemove.contains(sr.id) && sr.categoryId == "cat_kitap_kurdu"
                }.forEach { sr ->
                    val hasMatchingRecord = keptRecords.any { rec ->
                        rec.studentId == sr.studentId &&
                            (sr.note.contains(rec.bookName, ignoreCase = true) || kotlin.math.abs(sr.timestamp - rec.endDate) < 60000L)
                    }
                    if (!hasMatchingRecord) {
                        starIdsToRemove.add(sr.id)
                        revokedStarsCount += sr.starCount
                    }
                }
            }

            // Sanal kitap adlarını içeren tüm eski Kitap Kurdu yıldızlarını da temizle
            starRecords.filter { sr ->
                !starIdsToRemove.contains(sr.id) &&
                sr.categoryId == "cat_kitap_kurdu" &&
                LEGACY_SAMPLE_BOOK_NAMES_UPPER.any { sample ->
                    sample !in validBookNamesUpper && TurkishTextHelper.toTurkishUpperCase(sr.note).contains(sample)
                }
            }.forEach { sr ->
                starIdsToRemove.add(sr.id)
                revokedStarsCount += sr.starCount
            }

            if (starIdsToRemove.isNotEmpty()) {
                StarRewardPersistenceHelper.deleteRecordsByIds(context, classId, starIdsToRemove)
            }
        }

        if (removedBooksCount > 0 || fixedGhostLoansCount > 0 || resequencedCount > 0) {
            val changedBooksOnly = finalBooks.filter { it.id in changedBookIds }
            saveBooksDelta(context, classId, finalBooks, changedBooksOnly)
        }
        if (bookIdsToDeleteFromCloud.isNotEmpty()) {
            deleteBookDocsFromFirestore(context, classId, bookIdsToDeleteFromCloud)
        }
        if (removedRecords.isNotEmpty() || keptRecords.size != rawRecords.size || changedRecords.isNotEmpty()) {
            val cleanupStudentIds = (removedRecords + changedRecords)
                .mapNotNull { it.studentId.trim().takeIf(String::isNotBlank) }
                .toSet()
            val removedPages = removedRecords.sumOf { it.pageCount.coerceAtLeast(0) }
            saveReadingRecordsDelta(
                context = context,
                classId = classId,
                allRecords = keptRecords,
                changedRecords = changedRecords,
                affectedStudentIds = cleanupStudentIds,
                deletedRecordIds = recordIdsToDeleteFromCloud,
                summaryDeltaCount = -removedRecords.size,
                summaryDeltaPages = -removedPages
            )
        } else if (recordIdsToDeleteFromCloud.isNotEmpty()) {
            deleteRecordDocsFromFirestore(context, classId, recordIdsToDeleteFromCloud)
        }

        return LibraryCleanupReport(
            removedBooksCount = removedBooksCount,
            removedRecordsCount = removedRecords.size,
            fixedGhostLoansCount = fixedGhostLoansCount,
            revokedStarsCount = revokedStarsCount,
            resequencedBooksCount = resequencedCount
        )
    }

    /**
     * Okuma Kaydı Sil ve İlgili Kitap Kurdu Yıldızını Geri Al
     */
    fun deleteReadingRecord(context: Context, classRoomId: String, recordId: String): Int {
        val records = loadReadingRecords(context, classRoomId).toMutableList()
        val record = records.firstOrNull { it.id == recordId }
        records.removeAll { it.id == recordId }
        val affectedIds = record?.studentId?.trim()?.takeIf { it.isNotBlank() }?.let { setOf(it) }
        val deletedPages = record?.pageCount?.coerceAtLeast(0) ?: 0
        saveReadingRecordsDelta(
            context = context,
            classId = classRoomId,
            allRecords = records,
            changedRecords = emptyList(),
            affectedStudentIds = affectedIds,
            deletedRecordIds = setOf(recordId),
            summaryDeltaCount = if (record != null) -1 else 0,
            summaryDeltaPages = -deletedPages
        )

        var revokedStars = 0
        if (record != null && record.earnedStars > 0) {
            revokedStars = record.earnedStars
            val starRecords = StarRewardPersistenceHelper.loadStarRecords(context, classRoomId)
            val matching = starRecords.firstOrNull { sr ->
                sr.studentId == record.studentId &&
                sr.categoryId == "cat_kitap_kurdu" &&
                (sr.note.contains(record.bookName, ignoreCase = true) || Math.abs(sr.timestamp - record.endDate) < 60000L)
            }
            if (matching != null) {
                StarRewardPersistenceHelper.deleteStarRecord(context, classRoomId, matching.id)
            }
        }
        return revokedStars
    }

    /**
     * Kitap Ödünç Verme (Tek Öğrenci / Çoklu Öğrenci desteği)
     */
    fun borrowBook(
        context: Context,
        classRoomId: String,
        bookId: String,
        studentId: String,
        studentName: String,
        date: String? = null
    ): List<Book> {
        val assignDateMs = if (!date.isNullOrBlank()) {
            try {
                java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale("tr")).parse(date)?.time ?: System.currentTimeMillis()
            } catch (_: Exception) { System.currentTimeMillis() }
        } else System.currentTimeMillis()

        val currentBooks = loadBooks(context, classRoomId).toMutableList()
        val index = currentBooks.indexOfFirst { it.id == bookId }
        if (index != -1) {
            val book = currentBooks[index]
            val newAssignments = book.activeAssignments.toMutableList()
            if (newAssignments.none { it.studentId == studentId }) {
                newAssignments.add(
                    ActiveAssignment(
                        studentId = studentId,
                        studentName = studentName,
                        assignmentDate = assignDateMs
                    )
                )
            }
            val updated = normalizeBookState(
                book.copy(
                    status = "Okunuyor",
                    activeAssignments = newAssignments,
                    currentStudentId = newAssignments.firstOrNull()?.studentId,
                    currentStudentName = newAssignments.firstOrNull()?.studentName,
                    assignmentDate = newAssignments.firstOrNull()?.assignmentDate ?: assignDateMs,
                    updatedAt = System.currentTimeMillis()
                )
            )
            currentBooks[index] = updated
            saveBooksDelta(context, classRoomId, currentBooks, listOf(updated))
        }
        return currentBooks
    }

    fun borrowBook(
        context: Context,
        classId: String,
        bookId: String,
        students: List<Student>,
        assignmentDate: Long = System.currentTimeMillis()
    ): List<Book> {
        val currentBooks = loadBooks(context, classId).toMutableList()
        val index = currentBooks.indexOfFirst { it.id == bookId }
        if (index != -1) {
            val book = currentBooks[index]
            val newAssignments = book.activeAssignments.toMutableList()
            students.forEach { s ->
                if (newAssignments.none { it.studentId == s.id }) {
                    newAssignments.add(
                        ActiveAssignment(
                            studentId = s.id,
                            studentName = s.fullName,
                            assignmentDate = assignmentDate
                        )
                    )
                }
            }
            val updated = normalizeBookState(
                book.copy(
                    status = "Okunuyor",
                    activeAssignments = newAssignments,
                    currentStudentId = newAssignments.firstOrNull()?.studentId,
                    currentStudentName = newAssignments.firstOrNull()?.studentName,
                    assignmentDate = newAssignments.firstOrNull()?.assignmentDate ?: assignmentDate,
                    updatedAt = System.currentTimeMillis()
                )
            )
            currentBooks[index] = updated
            saveBooksDelta(context, classId, currentBooks, listOf(updated))
        }
        return currentBooks
    }

    /**
     * Bir öğrencinin belirli bir kitabı daha önce kaç kez okuyup tamamladığını döndürür.
     * Hem kitap ID'sine hem de Türkçe büyük/küçük harf duyarsız kitap adına göre eşleştirme yapar.
     */
    fun countPreviousReadsForBook(
        records: List<ReadingRecord>,
        studentId: String,
        bookId: String? = null,
        bookName: String = ""
    ): Int {
        val cleanStudentId = studentId.trim()
        if (cleanStudentId.isBlank()) return 0
        val cleanBookId = bookId?.trim().orEmpty()
        val normalizedBookName = TurkishTextHelper.toTurkishUpperCase(bookName.trim())
        if (cleanBookId.isBlank() && normalizedBookName.isBlank()) return 0

        return records.count { rec ->
            if (rec.studentId.trim() != cleanStudentId) return@count false
            val idMatches = cleanBookId.isNotBlank() && rec.bookId.trim() == cleanBookId
            val nameMatches = normalizedBookName.isNotBlank() &&
                TurkishTextHelper.toTurkishUpperCase(rec.bookName.trim()) == normalizedBookName
            idMatches || nameMatches
        }
    }

    fun countPreviousReadsForBookWithSummary(
        summary: StudentReadingSummary?,
        records: List<ReadingRecord>,
        studentId: String,
        bookId: String? = null,
        bookName: String = ""
    ): Int {
        val loadedCount = countPreviousReadsForBook(records, studentId, bookId, bookName)
        if (summary == null || summary.studentId.trim() != studentId.trim()) return loadedCount
        val cleanBookId = bookId?.trim().orEmpty()
        val upperBookName = TurkishTextHelper.toTurkishUpperCase(bookName.trim())
        val byId = if (cleanBookId.isNotEmpty()) summary.readBookIdCounts[cleanBookId] ?: 0 else 0
        val byName = if (upperBookName.isNotEmpty()) summary.readBookNameCounts[upperBookName] ?: 0 else 0
        return maxOf(byId, byName, loadedCount)
    }

    /**
     * Bir öğrencinin ilgili kitabı daha önce en az bir kez tamamlayıp tamamlamadığını döndürür.
     * Kural: Çocuk sevdiği bir kitabı dilediği kadar tekrar okuyabilir; ancak Kitap Kurdu
     * yıldız ödülü her kitapta yalnızca İLK okumada verilir (2, 3, 4... okumalarda 0 ⭐).
     */
    fun hasStudentPreviouslyReadBook(
        records: List<ReadingRecord>,
        studentId: String,
        bookId: String? = null,
        bookName: String = ""
    ): Boolean = countPreviousReadsForBook(records, studentId, bookId, bookName) > 0

    fun hasStudentPreviouslyReadBookIncludingSummary(
        context: Context,
        classId: String,
        records: List<ReadingRecord>,
        studentId: String,
        bookId: String? = null,
        bookName: String = ""
    ): Boolean {
        val summary = loadStudentReadingSummary(context, classId, studentId)
        return countPreviousReadsForBookWithSummary(
            summary = summary,
            records = records,
            studentId = studentId,
            bookId = bookId,
            bookName = bookName
        ) > 0
    }

    /**
     * Kitap İade Alma & İlk Okumada Otomatik Motivasyon Yıldızı Verme.
     * Öğrenci bu kitabı daha önce en az 1 kez okuduysa iade ve okuma kaydı eklenir,
     * ancak tekrar okumaya yıldız ödülü verilmez (0 ⭐).
     */
    fun returnBook(
        context: Context,
        classRoomId: String,
        bookId: String,
        studentId: String,
        studentName: String? = null,
        startDate: Long = 0L,
        returnDate: Long = System.currentTimeMillis()
    ): Int {
        val currentBooks = loadBooks(context, classRoomId).toMutableList()
        val currentRecords = loadReadingRecords(context, classRoomId).toMutableList()
        var starsEarned = 0

        val bookIndex = currentBooks.indexOfFirst { it.id == bookId }
        if (bookIndex != -1) {
            val book = currentBooks[bookIndex]
            val matchingAssignment = book.activeAssignments.firstOrNull { it.studentId == studentId }
            val realStartDate = if (startDate > 0) startDate else (matchingAssignment?.assignmentDate ?: book.assignmentDate ?: (returnDate - 86400000L * 3))
            val realStudentName = studentName ?: matchingAssignment?.studentName ?: book.currentStudentName ?: "Öğrenci"

            val alreadyReadBefore = hasStudentPreviouslyReadBookIncludingSummary(
                context = context,
                classId = classRoomId,
                records = currentRecords,
                studentId = studentId,
                bookId = book.id,
                bookName = book.name
            )
            starsEarned = if (alreadyReadBefore) 0 else calculateReadingStars(book.pageCount)

            if (starsEarned > 0) {
                val starRecord = StarRewardRecord(
                    id = UUID.randomUUID().toString(),
                    classId = classRoomId,
                    studentId = studentId,
                    studentName = realStudentName,
                    studentNumber = "",
                    categoryId = "cat_kitap_kurdu",
                    categoryName = "Kitap Kurdu 📚",
                    starCount = starsEarned,
                    note = "${book.name} okundu (${book.pageCount} sayfa)",
                    isLuckyBonus = false,
                    timestamp = returnDate
                )
                StarRewardPersistenceHelper.addStarRecord(context, classRoomId, starRecord)
            }

            val readingRecord = ReadingRecord(
                id = UUID.randomUUID().toString(),
                bookId = book.id,
                bookName = book.name,
                pageCount = book.pageCount,
                studentId = studentId,
                studentName = realStudentName,
                studentNumber = "",
                startDate = realStartDate,
                endDate = returnDate,
                earnedStars = starsEarned,
                teacherUid = safeCurrentTeacherUid(),
                createdAt = System.currentTimeMillis()
            )
            currentRecords.add(0, readingRecord)
            saveReadingRecordsDelta(
                context = context,
                classId = classRoomId,
                allRecords = currentRecords,
                changedRecords = listOf(readingRecord),
                summaryDeltaCount = 1,
                summaryDeltaPages = readingRecord.pageCount.coerceAtLeast(0)
            )

            val remainingAssignments = book.activeAssignments.filter { it.studentId != studentId }
            val updatedBook = normalizeBookState(
                book.copy(
                    status = if (remainingAssignments.isEmpty()) "Rafta" else "Okunuyor",
                    activeAssignments = remainingAssignments,
                    currentStudentId = remainingAssignments.firstOrNull()?.studentId,
                    currentStudentName = remainingAssignments.firstOrNull()?.studentName,
                    assignmentDate = remainingAssignments.firstOrNull()?.assignmentDate,
                    updatedAt = System.currentTimeMillis()
                )
            )
            currentBooks[bookIndex] = updatedBook
            saveBooksDelta(context, classRoomId, currentBooks, listOf(updatedBook))
        }
        return starsEarned
    }

    /**
     * Kitap İade Alma & Otomatik Motivasyon Yıldızı Verme
     */
    fun returnBook(
        context: Context,
        classId: String,
        bookId: String,
        studentId: String,
        returnDate: Long = System.currentTimeMillis()
    ): Pair<List<Book>, List<ReadingRecord>> {
        returnBook(
            context = context,
            classRoomId = classId,
            bookId = bookId,
            studentId = studentId,
            returnDate = returnDate
        )
        return Pair(loadBooks(context, classId), loadReadingRecords(context, classId))
    }

    data class BatchReturnEntry(
        val studentId: String,
        val studentName: String,
        val studentNumber: String,
        val startDate: Long,
        val alreadyReadBefore: Boolean = false,
        val starsToAward: Int = 0
    )

    data class BatchReturnPlan(
        val entriesToReturn: List<BatchReturnEntry>,
        val remainingAssignments: List<ActiveAssignment>,
        val nextBookStatus: String,
        val starsPerStudent: Int,
        val totalStarsAwarded: Int,
        val repeatReadCount: Int = 0
    )

    data class BatchReturnResult(
        val returnedCount: Int,
        val starsPerStudent: Int,
        val totalStarsAwarded: Int,
        val remainingReaderCount: Int,
        val returnedStudentNames: List<String>,
        val repeatReadCount: Int = 0,
        val firstTimeReadCount: Int = returnedCount - repeatReadCount
    )

    /**
     * Bir kitabı seçili birden fazla öğrenciden (veya okuyan tüm öğrencilerden)
     * aynı iade tarihinde toplu olarak iade alma planını saf iş mantığıyla hesaplar.
     * Her öğrencinin kendi ödünç alma başlangıç tarihini korur ve daha önce bu kitabı
     * okuyan öğrencilere tekrar yıldız vermemek için 0 ⭐ olarak planlar.
     */
    fun buildBatchReturnPlan(
        book: Book,
        selectedStudentIds: Set<String>,
        studentsById: Map<String, Student> = emptyMap(),
        returnDate: Long = System.currentTimeMillis(),
        existingRecords: List<ReadingRecord> = emptyList(),
        studentSummariesById: Map<String, StudentReadingSummary> = emptyMap()
    ): BatchReturnPlan {
        val effectiveAssignments: List<ActiveAssignment> = when {
            book.activeAssignments.isNotEmpty() -> book.activeAssignments
            !book.currentStudentId.isNullOrBlank() -> listOf(
                ActiveAssignment(
                    studentId = book.currentStudentId,
                    studentName = book.currentStudentName ?: studentsById[book.currentStudentId]?.fullName ?: "Öğrenci",
                    assignmentDate = book.assignmentDate ?: (returnDate - 86400000L * 3)
                )
            )
            else -> emptyList()
        }

        val normalizedSelected = selectedStudentIds.filter { it.isNotBlank() }.toSet()
        val starsPerStudent = calculateReadingStars(book.pageCount)

        val entriesToReturn = effectiveAssignments
            .filter { it.studentId in normalizedSelected }
            .distinctBy { it.studentId }
            .map { assignment ->
                val student = studentsById[assignment.studentId]
                val resolvedStart = if (assignment.assignmentDate > 0L) {
                    assignment.assignmentDate
                } else {
                    book.assignmentDate ?: (returnDate - 86400000L * 3)
                }
                val alreadyReadBefore = countPreviousReadsForBookWithSummary(
                    summary = studentSummariesById[assignment.studentId],
                    records = existingRecords,
                    studentId = assignment.studentId,
                    bookId = book.id,
                    bookName = book.name
                ) > 0
                BatchReturnEntry(
                    studentId = assignment.studentId,
                    studentName = assignment.studentName.ifBlank { student?.fullName ?: "Öğrenci" },
                    studentNumber = student?.studentNumber.orEmpty(),
                    startDate = resolvedStart,
                    alreadyReadBefore = alreadyReadBefore,
                    starsToAward = if (alreadyReadBefore) 0 else starsPerStudent
                )
            }

        val returnedIds = entriesToReturn.map { it.studentId }.toSet()
        val remainingAssignments = effectiveAssignments.filterNot { it.studentId in returnedIds }
        val nextStatus = if (remainingAssignments.isEmpty()) "Rafta" else "Okunuyor"
        val repeatReadCount = entriesToReturn.count { it.alreadyReadBefore }
        val totalStarsAwarded = entriesToReturn.sumOf { it.starsToAward }

        return BatchReturnPlan(
            entriesToReturn = entriesToReturn,
            remainingAssignments = remainingAssignments,
            nextBookStatus = nextStatus,
            starsPerStudent = starsPerStudent,
            totalStarsAwarded = totalStarsAwarded,
            repeatReadCount = repeatReadCount
        )
    }

    /**
     * Seçili bir veya birden fazla öğrenciden kitabı tek işlemde iade alır,
     * her öğrenci için kendi başlangıç tarihini koruyarak okuma kaydı ekler ve yalnızca
     * ilk okumada yıldız ödülü verir (tekrar okumalarda 0 ⭐).
     */
    fun returnBookForStudents(
        context: Context,
        classRoomId: String,
        bookId: String,
        selectedStudentIds: Set<String>,
        students: List<Student> = emptyList(),
        returnDate: Long = System.currentTimeMillis()
    ): BatchReturnResult {
        val currentBooks = loadBooks(context, classRoomId).toMutableList()
        val bookIndex = currentBooks.indexOfFirst { it.id == bookId }
        if (bookIndex == -1 || selectedStudentIds.isEmpty()) {
            return BatchReturnResult(0, 0, 0, 0, emptyList())
        }

        val book = currentBooks[bookIndex]
        val currentRecords = loadReadingRecords(context, classRoomId).toMutableList()
        val studentsById = students.associateBy { it.id }
        val summariesById = selectedStudentIds
            .mapNotNull { sid -> loadStudentReadingSummary(context, classRoomId, sid)?.let { sid to it } }
            .toMap()
        val plan = buildBatchReturnPlan(
            book = book,
            selectedStudentIds = selectedStudentIds,
            studentsById = studentsById,
            returnDate = returnDate,
            existingRecords = currentRecords,
            studentSummariesById = summariesById
        )
        if (plan.entriesToReturn.isEmpty()) {
            return BatchReturnResult(0, plan.starsPerStudent, 0, plan.remainingAssignments.size, emptyList())
        }

        val teacherUid = safeCurrentTeacherUid()
        val nowMs = System.currentTimeMillis()

        val newlyAddedRecords = mutableListOf<ReadingRecord>()
        plan.entriesToReturn.forEachIndexed { index, entry ->
            if (entry.starsToAward > 0) {
                val starRecord = StarRewardRecord(
                    id = UUID.randomUUID().toString(),
                    classId = classRoomId,
                    studentId = entry.studentId,
                    studentName = entry.studentName,
                    studentNumber = entry.studentNumber,
                    categoryId = "cat_kitap_kurdu",
                    categoryName = "Kitap Kurdu 📚",
                    starCount = entry.starsToAward,
                    note = "${book.name} okundu (${book.pageCount} sayfa)",
                    isLuckyBonus = false,
                    timestamp = returnDate
                )
                StarRewardPersistenceHelper.addStarRecord(context, classRoomId, starRecord)
            }

            val readingRecord = ReadingRecord(
                id = UUID.randomUUID().toString(),
                bookId = book.id,
                bookName = book.name,
                pageCount = book.pageCount,
                studentId = entry.studentId,
                studentName = entry.studentName,
                studentNumber = entry.studentNumber,
                startDate = entry.startDate,
                endDate = returnDate,
                earnedStars = entry.starsToAward,
                teacherUid = teacherUid,
                createdAt = nowMs + index
            )
            currentRecords.add(0, readingRecord)
            newlyAddedRecords.add(readingRecord)
        }

        saveReadingRecordsDelta(
            context = context,
            classId = classRoomId,
            allRecords = currentRecords,
            changedRecords = newlyAddedRecords,
            summaryDeltaCount = newlyAddedRecords.size,
            summaryDeltaPages = newlyAddedRecords.sumOf { it.pageCount.coerceAtLeast(0) }
        )

        val updatedBook = normalizeBookState(
            book.copy(
                status = plan.nextBookStatus,
                activeAssignments = plan.remainingAssignments,
                currentStudentId = plan.remainingAssignments.firstOrNull()?.studentId,
                currentStudentName = plan.remainingAssignments.firstOrNull()?.studentName,
                assignmentDate = plan.remainingAssignments.firstOrNull()?.assignmentDate,
                updatedAt = nowMs
            )
        )
        currentBooks[bookIndex] = updatedBook
        saveBooksDelta(context, classRoomId, currentBooks, listOf(updatedBook))

        return BatchReturnResult(
            returnedCount = plan.entriesToReturn.size,
            starsPerStudent = plan.starsPerStudent,
            totalStarsAwarded = plan.totalStarsAwarded,
            remainingReaderCount = plan.remainingAssignments.size,
            returnedStudentNames = plan.entriesToReturn.map { it.studentName },
            repeatReadCount = plan.repeatReadCount,
            firstTimeReadCount = plan.entriesToReturn.size - plan.repeatReadCount
        )
    }

    /**
     * Teslimatı İptal Et (Öğrenci okumadan hemen iade ettiyse veya yanlış atandıysa)
     */
    fun cancelAssignment(
        context: Context,
        classId: String,
        bookId: String,
        studentId: String? = null
    ): List<Book> {
        val currentBooks = loadBooks(context, classId).toMutableList()
        val bookIndex = currentBooks.indexOfFirst { it.id == bookId }
        if (bookIndex != -1) {
            val book = currentBooks[bookIndex]
            val remainingAssignments = if (!studentId.isNullOrBlank()) {
                book.activeAssignments.filter { it.studentId != studentId }
            } else emptyList()

            val updatedBook = normalizeBookState(
                book.copy(
                    status = if (remainingAssignments.isEmpty()) "Rafta" else "Okunuyor",
                    activeAssignments = remainingAssignments,
                    currentStudentId = remainingAssignments.firstOrNull()?.studentId,
                    currentStudentName = remainingAssignments.firstOrNull()?.studentName,
                    assignmentDate = remainingAssignments.firstOrNull()?.assignmentDate,
                    updatedAt = System.currentTimeMillis()
                )
            )
            currentBooks[bookIndex] = updatedBook
            saveBooksDelta(context, classId, currentBooks, listOf(updatedBook))
        }
        return currentBooks
    }

    /**
     * "Tüm Sınıf Okudu" Toplu Eylemi.
     * Kitabı daha önce okumuş öğrencilerin okuma kaydı eklenir ancak tekrar yıldız verilmez (0 ⭐).
     */
    fun recordClassRead(
        context: Context,
        classId: String,
        bookId: String,
        students: List<Student>,
        readDate: Long = System.currentTimeMillis()
    ): List<ReadingRecord> {
        val books = loadBooks(context, classId)
        val book = books.firstOrNull { it.id == bookId } ?: return loadReadingRecords(context, classId)
        val currentRecords = loadReadingRecords(context, classId).toMutableList()
        val baseStars = calculateReadingStars(book.pageCount)

        val addedRecords = mutableListOf<ReadingRecord>()
        students.forEach { s ->
            val alreadyReadBefore = hasStudentPreviouslyReadBookIncludingSummary(
                context = context,
                classId = classId,
                records = currentRecords,
                studentId = s.id,
                bookId = book.id,
                bookName = book.name
            )
            val earnedStarsForStudent = if (alreadyReadBefore) 0 else baseStars

            if (earnedStarsForStudent > 0) {
                val starRecord = StarRewardRecord(
                    id = UUID.randomUUID().toString(),
                    classId = classId,
                    studentId = s.id,
                    studentName = s.fullName,
                    studentNumber = s.studentNumber,
                    categoryId = "cat_kitap_kurdu",
                    categoryName = "Kitap Kurdu 📚",
                    starCount = earnedStarsForStudent,
                    note = "${book.name} (Ortak Sınıf Okuması)",
                    isLuckyBonus = false,
                    timestamp = readDate
                )
                StarRewardPersistenceHelper.addStarRecord(context, classId, starRecord)
            }

            val rec = ReadingRecord(
                id = UUID.randomUUID().toString(),
                bookId = book.id,
                bookName = book.name,
                pageCount = book.pageCount,
                studentId = s.id,
                studentName = s.fullName,
                studentNumber = s.studentNumber,
                startDate = readDate - 86400000L * 7,
                endDate = readDate,
                earnedStars = earnedStarsForStudent,
                teacherUid = safeCurrentTeacherUid(),
                createdAt = System.currentTimeMillis()
            )
            currentRecords.add(0, rec)
            addedRecords.add(rec)
        }
        saveReadingRecordsDelta(
            context = context,
            classId = classId,
            allRecords = currentRecords,
            changedRecords = addedRecords,
            summaryDeltaCount = addedRecords.size,
            summaryDeltaPages = addedRecords.sumOf { it.pageCount.coerceAtLeast(0) }
        )
        return currentRecords
    }

    fun recordBatchClassReading(
        context: Context,
        classRoomId: String,
        book: Book,
        students: List<Student>,
        date: String? = null
    ): Int {
        val dateMs = if (!date.isNullOrBlank()) {
            try {
                java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale("tr")).parse(date)?.time ?: System.currentTimeMillis()
            } catch (_: Exception) { System.currentTimeMillis() }
        } else System.currentTimeMillis()
        val records = recordClassRead(context, classRoomId, book.id, students, dateMs)
        return records.take(students.size).sumOf { it.earnedStars }
    }

    private fun serializeBook(book: Book, userCreated: Boolean = true): JSONObject {
        val assignArray = JSONArray()
        book.activeAssignments.forEach { a ->
            val aObj = JSONObject().apply {
                put("studentId", a.studentId)
                put("studentName", a.studentName)
                put("assignmentDate", a.assignmentDate)
            }
            assignArray.put(aObj)
        }
        return JSONObject().apply {
            put("id", book.id)
            put("registrationNo", book.registrationNo)
            put("name", book.name)
            put("author", book.author)
            put("pageCount", book.pageCount)
            put("status", book.status)
            put("activeAssignments", assignArray)
            put("userCreated", userCreated)
            book.currentStudentId?.let { put("currentStudentId", it) }
            book.currentStudentName?.let { put("currentStudentName", it) }
            book.assignmentDate?.let { put("assignmentDate", it) }
            put("createdAt", book.createdAt)
            put("updatedAt", book.updatedAt)
        }
    }

    internal fun deserializeBook(obj: JSONObject, defaultRegNo: Int = 1, fallbackId: String? = null): Book {
        val nowMs = System.currentTimeMillis()
        val assignmentsList = mutableListOf<ActiveAssignment>()
        val assignArray = obj.optJSONArray("activeAssignments")
        if (assignArray != null) {
            for (j in 0 until assignArray.length()) {
                val aObj = assignArray.optJSONObject(j) ?: continue
                val sId = safeOptString(aObj, "studentId", "").trim()
                val sName = safeOptString(aObj, "studentName", "").trim()
                val rawDate = aObj.optLong("assignmentDate", nowMs)
                if (sId.isNotEmpty() && sName.isNotEmpty()) {
                    assignmentsList.add(
                        ActiveAssignment(
                            studentId = sId,
                            studentName = sName,
                            assignmentDate = if (rawDate > 0L) rawDate else nowMs
                        )
                    )
                }
            }
        }
        // Eğer eski kayıtlarda activeAssignments boş ama currentStudentId dolu ise dönüştür
        val legacyStudentId = safeOptString(obj, "currentStudentId", "").trim()
        val legacyStudentName = safeOptString(obj, "currentStudentName", "").trim()
        val rawLegacyDate = if (obj.has("assignmentDate") && !obj.isNull("assignmentDate")) {
            obj.optLong("assignmentDate", nowMs)
        } else nowMs
        val legacyAssignDate = if (rawLegacyDate > 0L) rawLegacyDate else nowMs
        if (assignmentsList.isEmpty() && legacyStudentId.isNotEmpty() && legacyStudentName.isNotEmpty()) {
            assignmentsList.add(
                ActiveAssignment(
                    studentId = legacyStudentId,
                    studentName = legacyStudentName,
                    assignmentDate = legacyAssignDate
                )
            )
        }

        val resolvedId = safeOptString(obj, "id", "").trim()
            .ifBlank { fallbackId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString() }

        return normalizeBookState(
            Book(
                id = resolvedId,
                registrationNo = obj.optInt("registrationNo", defaultRegNo),
                name = safeOptString(obj, "name", "Kitap"),
                author = safeOptString(obj, "author", ""),
                pageCount = obj.optInt("pageCount", 0),
                status = if (assignmentsList.isNotEmpty()) "Okunuyor" else "Rafta",
                activeAssignments = assignmentsList,
                currentStudentId = assignmentsList.firstOrNull()?.studentId,
                currentStudentName = assignmentsList.firstOrNull()?.studentName,
                assignmentDate = assignmentsList.firstOrNull()?.assignmentDate,
                createdAt = obj.optLong("createdAt", nowMs),
                updatedAt = obj.optLong("updatedAt", nowMs)
            )
        )
    }

    private fun serializeReadingRecord(r: ReadingRecord): JSONObject {
        return JSONObject().apply {
            put("id", r.id)
            put("bookId", r.bookId)
            put("bookName", r.bookName)
            put("pageCount", r.pageCount)
            put("studentId", r.studentId)
            put("studentName", r.studentName)
            put("studentNumber", r.studentNumber)
            put("startDate", r.startDate)
            put("endDate", r.endDate)
            put("earnedStars", r.earnedStars)
            put("teacherUid", r.teacherUid)
            put("createdAt", r.createdAt)
        }
    }

    internal fun deserializeReadingRecord(obj: JSONObject, fallbackId: String? = null): ReadingRecord {
        val nowMs = System.currentTimeMillis()
        val resolvedId = safeOptString(obj, "id", "").trim()
            .ifBlank { fallbackId?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString() }
        return ReadingRecord(
            id = resolvedId,
            bookId = safeOptString(obj, "bookId", ""),
            bookName = safeOptString(obj, "bookName", ""),
            pageCount = obj.optInt("pageCount", 0),
            studentId = safeOptString(obj, "studentId", ""),
            studentName = safeOptString(obj, "studentName", ""),
            studentNumber = safeOptString(obj, "studentNumber", ""),
            startDate = obj.optLong("startDate", nowMs),
            endDate = obj.optLong("endDate", nowMs),
            earnedStars = obj.optInt("earnedStars", 1),
            teacherUid = safeOptString(obj, "teacherUid", ""),
            createdAt = obj.optLong("createdAt", nowMs)
        )
    }

    private fun deleteBookDocsFromFirestore(context: Context, classId: String, bookIds: Set<String>) {
        if (classId.isBlank() || classId == "default" || bookIds.isEmpty()) return
        val db = getFirestore(context) ?: return
        syncScope.launch {
            try {
                val col = db.collection("classrooms").document(classId).collection("library_books")
                bookIds.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    chunk.forEach { id ->
                        if (id.isNotBlank()) batch.delete(col.document(id))
                    }
                    batch.commit()
                }
                ClassActivityPulseHelper.markActivity(context, classId, ActivityPulseDomain.BOOKS)
            } catch (e: Exception) {
                Log.e(TAG, "Failed deleting books from Firestore", e)
            }
        }
    }

    private fun deleteRecordDocsFromFirestore(context: Context, classId: String, recordIds: Set<String>) {
        if (classId.isBlank() || classId == "default" || recordIds.isEmpty()) return
        val appCtx = context.applicationContext ?: context
        syncScope.launch {
            deleteRecordDocsFromFirestoreSuspend(appCtx, classId, recordIds)
        }
    }

    private suspend fun deleteRecordDocsFromFirestoreSuspend(
        context: Context,
        classId: String,
        recordIds: Set<String>
    ): Boolean {
        if (classId.isBlank() || classId == "default" || recordIds.isEmpty()) return false
        val appCtx = context.applicationContext ?: context
        val db = getFirestore(appCtx) ?: return false
        return try {
            val col = db.collection("classrooms").document(classId).collection("reading_records")
            recordIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    if (id.isNotBlank()) batch.delete(col.document(id))
                }
                batch.commit().await()
            }
            true
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "reading_delete:$classId", classId, "reading_records")
            }
            Log.e(TAG, "Failed deleting reading records from Firestore", e)
            false
        }
    }

    private fun deleteAllCollectionDocsFromFirestore(
        context: Context,
        classId: String,
        collectionName: String,
        knownIds: Set<String> = emptySet()
    ) {
        if (classId.isBlank() || classId == "default") return
        val db = getFirestore(context) ?: return
        syncScope.launch {
            try {
                val col = db.collection("classrooms").document(classId).collection(collectionName)
                if (knownIds.isNotEmpty()) {
                    knownIds.filter { it.isNotBlank() }.chunked(400).forEach { chunk ->
                        val batch = db.batch()
                        chunk.forEach { id -> batch.delete(col.document(id)) }
                        batch.commit()
                    }
                }
                col.get().addOnSuccessListener { snapshot ->
                    if (snapshot != null && !snapshot.isEmpty) {
                        snapshot.documents.chunked(400).forEach { chunk ->
                            val batch = db.batch()
                            chunk.forEach { doc -> batch.delete(doc.reference) }
                            batch.commit()
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed clearing collection $collectionName from Firestore", e)
            }
        }
    }

    fun uploadBooksToFirestore(context: Context, classId: String, books: List<Book>) {
        if (classId.isBlank() || classId == "default" || books.isEmpty()) return
        val appCtx = context.applicationContext ?: context
        val db = getFirestore(appCtx) ?: return
        syncScope.launch {
            try {
                val col = db.collection("classrooms").document(classId).collection("library_books")
                books.chunked(400).forEach { chunk ->
                    val batch = db.batch()
                    val chunkIds = mutableListOf<String>()
                    chunk.forEach { rawBook ->
                        val book = normalizeBookState(rawBook)
                        chunkIds.add(book.id)
                        val isExplicitTeacherBook = true
                        val doc = col.document(book.id)
                        batch.set(
                            doc,
                            mapOf(
                                "id" to book.id,
                                "registrationNo" to book.registrationNo,
                                "name" to book.name,
                                "author" to book.author,
                                "pageCount" to book.pageCount,
                                "status" to book.status,
                                "currentStudentId" to (book.currentStudentId ?: ""),
                                "currentStudentName" to (book.currentStudentName ?: ""),
                                "userCreated" to isExplicitTeacherBook,
                                "explicitlyAddedByTeacher" to isExplicitTeacherBook,
                                "json" to serializeBook(book, userCreated = isExplicitTeacherBook).toString(),
                                "updatedAt" to System.currentTimeMillis()
                            ),
                            SetOptions.merge()
                        )
                    }
                    batch.commit()
                        .addOnSuccessListener {
                            removePendingSyncIds(appCtx, KEY_PENDING_BOOK_SYNC_PREFIX, classId, chunkIds)
                        }
                        .addOnFailureListener { e ->
                            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "books_upload:$classId", classId, "library_books")
                            }
                            Log.w(TAG, "Book batch commit failed ($classId): ${e.message}")
                        }
                }
                ClassActivityPulseHelper.markActivity(appCtx, classId, ActivityPulseDomain.BOOKS)
            } catch (e: Exception) {
                if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "books_upload:$classId", classId, "library_books")
                }
                Log.e(TAG, "Failed uploading books to Firestore", e)
            }
        }
    }

    fun uploadRecordsToFirestore(context: Context, classId: String, records: List<ReadingRecord>) {
        if (classId.isBlank() || classId == "default" || records.isEmpty()) return
        val appCtx = context.applicationContext ?: context
        syncScope.launch {
            uploadRecordsToFirestoreSuspend(appCtx, classId, records)
        }
    }

    private suspend fun uploadRecordsToFirestoreSuspend(
        context: Context,
        classId: String,
        records: List<ReadingRecord>
    ): Boolean {
        if (classId.isBlank() || classId == "default" || records.isEmpty()) return false
        val appCtx = context.applicationContext ?: context
        val db = getFirestore(appCtx) ?: return false
        return try {
            val col = db.collection("classrooms").document(classId).collection("reading_records")
            records.chunked(400).forEach { chunk ->
                val batch = db.batch()
                val chunkIds = mutableListOf<String>()
                chunk.forEach { r ->
                    chunkIds.add(r.id)
                    val doc = col.document(r.id)
                    batch.set(
                        doc,
                        mapOf(
                            "id" to r.id,
                            "bookId" to r.bookId,
                            "bookName" to r.bookName,
                            "pageCount" to r.pageCount,
                            "studentId" to r.studentId,
                            "studentName" to r.studentName,
                            "studentNumber" to r.studentNumber,
                            "startDate" to r.startDate,
                            "endDate" to r.endDate,
                            "earnedStars" to r.earnedStars,
                            "teacherUid" to r.teacherUid,
                            "createdAt" to r.createdAt,
                            "json" to serializeReadingRecord(r).toString(),
                            "updatedAt" to System.currentTimeMillis()
                        ),
                        SetOptions.merge()
                    )
                }
                batch.commit().await()
                removePendingSyncIds(appCtx, KEY_PENDING_RECORD_SYNC_PREFIX, classId, chunkIds)
            }
            ClassActivityPulseHelper.markActivity(appCtx, classId, ActivityPulseDomain.READING)
            true
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "reading_upload:$classId", classId, "reading_records")
            }
            Log.e(TAG, "Failed uploading reading records to Firestore", e)
            false
        }
    }

    private fun parseReadingRecordFromDoc(doc: DocumentSnapshot): ReadingRecord? {
        return try {
            val jsonStr = safeDocString(doc, "json", "")
            if (jsonStr.isNotBlank()) {
                val obj = JSONObject(jsonStr)
                val docStudentNum = safeDocString(doc, "studentNumber", "")
                val docTeacherUid = safeDocString(doc, "teacherUid", "")
                deserializeReadingRecord(obj, fallbackId = doc.id).let { base ->
                    base.copy(
                        studentNumber = docStudentNum.ifBlank { base.studentNumber },
                        teacherUid = docTeacherUid.ifBlank { base.teacherUid }
                    )
                }
            } else {
                ReadingRecord(
                    id = doc.id,
                    bookId = safeDocString(doc, "bookId", ""),
                    bookName = safeDocString(doc, "bookName", ""),
                    pageCount = safeDocLong(doc, "pageCount", 0L).toInt(),
                    studentId = safeDocString(doc, "studentId", ""),
                    studentName = safeDocString(doc, "studentName", ""),
                    studentNumber = safeDocString(doc, "studentNumber", ""),
                    startDate = safeDocLong(doc, "startDate", System.currentTimeMillis()),
                    endDate = safeDocLong(doc, "endDate", System.currentTimeMillis()),
                    earnedStars = safeDocLong(doc, "earnedStars", 1L).toInt()
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun reconcileReadingSummariesAfterMutation(
        appCtx: Context,
        classId: String,
        affectedStudentIds: Set<String>,
        summaryDeltaCount: Int,
        summaryDeltaPages: Int
    ) {
        if (classId.isBlank() || classId == "default") return
        val db = getFirestore(appCtx) ?: return
        val recordsColl = db.collection("classrooms").document(classId).collection("reading_records")
        val studentSummariesColl = db.collection("classrooms").document(classId)
            .collection(STUDENT_READING_SUMMARIES_COLLECTION)
        val nowMs = System.currentTimeMillis()

        for (rawSid in affectedStudentIds) {
            val sid = rawSid.trim()
            if (sid.isBlank()) continue
            try {
                val snap = recordsColl.whereEqualTo("studentId", sid)
                    .get(Source.SERVER)
                    .await()
                val serverRecords = snap.documents
                    .mapNotNull { parseReadingRecordFromDoc(it) }
                    .filter { it.bookName.isNotBlank() && it.studentId.trim() == sid }
                    .distinctBy { it.id }
                val summary = buildStudentReadingSummary(
                    studentId = sid,
                    recordsForStudent = serverRecords,
                    nowMs = nowMs,
                    initializedByTeacher = true
                )
                saveStudentReadingSummaryLocal(appCtx, classId, summary)
                studentSummariesColl.document(sid)
                    .set(buildStudentReadingSummaryFirestoreMap(classId, summary))
                    .await()
                lastSyncedStudentReadingSummarySignature["$classId:$sid"] =
                    computeStudentReadingSummarySignature(summary)
            } catch (e: Exception) {
                if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "reading_reconcile:$classId", classId, "reading_records")
                    break
                }
                Log.w(TAG, "Öğrenci okuma özeti sunucu onarımı tamamlanamadı ($classId/$sid): ${e.message}")
            }
        }

        if (summaryDeltaCount != 0 || summaryDeltaPages != 0) {
            try {
                val metaDocRef = db.collection("classrooms").document(classId)
                    .collection(META_COLLECTION).document(META_READING_SUMMARY_DOC)
                metaDocRef.update(
                    mapOf(
                        "totalCount" to FieldValue.increment(summaryDeltaCount.toLong()),
                        "totalPages" to FieldValue.increment(summaryDeltaPages.toLong()),
                        "updatedAt" to System.currentTimeMillis()
                    )
                ).await()
            } catch (_: Exception) {
                // Eski sınıf özet belgesi henüz oluşturulmadıysa sessizce yoksayılır.
            }
        }
    }

    /**
     * Kota kesintisi veya çevrimdışı durum nedeniyle Firestore'a yazılamamış yerel kitap ve
     * okuma kayıtlarını bekleyen kuyruktan sunucuya gönderir.
     */
    suspend fun flushPendingSyncToFirestore(context: Context, classId: String): Boolean {
        if (classId.isBlank() || classId == "default") return true
        val appCtx = context.applicationContext ?: context
        val pendingBookIds = getPendingSyncIds(appCtx, KEY_PENDING_BOOK_SYNC_PREFIX, classId)
        val pendingRecordIds = getPendingSyncIds(appCtx, KEY_PENDING_RECORD_SYNC_PREFIX, classId)
        if (pendingBookIds.isEmpty() && pendingRecordIds.isEmpty()) return true
        val db = getFirestore(appCtx) ?: return false

        var allOk = true
        if (pendingBookIds.isNotEmpty()) {
            val pendingBooks = loadBooks(appCtx, classId).filter { it.id in pendingBookIds }
            val missingIds = pendingBookIds - pendingBooks.map { it.id }.toSet()
            if (missingIds.isNotEmpty()) {
                removePendingSyncIds(appCtx, KEY_PENDING_BOOK_SYNC_PREFIX, classId, missingIds)
            }
            if (pendingBooks.isNotEmpty()) {
                val col = db.collection("classrooms").document(classId).collection("library_books")
                for (chunk in pendingBooks.chunked(400)) {
                    try {
                        val batch = db.batch()
                        chunk.forEach { rawBook ->
                            val book = normalizeBookState(rawBook)
                            batch.set(
                                col.document(book.id),
                                mapOf(
                                    "id" to book.id,
                                    "registrationNo" to book.registrationNo,
                                    "name" to book.name,
                                    "author" to book.author,
                                    "pageCount" to book.pageCount,
                                    "status" to book.status,
                                    "currentStudentId" to (book.currentStudentId ?: ""),
                                    "currentStudentName" to (book.currentStudentName ?: ""),
                                    "userCreated" to true,
                                    "explicitlyAddedByTeacher" to true,
                                    "json" to serializeBook(book, userCreated = true).toString(),
                                    "updatedAt" to System.currentTimeMillis()
                                ),
                                SetOptions.merge()
                            )
                        }
                        batch.commit().await()
                        removePendingSyncIds(appCtx, KEY_PENDING_BOOK_SYNC_PREFIX, classId, chunk.map { it.id })
                        ClassActivityPulseHelper.markActivity(appCtx, classId, ActivityPulseDomain.BOOKS)
                    } catch (e: Exception) {
                        if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                            FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "books_flush:$classId", classId, "library_books")
                        }
                        allOk = false
                        break
                    }
                }
            }
        }

        if (allOk && pendingRecordIds.isNotEmpty()) {
            val pendingRecords = loadReadingRecords(appCtx, classId).filter { it.id in pendingRecordIds }
            val missingIds = pendingRecordIds - pendingRecords.map { it.id }.toSet()
            if (missingIds.isNotEmpty()) {
                removePendingSyncIds(appCtx, KEY_PENDING_RECORD_SYNC_PREFIX, classId, missingIds)
            }
            if (pendingRecords.isNotEmpty()) {
                val col = db.collection("classrooms").document(classId).collection("reading_records")
                val flushedRecords = mutableListOf<ReadingRecord>()
                for (chunk in pendingRecords.chunked(400)) {
                    try {
                        val batch = db.batch()
                        chunk.forEach { r ->
                            batch.set(
                                col.document(r.id),
                                mapOf(
                                    "id" to r.id,
                                    "bookId" to r.bookId,
                                    "bookName" to r.bookName,
                                    "pageCount" to r.pageCount,
                                    "studentId" to r.studentId,
                                    "studentName" to r.studentName,
                                    "studentNumber" to r.studentNumber,
                                    "startDate" to r.startDate,
                                    "endDate" to r.endDate,
                                    "earnedStars" to r.earnedStars,
                                    "teacherUid" to r.teacherUid,
                                    "createdAt" to r.createdAt,
                                    "json" to serializeReadingRecord(r).toString(),
                                    "updatedAt" to System.currentTimeMillis()
                                ),
                                SetOptions.merge()
                            )
                        }
                        batch.commit().await()
                        removePendingSyncIds(appCtx, KEY_PENDING_RECORD_SYNC_PREFIX, classId, chunk.map { it.id })
                        flushedRecords.addAll(chunk)
                        ClassActivityPulseHelper.markActivity(appCtx, classId, ActivityPulseDomain.READING)
                    } catch (e: Exception) {
                        if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                            FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "reading_flush:$classId", classId, "reading_records")
                        }
                        allOk = false
                        break
                    }
                }
                if (flushedRecords.isNotEmpty() && !isLocalParentRole(appCtx)) {
                    val flushedStudentIds = flushedRecords.mapNotNull { it.studentId.trim().takeIf(String::isNotBlank) }.toSet()
                    if (hasAuthoritativeFullReadingCache(false, isLiveCloudReadingSynced(classId), isTeacherFullReadingScope(appCtx, classId))) {
                        val latestAll = loadReadingRecords(appCtx, classId)
                        scheduleReadingSummarySync(appCtx, classId, latestAll)
                        scheduleStudentReadingSummariesSync(appCtx, classId, latestAll, flushedStudentIds)
                    } else {
                        reconcileReadingSummariesAfterMutation(
                            appCtx = appCtx,
                            classId = classId,
                            affectedStudentIds = flushedStudentIds,
                            summaryDeltaCount = flushedRecords.size,
                            summaryDeltaPages = flushedRecords.sumOf { it.pageCount.coerceAtLeast(0) }
                        )
                    }
                }
            }
        }
        return allOk
    }

    fun observeFirestoreBooks(
        context: Context,
        classId: String,
        onUpdate: (List<Book>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        return FirestoreListenerHub.subscribe(
            key = "books:$classId",
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                try {
                    db.collection("classrooms").document(classId).collection("library_books")
                        .addSnapshotListener { snapshot, error ->
                            if (error != null || snapshot == null) {
                                FirestoreListenerHub.reportUpstreamError("books:$classId", error)
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "books:$classId", classId, "library_books")
                                }
                                return@addSnapshotListener
                            }
                            try {
                                val knownUserIds = getUserAddedBookIds(appCtx, classId)
                                val rawDocs = mutableListOf<Pair<Book, Boolean>>()
                                val invalidDocIds = mutableSetOf<String>()

                                for (doc in snapshot.documents) {
                                    try {
                                        val docExplicitlyAdded = safeDocBoolean(doc, "explicitlyAddedByTeacher", false)
                                        val jsonStr = safeDocString(doc, "json", "")
                                        if (jsonStr.isNotBlank()) {
                                            val obj = JSONObject(jsonStr)
                                            val book = deserializeBook(obj, fallbackId = doc.id)
                                            val isUserCreated = docExplicitlyAdded || knownUserIds.contains(book.id)
                                            rawDocs.add(book to isUserCreated)
                                        } else {
                                            val regNo = safeDocLong(doc, "registrationNo", 1L).toInt()
                                            val name = safeDocString(doc, "name", "Kitap")
                                            val author = safeDocString(doc, "author", "")
                                            val pageCount = safeDocLong(doc, "pageCount", 0L).toInt()
                                            val status = safeDocString(doc, "status", "Rafta")
                                            val sId = safeDocString(doc, "currentStudentId", "").trim().takeIf { it.isNotEmpty() }
                                            val sName = safeDocString(doc, "currentStudentName", "").trim().takeIf { it.isNotEmpty() }
                                            val assignments = if (sId != null && sName != null) {
                                                listOf(ActiveAssignment(sId, sName, System.currentTimeMillis()))
                                            } else emptyList()
                                            val book = normalizeBookState(
                                                Book(
                                                    id = doc.id,
                                                    registrationNo = regNo,
                                                    name = name,
                                                    author = author,
                                                    pageCount = pageCount,
                                                    status = status,
                                                    activeAssignments = assignments,
                                                    currentStudentId = sId,
                                                    currentStudentName = sName
                                                )
                                            )
                                            val isUserCreated = docExplicitlyAdded || knownUserIds.contains(book.id)
                                            rawDocs.add(book to isUserCreated)
                                        }
                                    } catch (docErr: Exception) {
                                        Log.w(TAG, "Skipping malformed Firestore book doc ${doc.id}", docErr)
                                        invalidDocIds.add(doc.id)
                                    }
                                }

                                val cleanList = mutableListOf<Book>()
                                val seenNames = mutableSetOf<String>()
                                val seenIds = mutableSetOf<String>()

                                val sortedCandidates = rawDocs.sortedWith(
                                    compareByDescending<Pair<Book, Boolean>> { it.second || knownUserIds.contains(it.first.id) }
                                        .thenByDescending { it.first.activeAssignments.isNotEmpty() }
                                        .thenByDescending { it.first.updatedAt }
                                )

                                for ((book, isUserCreated) in sortedCandidates) {
                                    if (isVirtualOrCorruptBook(book, isUserCreated, knownUserIds)) {
                                        invalidDocIds.add(book.id)
                                        continue
                                    }
                                    val normName = TurkishTextHelper.toTurkishUpperCase(book.name.trim())
                                    if (!seenIds.add(book.id) || !seenNames.add(normName)) {
                                        invalidDocIds.add(book.id)
                                        continue
                                    }
                                    if (isUserCreated && !knownUserIds.contains(book.id)) {
                                        markBookAsUserAdded(appCtx, classId, book.id)
                                    }
                                    cleanList.add(normalizeBookState(book))
                                }

                                val isFromCache = snapshot.metadata.isFromCache
                                val isLocalParentRole = appCtx
                                    .getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
                                    .getString("key_saved_role", "")
                                    ?.equals(com.example.data.model.UserRole.PARENT.code, ignoreCase = true) == true

                                if (invalidDocIds.isNotEmpty() && !isFromCache && !isLocalParentRole) {
                                    deleteBookDocsFromFirestore(appCtx, classId, invalidDocIds)
                                }

                                val dedupedSorted = cleanList.distinctBy { it.id }.sortedBy { it.registrationNo }
                                if (dedupedSorted.isEmpty()) {
                                    val preserveMigrated = WebDataMigrationHelper.shouldPreserveLocalMigratedBooks(appCtx, classId)
                                    if (isFromCache || preserveMigrated) {
                                        val localMigrated = loadBooks(appCtx, classId)
                                        if (localMigrated.isNotEmpty()) {
                                            if (!isFromCache && !isLocalParentRole && preserveMigrated &&
                                                migratedBooksReuploadAttemptedClasses.add(classId)
                                            ) {
                                                uploadBooksToFirestore(appCtx, classId, localMigrated)
                                            }
                                            dispatch(localMigrated)
                                            return@addSnapshotListener
                                        }
                                    }
                                }
                                val pendingBookIds = getPendingSyncIds(appCtx, KEY_PENDING_BOOK_SYNC_PREFIX, classId)
                                val effectiveBooks = if (pendingBookIds.isNotEmpty()) {
                                    val localPendingById = loadBooks(appCtx, classId)
                                        .filter { it.id in pendingBookIds }
                                        .associateBy { it.id }
                                    val merged = dedupedSorted.map { cloudBook ->
                                        localPendingById[cloudBook.id] ?: cloudBook
                                    }.toMutableList()
                                    val existingIds = merged.map { it.id }.toSet()
                                    localPendingById.values.forEach { pendingBook ->
                                        if (pendingBook.id !in existingIds) {
                                            merged.add(pendingBook)
                                        }
                                    }
                                    merged.distinctBy { it.id }.sortedBy { it.registrationNo }
                                } else {
                                    dedupedSorted
                                }
                                // Firestore SSOT: Sunucu onaylıysa yerel önbelleği Firestore ile birebir eşitle (bekleyen yerel yazımlar korunarak)
                                if (!isFromCache || effectiveBooks.isNotEmpty()) {
                                    saveBooksToLocalPrefsOnly(appCtx, classId, effectiveBooks)
                                }
                                if (!isFromCache && !isLocalParentRole) {
                                    liveCloudBooksSyncedClasses[classId] = true
                                    scheduleBooksCatalogSummarySync(appCtx, classId, effectiveBooks)
                                }
                                dispatch(effectiveBooks)
                            } catch (e: Exception) {
                                Log.e(TAG, "Error in observeFirestoreBooks", e)
                            }
                        }
                } catch (_: Exception) {
                    null
                }
            },
            onUpdate = onUpdate
        )
    }

    /**
     * Veli rolünün Kitaplık sekmesi için TEK BELGELİK kitap kataloğunu dinler
     * (`classrooms/{classId}/meta/library_catalog` -> 1 Firestore okuması).
     * Öğretmen henüz yeni APK'yı açmadıysa veya katalog boyut sınırını aştıysa
     * geriye dönük uyumluluk için otomatik olarak koleksiyon dinleyicisine düşer.
     */
    fun observeFirestoreBooksSummaryForParent(
        context: Context,
        classId: String,
        onUpdate: (List<Book>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        if (FirestoreListenerHub.hasWarmCachedValue("books:$classId")) {
            return observeFirestoreBooks(context, classId, onUpdate)
        }
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        return FirestoreListenerHub.subscribe<List<Book>>(
            key = "books_catalog_summary:$classId",
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                var fallbackReg: ListenerRegistration? = null
                val fallbackLock = Any()
                try {
                    val docReg = db.collection("classrooms").document(classId)
                        .collection(META_COLLECTION).document(META_LIBRARY_CATALOG_DOC)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null || snapshot == null) {
                                FirestoreListenerHub.reportUpstreamError("books_catalog_summary:$classId", error)
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "books_catalog_summary:$classId", classId, "library_books")
                                }
                                return@addSnapshotListener
                            }
                            val isFromCache = snapshot.metadata.isFromCache
                            val initialized = snapshot.exists() &&
                                safeDocBoolean(snapshot, "initializedByTeacher", false) &&
                                !safeDocBoolean(snapshot, "overflow", false)
                            if (initialized) {
                                synchronized(fallbackLock) {
                                    fallbackReg?.remove()
                                    fallbackReg = null
                                }
                                val parsed = parseBooksCatalogSummaryJson(safeDocString(snapshot, "booksJson", ""))
                                val pendingBookIds = getPendingSyncIds(appCtx, KEY_PENDING_BOOK_SYNC_PREFIX, classId)
                                val effectiveBooks = if (pendingBookIds.isNotEmpty()) {
                                    val localPendingById = loadBooks(appCtx, classId)
                                        .filter { it.id in pendingBookIds }
                                        .associateBy { it.id }
                                    val merged = parsed.map { cloudBook ->
                                        localPendingById[cloudBook.id] ?: cloudBook
                                    }.toMutableList()
                                    val existingIds = merged.map { it.id }.toSet()
                                    localPendingById.values.forEach { pendingBook ->
                                        if (pendingBook.id !in existingIds) {
                                            merged.add(pendingBook)
                                        }
                                    }
                                    merged.distinctBy { it.id }.sortedBy { it.registrationNo }
                                } else {
                                    parsed
                                }
                                if (!isFromCache || effectiveBooks.isNotEmpty()) {
                                    saveBooksToLocalPrefsOnly(appCtx, classId, effectiveBooks)
                                }
                                if (!isFromCache && !isLocalParentRole(appCtx)) {
                                    liveCloudBooksSyncedClasses[classId] = true
                                }
                                dispatch(effectiveBooks)
                            } else if (!isFromCache) {
                                // Eski sürüm öğretmen henüz özet belge oluşturmadıysa yedek koleksiyon kanalı
                                synchronized(fallbackLock) {
                                    if (fallbackReg == null) {
                                        fallbackReg = observeFirestoreBooks(appCtx, classId) { fullBooks ->
                                            dispatch(fullBooks)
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
                    Log.e(TAG, "Error in observeFirestoreBooksSummaryForParent", e)
                    null
                }
            },
            onUpdate = onUpdate
        )
    }

    /**
     * Veli Kitaplık sekmesi için kalıcı snapshot listener açmadan tek seferlik, saat kaymasına
     * dayanıklı nabız + kalıcı TTL kontrollü kitap kataloğu okuyucusu (`meta/library_catalog`).
     * Öğretmen kitap ekleme/düzenleme/silme yapmadıysa (`booksAt` değişmediyse) 0 ek RU ile
     * yerel önbelleği döner.
     */
    suspend fun fetchBooksSummaryForParentIfStale(
        context: Context,
        classId: String,
        ttlMs: Long = PARENT_BOOKS_CATALOG_TTL_MS,
        force: Boolean = false
    ): List<Book> = withContext(Dispatchers.IO) {
        if (classId.isBlank() || classId == "default") return@withContext emptyList()
        val appCtx = context.applicationContext ?: context
        val local = loadBooks(appCtx, classId)
        val now = System.currentTimeMillis()
        val pulse = if (!force) {
            ClassActivityPulseHelper.fetchActivityPulseCached(appCtx, classId)
        } else {
            null
        }
        val (lastDomainTs, persistedSyncAt) = ClassActivityPulseHelper.getDomainSyncState(
            appCtx,
            classId,
            ActivityPulseDomain.BOOKS
        )
        val lastMem = lastParentBooksCatalogFetchAtMs[classId] ?: 0L
        val effectiveLastSyncAt = maxOf(lastMem, persistedSyncAt)
        val shouldFetch = ClassActivityPulseHelper.shouldFetchWithPulseAndTtl(
            pulse = pulse,
            domain = ActivityPulseDomain.BOOKS,
            lastSyncedDomainTs = lastDomainTs,
            lastLocalSyncAtMs = effectiveLastSyncAt,
            hasLocalData = local.isNotEmpty(),
            nowMs = now,
            fallbackTtlMs = ttlMs,
            force = force
        )
        if (!shouldFetch) {
            lastParentBooksCatalogFetchAtMs[classId] = now
            return@withContext local
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return@withContext local
        val db = getFirestore(appCtx) ?: return@withContext local

        fun mergeWithPendingLocal(cloudBooks: List<Book>): List<Book> {
            val pendingBookIds = getPendingSyncIds(appCtx, KEY_PENDING_BOOK_SYNC_PREFIX, classId)
            return if (pendingBookIds.isNotEmpty()) {
                val localPendingById = local
                    .filter { it.id in pendingBookIds }
                    .associateBy { it.id }
                val merged = cloudBooks.map { cloudBook ->
                    localPendingById[cloudBook.id] ?: cloudBook
                }.toMutableList()
                val existingIds = merged.map { it.id }.toSet()
                localPendingById.values.forEach { pendingBook ->
                    if (pendingBook.id !in existingIds) {
                        merged.add(pendingBook)
                    }
                }
                merged.distinctBy { it.id }.sortedBy { it.registrationNo }
            } else {
                cloudBooks.distinctBy { it.id }.sortedBy { it.registrationNo }
            }
        }

        try {
            val snap = db.collection("classrooms").document(classId)
                .collection(META_COLLECTION).document(META_LIBRARY_CATALOG_DOC)
                .get()
                .await()
            val initialized = snap.exists() &&
                safeDocBoolean(snap, "initializedByTeacher", false) &&
                !safeDocBoolean(snap, "overflow", false)
            val effectiveBooks = if (initialized) {
                val parsed = parseBooksCatalogSummaryJson(safeDocString(snap, "booksJson", ""))
                mergeWithPendingLocal(parsed)
            } else {
                // Eski sürüm öğretmen henüz meta/library_catalog oluşturmadıysa tek seferlik yedek okuma
                val colSnap = db.collection("classrooms").document(classId)
                    .collection("library_books")
                    .get()
                    .await()
                val knownUserIds = getUserAddedBookIds(appCtx, classId)
                val parsedFallback = mutableListOf<Book>()
                val seenNames = mutableSetOf<String>()
                val seenIds = mutableSetOf<String>()
                val rawDocs = mutableListOf<Pair<Book, Boolean>>()
                for (doc in colSnap.documents) {
                    try {
                        val docExplicitlyAdded = safeDocBoolean(doc, "explicitlyAddedByTeacher", false)
                        val jsonStr = safeDocString(doc, "json", "")
                        if (jsonStr.isNotBlank()) {
                            val book = deserializeBook(JSONObject(jsonStr), fallbackId = doc.id)
                            rawDocs.add(book to (docExplicitlyAdded || knownUserIds.contains(book.id)))
                        } else {
                            val sId = safeDocString(doc, "currentStudentId", "").trim().takeIf { it.isNotEmpty() }
                            val sName = safeDocString(doc, "currentStudentName", "").trim().takeIf { it.isNotEmpty() }
                            val assignments = if (sId != null && sName != null) {
                                listOf(ActiveAssignment(sId, sName, now))
                            } else emptyList()
                            val book = normalizeBookState(
                                Book(
                                    id = doc.id,
                                    registrationNo = safeDocLong(doc, "registrationNo", 1L).toInt(),
                                    name = safeDocString(doc, "name", "Kitap"),
                                    author = safeDocString(doc, "author", ""),
                                    pageCount = safeDocLong(doc, "pageCount", 0L).toInt(),
                                    status = safeDocString(doc, "status", "Rafta"),
                                    activeAssignments = assignments,
                                    currentStudentId = sId,
                                    currentStudentName = sName
                                )
                            )
                            rawDocs.add(book to (docExplicitlyAdded || knownUserIds.contains(book.id)))
                        }
                    } catch (_: Exception) {
                    }
                }
                rawDocs.sortedWith(
                    compareByDescending<Pair<Book, Boolean>> { it.second || knownUserIds.contains(it.first.id) }
                        .thenByDescending { it.first.activeAssignments.isNotEmpty() }
                        .thenByDescending { it.first.updatedAt }
                ).forEach { (book, isUserCreated) ->
                    if (!isVirtualOrCorruptBook(book, isUserCreated, knownUserIds)) {
                        val normName = TurkishTextHelper.toTurkishUpperCase(book.name.trim())
                        if (seenIds.add(book.id) && seenNames.add(normName)) {
                            parsedFallback.add(normalizeBookState(book))
                        }
                    }
                }
                mergeWithPendingLocal(parsedFallback)
            }
            if (effectiveBooks.isNotEmpty() || initialized) {
                saveBooksToLocalPrefsOnly(appCtx, classId, effectiveBooks)
            }
            val syncedNow = System.currentTimeMillis()
            lastParentBooksCatalogFetchAtMs[classId] = syncedNow
            val pulseDomainTs = pulse?.timestampFor(ActivityPulseDomain.BOOKS) ?: 0L
            ClassActivityPulseHelper.recordDomainSynced(
                appCtx,
                classId,
                ActivityPulseDomain.BOOKS,
                pulseDomainTs,
                syncedNow
            )
            effectiveBooks
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "books_catalog_once:$classId", classId, "library_books")
            } else {
                Log.w(TAG, "Error in fetchBooksSummaryForParentIfStale for $classId: ${e.message}")
            }
            local
        }
    }

    fun computeDeltaReadingSinceMs(
        cachedRecords: List<ReadingRecord>,
        lastFullSyncAtMs: Long,
        savedWatermarkMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        fullReconcileIntervalMs: Long = READING_FULL_RECONCILE_INTERVAL_MS,
        overlapMs: Long = READING_DELTA_OVERLAP_MS
    ): Long? {
        if (lastFullSyncAtMs <= 0L) return null
        if (nowMs - lastFullSyncAtMs > fullReconcileIntervalMs) return null
        if (cachedRecords.isEmpty()) return null
        val maxEndDate = cachedRecords.maxOfOrNull { it.endDate } ?: 0L
        val baseWatermark = maxOf(savedWatermarkMs, maxEndDate)
        if (baseWatermark <= 0L) return null
        return (baseWatermark - overlapMs.coerceAtLeast(0L)).coerceAtLeast(1L)
    }

    private fun getReadingFullSyncAt(context: Context, classId: String): Long {
        if (classId.isBlank()) return 0L
        return synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong("$KEY_READING_FULL_SYNC_AT_PREFIX$classId", 0L)
        }
    }

    private fun saveReadingFullSyncAt(context: Context, classId: String, timestampMs: Long) {
        if (classId.isBlank() || timestampMs <= 0L) return
        synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong("$KEY_READING_FULL_SYNC_AT_PREFIX$classId", timestampMs)
                .apply()
        }
    }

    private fun getReadingDeltaWatermark(context: Context, classId: String): Long {
        if (classId.isBlank()) return 0L
        return synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong("$KEY_READING_DELTA_WATERMARK_PREFIX$classId", 0L)
        }
    }

    private fun saveReadingDeltaWatermark(context: Context, classId: String, watermarkMs: Long) {
        if (classId.isBlank() || watermarkMs <= 0L) return
        synchronized(prefsLock) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val current = prefs.getLong("$KEY_READING_DELTA_WATERMARK_PREFIX$classId", 0L)
            if (watermarkMs > current) {
                prefs.edit()
                    .putLong("$KEY_READING_DELTA_WATERMARK_PREFIX$classId", watermarkMs)
                    .apply()
            }
        }
    }

    fun observeFirestoreReadingRecords(
        context: Context,
        classId: String,
        onUpdate: (List<ReadingRecord>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        return FirestoreListenerHub.subscribe(
            key = "reading:$classId",
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                try {
                    val cachedAtStart = loadReadingRecords(appCtx, classId)
                    val isTeacherScopeAtStart = !isLocalParentRole(appCtx) && isTeacherFullReadingScope(appCtx, classId)
                    val deltaSinceMs = if (isTeacherScopeAtStart) {
                        computeDeltaReadingSinceMs(
                            cachedRecords = cachedAtStart,
                            lastFullSyncAtMs = getReadingFullSyncAt(appCtx, classId),
                            savedWatermarkMs = getReadingDeltaWatermark(appCtx, classId)
                        )
                    } else {
                        null
                    }
                    val isDeltaMode = deltaSinceMs != null
                    if (isDeltaMode && cachedAtStart.isNotEmpty()) {
                        dispatch(cachedAtStart)
                    }

                    val baseCol = db.collection("classrooms").document(classId).collection("reading_records")
                    val query = if (deltaSinceMs != null) {
                        baseCol.whereGreaterThan("endDate", deltaSinceMs)
                    } else {
                        baseCol
                    }

                    query.addSnapshotListener { snapshot, error ->
                            if (error != null || snapshot == null) {
                                FirestoreListenerHub.reportUpstreamError("reading:$classId", error)
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "reading:$classId", classId, "reading_records")
                                }
                                return@addSnapshotListener
                            }
                            try {
                                val knownUserIds = getUserAddedBookIds(appCtx, classId)
                                val validBookIds = loadBooks(appCtx, classId).map { it.id }.toSet()
                                val list = mutableListOf<ReadingRecord>()
                                val invalidRecordIds = mutableSetOf<String>()

                                for (doc in snapshot.documents) {
                                    val record = try {
                                        val jsonStr = safeDocString(doc, "json", "")
                                        if (jsonStr.isNotBlank()) {
                                            val obj = JSONObject(jsonStr)
                                            val docStudentNum = safeDocString(doc, "studentNumber", "")
                                            val docTeacherUid = safeDocString(doc, "teacherUid", "")
                                            deserializeReadingRecord(obj, fallbackId = doc.id).let { base ->
                                                base.copy(
                                                    studentNumber = docStudentNum.ifBlank { base.studentNumber },
                                                    teacherUid = docTeacherUid.ifBlank { base.teacherUid }
                                                )
                                            }
                                        } else {
                                            val bId = safeDocString(doc, "bookId", "")
                                            val bName = safeDocString(doc, "bookName", "")
                                            val page = safeDocLong(doc, "pageCount", 0L).toInt()
                                            val sId = safeDocString(doc, "studentId", "")
                                            val sName = safeDocString(doc, "studentName", "")
                                            val sNumber = safeDocString(doc, "studentNumber", "")
                                            val sDate = safeDocLong(doc, "startDate", System.currentTimeMillis())
                                            val eDate = safeDocLong(doc, "endDate", System.currentTimeMillis())
                                            val stars = safeDocLong(doc, "earnedStars", 1L).toInt()
                                            ReadingRecord(
                                                id = doc.id,
                                                bookId = bId,
                                                bookName = bName,
                                                pageCount = page,
                                                studentId = sId,
                                                studentName = sName,
                                                studentNumber = sNumber,
                                                startDate = sDate,
                                                endDate = eDate,
                                                earnedStars = stars
                                            )
                                        }
                                    } catch (docErr: Exception) {
                                        Log.w(TAG, "Skipping malformed Firestore reading record ${doc.id}", docErr)
                                        null
                                    }

                                    if (record == null || record.bookName.isBlank() || record.studentId.isBlank()) {
                                        invalidRecordIds.add(doc.id)
                                        continue
                                    }

                                    val upperBookName = TurkishTextHelper.toTurkishUpperCase(record.bookName.trim())
                                    val isTeacherBook = record.bookId in knownUserIds || record.bookId in validBookIds
                                    if (upperBookName in LEGACY_SAMPLE_BOOK_NAMES_UPPER && !isTeacherBook) {
                                        invalidRecordIds.add(doc.id)
                                        continue
                                    }

                                    list.add(record)
                                }

                                val isFromCache = snapshot.metadata.isFromCache
                                val isLocalParentRole = appCtx
                                    .getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
                                    .getString("key_saved_role", "")
                                    ?.equals(com.example.data.model.UserRole.PARENT.code, ignoreCase = true) == true

                                if (invalidRecordIds.isNotEmpty() && !isFromCache && !isLocalParentRole) {
                                    deleteRecordDocsFromFirestore(appCtx, classId, invalidRecordIds)
                                }

                                val cleanSorted = list.distinctBy { it.id }.sortedByDescending { it.endDate }
                                if (isDeltaMode) {
                                    if (isFromCache && cleanSorted.isEmpty()) {
                                        return@addSnapshotListener
                                    }
                                    val mergedLocal = (cleanSorted + loadReadingRecords(appCtx, classId))
                                        .distinctBy { it.id }
                                        .sortedByDescending { it.endDate }
                                    val pendingRecordIds = getPendingSyncIds(appCtx, KEY_PENDING_RECORD_SYNC_PREFIX, classId)
                                    val effectiveRecords = if (pendingRecordIds.isNotEmpty()) {
                                        val localPendingById = loadReadingRecords(appCtx, classId)
                                            .filter { it.id in pendingRecordIds }
                                            .associateBy { it.id }
                                        mergedLocal.map { rec -> localPendingById[rec.id] ?: rec }
                                            .distinctBy { it.id }
                                            .sortedByDescending { it.endDate }
                                    } else {
                                        mergedLocal
                                    }
                                    if (!isFromCache || cleanSorted.isNotEmpty()) {
                                        saveRecordsToLocalPrefsOnly(appCtx, classId, effectiveRecords)
                                    }
                                    val maxEnd = effectiveRecords.maxOfOrNull { it.endDate } ?: 0L
                                    if (!isFromCache && maxEnd > 0L) {
                                        saveReadingDeltaWatermark(appCtx, classId, maxEnd)
                                    }
                                    if (!isFromCache && !isLocalParentRole) {
                                        liveCloudReadingSyncedClasses[classId] = true
                                        setTeacherFullReadingScope(appCtx, classId, true)
                                        if (cleanSorted.isNotEmpty()) {
                                            scheduleReadingSummarySync(appCtx, classId, effectiveRecords)
                                            scheduleStudentReadingSummariesSync(appCtx, classId, effectiveRecords)
                                        }
                                    }
                                    dispatch(effectiveRecords)
                                    return@addSnapshotListener
                                }

                                if (cleanSorted.isEmpty()) {
                                    val preserveMigrated = WebDataMigrationHelper.shouldPreserveLocalMigratedReadingRecords(appCtx, classId)
                                    if (isFromCache || preserveMigrated) {
                                        val localMigrated = loadReadingRecords(appCtx, classId)
                                        if (localMigrated.isNotEmpty()) {
                                            if (!isFromCache && !isLocalParentRole && preserveMigrated &&
                                                migratedRecordsReuploadAttemptedClasses.add(classId)
                                            ) {
                                                uploadRecordsToFirestore(appCtx, classId, localMigrated)
                                            }
                                            dispatch(localMigrated)
                                            return@addSnapshotListener
                                        }
                                    }
                                }
                                val pendingRecordIds = getPendingSyncIds(appCtx, KEY_PENDING_RECORD_SYNC_PREFIX, classId)
                                val effectiveRecords = if (pendingRecordIds.isNotEmpty()) {
                                    val localPendingById = loadReadingRecords(appCtx, classId)
                                        .filter { it.id in pendingRecordIds }
                                        .associateBy { it.id }
                                    val merged = cleanSorted.map { cloudRec ->
                                        localPendingById[cloudRec.id] ?: cloudRec
                                    }.toMutableList()
                                    val existingIds = merged.map { it.id }.toSet()
                                    localPendingById.values.forEach { pendingRec ->
                                        if (pendingRec.id !in existingIds) {
                                            merged.add(pendingRec)
                                        }
                                    }
                                    merged.distinctBy { it.id }.sortedByDescending { it.endDate }
                                } else {
                                    cleanSorted
                                }
                                // Firestore SSOT: Sunucu onaylıysa yerel önbelleği Firestore ile birebir eşitle (bekleyen yerel yazımlar korunarak)
                                if (!isFromCache || effectiveRecords.isNotEmpty()) {
                                    saveRecordsToLocalPrefsOnly(appCtx, classId, effectiveRecords)
                                }
                                if (!isFromCache) {
                                    saveReadingFullSyncAt(appCtx, classId, System.currentTimeMillis())
                                    val maxEnd = effectiveRecords.maxOfOrNull { it.endDate } ?: 0L
                                    if (maxEnd > 0L) {
                                        saveReadingDeltaWatermark(appCtx, classId, maxEnd)
                                    }
                                }
                                if (!isFromCache && !isLocalParentRole) {
                                    liveCloudReadingSyncedClasses[classId] = true
                                    setTeacherFullReadingScope(appCtx, classId, true)
                                    scheduleReadingSummarySync(appCtx, classId, effectiveRecords)
                                    scheduleStudentReadingSummariesSync(appCtx, classId, effectiveRecords)
                                }
                                dispatch(effectiveRecords)
                            } catch (e: Exception) {
                                Log.e(TAG, "Error in observeFirestoreReadingRecords", e)
                            }
                        }
                } catch (_: Exception) {
                    null
                }
            },
            onUpdate = onUpdate
        )
    }

    /**
     * Öğretmen Ana Sayfa kartı için tek belgelik okuma sayacını (`meta/reading_summary`) dinler.
     * - Tam koleksiyon kanalı (`reading:$classId`) zaten sıcaksa ek okuma yapmadan onu paylaşır.
     * - Özet belge henüz yoksa bir kereliğine tam koleksiyon yedeğine düşer ve özeti oluşturur.
     */
    fun observeFirestoreReadingSummaryCount(
        context: Context,
        classId: String,
        onCountUpdate: (Int) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        if (FirestoreListenerHub.hasWarmCachedValue("reading:$classId")) {
            return observeFirestoreReadingRecords(context, classId) { full ->
                onCountUpdate(full.size)
            }
        }
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        return FirestoreListenerHub.subscribe<Int>(
            key = "reading_summary:$classId",
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                var fallbackReg: ListenerRegistration? = null
                val fallbackLock = Any()
                try {
                    val docReg = db.collection("classrooms").document(classId)
                        .collection(META_COLLECTION).document(META_READING_SUMMARY_DOC)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null || snapshot == null) {
                                FirestoreListenerHub.reportUpstreamError("reading_summary:$classId", error)
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "reading_summary:$classId", classId, "reading_records")
                                }
                                return@addSnapshotListener
                            }
                            val isFromCache = snapshot.metadata.isFromCache
                            val initialized = snapshot.exists() && safeDocBoolean(snapshot, "initializedByTeacher", false)
                            if (initialized) {
                                synchronized(fallbackLock) {
                                    fallbackReg?.remove()
                                    fallbackReg = null
                                }
                                val count = safeDocLong(snapshot, "totalCount", 0L).toInt().coerceAtLeast(0)
                                saveReadingSummaryCountLocal(appCtx, classId, count)
                                dispatch(count)
                            } else if (!isFromCache) {
                                synchronized(fallbackLock) {
                                    if (fallbackReg == null) {
                                        fallbackReg = observeFirestoreReadingRecords(appCtx, classId) { fullRecords ->
                                            saveReadingSummaryCountLocal(appCtx, classId, fullRecords.size)
                                            dispatch(fullRecords.size)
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
                    Log.e(TAG, "Error in observeFirestoreReadingSummaryCount", e)
                    null
                }
            },
            onUpdate = onCountUpdate
        )
    }

    /**
     * Veli rolü için yalnızca kendi bağlı öğrencilerinin okuma kayıtlarını dinler.
     * Tüm sınıfın okuma geçmişi yerine yalnızca ilgili öğrencinin belgelerini okur.
     */
    fun observeFirestoreReadingRecordsForStudents(
        context: Context,
        classId: String,
        studentIds: Collection<String>,
        onUpdate: (List<ReadingRecord>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val cleanIds = studentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        if (cleanIds.isEmpty() || cleanIds.size > 10) {
            return observeFirestoreReadingRecords(context, classId, onUpdate)
        }
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        val scopedKey = "reading_students:$classId:${cleanIds.joinToString(",")}"
        return FirestoreListenerHub.subscribe(
            key = scopedKey,
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                try {
                    db.collection("classrooms").document(classId).collection("reading_records")
                        .whereIn("studentId", cleanIds)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null || snapshot == null) {
                                FirestoreListenerHub.reportUpstreamError(scopedKey, error)
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, scopedKey, classId, "reading_records")
                                }
                                return@addSnapshotListener
                            }
                            try {
                                val list = snapshot.documents.mapNotNull { doc ->
                                    try {
                                        val jsonStr = safeDocString(doc, "json", "")
                                        if (jsonStr.isNotBlank()) {
                                            val obj = JSONObject(jsonStr)
                                            val docStudentNum = safeDocString(doc, "studentNumber", "")
                                            val docTeacherUid = safeDocString(doc, "teacherUid", "")
                                            deserializeReadingRecord(obj, fallbackId = doc.id).let { base ->
                                                base.copy(
                                                    studentNumber = docStudentNum.ifBlank { base.studentNumber },
                                                    teacherUid = docTeacherUid.ifBlank { base.teacherUid }
                                                )
                                            }
                                        } else {
                                            ReadingRecord(
                                                id = doc.id,
                                                bookId = safeDocString(doc, "bookId", ""),
                                                bookName = safeDocString(doc, "bookName", ""),
                                                pageCount = safeDocLong(doc, "pageCount", 0L).toInt(),
                                                studentId = safeDocString(doc, "studentId", ""),
                                                studentName = safeDocString(doc, "studentName", ""),
                                                studentNumber = safeDocString(doc, "studentNumber", ""),
                                                startDate = safeDocLong(doc, "startDate", System.currentTimeMillis()),
                                                endDate = safeDocLong(doc, "endDate", System.currentTimeMillis()),
                                                earnedStars = safeDocLong(doc, "earnedStars", 1L).toInt()
                                            )
                                        }
                                    } catch (_: Exception) {
                                        null
                                    }
                                }.filter { it.bookName.isNotBlank() && it.studentId.isNotBlank() }
                                    .distinctBy { it.id }
                                    .sortedByDescending { it.endDate }

                                val scopedSet = cleanIds.toSet()
                                val mergedLocal = (
                                    loadReadingRecords(appCtx, classId).filterNot { it.studentId in scopedSet } + list
                                    ).distinctBy { it.id }.sortedByDescending { it.endDate }
                                invalidateTeacherReadingFullSyncState(appCtx, classId)
                                saveRecordsToLocalPrefsOnly(appCtx, classId, mergedLocal)
                                dispatch(list)
                            } catch (e: Exception) {
                                Log.e(TAG, "Error in observeFirestoreReadingRecordsForStudents", e)
                            }
                        }
                } catch (_: Exception) {
                    null
                }
            },
            onUpdate = onUpdate
        )
    }

    /**
     * Veli rolü için bağlı öğrencilerin her biri için TEK BELGELİK okuma özetini dinler
     * (`classrooms/{classId}/student_reading_summaries/{studentId}` -> çocuk başına 1 okuma, 0 indeks).
     * - Toplam kitap, toplam sayfa, okuma yıldızı, "Okundu ✓" envanter rozetleri ve son 5 okuma kaydını tek belgeden getirir.
     * - Öğretmen henüz yeni APK'yı açmadıysa geriye dönük uyumluluk için otomatik olarak
     *   `observeFirestoreReadingRecordsForStudents` yedek kanalına düşüp aynı özeti derler.
     */
    fun observeStudentReadingSummariesForParent(
        context: Context,
        classId: String,
        studentIds: Collection<String>,
        onUpdate: (Map<String, StudentReadingSummary>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val cleanIds = studentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        if (cleanIds.isEmpty()) return null
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        val hubKey = "student_reading_summaries:$classId:${cleanIds.joinToString(",")}"

        return FirestoreListenerHub.subscribe<Map<String, StudentReadingSummary>>(
            key = hubKey,
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                val stateLock = Any()
                val summariesById = LinkedHashMap<String, StudentReadingSummary>()
                val docRegs = mutableListOf<ListenerRegistration>()
                val fallbackRegs = mutableMapOf<String, ListenerRegistration>()

                cleanIds.forEach { sid ->
                    loadStudentReadingSummary(appCtx, classId, sid)?.let { cached ->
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
                        val reg = db.collection("classrooms").document(classId)
                            .collection(STUDENT_READING_SUMMARIES_COLLECTION).document(sid)
                            .addSnapshotListener { snapshot, error ->
                                if (error != null || snapshot == null) {
                                    if (error != null) {
                                        FirestoreListenerHub.reportUpstreamError(hubKey, error)
                                        if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                            FirestoreQuotaGuard.recordQuotaExceeded(appCtx, hubKey, classId, "reading_records")
                                        }
                                    }
                                    return@addSnapshotListener
                                }

                                val isFromCache = snapshot.metadata.isFromCache
                                val parsed = parseStudentReadingSummaryFromDoc(snapshot)
                                val initialized = parsed != null && parsed.initializedByTeacher

                                if (initialized && parsed != null) {
                                    synchronized(stateLock) {
                                        fallbackRegs.remove(sid)?.remove()
                                    }
                                    saveStudentReadingSummaryLocal(appCtx, classId, parsed)
                                    synchronized(stateLock) {
                                        summariesById[sid] = parsed
                                    }
                                    publishCurrent()
                                } else if (!isFromCache) {
                                    // Öğretmen henüz yeni APK'yı açmadıysa geriye dönük uyumlu yedek dinleyici
                                    val needFallback = synchronized(stateLock) {
                                        !fallbackRegs.containsKey(sid)
                                    }
                                    if (needFallback) {
                                        val fb = observeFirestoreReadingRecordsForStudents(appCtx, classId, listOf(sid)) { scopedRecords ->
                                            val computed = buildStudentReadingSummary(
                                                studentId = sid,
                                                recordsForStudent = scopedRecords,
                                                initializedByTeacher = false
                                            )
                                            saveStudentReadingSummaryLocal(appCtx, classId, computed)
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
                                    val cached = loadStudentReadingSummary(appCtx, classId, sid)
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
                    Log.e(TAG, "Error in observeStudentReadingSummariesForParent", e)
                    null
                }
            },
            onUpdate = onUpdate
        )
    }

    /**
     * Veli "Daha Eski Okumaları Yükle" butonuna bastığında yalnızca ilgili öğrencinin
     * tüm geçmiş okuma kayıtlarını tek seferlik `.get()` sorgusuyla çeker (0 birleşik indeks).
     */
    suspend fun fetchAllReadingRecordsForStudentFromCloud(
        context: Context,
        classId: String,
        studentId: String
    ): Result<List<ReadingRecord>> {
        val cleanClassId = classId.trim()
        val cleanStudentId = studentId.trim()
        if (cleanClassId.isBlank() || cleanClassId == "default" || cleanStudentId.isBlank()) {
            return Result.success(emptyList())
        }
        val db = getFirestore(context) ?: return Result.failure(IllegalStateException("Bulut bağlantısı hazır değil"))
        val appCtx = context.applicationContext ?: context
        return try {
            val snap = db.collection("classrooms").document(cleanClassId)
                .collection("reading_records")
                .whereEqualTo("studentId", cleanStudentId)
                .get()
                .await()
            val list = snap.documents.mapNotNull { doc ->
                try {
                    val jsonStr = safeDocString(doc, "json", "")
                    if (jsonStr.isNotBlank()) {
                        val obj = JSONObject(jsonStr)
                        val docStudentNum = safeDocString(doc, "studentNumber", "")
                        val docTeacherUid = safeDocString(doc, "teacherUid", "")
                        deserializeReadingRecord(obj, fallbackId = doc.id).let { base ->
                            base.copy(
                                studentNumber = docStudentNum.ifBlank { base.studentNumber },
                                teacherUid = docTeacherUid.ifBlank { base.teacherUid }
                            )
                        }
                    } else {
                        ReadingRecord(
                            id = doc.id,
                            bookId = safeDocString(doc, "bookId", ""),
                            bookName = safeDocString(doc, "bookName", ""),
                            pageCount = safeDocLong(doc, "pageCount", 0L).toInt(),
                            studentId = safeDocString(doc, "studentId", ""),
                            studentName = safeDocString(doc, "studentName", ""),
                            studentNumber = safeDocString(doc, "studentNumber", ""),
                            startDate = safeDocLong(doc, "startDate", System.currentTimeMillis()),
                            endDate = safeDocLong(doc, "endDate", System.currentTimeMillis()),
                            earnedStars = safeDocLong(doc, "earnedStars", 1L).toInt()
                        )
                    }
                } catch (_: Exception) {
                    null
                }
            }.filter { it.bookName.isNotBlank() && it.studentId.trim() == cleanStudentId }
                .distinctBy { it.id }
                .sortedByDescending { maxOf(it.endDate, it.createdAt) }

            val mergedLocal = (
                loadReadingRecords(appCtx, cleanClassId).filterNot { it.studentId.trim() == cleanStudentId } + list
                ).distinctBy { it.id }.sortedByDescending { it.endDate }
            invalidateTeacherReadingFullSyncState(appCtx, cleanClassId)
            saveRecordsToLocalPrefsOnly(appCtx, cleanClassId, mergedLocal)
            Result.success(list)
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "reading_older:$cleanClassId:$cleanStudentId", cleanClassId, "reading_records")
            }
            Log.e(TAG, "fetchAllReadingRecordsForStudentFromCloud error", e)
            Result.failure(e)
        }
    }
}
