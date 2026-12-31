package com.example.util

import android.content.Context
import android.util.Log
import com.example.data.model.Book
import com.example.data.model.LibraryBookRequest
import com.example.data.model.LibraryRequestStatus
import com.example.data.model.LibraryRequestType
import com.example.data.model.Student
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

data class StartBookRequestValidation(
    val isValid: Boolean,
    val errorMessage: String? = null,
    val matchedExistingBook: Book? = null,
    val resolvedBookName: String = "",
    val resolvedAuthor: String = "",
    val resolvedPageCount: Int = 0
)

data class FinishBookRequestValidation(
    val isValid: Boolean,
    val errorMessage: String? = null
)

data class LibraryRequestActionResult(
    val success: Boolean,
    val message: String,
    val earnedStars: Int = 0,
    val request: LibraryBookRequest? = null,
    val queuedForQuotaSync: Boolean = false
)

data class LibrarySyncStatus(
    val attempted: Boolean = false,
    val succeeded: Boolean = false,
    val quotaExceeded: Boolean = false,
    val pendingOutboxCount: Int = 0,
    val needsRecovery: Boolean = false,
    val syncedRequestsCount: Int = 0,
    val newPendingFetchedCount: Int = 0,
    val statusMessage: String = ""
)

/**
 * Veli -> Öğretmen Kitap Ekleme / Okumaya Başlama ve Kitap Bitirme Talepleri
 * Kalıcı Veri & İş Mantığı Yöneticisi (Firestore SSOT + Yerel Önbellek + Kota Giden Kutusu)
 */
object LibraryRequestPersistenceHelper {
    private const val TAG = "LibraryRequestHelper"
    private const val PREFS_NAME = "biriz_library_requests_prefs"
    private const val KEY_REQUESTS_PREFIX = "lib_requests_"
    private const val KEY_PENDING_SYNC_PREFIX = "lib_requests_pending_sync_"
    private const val KEY_FULL_HISTORY_BACKFILL_V1_PREFIX = "lib_req_full_history_v1_"
    private const val KEY_SCOPED_REQ_SYNC_AT_PREFIX = "lib_req_scoped_sync_at_"
    private const val KEY_SCOPED_REQ_PULSE_TS_PREFIX = "lib_req_scoped_pulse_ts_"
    private const val COLLECTION_NAME = "library_requests"
    const val DOMAIN_LIBRARY_REQUESTS = "library_requests"
    const val FIRESTORE_REQUESTS_LIMIT = 25L
    const val PARENT_REQUESTS_TTL_MS = 15L * 60_000L
    private const val FULL_HISTORY_PAGE_SIZE = 200
    private const val FULL_HISTORY_MAX_PAGES = 25

    private val syncScope = CoroutineScope(Dispatchers.IO)
    private val prefsLock = Any()
    private val actionLock = Any()
    private val localListeners = ConcurrentHashMap<String, CopyOnWriteArrayList<(List<LibraryBookRequest>) -> Unit>>()
    private val classSyncMutexes = ConcurrentHashMap<String, Mutex>()
    private val lastScopedReqFetchAtMs = ConcurrentHashMap<String, Long>()

    private fun getFirestore(context: Context): FirebaseFirestore? {
        return try {
            FirestoreProvider.get(context)
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun getQuickBearerToken(): String? {
        return try {
            withTimeoutOrNull(1800L) {
                Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
            }
        } catch (_: Exception) {
            null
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

    fun hasPendingOutbox(context: Context, classId: String): Boolean {
        if (classId.isBlank() || classId == "default") return false
        return loadOutboxRequests(context.applicationContext ?: context, classId).isNotEmpty()
    }

    fun hasCompletedFullHistorySync(context: Context, classId: String): Boolean {
        if (classId.isBlank()) return false
        val appCtx = context.applicationContext ?: context
        return synchronized(prefsLock) {
            appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean("$KEY_FULL_HISTORY_BACKFILL_V1_PREFIX$classId", false)
        }
    }

    private fun markFullHistorySyncDone(context: Context, classId: String) {
        if (classId.isBlank()) return
        val appCtx = context.applicationContext ?: context
        synchronized(prefsLock) {
            appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("$KEY_FULL_HISTORY_BACKFILL_V1_PREFIX$classId", true)
                .apply()
        }
    }

    /**
     * Sınıf kitaplığında Türkçe büyük/küçük harf duyarsız tam ad eşleşmesi arar.
     */
    fun findMatchingLibraryBook(books: List<Book>, rawName: String): Book? {
        val cleanUpper = TurkishTextHelper.toTurkishUpperCase(rawName.trim())
        if (cleanUpper.isBlank()) return null
        return books.firstOrNull { b ->
            TurkishTextHelper.toTurkishUpperCase(b.name.trim()) == cleanUpper
        }
    }

    /**
     * Takvim günü başlangıcını (00:00:00.000) döndürerek tarih karşılaştırmalarını saat farkından bağımsız yapar.
     */
    fun normalizeCalendarDayStart(millis: Long): Long {
        if (millis <= 0L) return 0L
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    /**
     * Takvim günü sonunu (23:59:59.999) döndürerek DatePicker üst sınırlarında bugünün seçilebilmesini sağlar.
     */
    fun normalizeCalendarDayEnd(millis: Long): Long {
        if (millis <= 0L) return 0L
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    /**
     * Verilen tarihten 1 takvim ayı öncesinin gün başlangıcını (00:00:00.000) döndürür.
     * Ay uzunlukları (28/29/30/31) Calendar.MONTH tarafından otomatik yönetilir.
     */
    fun subtractOneCalendarMonthStart(millis: Long): Long {
        if (millis <= 0L) return 0L
        val cal = Calendar.getInstance().apply {
            timeInMillis = normalizeCalendarDayStart(millis)
            add(Calendar.MONTH, -1)
        }
        return normalizeCalendarDayStart(cal.timeInMillis)
    }

    /**
     * Veli tarafından gönderilecek kitap ekleme / okumaya başlama talebini doğrular.
     * Kitap sınıf kütüphanesinde kayıtlıysa kitap adı, yazar ve sayfa sayısı kütüphanedeki kayıttan kilitli olarak alınır.
     */
    fun validateStartBookRequest(
        studentId: String,
        rawBookName: String,
        rawAuthor: String,
        enteredPageCount: Int,
        startDateMs: Long,
        classBooks: List<Book>,
        existingRequests: List<LibraryBookRequest>,
        nowMs: Long = System.currentTimeMillis()
    ): StartBookRequestValidation {
        if (studentId.isBlank()) {
            return StartBookRequestValidation(false, "Öğrenci bilgisi bulunamadı.")
        }
        val trimmedName = rawBookName.trim()
        if (trimmedName.isBlank()) {
            return StartBookRequestValidation(false, "Lütfen kitap adını girin.")
        }
        if (startDateMs <= 0L) {
            return StartBookRequestValidation(false, "Lütfen geçerli bir başlama tarihi seçin.")
        }
        val startDayStartMs = normalizeCalendarDayStart(startDateMs)
        val todayDayStartMs = normalizeCalendarDayStart(nowMs)
        val minStartDayStartMs = subtractOneCalendarMonthStart(todayDayStartMs)
        if (startDayStartMs > todayDayStartMs) {
            return StartBookRequestValidation(false, "Başlama tarihi bugünden ileri bir tarih olamaz.")
        }
        if (startDayStartMs < minStartDayStartMs) {
            return StartBookRequestValidation(false, "Başlama tarihi bugünden en fazla 1 ay önce olabilir.")
        }

        val matched = findMatchingLibraryBook(classBooks, trimmedName)
        val resolvedName = matched?.name?.trim() ?: TurkishTextHelper.toTurkishTitleCase(trimmedName)
        val resolvedAuthor = matched?.author?.trim() ?: TurkishTextHelper.toTurkishTitleCase(rawAuthor.trim())
        val resolvedPageCount = matched?.pageCount ?: enteredPageCount

        if (resolvedPageCount <= 0) {
            return StartBookRequestValidation(
                isValid = false,
                errorMessage = "Sayfa sayısı 0'dan büyük olmalıdır.",
                matchedExistingBook = matched
            )
        }

        // Öğrenci bu kitabı zaten aktif olarak okuyorsa mükerrer başlama talebini engelle
        if (matched != null) {
            val alreadyReading = matched.activeAssignments.any { it.studentId == studentId } ||
                matched.currentStudentId == studentId
            if (alreadyReading) {
                return StartBookRequestValidation(
                    isValid = false,
                    errorMessage = "Öğrenciniz bu kitabı zaten okumaktadır. Bitirdiyseniz 'Kitap Bitti' tuşunu kullanabilirsiniz.",
                    matchedExistingBook = matched,
                    resolvedBookName = resolvedName,
                    resolvedAuthor = resolvedAuthor,
                    resolvedPageCount = resolvedPageCount
                )
            }
        }

        // Aynı öğrenci + aynı kitap için zaten bekleyen bir başlama talebi var mı?
        val normalizedUpper = TurkishTextHelper.toTurkishUpperCase(resolvedName)
        val hasPendingSame = existingRequests.any { req ->
            req.status == LibraryRequestStatus.PENDING &&
                req.requestType == LibraryRequestType.START_BOOK &&
                req.studentId == studentId &&
                ((matched != null && req.existingBookId == matched.id) ||
                    TurkishTextHelper.toTurkishUpperCase(req.bookName.trim()) == normalizedUpper)
        }
        if (hasPendingSame) {
            return StartBookRequestValidation(
                isValid = false,
                errorMessage = "Bu kitap için öğretmen onayı bekleyen bir talebiniz zaten bulunuyor.",
                matchedExistingBook = matched,
                resolvedBookName = resolvedName,
                resolvedAuthor = resolvedAuthor,
                resolvedPageCount = resolvedPageCount
            )
        }

        return StartBookRequestValidation(
            isValid = true,
            matchedExistingBook = matched,
            resolvedBookName = resolvedName,
            resolvedAuthor = resolvedAuthor,
            resolvedPageCount = resolvedPageCount
        )
    }

    /**
     * Veli tarafından gönderilecek 'Kitap Bitti' talebini doğrular.
     */
    fun validateFinishBookRequest(
        studentId: String,
        book: Book,
        startDateMs: Long,
        endDateMs: Long,
        existingRequests: List<LibraryBookRequest>,
        nowMs: Long = System.currentTimeMillis()
    ): FinishBookRequestValidation {
        if (studentId.isBlank() || book.id.isBlank()) {
            return FinishBookRequestValidation(false, "Kitap veya öğrenci bilgisi eksik.")
        }
        if (endDateMs <= 0L) {
            return FinishBookRequestValidation(false, "Lütfen geçerli bir bitiş tarihi seçin.")
        }
        val endDayStartMs = normalizeCalendarDayStart(endDateMs)
        val todayDayStartMs = normalizeCalendarDayStart(nowMs)
        if (endDayStartMs > todayDayStartMs) {
            return FinishBookRequestValidation(false, "Bitiş tarihi bugünden ileri bir tarih olamaz.")
        }
        if (startDateMs > 0L && endDayStartMs < normalizeCalendarDayStart(startDateMs)) {
            return FinishBookRequestValidation(false, "Bitiş tarihi, okumaya başlama tarihinden önce olamaz.")
        }

        val normalizedUpper = TurkishTextHelper.toTurkishUpperCase(book.name.trim())
        val hasPendingFinish = existingRequests.any { req ->
            req.status == LibraryRequestStatus.PENDING &&
                req.requestType == LibraryRequestType.FINISH_BOOK &&
                req.studentId == studentId &&
                (req.existingBookId == book.id ||
                    TurkishTextHelper.toTurkishUpperCase(req.bookName.trim()) == normalizedUpper)
        }
        if (hasPendingFinish) {
            return FinishBookRequestValidation(false, "Bu kitap için öğretmen onayı bekleyen bir bitirme talebiniz zaten var.")
        }

        return FinishBookRequestValidation(true)
    }

    fun loadRequests(context: Context, classId: String): List<LibraryBookRequest> {
        if (classId.isBlank()) return emptyList()
        val jsonStr = synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString("$KEY_REQUESTS_PREFIX$classId", null)
        } ?: return emptyList()

        return try {
            val arr = JSONArray(jsonStr)
            val list = mutableListOf<LibraryBookRequest>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val req = deserializeRequest(obj)
                if (req.id.isNotBlank() && req.studentId.isNotBlank() && req.bookName.isNotBlank()) {
                    list.add(req)
                }
            }
            list.distinctBy { it.id }.sortedByDescending { it.createdAt }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse cached library requests for $classId", e)
            emptyList()
        }
    }

    private fun saveRequestsLocalOnly(context: Context, classId: String, requests: List<LibraryBookRequest>) {
        if (classId.isBlank()) return
        val sorted = requests.distinctBy { it.id }.sortedByDescending { it.createdAt }
        val arr = JSONArray()
        sorted.forEach { arr.put(serializeRequest(it)) }
        synchronized(prefsLock) {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("$KEY_REQUESTS_PREFIX$classId", arr.toString())
                .apply()
        }
    }

    fun observeLocalRequests(
        context: Context,
        classId: String,
        onUpdate: (List<LibraryBookRequest>) -> Unit
    ): ListenerRegistration {
        if (classId.isBlank()) return ListenerRegistration { }
        val bucket = localListeners.computeIfAbsent(classId) { CopyOnWriteArrayList() }
        bucket.add(onUpdate)
        try {
            onUpdate(loadRequests(context, classId))
        } catch (_: Exception) {
        }
        return ListenerRegistration {
            localListeners[classId]?.remove(onUpdate)
        }
    }

    private fun notifyLocalListeners(classId: String, requests: List<LibraryBookRequest>) {
        if (classId.isBlank()) return
        val listeners = localListeners[classId] ?: return
        val snapshot = requests.distinctBy { it.id }.sortedByDescending { it.createdAt }
        listeners.forEach { cb ->
            try {
                cb(snapshot)
            } catch (_: Exception) {
            }
        }
    }

    fun loadOutboxRequests(context: Context, classId: String): List<LibraryBookRequest> {
        if (classId.isBlank() || classId == "default") return emptyList()
        val jsonStr = synchronized(prefsLock) {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString("$KEY_PENDING_SYNC_PREFIX$classId", null)
        } ?: return emptyList()
        return try {
            val arr = JSONArray(jsonStr)
            val list = mutableListOf<LibraryBookRequest>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val req = deserializeRequest(obj)
                if (req.id.isNotBlank() && req.studentId.isNotBlank() && req.bookName.isNotBlank()) {
                    list.add(req)
                }
            }
            list.distinctBy { it.id }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse pending library request outbox for $classId", e)
            emptyList()
        }
    }

    fun getPendingOutboxCount(context: Context, classId: String): Int {
        return loadOutboxRequests(context, classId).size
    }

    private fun saveOutboxRequestsLocalOnly(context: Context, classId: String, outbox: List<LibraryBookRequest>) {
        if (classId.isBlank() || classId == "default") return
        val deduped = outbox.distinctBy { it.id }
        synchronized(prefsLock) {
            val editor = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            if (deduped.isEmpty()) {
                editor.remove("$KEY_PENDING_SYNC_PREFIX$classId")
            } else {
                val arr = JSONArray()
                deduped.forEach { arr.put(serializeRequest(it)) }
                editor.putString("$KEY_PENDING_SYNC_PREFIX$classId", arr.toString())
            }
            editor.apply()
        }
    }

    private fun enqueueOutboxRequests(context: Context, classId: String, items: List<LibraryBookRequest>) {
        if (classId.isBlank() || classId == "default" || items.isEmpty()) return
        val map = LinkedHashMap<String, LibraryBookRequest>()
        loadOutboxRequests(context, classId).forEach { map[it.id] = it }
        items.forEach { map[it.id] = it }
        saveOutboxRequestsLocalOnly(context, classId, map.values.toList())
    }

    private fun removeFromOutbox(context: Context, classId: String, requestIds: Collection<String>) {
        if (classId.isBlank() || classId == "default" || requestIds.isEmpty()) return
        val removeSet = requestIds.filter { it.isNotBlank() }.toSet()
        if (removeSet.isEmpty()) return
        val current = loadOutboxRequests(context, classId)
        val remaining = current.filterNot { it.id in removeSet }
        if (remaining.size != current.size) {
            saveOutboxRequestsLocalOnly(context, classId, remaining)
        }
    }

    internal fun isSameBookTarget(a: LibraryBookRequest, b: LibraryBookRequest): Boolean {
        val aBookId = a.existingBookId?.trim().orEmpty()
        val bBookId = b.existingBookId?.trim().orEmpty()
        if (aBookId.isNotBlank() && bBookId.isNotBlank() && aBookId == bBookId) {
            return true
        }
        val aName = TurkishTextHelper.toTurkishUpperCase(a.bookName.trim())
        val bName = TurkishTextHelper.toTurkishUpperCase(b.bookName.trim())
        return aName.isNotBlank() && aName == bName
    }

    /**
     * Aynı öğrenci + aynı kitap + aynı talep türü için oluşmuş mükerrer bekleyen talepleri
     * (ör. çift tıklama veya çoklu cihaz çevrimdışı gönderim) tek seferde aynı kararla sonuçlandırır.
     */
    internal fun settleDuplicatePendingSiblings(
        allRequests: List<LibraryBookRequest>,
        resolvedRequest: LibraryBookRequest
    ): Pair<List<LibraryBookRequest>, List<LibraryBookRequest>> {
        val settledSiblings = mutableListOf<LibraryBookRequest>()
        val updatedList = allRequests.map { item ->
            when {
                item.id == resolvedRequest.id -> resolvedRequest
                item.status == LibraryRequestStatus.PENDING &&
                    item.studentId == resolvedRequest.studentId &&
                    item.requestType == resolvedRequest.requestType &&
                    isSameBookTarget(item, resolvedRequest) -> {
                    val syncedSibling = item.copy(
                        status = resolvedRequest.status,
                        existingBookId = resolvedRequest.existingBookId ?: item.existingBookId,
                        pageCount = resolvedRequest.pageCount.takeIf { it > 0 } ?: item.pageCount,
                        earnedStarsPreview = resolvedRequest.earnedStarsPreview,
                        rejectionReason = resolvedRequest.rejectionReason,
                        reviewedAt = resolvedRequest.reviewedAt,
                        reviewedByTeacherUid = resolvedRequest.reviewedByTeacherUid
                    )
                    settledSiblings.add(syncedSibling)
                    syncedSibling
                }
                else -> item
            }
        }.toMutableList()

        if (updatedList.none { it.id == resolvedRequest.id }) {
            updatedList.add(0, resolvedRequest)
        }
        return updatedList.distinctBy { it.id }.sortedByDescending { it.createdAt } to settledSiblings
    }

    /**
     * Sunucudan gelen talepleri yerel önbellek ve giden kutusuyla (outbox) güvenli biçimde birleştirir:
     * - Kota/ağ kesintisi nedeniyle sunucuya yazılamamış öğretmen onay/red kararları (outbox)
     *   sunucudan gelen eski PENDING anlık görüntüsü tarafından ASLA geri döndürülmez.
     * - Sorgu limiti (`limit`) dolduğunda yerel geçmiş/bekleyen talepler silinmez.
     * Returns (mergedRequests, confirmedOutboxIdsToRemove).
     */
    internal fun mergeCloudRequestsWithLocalState(
        localRequests: List<LibraryBookRequest>,
        outboxRequests: List<LibraryBookRequest>,
        cloudRequests: List<LibraryBookRequest>,
        queryLimit: Int,
        isFromCache: Boolean,
        includesDedicatedPendingQuery: Boolean = false,
        forceAuthoritativeFullReplace: Boolean = false
    ): Pair<List<LibraryBookRequest>, Set<String>> {
        val outboxById = outboxRequests.associateBy { it.id }
        val cloudById = cloudRequests.associateBy { it.id }
        val confirmedIds = mutableSetOf<String>()
        val merged = LinkedHashMap<String, LibraryBookRequest>()

        cloudRequests.forEach { cloudReq ->
            val outboxReq = outboxById[cloudReq.id]
            if (outboxReq != null) {
                if (outboxReq.status != LibraryRequestStatus.PENDING) {
                    val serverConfirmedDecision = !isFromCache &&
                        cloudReq.status == outboxReq.status &&
                        (outboxReq.reviewedAt == null || cloudReq.reviewedAt == outboxReq.reviewedAt)
                    if (serverConfirmedDecision) {
                        confirmedIds.add(cloudReq.id)
                        merged[cloudReq.id] = cloudReq
                    } else {
                        // Öğretmenin yerel onayı/reddi sunucu rollback veya eski önbellek karşısında korunur
                        merged[cloudReq.id] = outboxReq
                    }
                } else {
                    if (cloudReq.status != LibraryRequestStatus.PENDING) {
                        confirmedIds.add(cloudReq.id)
                        merged[cloudReq.id] = cloudReq
                    } else {
                        if (!isFromCache) {
                            confirmedIds.add(cloudReq.id)
                        }
                        merged[cloudReq.id] = cloudReq
                    }
                }
            } else {
                merged[cloudReq.id] = cloudReq
            }
        }

        val mayBeTruncated = !forceAuthoritativeFullReplace &&
            (isFromCache || (queryLimit > 0 && cloudRequests.size >= queryLimit))
        if (mayBeTruncated) {
            localRequests.forEach { localReq ->
                if (localReq.id !in merged && localReq.id !in cloudById) {
                    merged[localReq.id] = localReq
                }
            }
        } else if (!includesDedicatedPendingQuery) {
            // Limit dolmamış olsa bile eski bir PENDING yerel talebin kazara kaybolmasını engelle
            localRequests.forEach { localReq ->
                if (localReq.status == LibraryRequestStatus.PENDING &&
                    localReq.id in outboxById &&
                    localReq.id !in merged
                ) {
                    merged[localReq.id] = localReq
                }
            }
        }

        outboxById.forEach { (id, outboxReq) ->
            if (id !in confirmedIds && id !in merged) {
                merged[id] = outboxReq
            }
        }

        val sorted = merged.values.distinctBy { it.id }.sortedByDescending { it.createdAt }
        return sorted to confirmedIds
    }

    /**
     * Veli yeni kitap girişi / okumaya başlama talebi gönderir.
     */
    fun submitStartBookRequest(
        context: Context,
        classId: String,
        student: Student,
        parentName: String,
        parentEmail: String,
        rawBookName: String,
        rawAuthor: String,
        enteredPageCount: Int,
        startDateMs: Long,
        classBooks: List<Book>
    ): LibraryRequestActionResult {
        val currentRequests = loadRequests(context, classId)
        val validation = validateStartBookRequest(
            studentId = student.id,
            rawBookName = rawBookName,
            rawAuthor = rawAuthor,
            enteredPageCount = enteredPageCount,
            startDateMs = startDateMs,
            classBooks = classBooks,
            existingRequests = currentRequests
        )
        if (!validation.isValid) {
            return LibraryRequestActionResult(false, validation.errorMessage ?: "Talep doğrulanamadı.")
        }

        val nowMs = System.currentTimeMillis()
        val existingRecords = LibraryPersistenceHelper.loadReadingRecords(context, classId)
        val alreadyReadBefore = LibraryPersistenceHelper.hasStudentPreviouslyReadBookIncludingSummary(
            context = context,
            classId = classId,
            records = existingRecords,
            studentId = student.id,
            bookId = validation.matchedExistingBook?.id,
            bookName = validation.resolvedBookName
        )
        val previewStars = if (alreadyReadBefore) 0 else LibraryPersistenceHelper.calculateReadingStars(validation.resolvedPageCount)
        val request = LibraryBookRequest(
            id = "lreq_${UUID.randomUUID()}",
            classId = classId,
            studentId = student.id,
            studentName = student.fullName,
            studentNumber = student.studentNumber,
            parentEmail = parentEmail.trim(),
            parentName = parentName.trim().ifBlank { "Veli" },
            requestType = LibraryRequestType.START_BOOK,
            status = LibraryRequestStatus.PENDING,
            existingBookId = validation.matchedExistingBook?.id,
            bookName = validation.resolvedBookName,
            author = validation.resolvedAuthor,
            pageCount = validation.resolvedPageCount,
            startDate = startDateMs,
            endDate = null,
            earnedStarsPreview = previewStars,
            rejectionReason = "",
            createdAt = nowMs,
            reviewedAt = null,
            reviewedByTeacherUid = ""
        )

        val updatedList = listOf(request) + currentRequests.filter { it.id != request.id }
        saveRequestsLocalOnly(context, classId, updatedList)
        enqueueOutboxRequests(context, classId, listOf(request))
        notifyLocalListeners(classId, updatedList)
        uploadRequestsToFirestore(context, classId, listOf(request))
        CloudflarePushRelayHelper.notifyPush(
            classId = classId,
            targetRole = "teacher",
            title = "📚 Yeni Kitap Okuma Talebi",
            body = "${student.fullName} • ${request.bookName}",
            type = com.example.data.model.NotificationType.LIBRARY,
            notifId = "lib_req_${request.id}",
            targetSubPage = "KITAPLIK",
            targetId = request.id
        )

        val submitMsg = if (alreadyReadBefore) {
            "📚 Tekrar okuma talebiniz öğretmeninize gönderildi (yıldız yalnızca ilk okumada verilir • 0 ⭐)."
        } else {
            "📚 Kitap talebiniz öğretmeninize gönderildi. Onaylandığında okuma kaydınız başlayacaktır."
        }
        return LibraryRequestActionResult(
            success = true,
            message = submitMsg,
            earnedStars = previewStars,
            request = request,
            queuedForQuotaSync = FirestoreQuotaGuard.isForegroundCoolingDown()
        )
    }

    /**
     * Veli aktif okunan bir kitap için 'Kitap Bitti' talebi gönderir.
     */
    fun submitFinishBookRequest(
        context: Context,
        classId: String,
        student: Student,
        parentName: String,
        parentEmail: String,
        book: Book,
        startDateMs: Long,
        endDateMs: Long
    ): LibraryRequestActionResult {
        val currentRequests = loadRequests(context, classId)
        val validation = validateFinishBookRequest(
            studentId = student.id,
            book = book,
            startDateMs = startDateMs,
            endDateMs = endDateMs,
            existingRequests = currentRequests
        )
        if (!validation.isValid) {
            return LibraryRequestActionResult(false, validation.errorMessage ?: "Talep doğrulanamadı.")
        }

        val nowMs = System.currentTimeMillis()
        val resolvedStartMs = if (startDateMs > 0L) startDateMs else endDateMs
        val existingRecords = LibraryPersistenceHelper.loadReadingRecords(context, classId)
        val alreadyReadBefore = LibraryPersistenceHelper.hasStudentPreviouslyReadBookIncludingSummary(
            context = context,
            classId = classId,
            records = existingRecords,
            studentId = student.id,
            bookId = book.id,
            bookName = book.name
        )
        val expectedStars = if (alreadyReadBefore) 0 else LibraryPersistenceHelper.calculateReadingStars(book.pageCount)
        val request = LibraryBookRequest(
            id = "lreq_${UUID.randomUUID()}",
            classId = classId,
            studentId = student.id,
            studentName = student.fullName,
            studentNumber = student.studentNumber,
            parentEmail = parentEmail.trim(),
            parentName = parentName.trim().ifBlank { "Veli" },
            requestType = LibraryRequestType.FINISH_BOOK,
            status = LibraryRequestStatus.PENDING,
            existingBookId = book.id,
            bookName = book.name.trim(),
            author = book.author.trim(),
            pageCount = book.pageCount,
            startDate = resolvedStartMs,
            endDate = endDateMs,
            earnedStarsPreview = expectedStars,
            rejectionReason = "",
            createdAt = nowMs,
            reviewedAt = null,
            reviewedByTeacherUid = ""
        )

        val updatedList = listOf(request) + currentRequests.filter { it.id != request.id }
        saveRequestsLocalOnly(context, classId, updatedList)
        enqueueOutboxRequests(context, classId, listOf(request))
        notifyLocalListeners(classId, updatedList)
        uploadRequestsToFirestore(context, classId, listOf(request))
        CloudflarePushRelayHelper.notifyPush(
            classId = classId,
            targetRole = "teacher",
            title = "🏁 Kitap Bitirme Onay Talebi",
            body = "${student.fullName} • ${request.bookName}",
            type = com.example.data.model.NotificationType.LIBRARY,
            notifId = "lib_req_${request.id}",
            targetSubPage = "KITAPLIK",
            targetId = request.id
        )

        val finishSubmitMsg = if (alreadyReadBefore) {
            "🏁 Tekrar okuma bitirme talebiniz öğretmeninize gönderildi (tekrar okumada yıldız eklenmez • 0 ⭐)."
        } else {
            "🏁 Kitap bitirme talebiniz öğretmeninize gönderildi."
        }
        return LibraryRequestActionResult(
            success = true,
            message = finishSubmitMsg,
            earnedStars = expectedStars,
            request = request,
            queuedForQuotaSync = FirestoreQuotaGuard.isForegroundCoolingDown()
        )
    }

    /**
     * Öğretmen talebi onaylar:
     * - START_BOOK: Kitap kütüphanede yoksa ekler + öğrencinin belirttiği başlama tarihinde ödünç başlatır;
     *               kütüphanede varsa o kitabı öğrencinin belirttiği başlama tarihinde ödünç başlatır.
     * - FINISH_BOOK: Kitabı öğrenciden iade alır, okuma geçmişine kaydeder ve yalnızca ilk okumada Kitap Kurdu yıldızını verir.
     */
    fun approveRequest(
        context: Context,
        classId: String,
        request: LibraryBookRequest,
        students: List<Student>
    ): LibraryRequestActionResult = synchronized(actionLock) {
        if (request.status != LibraryRequestStatus.PENDING) {
            return@synchronized LibraryRequestActionResult(false, "Bu talep daha önce sonuçlandırılmış.")
        }
        val persistedCurrent = loadRequests(context, classId).firstOrNull { it.id == request.id }
        if (persistedCurrent != null && persistedCurrent.status != LibraryRequestStatus.PENDING) {
            return@synchronized LibraryRequestActionResult(false, "Bu talep daha önce sonuçlandırılmış.")
        }

        val currentBooks = LibraryPersistenceHelper.loadBooks(context, classId)
        val matchedStudent = students.firstOrNull { it.id == request.studentId }
        val resolvedStudentName = matchedStudent?.fullName?.takeIf { it.isNotBlank() } ?: request.studentName
        val resolvedStudentNumber = matchedStudent?.studentNumber?.takeIf { it.isNotBlank() } ?: request.studentNumber
        val teacherUid = try { Firebase.auth.currentUser?.uid ?: "" } catch (_: Throwable) { "" }
        val nowMs = System.currentTimeMillis()

        return when (request.requestType) {
            LibraryRequestType.START_BOOK -> {
                val existingBook = currentBooks.firstOrNull { !request.existingBookId.isNullOrBlank() && it.id == request.existingBookId }
                    ?: findMatchingLibraryBook(currentBooks, request.bookName)

                val resolvedBookId: String
                val resolvedPageCount: Int
                val rawStartMs = if (request.startDate > 0L) request.startDate else nowMs
                val startMs = if (rawStartMs > normalizeCalendarDayEnd(nowMs)) nowMs else rawStartMs
                val startStr = SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(Date(startMs))

                if (existingBook != null) {
                    val targetStudent = matchedStudent ?: Student(
                        id = request.studentId,
                        fullName = resolvedStudentName,
                        studentNumber = resolvedStudentNumber,
                        gender = ""
                    )
                    LibraryPersistenceHelper.borrowBook(
                        context = context,
                        classId = classId,
                        bookId = existingBook.id,
                        students = listOf(targetStudent),
                        assignmentDate = startMs
                    )
                    resolvedBookId = existingBook.id
                    resolvedPageCount = existingBook.pageCount
                } else {
                    val titleCasedName = TurkishTextHelper.toTurkishTitleCase(request.bookName)
                    val titleCasedAuthor = TurkishTextHelper.toTurkishTitleCase(request.author)
                    val createdBook = LibraryPersistenceHelper.addBook(
                        context = context,
                        classRoomId = classId,
                        name = titleCasedName,
                        author = titleCasedAuthor,
                        pageCount = request.pageCount.coerceAtLeast(1),
                        registrationNo = 0,
                        initialStudentId = request.studentId,
                        initialStudentName = resolvedStudentName,
                        assignmentDate = startStr
                    )
                    resolvedBookId = createdBook.id
                    resolvedPageCount = createdBook.pageCount
                }

                val existingRecords = LibraryPersistenceHelper.loadReadingRecords(context, classId)
                val alreadyReadBefore = LibraryPersistenceHelper.hasStudentPreviouslyReadBookIncludingSummary(
                    context = context,
                    classId = classId,
                    records = existingRecords,
                    studentId = request.studentId,
                    bookId = resolvedBookId,
                    bookName = existingBook?.name ?: request.bookName
                )
                val previewStars = if (alreadyReadBefore) 0 else LibraryPersistenceHelper.calculateReadingStars(resolvedPageCount)

                val updatedReq = request.copy(
                    status = LibraryRequestStatus.APPROVED,
                    existingBookId = resolvedBookId,
                    pageCount = resolvedPageCount,
                    earnedStarsPreview = previewStars,
                    reviewedAt = nowMs,
                    reviewedByTeacherUid = teacherUid
                )
                persistUpdatedRequest(context, classId, updatedReq)

                val repeatSuffix = if (alreadyReadBefore) " (tekrar okuma • 0 ⭐)" else ""
                val isQuotaCoolingDown = FirestoreQuotaGuard.isForegroundCoolingDown()
                val quotaSuffix = if (isQuotaCoolingDown) " (Kota yenilenince buluta otomatik gönderilecek)" else ""
                val actionMsg = if (existingBook != null) {
                    "✅ Onaylandı! \"${request.bookName}\" kitabı $resolvedStudentName için okuma kaydına alındı$repeatSuffix.$quotaSuffix"
                } else {
                    "✅ Onaylandı! \"${request.bookName}\" kitaplığa eklendi ve $resolvedStudentName için okuma kaydı başlatıldı$repeatSuffix.$quotaSuffix"
                }
                LibraryRequestActionResult(
                    success = true,
                    message = actionMsg,
                    earnedStars = previewStars,
                    request = updatedReq,
                    queuedForQuotaSync = isQuotaCoolingDown
                )
            }

            LibraryRequestType.FINISH_BOOK -> {
                val targetBook = currentBooks.firstOrNull { !request.existingBookId.isNullOrBlank() && it.id == request.existingBookId }
                    ?: findMatchingLibraryBook(currentBooks, request.bookName)

                if (targetBook == null) {
                    return@synchronized LibraryRequestActionResult(
                        false,
                        "İlgili kitap kütüphanede bulunamadı. Kitap silinmiş olabilir; talebi reddedebilirsiniz."
                    )
                }

                val rawFinishMs = request.endDate?.takeIf { it > 0L } ?: nowMs
                val todayEndMs = normalizeCalendarDayEnd(nowMs)
                val finishMs = when {
                    rawFinishMs > todayEndMs -> nowMs
                    request.startDate > 0L &&
                        normalizeCalendarDayStart(rawFinishMs) < normalizeCalendarDayStart(request.startDate) ->
                        minOf(request.startDate, nowMs)
                    else -> rawFinishMs
                }
                val earnedStars = LibraryPersistenceHelper.returnBook(
                    context = context,
                    classRoomId = classId,
                    bookId = targetBook.id,
                    studentId = request.studentId,
                    studentName = resolvedStudentName,
                    startDate = request.startDate,
                    returnDate = finishMs
                )

                val updatedReq = request.copy(
                    status = LibraryRequestStatus.APPROVED,
                    existingBookId = targetBook.id,
                    pageCount = targetBook.pageCount,
                    earnedStarsPreview = earnedStars,
                    reviewedAt = nowMs,
                    reviewedByTeacherUid = teacherUid
                )
                persistUpdatedRequest(context, classId, updatedReq)

                val isQuotaCoolingDown = FirestoreQuotaGuard.isForegroundCoolingDown()
                val quotaSuffix = if (isQuotaCoolingDown) " (Kota yenilenince buluta otomatik gönderilecek)" else ""
                val finishMsg = if (earnedStars > 0) {
                    "🎉 Onaylandı! $resolvedStudentName \"${targetBook.name}\" kitabını tamamladı (+$earnedStars ⭐).$quotaSuffix"
                } else {
                    "✅ Onaylandı! $resolvedStudentName \"${targetBook.name}\" kitabını tekrar tamamladı (yıldız yalnızca ilk okumada verilir • 0 ⭐).$quotaSuffix"
                }
                LibraryRequestActionResult(
                    success = true,
                    message = finishMsg,
                    earnedStars = earnedStars,
                    request = updatedReq,
                    queuedForQuotaSync = isQuotaCoolingDown
                )
            }
        }
    }

    /**
     * Öğretmen talebi reddeder (isteğe bağlı açıklama ile).
     */
    fun rejectRequest(
        context: Context,
        classId: String,
        request: LibraryBookRequest,
        reason: String = ""
    ): LibraryRequestActionResult = synchronized(actionLock) {
        if (request.status != LibraryRequestStatus.PENDING) {
            return@synchronized LibraryRequestActionResult(false, "Bu talep daha önce sonuçlandırılmış.")
        }
        val persistedCurrent = loadRequests(context, classId).firstOrNull { it.id == request.id }
        if (persistedCurrent != null && persistedCurrent.status != LibraryRequestStatus.PENDING) {
            return@synchronized LibraryRequestActionResult(false, "Bu talep daha önce sonuçlandırılmış.")
        }
        val teacherUid = try { Firebase.auth.currentUser?.uid ?: "" } catch (_: Throwable) { "" }
        val updatedReq = request.copy(
            status = LibraryRequestStatus.REJECTED,
            rejectionReason = reason.trim(),
            reviewedAt = System.currentTimeMillis(),
            reviewedByTeacherUid = teacherUid
        )
        persistUpdatedRequest(context, classId, updatedReq)
        val isQuotaCoolingDown = FirestoreQuotaGuard.isForegroundCoolingDown()
        val quotaSuffix = if (isQuotaCoolingDown) " (Kota yenilenince buluta gönderilecek)" else ""
        LibraryRequestActionResult(
            success = true,
            message = "Talep reddedildi ve veliye bilgi iletildi.$quotaSuffix",
            request = updatedReq,
            queuedForQuotaSync = isQuotaCoolingDown
        )
    }

    /**
     * Veli, henüz öğretmen tarafından incelenmemiş bekleyen talebini geri çeker.
     */
    fun cancelPendingRequest(context: Context, classId: String, requestId: String) {
        if (classId.isBlank() || requestId.isBlank()) return
        val current = loadRequests(context, classId)
        val filtered = current.filter { it.id != requestId }
        saveRequestsLocalOnly(context, classId, filtered)
        removeFromOutbox(context, classId, listOf(requestId))
        notifyLocalListeners(classId, filtered)

        if (classId != "default") {
            syncScope.launch {
                try {
                    getFirestore(context)
                        ?.collection("classrooms")?.document(classId)
                        ?.collection(COLLECTION_NAME)?.document(requestId)
                        ?.delete()
                } catch (e: Exception) {
                    Log.e(TAG, "Error deleting pending library request $requestId", e)
                }
            }
        }
    }

    private fun persistUpdatedRequest(context: Context, classId: String, updated: LibraryBookRequest) {
        val current = loadRequests(context, classId)
        val (updatedList, settledSiblings) = settleDuplicatePendingSiblings(current, updated)
        val changedRequests = listOf(updated) + settledSiblings

        saveRequestsLocalOnly(context, classId, updatedList)
        enqueueOutboxRequests(context, classId, changedRequests)
        notifyLocalListeners(classId, updatedList)
        uploadRequestsToFirestore(context, classId, changedRequests)

        if (updated.status == LibraryRequestStatus.APPROVED || updated.status == LibraryRequestStatus.REJECTED) {
            val isApproved = updated.status == LibraryRequestStatus.APPROVED
            val title = if (isApproved) "✅ Kitap Talebi Onaylandı" else "📚 Kitap Talebi Sonuçlandı"
            val body = if (isApproved) {
                val starSuffix = if (updated.requestType == LibraryRequestType.FINISH_BOOK && updated.earnedStarsPreview > 0) {
                    " (+${updated.earnedStarsPreview} ⭐)"
                } else ""
                "${updated.studentName} • ${updated.bookName}$starSuffix"
            } else {
                val reasonSuffix = updated.rejectionReason.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""
                "${updated.bookName} talebi reddedildi$reasonSuffix"
            }
            CloudflarePushRelayHelper.notifyPush(
                classId = classId,
                targetRole = "parent",
                targetStudentIds = listOf(updated.studentId),
                title = title,
                body = body,
                type = com.example.data.model.NotificationType.LIBRARY,
                notifId = "lib_res_${updated.id}_${updated.status.name}",
                targetSubPage = "KITAPLIK",
                targetId = updated.id
            )
        }
    }

    private fun buildFirestoreMap(classId: String, request: LibraryBookRequest): HashMap<String, Any?> {
        return hashMapOf(
            "id" to request.id,
            "classId" to classId,
            "studentId" to request.studentId,
            "studentName" to request.studentName,
            "studentNumber" to request.studentNumber,
            "parentEmail" to request.parentEmail,
            "parentName" to request.parentName,
            "requestType" to request.requestType.name,
            "status" to request.status.name,
            "existingBookId" to request.existingBookId,
            "bookName" to request.bookName,
            "author" to request.author,
            "pageCount" to request.pageCount,
            "startDate" to request.startDate,
            "endDate" to request.endDate,
            "earnedStarsPreview" to request.earnedStarsPreview,
            "rejectionReason" to request.rejectionReason,
            "createdAt" to request.createdAt,
            "reviewedAt" to request.reviewedAt,
            "reviewedByTeacherUid" to request.reviewedByTeacherUid
        )
    }

    private fun uploadRequestsToFirestore(
        context: Context,
        classId: String,
        requests: List<LibraryBookRequest>
    ) {
        if (classId.isBlank() || classId == "default" || requests.isEmpty()) return
        val appCtx = context.applicationContext ?: context
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            FirestoreQuotaGuard.markDomainNeedsRecovery(appCtx, classId, DOMAIN_LIBRARY_REQUESTS)
            return
        }
        val db = getFirestore(appCtx) ?: return
        requests.forEach { request ->
            try {
                db.collection("classrooms").document(classId)
                    .collection(COLLECTION_NAME).document(request.id)
                    .set(buildFirestoreMap(classId, request), SetOptions.merge())
                    .addOnSuccessListener {
                        removeFromOutbox(appCtx, classId, listOf(request.id))
                        ClassActivityPulseHelper.markActivity(appCtx, classId, ActivityPulseDomain.LIBRARY_REQUESTS)
                    }
                    .addOnFailureListener { e ->
                        if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                            FirestoreQuotaGuard.recordQuotaExceeded(
                                context = appCtx,
                                source = "library_requests_write:$classId",
                                classId = classId,
                                domain = DOMAIN_LIBRARY_REQUESTS
                            )
                        } else {
                            FirestoreQuotaGuard.markDomainNeedsRecovery(appCtx, classId, DOMAIN_LIBRARY_REQUESTS)
                        }
                        Log.w(TAG, "Library request ${request.id} queued in outbox after Firestore failure: ${e.message}")
                    }
            } catch (e: Exception) {
                if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "library_requests_write:$classId", classId, DOMAIN_LIBRARY_REQUESTS)
                }
                Log.e(TAG, "Error uploading library request ${request.id} to Firestore", e)
            }
        }
    }

    fun observeFirestoreRequests(
        context: Context,
        classId: String,
        onUpdate: (List<LibraryBookRequest>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        val channelKey = "library_requests:$classId"
        return FirestoreListenerHub.subscribe(
            key = channelKey,
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                try {
                    val colRef = db.collection("classrooms").document(classId)
                        .collection(COLLECTION_NAME)
                    val mergeLock = Any()
                    var latestRecentList: List<LibraryBookRequest> = emptyList()
                    var latestPendingList: List<LibraryBookRequest> = emptyList()
                    var recentFromServer = false
                    var pendingFromServer = false

                    fun publishCombined() {
                        val combinedCloud: List<LibraryBookRequest>
                        val combinedIsFromCache: Boolean
                        val hasAuthoritativePending: Boolean
                        val recentCount: Int
                        synchronized(mergeLock) {
                            combinedCloud = (latestPendingList + latestRecentList)
                                .distinctBy { it.id }
                                .sortedByDescending { it.createdAt }
                            combinedIsFromCache = !(recentFromServer && pendingFromServer)
                            hasAuthoritativePending = pendingFromServer
                            recentCount = latestRecentList.size
                        }
                        val localList = loadRequests(appCtx, classId)
                        val outboxList = loadOutboxRequests(appCtx, classId)
                        val (merged, confirmedOutboxIds) = mergeCloudRequestsWithLocalState(
                            localRequests = localList,
                            outboxRequests = outboxList,
                            cloudRequests = combinedCloud,
                            queryLimit = FIRESTORE_REQUESTS_LIMIT.toInt(),
                            isFromCache = combinedIsFromCache,
                            includesDedicatedPendingQuery = hasAuthoritativePending
                        )
                        if (confirmedOutboxIds.isNotEmpty()) {
                            removeFromOutbox(appCtx, classId, confirmedOutboxIds)
                        }
                        saveRequestsLocalOnly(appCtx, classId, merged)
                        notifyLocalListeners(classId, merged)
                        dispatch(merged)

                        if (!combinedIsFromCache) {
                            val remainingOutbox = loadOutboxRequests(appCtx, classId)
                            val stillNeedsRecovery = FirestoreQuotaGuard.hasDomainNeedsRecovery(
                                appCtx,
                                classId,
                                DOMAIN_LIBRARY_REQUESTS
                            )
                            if (!hasCompletedFullHistorySync(appCtx, classId) &&
                                recentCount < FIRESTORE_REQUESTS_LIMIT.toInt()
                            ) {
                                // Tüm sınıf talepleri 25'lik canlı pencereye sığdı; ekstra okuma yapmadan işaretle
                                markFullHistorySyncDone(appCtx, classId)
                            }
                            val needsFullHistoryBackfill = !hasCompletedFullHistorySync(appCtx, classId)
                            if (remainingOutbox.isNotEmpty() ||
                                needsFullHistoryBackfill ||
                                (stillNeedsRecovery && recentCount >= FIRESTORE_REQUESTS_LIMIT.toInt())
                            ) {
                                syncScope.launch {
                                    syncPendingAndRecoverIfNeeded(appCtx, classId, force = false)
                                }
                            } else if (stillNeedsRecovery) {
                                FirestoreQuotaGuard.clearDomainRecovery(appCtx, classId, DOMAIN_LIBRARY_REQUESTS)
                            }
                        }
                    }

                    val recentReg = colRef
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(FIRESTORE_REQUESTS_LIMIT)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null || snapshot == null) {
                                FirestoreListenerHub.reportUpstreamError(channelKey, error)
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(
                                        context = appCtx,
                                        source = channelKey,
                                        classId = classId,
                                        domain = DOMAIN_LIBRARY_REQUESTS
                                    )
                                }
                                return@addSnapshotListener
                            }
                            try {
                                val parsed = snapshot.documents.mapNotNull { parseDocument(it, classId) }
                                    .distinctBy { it.id }
                                    .sortedByDescending { it.createdAt }
                                synchronized(mergeLock) {
                                    latestRecentList = parsed
                                    if (!snapshot.metadata.isFromCache) {
                                        recentFromServer = true
                                    }
                                }
                                publishCombined()
                            } catch (e: Exception) {
                                Log.e(TAG, "Error parsing library recent requests snapshot", e)
                            }
                        }

                    val pendingReg = colRef
                        .whereEqualTo("status", LibraryRequestStatus.PENDING.name)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null || snapshot == null) {
                                FirestoreListenerHub.reportUpstreamError(channelKey, error)
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(
                                        context = appCtx,
                                        source = "$channelKey:pending",
                                        classId = classId,
                                        domain = DOMAIN_LIBRARY_REQUESTS
                                    )
                                }
                                return@addSnapshotListener
                            }
                            try {
                                val parsed = snapshot.documents.mapNotNull { parseDocument(it, classId) }
                                    .distinctBy { it.id }
                                    .sortedByDescending { it.createdAt }
                                synchronized(mergeLock) {
                                    latestPendingList = parsed
                                    if (!snapshot.metadata.isFromCache) {
                                        pendingFromServer = true
                                    }
                                }
                                publishCombined()
                            } catch (e: Exception) {
                                Log.e(TAG, "Error parsing library pending requests snapshot", e)
                            }
                        }

                    ListenerRegistration {
                        recentReg.remove()
                        pendingReg.remove()
                    }
                } catch (e: Exception) {
                    FirestoreListenerHub.reportUpstreamError(channelKey, e)
                    Log.e(TAG, "Error subscribing to library requests for $classId", e)
                    null
                }
            },
            onUpdate = onUpdate
        )
    }

    /**
     * Veli rolü için yalnızca bağlı öğrencilerinin kitaplık taleplerini dinler.
     */
    fun observeFirestoreRequestsForStudents(
        context: Context,
        classId: String,
        studentIds: Collection<String>,
        onUpdate: (List<LibraryBookRequest>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val cleanIds = studentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        if (cleanIds.isEmpty() || cleanIds.size > 10) {
            return observeFirestoreRequests(context, classId, onUpdate)
        }
        val db = getFirestore(context) ?: return null
        val appCtx = context.applicationContext ?: context
        val scopedKey = "library_requests_students:$classId:${cleanIds.joinToString(",")}"
        return FirestoreListenerHub.subscribe(
            key = scopedKey,
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { dispatch ->
                try {
                    db.collection("classrooms").document(classId)
                        .collection(COLLECTION_NAME)
                        .whereIn("studentId", cleanIds)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null || snapshot == null) {
                                FirestoreListenerHub.reportUpstreamError(scopedKey, error)
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(
                                        context = appCtx,
                                        source = scopedKey,
                                        classId = classId,
                                        domain = DOMAIN_LIBRARY_REQUESTS
                                    )
                                }
                                return@addSnapshotListener
                            }
                            try {
                                val cloudList = snapshot.documents.mapNotNull { parseDocument(it, classId) }
                                    .distinctBy { it.id }
                                    .sortedByDescending { it.createdAt }
                                val isFromCache = snapshot.metadata.isFromCache
                                val scopedSet = cleanIds.toSet()
                                val allLocal = loadRequests(appCtx, classId)
                                val scopedLocal = allLocal.filter { it.studentId in scopedSet }
                                val scopedOutbox = loadOutboxRequests(appCtx, classId).filter { it.studentId in scopedSet }
                                val (mergedScoped, confirmedIds) = mergeCloudRequestsWithLocalState(
                                    localRequests = scopedLocal,
                                    outboxRequests = scopedOutbox,
                                    cloudRequests = cloudList,
                                    queryLimit = Int.MAX_VALUE,
                                    isFromCache = isFromCache,
                                    includesDedicatedPendingQuery = true
                                )
                                if (confirmedIds.isNotEmpty()) {
                                    removeFromOutbox(appCtx, classId, confirmedIds)
                                }
                                val mergedLocalAll = (
                                    allLocal.filterNot { it.studentId in scopedSet } + mergedScoped
                                    ).distinctBy { it.id }.sortedByDescending { it.createdAt }
                                saveRequestsLocalOnly(appCtx, classId, mergedLocalAll)
                                notifyLocalListeners(classId, mergedLocalAll)
                                dispatch(mergedScoped)
                            } catch (e: Exception) {
                                Log.e(TAG, "Error parsing scoped library requests snapshot", e)
                            }
                        }
                } catch (e: Exception) {
                    FirestoreListenerHub.reportUpstreamError(scopedKey, e)
                    Log.e(TAG, "Error subscribing to scoped library requests for $classId", e)
                    null
                }
            },
            onUpdate = onUpdate
        )
    }

    /**
     * Veli Kitaplık sekmesi için kalıcı snapshot listener açmadan, yalnızca bağlı öğrencilerin
     * kitaplık taleplerini saat kaymasına dayanıklı nabız + kalıcı TTL ile tek seferlik çeker.
     * Tek alanlı `whereIn("studentId", ...)` kullandığından ekstra composite index gerektirmez.
     */
    suspend fun fetchRequestsForStudentsIfStale(
        context: Context,
        classId: String,
        studentIds: Collection<String>,
        ttlMs: Long = PARENT_REQUESTS_TTL_MS,
        force: Boolean = false
    ): List<LibraryBookRequest> = withContext(Dispatchers.IO) {
        if (classId.isBlank() || classId == "default") return@withContext emptyList()
        val cleanIds = studentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        val appCtx = context.applicationContext ?: context
        val allLocal = loadRequests(appCtx, classId)
        if (cleanIds.isEmpty()) return@withContext emptyList()
        val scopedSet = cleanIds.toSet()
        val scopedLocal = allLocal.filter { it.studentId in scopedSet }
            .distinctBy { it.id }
            .sortedByDescending { it.createdAt }

        val scopeSuffix = "${classId}_${cleanIds.joinToString(",")}"
        val now = System.currentTimeMillis()
        val (persistedPulseTs, persistedLocalAt) = synchronized(prefsLock) {
            try {
                val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.getLong("$KEY_SCOPED_REQ_PULSE_TS_PREFIX$scopeSuffix", 0L) to
                    prefs.getLong("$KEY_SCOPED_REQ_SYNC_AT_PREFIX$scopeSuffix", 0L)
            } catch (_: Exception) {
                0L to 0L
            }
        }
        val effectiveLastAt = maxOf(lastScopedReqFetchAtMs[scopeSuffix] ?: 0L, persistedLocalAt)
        val pulse = if (!force) {
            ClassActivityPulseHelper.fetchActivityPulseCached(appCtx, classId)
        } else {
            null
        }
        val shouldFetch = ClassActivityPulseHelper.shouldFetchWithPulseAndTtl(
            pulse = pulse,
            domain = ActivityPulseDomain.LIBRARY_REQUESTS,
            lastSyncedDomainTs = persistedPulseTs,
            lastLocalSyncAtMs = effectiveLastAt,
            hasLocalData = scopedLocal.isNotEmpty() || persistedPulseTs > 0L,
            nowMs = now,
            fallbackTtlMs = ttlMs,
            force = force
        )
        if (!shouldFetch) {
            lastScopedReqFetchAtMs[scopeSuffix] = now
            return@withContext scopedLocal
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return@withContext scopedLocal
        val db = getFirestore(appCtx) ?: return@withContext scopedLocal

        try {
            val cloudList = if (cleanIds.size <= 10) {
                val snap = db.collection("classrooms").document(classId)
                    .collection(COLLECTION_NAME)
                    .whereIn("studentId", cleanIds)
                    .get()
                    .await()
                snap.documents.mapNotNull { parseDocument(it, classId) }
                    .distinctBy { it.id }
                    .sortedByDescending { it.createdAt }
            } else {
                fetchFirestoreRequestsOnce(db, classId, maxLimit = 15L, context = appCtx)
                    .filter { it.studentId in scopedSet }
            }
            val latestAllLocal = loadRequests(appCtx, classId)
            val latestScopedLocal = latestAllLocal.filter { it.studentId in scopedSet }
            val scopedOutbox = loadOutboxRequests(appCtx, classId).filter { it.studentId in scopedSet }
            val (mergedScoped, confirmedIds) = mergeCloudRequestsWithLocalState(
                localRequests = latestScopedLocal,
                outboxRequests = scopedOutbox,
                cloudRequests = cloudList,
                queryLimit = Int.MAX_VALUE,
                isFromCache = false,
                includesDedicatedPendingQuery = true
            )
            if (confirmedIds.isNotEmpty()) {
                removeFromOutbox(appCtx, classId, confirmedIds)
            }
            val mergedLocalAll = (
                latestAllLocal.filterNot { it.studentId in scopedSet } + mergedScoped
                ).distinctBy { it.id }.sortedByDescending { it.createdAt }
            saveRequestsLocalOnly(appCtx, classId, mergedLocalAll)
            notifyLocalListeners(classId, mergedLocalAll)

            val syncedNow = System.currentTimeMillis()
            lastScopedReqFetchAtMs[scopeSuffix] = syncedNow
            val pulseDomainTs = pulse?.timestampFor(ActivityPulseDomain.LIBRARY_REQUESTS) ?: 0L
            synchronized(prefsLock) {
                try {
                    val editor = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putLong("$KEY_SCOPED_REQ_SYNC_AT_PREFIX$scopeSuffix", syncedNow)
                    if (pulseDomainTs > 0L) {
                        editor.putLong("$KEY_SCOPED_REQ_PULSE_TS_PREFIX$scopeSuffix", pulseDomainTs)
                    }
                    editor.apply()
                } catch (_: Exception) {
                }
            }
            mergedScoped
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(
                    context = appCtx,
                    source = "library_requests_students_stale:$classId",
                    classId = classId,
                    domain = DOMAIN_LIBRARY_REQUESTS
                )
            } else {
                Log.w(TAG, "Error in fetchRequestsForStudentsIfStale for $classId: ${e.message}")
            }
            scopedLocal
        }
    }

    /**
     * Kota yenilendiğinde veya elle yenileme istendiğinde:
     * 1. Giden kutusundaki yerel kitap, okuma kaydı ve talep onay/red kararlarını Firestore'a gönderir.
     * 2. Sunucudan (Source.SERVER) tüm PENDING talepleri + son 150 talebi çeker; kota sırasında
     *    kaçırılmış tek bir veli isteğinin bile gözden kaçmamasını garanti eder.
     * 3. Hata almış canlı Firestore dinleyicilerini yeniden ayağa kaldırır.
     */
    suspend fun syncPendingAndRecoverIfNeeded(
        context: Context,
        classId: String,
        force: Boolean = false
    ): LibrarySyncStatus {
        if (classId.isBlank() || classId == "default") {
            return LibrarySyncStatus(attempted = false, succeeded = true)
        }
        val appCtx = context.applicationContext ?: context
        FirestoreQuotaGuard.hydrateFromPrefs(appCtx)

        val mutex = classSyncMutexes.computeIfAbsent(classId) { Mutex() }
        return mutex.withLock {
            val isParentRole = isLocalParentRole(appCtx)
            val outboxBefore = loadOutboxRequests(appCtx, classId)
            val needsRecoveryBefore = FirestoreQuotaGuard.hasDomainNeedsRecovery(appCtx, classId, DOMAIN_LIBRARY_REQUESTS)
            // KRİTİK KOTA KORUMASI: Veli cihazları ASLA tüm sınıfın kitaplık talep geçmişini
            // (`needsFullHistory` / `fetchPendingAndRecentRequestsForSync`) tarayamaz.
            // Veli yalnızca kendi bekleyen giden kutusu (outbox) varsa bunu buluta iletir.
            if (isParentRole) {
                if (outboxBefore.isEmpty()) {
                    if (needsRecoveryBefore) {
                        FirestoreQuotaGuard.clearDomainRecovery(appCtx, classId, DOMAIN_LIBRARY_REQUESTS)
                    }
                    return@withLock LibrarySyncStatus(
                        attempted = false,
                        succeeded = true,
                        quotaExceeded = FirestoreQuotaGuard.isForegroundCoolingDown(),
                        pendingOutboxCount = 0,
                        needsRecovery = false
                    )
                }
            }
            val needsFullHistory = !isParentRole && !hasCompletedFullHistorySync(appCtx, classId)
            val listenerDead = !isParentRole && FirestoreListenerHub.hasErroredUpstream("library_requests:$classId")
            val shouldRun = force || needsFullHistory || outboxBefore.isNotEmpty() || needsRecoveryBefore || listenerDead
            if (!shouldRun) {
                return@withLock LibrarySyncStatus(
                    attempted = false,
                    succeeded = true,
                    quotaExceeded = FirestoreQuotaGuard.isForegroundCoolingDown(),
                    pendingOutboxCount = 0,
                    needsRecovery = false
                )
            }

            if (!force && FirestoreQuotaGuard.isForegroundCoolingDown()) {
                return@withLock LibrarySyncStatus(
                    attempted = false,
                    succeeded = false,
                    quotaExceeded = true,
                    pendingOutboxCount = outboxBefore.size,
                    needsRecovery = needsRecoveryBefore,
                    statusMessage = "Kota soğuma süresi bekleniyor; yenilenince otomatik eşitlenecek."
                )
            }
            if (!force && !FirestoreQuotaGuard.shouldAttemptAutoRecovery(appCtx, classId, DOMAIN_LIBRARY_REQUESTS)) {
                return@withLock LibrarySyncStatus(
                    attempted = false,
                    succeeded = false,
                    quotaExceeded = false,
                    pendingOutboxCount = outboxBefore.size,
                    needsRecovery = needsRecoveryBefore
                )
            }

            val db = getFirestore(appCtx) ?: return@withLock LibrarySyncStatus(
                attempted = false,
                succeeded = false,
                pendingOutboxCount = outboxBefore.size,
                needsRecovery = needsRecoveryBefore
            )
            FirestoreQuotaGuard.markRecoveryAttempted(appCtx, classId, DOMAIN_LIBRARY_REQUESTS)

            // 1. Önce yerel kitap / okuma kaydı değişimlerini buluta aktar (yalnızca öğretmen rolünde)
            if (!isParentRole) {
                val libFlushed = LibraryPersistenceHelper.flushPendingSyncToFirestore(appCtx, classId)
                if (!libFlushed && FirestoreQuotaGuard.isForegroundCoolingDown()) {
                    FirestoreQuotaGuard.markDomainNeedsRecovery(appCtx, classId, DOMAIN_LIBRARY_REQUESTS)
                    return@withLock LibrarySyncStatus(
                        attempted = true,
                        succeeded = false,
                        quotaExceeded = true,
                        pendingOutboxCount = loadOutboxRequests(appCtx, classId).size,
                        needsRecovery = true,
                        statusMessage = "Günlük kota henüz sıfırlanmadı; yerel onaylarınız güvende."
                    )
                }
            }

            // 2. Giden kutusundaki yerel talep kararlarını / yeni talepleri sırayla buluta yaz
            val outboxToFlush = loadOutboxRequests(appCtx, classId)
            val flushedIds = mutableListOf<String>()
            var hadQuotaFailure = false
            var hadWriteFailure = false
            for (req in outboxToFlush) {
                try {
                    db.collection("classrooms").document(classId)
                        .collection(COLLECTION_NAME).document(req.id)
                        .set(buildFirestoreMap(classId, req), SetOptions.merge())
                        .await()
                    flushedIds.add(req.id)
                } catch (e: Exception) {
                    if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                        FirestoreQuotaGuard.recordQuotaExceeded(
                            appCtx,
                            "library_requests_flush:$classId",
                            classId,
                            DOMAIN_LIBRARY_REQUESTS
                        )
                        hadQuotaFailure = true
                    } else {
                        hadWriteFailure = true
                    }
                    break
                }
            }
            if (flushedIds.isNotEmpty()) {
                removeFromOutbox(appCtx, classId, flushedIds)
                ClassActivityPulseHelper.markActivity(appCtx, classId, ActivityPulseDomain.LIBRARY_REQUESTS)
            }
            if (hadQuotaFailure || hadWriteFailure) {
                FirestoreQuotaGuard.markDomainNeedsRecovery(appCtx, classId, DOMAIN_LIBRARY_REQUESTS)
                return@withLock LibrarySyncStatus(
                    attempted = true,
                    succeeded = false,
                    quotaExceeded = hadQuotaFailure,
                    pendingOutboxCount = loadOutboxRequests(appCtx, classId).size,
                    needsRecovery = true,
                    statusMessage = if (hadQuotaFailure) {
                        "Sunucu kotası henüz sıfırlanmadı; yerel onaylarınız kota açılınca gönderilecek."
                    } else {
                        "Bağlantı nedeniyle eşitleme tamamlanamadı; yeniden denenecek."
                    }
                )
            }

            // Veli rolü kendi giden kutusunu başarıyla ilettiyse sınıf geneli talep taraması yapmadan çık
            if (isParentRole) {
                if (loadOutboxRequests(appCtx, classId).isEmpty()) {
                    FirestoreQuotaGuard.clearDomainRecovery(appCtx, classId, DOMAIN_LIBRARY_REQUESTS)
                }
                return@withLock LibrarySyncStatus(
                    attempted = true,
                    succeeded = true,
                    quotaExceeded = false,
                    pendingOutboxCount = loadOutboxRequests(appCtx, classId).size,
                    needsRecovery = false,
                    statusMessage = if (flushedIds.isNotEmpty()) {
                        "${flushedIds.size} bekleyen kitap talebi buluta iletildi."
                    } else {
                        "Kitap talepleri güncel."
                    }
                )
            }

            // 3. Sunucudan (Source.SERVER) hem tüm PENDING talepleri hem tam geçmiş / son pencereyi çek (yalnızca öğretmen)
            val fetchAllHistory = force || !hasCompletedFullHistorySync(appCtx, classId)
            val fetchedResult = fetchPendingAndRecentRequestsForSync(
                db = db,
                context = appCtx,
                classId = classId,
                maxRecent = FIRESTORE_REQUESTS_LIMIT,
                source = Source.SERVER,
                fetchAllHistory = fetchAllHistory
            )
            if (!fetchedResult.succeeded) {
                return@withLock LibrarySyncStatus(
                    attempted = true,
                    succeeded = false,
                    quotaExceeded = fetchedResult.quotaExceeded,
                    pendingOutboxCount = loadOutboxRequests(appCtx, classId).size,
                    needsRecovery = true,
                    statusMessage = if (fetchedResult.quotaExceeded) {
                        "Sunucu kotası henüz yenilenmedi; yenilenince bekleyen istekler otomatik getirilecek."
                    } else {
                        "Sunucudan talepler alınamadı; lütfen bağlantınızı kontrol edin."
                    }
                )
            }

            // 4. Ölü dinleyicileri yeniden başlat
            FirestoreListenerHub.retryErroredChannels(keyPrefix = "library_requests:$classId", force = true)
            FirestoreListenerHub.retryErroredChannels(keyPrefix = "books:$classId", force = true)
            FirestoreListenerHub.retryErroredChannels(keyPrefix = "reading:$classId", force = true)

            return@withLock LibrarySyncStatus(
                attempted = true,
                succeeded = true,
                quotaExceeded = false,
                pendingOutboxCount = loadOutboxRequests(appCtx, classId).size,
                needsRecovery = FirestoreQuotaGuard.hasDomainNeedsRecovery(appCtx, classId, DOMAIN_LIBRARY_REQUESTS),
                syncedRequestsCount = fetchedResult.mergedRequests.size,
                newPendingFetchedCount = fetchedResult.newPendingDiscoveredCount,
                statusMessage = when {
                    fetchedResult.newPendingDiscoveredCount > 0 ->
                        "${fetchedResult.newPendingDiscoveredCount} yeni bekleyen veli kitap isteği sunucudan getirildi."
                    flushedIds.isNotEmpty() ->
                        "${flushedIds.size} bekleyen işlem bulutla eşitlendi."
                    else -> "Veli kitap istekleri bulutla güncellendi."
                }
            )
        }
    }

    data class PendingAndRecentFetchResult(
        val succeeded: Boolean,
        val quotaExceeded: Boolean = false,
        val mergedRequests: List<LibraryBookRequest> = emptyList(),
        val newPendingDiscoveredCount: Int = 0
    )

    suspend fun fetchPendingAndRecentRequestsForSync(
        db: FirebaseFirestore,
        context: Context,
        classId: String,
        maxRecent: Long = FIRESTORE_REQUESTS_LIMIT,
        source: Source = Source.DEFAULT,
        fetchAllHistory: Boolean = false
    ): PendingAndRecentFetchResult {
        if (classId.isBlank() || classId == "default") {
            return PendingAndRecentFetchResult(succeeded = true)
        }
        val appCtx = context.applicationContext ?: context
        val previousPendingIds = loadRequests(appCtx, classId)
            .filter { it.status == LibraryRequestStatus.PENDING }
            .map { it.id }
            .toSet()

        if (fetchAllHistory) {
            if (source != Source.CACHE) {
                when (
                    val restRes = FirestoreAuthRestHelper.listSubcollectionDocumentsPaginated(
                        context = appCtx,
                        pathSegments = listOf("classrooms", classId, COLLECTION_NAME),
                        pageSize = FULL_HISTORY_PAGE_SIZE,
                        maxPages = FULL_HISTORY_MAX_PAGES,
                        bearerToken = getQuickBearerToken()
                    )
                ) {
                    is FirestoreAuthRestHelper.RestFetchResult.Found -> {
                        val cloudAll = restRes.data.documents.mapNotNull { parseRestDocument(it, classId) }
                            .distinctBy { it.id }
                            .sortedByDescending { it.createdAt }
                        val localList = loadRequests(appCtx, classId)
                        val outboxList = loadOutboxRequests(appCtx, classId)
                        val (merged, confirmedIds) = mergeCloudRequestsWithLocalState(
                            localRequests = localList,
                            outboxRequests = outboxList,
                            cloudRequests = cloudAll,
                            queryLimit = Int.MAX_VALUE,
                            isFromCache = false,
                            includesDedicatedPendingQuery = restRes.data.isComplete,
                            forceAuthoritativeFullReplace = restRes.data.isComplete
                        )
                        if (confirmedIds.isNotEmpty()) {
                            removeFromOutbox(appCtx, classId, confirmedIds)
                        }
                        saveRequestsLocalOnly(appCtx, classId, merged)
                        notifyLocalListeners(classId, merged)
                        if (restRes.data.isComplete) {
                            markFullHistorySyncDone(appCtx, classId)
                        }
                        if (loadOutboxRequests(appCtx, classId).isEmpty()) {
                            FirestoreQuotaGuard.clearDomainRecovery(appCtx, classId, DOMAIN_LIBRARY_REQUESTS)
                        }
                        val newPendingCount = merged.count {
                            it.status == LibraryRequestStatus.PENDING && it.id !in previousPendingIds
                        }
                        return PendingAndRecentFetchResult(
                            succeeded = true,
                            mergedRequests = merged,
                            newPendingDiscoveredCount = newPendingCount
                        )
                    }
                    is FirestoreAuthRestHelper.RestFetchResult.Error -> {
                        if (FirestoreQuotaGuard.isQuotaRestError(restRes.httpCode, restRes.detail)) {
                            FirestoreQuotaGuard.recordQuotaExceeded(
                                context = appCtx,
                                source = "library_requests_backfill_rest:$classId",
                                classId = classId,
                                domain = DOMAIN_LIBRARY_REQUESTS
                            )
                            return PendingAndRecentFetchResult(succeeded = false, quotaExceeded = true)
                        }
                        Log.w(TAG, "REST full history library request fetch fallback (${restRes.httpCode}): ${restRes.detail}")
                    }
                    is FirestoreAuthRestHelper.RestFetchResult.NotFound -> {
                        // Koleksiyon henüz yoksa SDK akışına devam et
                    }
                }
            }

            return try {
                val col = db.collection("classrooms").document(classId).collection(COLLECTION_NAME)
                val pendingSnap = withTimeoutOrNull(8000L) {
                    col.whereEqualTo("status", LibraryRequestStatus.PENDING.name)
                        .get(source)
                        .await()
                }
                val historyDocs = mutableListOf<DocumentSnapshot>()
                var lastDoc: DocumentSnapshot? = null
                var reachedEnd = false
                for (page in 0 until FULL_HISTORY_MAX_PAGES) {
                    val pageQuery = col.orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(FULL_HISTORY_PAGE_SIZE.toLong())
                        .let { q -> if (lastDoc != null) q.startAfter(lastDoc!!) else q }
                    val snap = withTimeoutOrNull(8000L) {
                        pageQuery.get(source).await()
                    } ?: break
                    historyDocs.addAll(snap.documents)
                    if (snap.documents.size < FULL_HISTORY_PAGE_SIZE) {
                        reachedEnd = true
                        break
                    }
                    lastDoc = snap.documents.lastOrNull() ?: break
                }

                if (historyDocs.isEmpty() && !reachedEnd && pendingSnap == null) {
                    throw IllegalStateException("Tam kitaplık talep geçmişi zaman aşımına uğradı")
                }

                val combinedCloud = ((pendingSnap?.documents ?: emptyList()) + historyDocs)
                    .mapNotNull { parseDocument(it, classId) }
                    .distinctBy { it.id }
                    .sortedByDescending { it.createdAt }

                val localList = loadRequests(appCtx, classId)
                val outboxList = loadOutboxRequests(appCtx, classId)
                val (merged, confirmedIds) = mergeCloudRequestsWithLocalState(
                    localRequests = localList,
                    outboxRequests = outboxList,
                    cloudRequests = combinedCloud,
                    queryLimit = if (reachedEnd) Int.MAX_VALUE else FULL_HISTORY_PAGE_SIZE,
                    isFromCache = source == Source.CACHE,
                    includesDedicatedPendingQuery = pendingSnap != null,
                    forceAuthoritativeFullReplace = reachedEnd && source != Source.CACHE
                )
                if (confirmedIds.isNotEmpty()) {
                    removeFromOutbox(appCtx, classId, confirmedIds)
                }
                saveRequestsLocalOnly(appCtx, classId, merged)
                notifyLocalListeners(classId, merged)
                if (reachedEnd && source != Source.CACHE) {
                    markFullHistorySyncDone(appCtx, classId)
                }
                if (loadOutboxRequests(appCtx, classId).isEmpty()) {
                    FirestoreQuotaGuard.clearDomainRecovery(appCtx, classId, DOMAIN_LIBRARY_REQUESTS)
                }
                val newPendingCount = merged.count {
                    it.status == LibraryRequestStatus.PENDING && it.id !in previousPendingIds
                }
                PendingAndRecentFetchResult(
                    succeeded = true,
                    mergedRequests = merged,
                    newPendingDiscoveredCount = newPendingCount
                )
            } catch (e: Exception) {
                val isQuota = FirestoreQuotaGuard.isQuotaExceededError(e)
                if (isQuota) {
                    FirestoreQuotaGuard.recordQuotaExceeded(
                        context = appCtx,
                        source = "library_requests_backfill:$classId",
                        classId = classId,
                        domain = DOMAIN_LIBRARY_REQUESTS
                    )
                } else {
                    FirestoreQuotaGuard.markDomainNeedsRecovery(appCtx, classId, DOMAIN_LIBRARY_REQUESTS)
                }
                Log.w(TAG, "Error recovering full library requests for $classId: ${e.message}")
                PendingAndRecentFetchResult(succeeded = false, quotaExceeded = isQuota)
            }
        }

        return try {
            val col = db.collection("classrooms").document(classId).collection(COLLECTION_NAME)
            val pendingSnap = col.whereEqualTo("status", LibraryRequestStatus.PENDING.name)
                .get(source)
                .await()
            val recentSnap = col.orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(maxRecent.coerceAtLeast(1L))
                .get(source)
                .await()

            val combinedCloud = (pendingSnap.documents + recentSnap.documents)
                .mapNotNull { parseDocument(it, classId) }
                .distinctBy { it.id }
                .sortedByDescending { it.createdAt }

            val localList = loadRequests(appCtx, classId)
            val outboxList = loadOutboxRequests(appCtx, classId)
            val (merged, confirmedIds) = mergeCloudRequestsWithLocalState(
                localRequests = localList,
                outboxRequests = outboxList,
                cloudRequests = combinedCloud,
                queryLimit = maxRecent.toInt(),
                isFromCache = false,
                includesDedicatedPendingQuery = true
            )
            if (confirmedIds.isNotEmpty()) {
                removeFromOutbox(appCtx, classId, confirmedIds)
            }
            saveRequestsLocalOnly(appCtx, classId, merged)
            notifyLocalListeners(classId, merged)
            if (loadOutboxRequests(appCtx, classId).isEmpty()) {
                FirestoreQuotaGuard.clearDomainRecovery(appCtx, classId, DOMAIN_LIBRARY_REQUESTS)
            }

            val newPendingCount = merged.count {
                it.status == LibraryRequestStatus.PENDING && it.id !in previousPendingIds
            }
            PendingAndRecentFetchResult(
                succeeded = true,
                mergedRequests = merged,
                newPendingDiscoveredCount = newPendingCount
            )
        } catch (e: Exception) {
            val isQuota = FirestoreQuotaGuard.isQuotaExceededError(e)
            if (isQuota) {
                FirestoreQuotaGuard.recordQuotaExceeded(
                    context = appCtx,
                    source = "library_requests_recovery:$classId",
                    classId = classId,
                    domain = DOMAIN_LIBRARY_REQUESTS
                )
            } else {
                FirestoreQuotaGuard.markDomainNeedsRecovery(appCtx, classId, DOMAIN_LIBRARY_REQUESTS)
            }
            Log.w(TAG, "Error recovering library requests for $classId: ${e.message}")
            PendingAndRecentFetchResult(succeeded = false, quotaExceeded = isQuota)
        }
    }

    suspend fun fetchFirestoreRequestsOnce(
        db: FirebaseFirestore,
        classId: String,
        maxLimit: Long = 25L,
        context: Context? = null
    ): List<LibraryBookRequest> {
        if (classId.isBlank() || classId == "default") return emptyList()
        return try {
            val snap = db.collection("classrooms").document(classId)
                .collection(COLLECTION_NAME)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(maxLimit.coerceAtLeast(1L))
                .get()
                .await()
            snap.documents.mapNotNull { parseDocument(it, classId) }
                .distinctBy { it.id }
                .sortedByDescending { it.createdAt }
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(
                    context = context,
                    source = "library_requests_once:$classId",
                    classId = classId,
                    domain = DOMAIN_LIBRARY_REQUESTS
                )
            } else if (context != null) {
                FirestoreQuotaGuard.markDomainNeedsRecovery(context, classId, DOMAIN_LIBRARY_REQUESTS)
            }
            Log.e(TAG, "Error fetching library requests once for $classId", e)
            emptyList()
        }
    }

    /**
     * Veli rolünün arka plan bildirim taramasında yalnızca bağlı öğrencilerin kitaplık taleplerini çeker.
     */
    suspend fun fetchFirestoreRequestsForStudentsOnce(
        db: FirebaseFirestore,
        classId: String,
        studentIds: Collection<String>,
        context: Context? = null
    ): List<LibraryBookRequest> {
        if (classId.isBlank() || classId == "default") return emptyList()
        val cleanIds = studentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        if (cleanIds.isEmpty() || cleanIds.size > 10) {
            return fetchFirestoreRequestsOnce(db, classId, maxLimit = 15L, context = context)
        }
        return try {
            val snap = db.collection("classrooms").document(classId)
                .collection(COLLECTION_NAME)
                .whereIn("studentId", cleanIds)
                .get()
                .await()
            snap.documents.mapNotNull { parseDocument(it, classId) }
                .distinctBy { it.id }
                .sortedByDescending { it.createdAt }
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(
                    context = context,
                    source = "library_requests_students_once:$classId",
                    classId = classId,
                    domain = DOMAIN_LIBRARY_REQUESTS
                )
            } else if (context != null) {
                FirestoreQuotaGuard.markDomainNeedsRecovery(context, classId, DOMAIN_LIBRARY_REQUESTS)
            }
            Log.e(TAG, "Error fetching scoped library requests once for $classId", e)
            emptyList()
        }
    }

    private fun safeDocString(doc: DocumentSnapshot, field: String, fallback: String = ""): String {
        return try {
            when (val v = doc.get(field)) {
                is String -> v
                is Number, is Boolean -> v.toString()
                else -> fallback
            }
        } catch (_: Exception) {
            fallback
        }
    }

    private fun safeDocLong(doc: DocumentSnapshot, field: String, fallback: Long = 0L): Long {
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

    private fun parseDocument(doc: DocumentSnapshot, classId: String): LibraryBookRequest? {
        val id = safeDocString(doc, "id", doc.id).ifBlank { doc.id }
        val studentId = safeDocString(doc, "studentId")
        val bookName = safeDocString(doc, "bookName")
        if (id.isBlank() || studentId.isBlank() || bookName.isBlank()) return null

        val typeStr = safeDocString(doc, "requestType", LibraryRequestType.START_BOOK.name)
        val statusStr = safeDocString(doc, "status", LibraryRequestStatus.PENDING.name)
        val reqType = LibraryRequestType.entries.firstOrNull { it.name == typeStr } ?: LibraryRequestType.START_BOOK
        val reqStatus = LibraryRequestStatus.entries.firstOrNull { it.name == statusStr } ?: LibraryRequestStatus.PENDING
        val existingBookId = safeDocString(doc, "existingBookId").takeIf { it.isNotBlank() }
        val endDateRaw = safeDocLong(doc, "endDate", 0L)
        val reviewedAtRaw = safeDocLong(doc, "reviewedAt", 0L)

        return LibraryBookRequest(
            id = id,
            classId = safeDocString(doc, "classId", classId).ifBlank { classId },
            studentId = studentId,
            studentName = safeDocString(doc, "studentName"),
            studentNumber = safeDocString(doc, "studentNumber"),
            parentEmail = safeDocString(doc, "parentEmail"),
            parentName = safeDocString(doc, "parentName"),
            requestType = reqType,
            status = reqStatus,
            existingBookId = existingBookId,
            bookName = bookName,
            author = safeDocString(doc, "author"),
            pageCount = safeDocLong(doc, "pageCount", 0L).toInt().coerceAtLeast(0),
            startDate = safeDocLong(doc, "startDate", 0L),
            endDate = endDateRaw.takeIf { it > 0L },
            earnedStarsPreview = safeDocLong(doc, "earnedStarsPreview", 0L).toInt().coerceAtLeast(0),
            rejectionReason = safeDocString(doc, "rejectionReason"),
            createdAt = safeDocLong(doc, "createdAt", System.currentTimeMillis()),
            reviewedAt = reviewedAtRaw.takeIf { it > 0L },
            reviewedByTeacherUid = safeDocString(doc, "reviewedByTeacherUid")
        )
    }

    private fun parseRestDocument(docObj: JSONObject, classId: String): LibraryBookRequest? {
        val fields = docObj.optJSONObject("fields") ?: return null
        val docId = FirestoreAuthRestHelper.extractDocumentId(docObj.optString("name"))
        val id = FirestoreAuthRestHelper.readStringField(fields, "id")?.takeIf { it.isNotBlank() } ?: docId
        val studentId = FirestoreAuthRestHelper.readStringField(fields, "studentId")?.trim().orEmpty()
        val bookName = FirestoreAuthRestHelper.readStringField(fields, "bookName")?.trim().orEmpty()
        if (id.isBlank() || studentId.isBlank() || bookName.isBlank()) return null

        val typeStr = FirestoreAuthRestHelper.readStringField(fields, "requestType") ?: LibraryRequestType.START_BOOK.name
        val statusStr = FirestoreAuthRestHelper.readStringField(fields, "status") ?: LibraryRequestStatus.PENDING.name
        val reqType = LibraryRequestType.entries.firstOrNull { it.name == typeStr } ?: LibraryRequestType.START_BOOK
        val reqStatus = LibraryRequestStatus.entries.firstOrNull { it.name == statusStr } ?: LibraryRequestStatus.PENDING
        val existingBookId = FirestoreAuthRestHelper.readStringField(fields, "existingBookId")?.takeIf { it.isNotBlank() }
        val endDateRaw = FirestoreAuthRestHelper.readLongField(fields, "endDate") ?: 0L
        val reviewedAtRaw = FirestoreAuthRestHelper.readLongField(fields, "reviewedAt") ?: 0L

        return LibraryBookRequest(
            id = id,
            classId = FirestoreAuthRestHelper.readStringField(fields, "classId")?.takeIf { it.isNotBlank() } ?: classId,
            studentId = studentId,
            studentName = FirestoreAuthRestHelper.readStringField(fields, "studentName").orEmpty(),
            studentNumber = FirestoreAuthRestHelper.readStringField(fields, "studentNumber").orEmpty(),
            parentEmail = FirestoreAuthRestHelper.readStringField(fields, "parentEmail").orEmpty(),
            parentName = FirestoreAuthRestHelper.readStringField(fields, "parentName").orEmpty(),
            requestType = reqType,
            status = reqStatus,
            existingBookId = existingBookId,
            bookName = bookName,
            author = FirestoreAuthRestHelper.readStringField(fields, "author").orEmpty(),
            pageCount = (FirestoreAuthRestHelper.readLongField(fields, "pageCount") ?: 0L).toInt().coerceAtLeast(0),
            startDate = FirestoreAuthRestHelper.readLongField(fields, "startDate") ?: 0L,
            endDate = endDateRaw.takeIf { it > 0L },
            earnedStarsPreview = (FirestoreAuthRestHelper.readLongField(fields, "earnedStarsPreview") ?: 0L).toInt().coerceAtLeast(0),
            rejectionReason = FirestoreAuthRestHelper.readStringField(fields, "rejectionReason").orEmpty(),
            createdAt = FirestoreAuthRestHelper.readLongField(fields, "createdAt") ?: System.currentTimeMillis(),
            reviewedAt = reviewedAtRaw.takeIf { it > 0L },
            reviewedByTeacherUid = FirestoreAuthRestHelper.readStringField(fields, "reviewedByTeacherUid").orEmpty()
        )
    }

    private fun serializeRequest(req: LibraryBookRequest): JSONObject {
        return JSONObject().apply {
            put("id", req.id)
            put("classId", req.classId)
            put("studentId", req.studentId)
            put("studentName", req.studentName)
            put("studentNumber", req.studentNumber)
            put("parentEmail", req.parentEmail)
            put("parentName", req.parentName)
            put("requestType", req.requestType.name)
            put("status", req.status.name)
            req.existingBookId?.let { put("existingBookId", it) }
            put("bookName", req.bookName)
            put("author", req.author)
            put("pageCount", req.pageCount)
            put("startDate", req.startDate)
            req.endDate?.let { put("endDate", it) }
            put("earnedStarsPreview", req.earnedStarsPreview)
            put("rejectionReason", req.rejectionReason)
            put("createdAt", req.createdAt)
            req.reviewedAt?.let { put("reviewedAt", it) }
            put("reviewedByTeacherUid", req.reviewedByTeacherUid)
        }
    }

    private fun deserializeRequest(obj: JSONObject): LibraryBookRequest {
        val typeStr = obj.optString("requestType", LibraryRequestType.START_BOOK.name)
        val statusStr = obj.optString("status", LibraryRequestStatus.PENDING.name)
        val reqType = LibraryRequestType.entries.firstOrNull { it.name == typeStr } ?: LibraryRequestType.START_BOOK
        val reqStatus = LibraryRequestStatus.entries.firstOrNull { it.name == statusStr } ?: LibraryRequestStatus.PENDING
        val existingBookId = if (obj.has("existingBookId") && !obj.isNull("existingBookId")) {
            obj.optString("existingBookId", "").takeIf { it.isNotBlank() }
        } else null
        val endDate = if (obj.has("endDate") && !obj.isNull("endDate")) {
            obj.optLong("endDate", 0L).takeIf { it > 0L }
        } else null
        val reviewedAt = if (obj.has("reviewedAt") && !obj.isNull("reviewedAt")) {
            obj.optLong("reviewedAt", 0L).takeIf { it > 0L }
        } else null

        return LibraryBookRequest(
            id = obj.optString("id", ""),
            classId = obj.optString("classId", ""),
            studentId = obj.optString("studentId", ""),
            studentName = obj.optString("studentName", ""),
            studentNumber = obj.optString("studentNumber", ""),
            parentEmail = obj.optString("parentEmail", ""),
            parentName = obj.optString("parentName", ""),
            requestType = reqType,
            status = reqStatus,
            existingBookId = existingBookId,
            bookName = obj.optString("bookName", ""),
            author = obj.optString("author", ""),
            pageCount = obj.optInt("pageCount", 0).coerceAtLeast(0),
            startDate = obj.optLong("startDate", 0L),
            endDate = endDate,
            earnedStarsPreview = obj.optInt("earnedStarsPreview", 0).coerceAtLeast(0),
            rejectionReason = obj.optString("rejectionReason", ""),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            reviewedAt = reviewedAt,
            reviewedByTeacherUid = obj.optString("reviewedByTeacherUid", "")
        )
    }
}
