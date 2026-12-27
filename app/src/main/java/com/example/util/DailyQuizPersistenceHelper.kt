package com.example.util

import android.content.Context
import android.util.Base64
import android.util.Log
import com.example.data.model.DailyQuestionAnswerRecord
import com.example.data.model.DailyQuestionType
import com.example.data.model.DailyQuiz
import com.example.data.model.DailyQuizDraftProgress
import com.example.data.model.DailyQuizOption
import com.example.data.model.DailyQuizQuestion
import com.example.data.model.DailyQuizSubmission
import com.example.data.model.QuizMediaAsset
import com.example.data.model.QuizMediaKind
import com.example.data.model.Student
import com.example.data.repository.StarRewardPersistenceHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

data class DailyQuizSubmitResult(
    val success: Boolean,
    val alreadySubmitted: Boolean = false,
    val submission: DailyQuizSubmission? = null,
    val awardedStars: Int = 0,
    val bonusStars: Int = 0,
    val message: String = ""
)

sealed class CloudSubmissionCheckResult {
    data class Found(val submission: DailyQuizSubmission) : CloudSubmissionCheckResult()
    object NotFound : CloudSubmissionCheckResult()
    data class OfflineOrError(val reason: String) : CloudSubmissionCheckResult()
}

data class DuplicateSubmissionConflictCheck(
    val isDuplicate: Boolean,
    val authoritativeSubmission: DailyQuizSubmission?
)

data class QuizDeviceLockSnapshot(
    val lockedByDeviceId: String = "",
    val lockedByParentName: String = "",
    val status: String = "",
    val leaseExpiresAtMs: Long = 0L,
    val cooldownUntilMs: Long = 0L,
    val updatedAtMs: Long = 0L
)

sealed class QuizDeviceLockResult {
    data class Acquired(val deviceId: String, val leaseExpiresAtMs: Long) : QuizDeviceLockResult()
    data class BlockedActiveOnOtherDevice(
        val holderName: String,
        val remainingLeaseSeconds: Int
    ) : QuizDeviceLockResult()
    data class BlockedCooldown(
        val holderName: String,
        val completedByOtherDevice: Boolean,
        val remainingCooldownSeconds: Int
    ) : QuizDeviceLockResult()
    data class OfflineOrError(val reason: String) : QuizDeviceLockResult()
}

/**
 * Günün Yıldızlı Soruları kalıcı depolama ve gerçek zamanlı Firestore yöneticisi.
 *
 * Firestore Koleksiyonları (classrooms/{classId}/...):
 * - daily_quizzes/{quizId}
 * - daily_quiz_submissions/{quizId}_{studentId}
 * - daily_quiz_media/{mediaId} (Görsel ve ses kayıtları ayrı belgelerde saklanır)
 */
object DailyQuizPersistenceHelper {
    private const val TAG = "DailyQuizPersistence"
    private const val PREFS_NAME = "biriz_daily_quiz_prefs"
    private const val KEY_QUIZZES_PREFIX = "dq_quizzes_"
    private const val KEY_QUIZZES_FULL_SYNC_AT_PREFIX = "dq_quizzes_full_sync_at_"
    private const val KEY_QUIZZES_LAST_SYNC_MS_PREFIX = "dq_quizzes_last_sync_ms_"
    private const val KEY_QUIZZES_FULL_BACKFILL_V2_PREFIX = "dq_quizzes_full_backfill_v2_"
    private const val KEY_DELETED_QUIZ_IDS_PREFIX = "dq_deleted_quiz_ids_"
    private const val KEY_SUBMISSIONS_PREFIX = "dq_submissions_"
    private const val KEY_SUB_FULL_SYNC_DONE_PREFIX = "dq_sub_full_sync_done_"
    private const val KEY_SUB_FULL_BACKFILL_V2_PREFIX = "dq_sub_full_backfill_v2_"
    private const val KEY_SUB_STUDENT_FULL_SYNC_DONE_PREFIX = "dq_sub_student_full_sync_done_"
    private const val KEY_SUB_STUDENT_FULL_BACKFILL_V2_PREFIX = "dq_sub_student_full_backfill_v2_"
    private const val KEY_SUB_STUDENT_LAST_SYNC_AT_PREFIX = "dq_sub_student_last_sync_at_"
    private const val KEY_SCOPED_SUB_DELTA_INDEX_MISSING_UNTIL = "dq_scoped_sub_delta_index_missing_until"
    private const val KEY_QUIZ_DEVICE_ID = "dq_device_id"
    private const val KEY_DRAFT_PREFIX = "dq_draft_"
    private const val MAX_DELETED_QUIZ_TOMBSTONES = 250
    private const val FULL_BACKFILL_PAGE_SIZE = 200
    private const val FULL_BACKFILL_MAX_PAGES = 25

    private const val COLL_QUIZZES = "daily_quizzes"
    private const val COLL_SUBMISSIONS = "daily_quiz_submissions"
    private const val COLL_MEDIA = "daily_quiz_media"
    private const val COLL_META = "meta"
    private const val QUIZ_LOCK_DOC_PREFIX = "quiz_lock_"

    private const val MIN_CLOUD_REFRESH_COOLDOWN_MS = 60_000L
    const val PARENT_QUIZZES_HOME_TTL_MS = 10L * 60_000L
    const val PARENT_QUIZZES_TAB_TTL_MS = 3L * 60_000L
    const val QUIZ_FULL_RECONCILE_INTERVAL_MS = 6L * 60L * 60_000L
    const val PARENT_SUBMISSIONS_TTL_MS = 30L * 60_000L
    const val PARENT_DAILY_QUIZ_ENTRY_TTL_MS = 15L * 60_000L
    const val STUDENT_SUBMISSIONS_FALLBACK_TTL_MS = 6L * 60L * 60_000L
    const val STUDENT_SUBMISSIONS_RECENT_WINDOW_MS = 14L * 24L * 60L * 60_000L
    const val STUDENT_SUBMISSIONS_DIRECT_LOOKUP_MAX = 4
    const val INCREMENTAL_WATERMARK_OVERLAP_MS = 5_000L
    const val QUIZ_LOCK_LEASE_MS = 4L * 60_000L
    const val QUIZ_LOCK_HEARTBEAT_MS = 2L * 60_000L
    const val QUIZ_LOCK_COOLDOWN_MS = 60_000L
    private const val MISSING_INDEX_BACKOFF_MS = 12L * 60 * 60_000L
    private const val GRPC_FALLBACK_WAIT_MS = 30_000L
    private const val MISSING_MEDIA_CACHE_MS = 2 * 60_000L
    private const val LIVE_QUIZZES_WINDOW_LIMIT = 8L
    const val LIVE_HOME_QUIZZES_WINDOW_LIMIT = 5L
    const val LIVE_SUBMISSIONS_WINDOW_LIMIT = 45L
    const val LIVE_HOME_SUBMISSIONS_WINDOW_LIMIT = 35L
    private const val QUIZ_SPECIFIC_SUB_FETCH_COOLDOWN_MS = 5L * 60_000L

    sealed class QuizFetchStrategy {
        object SkipUnmodified : QuizFetchStrategy()
        data class DeltaNewOnly(val createdAfterMs: Long) : QuizFetchStrategy()
        data class DeltaUpdatedOnly(val updatedAfterMs: Long) : QuizFetchStrategy()
        object FullWindow : QuizFetchStrategy()
    }

    private val syncScope = CoroutineScope(Dispatchers.IO)
    private val prefsLock = Any()
    private val mediaMemoryCache = ConcurrentHashMap<String, QuizMediaAsset>()
    private val missingMediaCacheMs = ConcurrentHashMap<String, Long>()
    private val mediaFetchLock = Any()
    private val inFlightMediaCallbacks = HashMap<String, MutableList<(QuizMediaAsset?) -> Unit>>()
    private val lastQuizCloudRefreshAtMs = ConcurrentHashMap<String, Long>()
    private val lastSubCloudRefreshAtMs = ConcurrentHashMap<String, Long>()
    private val lastQuizSpecificSubFetchAtMs = ConcurrentHashMap<String, Long>()
    private val inFlightQuizFetchByClass = ConcurrentHashMap<String, kotlinx.coroutines.Deferred<Result<List<DailyQuiz>>>>()
    private val inFlightStudentSubFetchByKey = ConcurrentHashMap<String, kotlinx.coroutines.Deferred<Result<List<DailyQuizSubmission>>>>()

    fun computeIncrementalQuizWatermarkMs(
        cachedQuizzes: List<DailyQuiz>,
        overlapMs: Long = INCREMENTAL_WATERMARK_OVERLAP_MS
    ): Long? {
        val maxCreated = cachedQuizzes.maxOfOrNull { it.createdAt } ?: 0L
        if (maxCreated <= 0L) return null
        return (maxCreated - overlapMs.coerceAtLeast(0L)).coerceAtLeast(1L)
    }

    fun computeIncrementalQuizUpdatedWatermarkMs(
        cachedQuizzes: List<DailyQuiz>,
        overlapMs: Long = INCREMENTAL_WATERMARK_OVERLAP_MS
    ): Long? {
        val maxUpdated = cachedQuizzes.maxOfOrNull { maxOf(it.updatedAt, it.createdAt) } ?: 0L
        if (maxUpdated <= 0L) return null
        return (maxUpdated - overlapMs.coerceAtLeast(0L)).coerceAtLeast(1L)
    }

    /**
     * Veli cihazlarının her açılışta 8-12 adet büyük (~5 KB = 2 RU) soru belgesini baştan okumasını
     * önleyen akıllı çekim stratejisi:
     * 1) `meta/activity_pulse` içindeki `dailyQuizzesAt` ve `dailyQuizzesDeletedAt` son eşleşen
     *    damgalarla aynıysa -> 0 soru okuması (`SkipUnmodified`, saat kaymasına tam dayanıklı).
     * 2) Öğretmen soru sildiyse (`dailyQuizzesDeletedAt` değiştiyse) -> `FullWindow`.
     * 3) Öğretmen yalnızca yeni soru eklediyse veya tarih/içerik güncellediyse -> `DeltaUpdatedOnly`
     *    (`updatedAt > watermark` tek alanlı indeks ile 8 belge yerine yalnızca 1 yeni/güncel belge okunur).
     * 4) Öğretmen henüz yeni nabız alanını yazmamış eski sürümdeyse ve son 6 saat içinde tam senkronizasyon
     *    yapıldıysa -> `DeltaNewOnly` (`createdAt > watermark`).
     */
    fun decideQuizFetchStrategy(
        cachedQuizzes: List<DailyQuiz>,
        lastFullSyncAtMs: Long,
        lastSyncMs: Long,
        pulse: ClassActivityPulse?,
        force: Boolean = false,
        nowMs: Long = System.currentTimeMillis(),
        lastSyncedQuizDomainTs: Long = 0L,
        lastSyncedDeletedDomainTs: Long = 0L
    ): QuizFetchStrategy {
        if (force || cachedQuizzes.isEmpty() || lastFullSyncAtMs <= 0L) {
            return QuizFetchStrategy.FullWindow
        }
        if (pulse != null && pulse.initialized) {
            val deletedDomainTs = pulse.timestampFor(ActivityPulseDomain.DAILY_QUIZZES_DELETED)
            if (deletedDomainTs > 0L && deletedDomainTs != lastSyncedDeletedDomainTs) {
                return QuizFetchStrategy.FullWindow
            }
            val quizDomainTs = pulse.timestampFor(ActivityPulseDomain.DAILY_QUIZZES)
            if (quizDomainTs > 0L) {
                if (lastSyncedQuizDomainTs > 0L && lastSyncedQuizDomainTs == quizDomainTs) {
                    return QuizFetchStrategy.SkipUnmodified
                }
                if (lastSyncedQuizDomainTs <= 0L) {
                    val pulseChangedLegacy = ClassActivityPulseHelper.hasDomainChangedSince(
                        pulse = pulse,
                        domain = ActivityPulseDomain.DAILY_QUIZZES,
                        lastLocalSyncMs = lastSyncMs.takeIf { it > 0L } ?: lastFullSyncAtMs,
                        requirePositiveDomainStamp = true
                    )
                    if (pulseChangedLegacy == false) {
                        return QuizFetchStrategy.SkipUnmodified
                    }
                }
                val updatedWatermark = computeIncrementalQuizUpdatedWatermarkMs(cachedQuizzes)
                if (updatedWatermark != null) {
                    return QuizFetchStrategy.DeltaUpdatedOnly(updatedWatermark)
                }
                return QuizFetchStrategy.FullWindow
            }
        }
        // Geriye dönük uyumluluk: Öğretmen henüz `dailyQuizzesAt` yazmıyorsa 6 saat boyunca delta pencere kullan
        val fullSyncFresh = nowMs >= lastFullSyncAtMs &&
            (nowMs - lastFullSyncAtMs) < QUIZ_FULL_RECONCILE_INTERVAL_MS
        if (fullSyncFresh) {
            val watermark = computeIncrementalQuizWatermarkMs(cachedQuizzes)
            if (watermark != null) {
                return QuizFetchStrategy.DeltaNewOnly(watermark)
            }
        }
        return QuizFetchStrategy.FullWindow
    }

    /**
     * Veli cihazında çoklu cihaz senkronizasyonu (anne/baba telefonu) için tüm geçmişi taramak yerine
     * yalnızca son 14 günde açılmış/aktif ve yerelde henüz çözülmemiş `(quizId, studentId)` çiftlerini seçer.
     */
    fun selectUnsolvedRecentQuizStudentPairs(
        quizzes: List<DailyQuiz>,
        submissions: List<DailyQuizSubmission>,
        studentIds: Collection<String>,
        todayKey: String = DailyQuizAnalyticsHelper.todayDateKey(),
        nowMs: Long = System.currentTimeMillis(),
        recentWindowMs: Long = STUDENT_SUBMISSIONS_RECENT_WINDOW_MS
    ): List<Pair<String, String>> {
        val cleanStudentIds = studentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        if (quizzes.isEmpty() || cleanStudentIds.isEmpty()) return emptyList()
        val solvedKeys = HashSet<String>(submissions.size * 2)
        submissions.forEach { sub ->
            if (sub.quizId.isNotBlank() && sub.studentId.isNotBlank()) {
                solvedKeys.add("${sub.quizId}_${sub.studentId}")
            }
        }
        val cutoffMs = (nowMs - recentWindowMs.coerceAtLeast(0L)).coerceAtLeast(0L)
        val recentOrActiveQuizzes = sortQuizzesCanonical(quizzes).filter { quiz ->
            quiz.id.isNotBlank() && (
                DailyQuizAnalyticsHelper.getQuizLifecycleStatus(quiz, todayKey) ==
                    DailyQuizAnalyticsHelper.QuizLifecycleStatus.ACTIVE_TODAY ||
                    maxOf(quiz.updatedAt, quiz.createdAt) >= cutoffMs
                )
        }
        val pairs = ArrayList<Pair<String, String>>()
        recentOrActiveQuizzes.forEach { quiz ->
            cleanStudentIds.forEach { sid ->
                if ("${quiz.id}_$sid" !in solvedKeys) {
                    pairs.add(quiz.id to sid)
                }
            }
        }
        return pairs
    }

    fun computeIncrementalSubmissionWatermarkMs(
        cachedSubmissions: List<DailyQuizSubmission>,
        overlapMs: Long = INCREMENTAL_WATERMARK_OVERLAP_MS
    ): Long? {
        val maxCompleted = cachedSubmissions.maxOfOrNull { it.completedAt } ?: 0L
        if (maxCompleted <= 0L) return null
        return (maxCompleted - overlapMs.coerceAtLeast(0L)).coerceAtLeast(1L)
    }

    private fun loadQuizFullSyncAtMs(context: Context, classId: String): Long {
        if (classId.isBlank()) return 0L
        return synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong("$KEY_QUIZZES_FULL_SYNC_AT_PREFIX$classId", 0L)
        }
    }

    private fun loadQuizLastSyncMs(context: Context, classId: String): Long {
        if (classId.isBlank()) return 0L
        return synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong("$KEY_QUIZZES_LAST_SYNC_MS_PREFIX$classId", 0L)
        }
    }

    private fun markQuizSyncMetadata(
        context: Context,
        classId: String,
        fullSync: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (classId.isBlank()) return
        synchronized(prefsLock) {
            val editor = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putLong("$KEY_QUIZZES_LAST_SYNC_MS_PREFIX$classId", nowMs)
            if (fullSync) {
                editor.putLong("$KEY_QUIZZES_FULL_SYNC_AT_PREFIX$classId", nowMs)
            }
            editor.apply()
        }
    }

    fun hasCompletedQuizFullBackfillV2(context: Context, classId: String): Boolean {
        if (classId.isBlank()) return false
        return synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean("$KEY_QUIZZES_FULL_BACKFILL_V2_PREFIX$classId", false)
        }
    }

    private fun markQuizFullBackfillV2Done(context: Context, classId: String) {
        if (classId.isBlank()) return
        synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("$KEY_QUIZZES_FULL_BACKFILL_V2_PREFIX$classId", true)
                .apply()
        }
    }

    fun hasCompletedSubmissionFullBackfillV2(context: Context, classId: String): Boolean {
        if (classId.isBlank()) return false
        return synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean("$KEY_SUB_FULL_BACKFILL_V2_PREFIX$classId", false)
        }
    }

    private fun markSubmissionFullBackfillV2Done(context: Context, classId: String) {
        if (classId.isBlank()) return
        synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("$KEY_SUB_FULL_BACKFILL_V2_PREFIX$classId", true)
                .putBoolean("$KEY_SUB_FULL_SYNC_DONE_PREFIX$classId", true)
                .apply()
        }
    }

    fun hasCompletedStudentSubmissionFullBackfillV2(context: Context, cacheKey: String): Boolean {
        if (cacheKey.isBlank()) return false
        return synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean("$KEY_SUB_STUDENT_FULL_BACKFILL_V2_PREFIX$cacheKey", false)
        }
    }

    private fun markStudentSubmissionFullBackfillV2Done(context: Context, cacheKey: String) {
        if (cacheKey.isBlank()) return
        synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("$KEY_SUB_STUDENT_FULL_BACKFILL_V2_PREFIX$cacheKey", true)
                .putBoolean("$KEY_SUB_STUDENT_FULL_SYNC_DONE_PREFIX$cacheKey", true)
                .apply()
        }
    }

    internal fun loadStudentSubLastSyncAtMs(context: Context, cacheKey: String): Long {
        if (cacheKey.isBlank()) return 0L
        return synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong("$KEY_SUB_STUDENT_LAST_SYNC_AT_PREFIX$cacheKey", 0L)
        }
    }

    internal fun markStudentSubLastSyncAtMs(
        context: Context,
        cacheKey: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (cacheKey.isBlank()) return
        lastSubCloudRefreshAtMs[cacheKey] = nowMs
        synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong("$KEY_SUB_STUDENT_LAST_SYNC_AT_PREFIX$cacheKey", nowMs)
                .apply()
        }
    }

    fun loadDeletedQuizIds(context: Context, classId: String): Set<String> {
        if (classId.isBlank()) return emptySet()
        return synchronized(prefsLock) {
            val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString("$KEY_DELETED_QUIZ_IDS_PREFIX$classId", null)
                ?: return@synchronized emptySet()
            try {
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
    }

    private fun recordDeletedQuizId(context: Context, classId: String, quizId: String) {
        if (classId.isBlank() || quizId.isBlank()) return
        synchronized(prefsLock) {
            val existing = loadDeletedQuizIds(context, classId).toMutableList()
            existing.removeAll { it == quizId }
            existing.add(quizId)
            val trimmed = if (existing.size > MAX_DELETED_QUIZ_TOMBSTONES) {
                existing.takeLast(MAX_DELETED_QUIZ_TOMBSTONES)
            } else {
                existing
            }
            val arr = JSONArray()
            trimmed.forEach { arr.put(it) }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("$KEY_DELETED_QUIZ_IDS_PREFIX$classId", arr.toString())
                .apply()
        }
    }

    private fun clearDeletedQuizId(context: Context, classId: String, quizId: String) {
        if (classId.isBlank() || quizId.isBlank()) return
        synchronized(prefsLock) {
            val existing = loadDeletedQuizIds(context, classId)
            if (quizId !in existing) return
            val arr = JSONArray()
            existing.filterNot { it == quizId }.forEach { arr.put(it) }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("$KEY_DELETED_QUIZ_IDS_PREFIX$classId", arr.toString())
                .apply()
        }
    }

    /**
     * Canlı 8'li soru penceresinden gelen güncel veriyi yerel geçmişteki daha eski
     * Günün Soruları paketlerini silmeden birleştirir (açıkça silinenler hariç).
     */
    fun mergeQuizzesPreservingHistory(
        recentCloud: List<DailyQuiz>,
        cachedLocal: List<DailyQuiz>,
        deletedQuizIds: Set<String> = emptySet()
    ): List<DailyQuiz> {
        val byId = LinkedHashMap<String, DailyQuiz>()
        cachedLocal.forEach { quiz ->
            if (quiz.id.isNotBlank() && quiz.id !in deletedQuizIds) {
                byId[quiz.id] = quiz
            }
        }
        recentCloud.forEach { quiz ->
            if (quiz.id.isNotBlank() && quiz.id !in deletedQuizIds) {
                byId[quiz.id] = quiz
            }
        }
        return sortQuizzesCanonical(byId.values.toList())
    }

    private fun isScopedSubDeltaIndexMissingCached(context: Context): Boolean {
        val now = System.currentTimeMillis()
        val until = synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_SCOPED_SUB_DELTA_INDEX_MISSING_UNTIL, 0L)
        }
        return now < until
    }

    private fun markScopedSubDeltaIndexMissing(context: Context) {
        val until = System.currentTimeMillis() + MISSING_INDEX_BACKOFF_MS
        synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_SCOPED_SUB_DELTA_INDEX_MISSING_UNTIL, until)
                .apply()
        }
    }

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

    private fun sortQuizzesCanonical(quizzes: List<DailyQuiz>): List<DailyQuiz> {
        return quizzes.distinctBy { it.id }
            .sortedWith(
                compareByDescending<DailyQuiz> { it.publishDateKey }
                    .thenByDescending { it.createdAt }
                    .thenByDescending { it.updatedAt }
            )
    }

    // -------------------------------------------------------------------------
    // 1. QUIZZES (Yerel Önbellek + Çift Kanallı Firestore SDK & HTTPS REST v1)
    // -------------------------------------------------------------------------

    fun loadQuizzes(context: Context, classId: String): List<DailyQuiz> {
        if (classId.isBlank()) return emptyList()
        val jsonStr = synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString("$KEY_QUIZZES_PREFIX$classId", null)
        } ?: return emptyList()

        return try {
            val arr = JSONArray(jsonStr)
            val list = mutableListOf<DailyQuiz>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val quiz = deserializeQuiz(obj, classId)
                if (quiz.id.isNotBlank()) list.add(quiz)
            }
            sortQuizzesCanonical(list)
        } catch (e: Exception) {
            Log.e(TAG, "Günlük sorular önbellekten okunamadı: ${e.message}")
            emptyList()
        }
    }

    private fun saveQuizzesLocalOnly(context: Context, classId: String, quizzes: List<DailyQuiz>) {
        if (classId.isBlank()) return
        val sorted = sortQuizzesCanonical(quizzes)
        val arr = JSONArray()
        sorted.forEach { arr.put(serializeQuiz(it)) }
        synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("$KEY_QUIZZES_PREFIX$classId", arr.toString())
                .apply()
        }
    }

    fun saveQuiz(
        context: Context,
        classId: String,
        quiz: DailyQuiz,
        pendingMediaAssets: Map<String, QuizMediaAsset> = emptyMap()
    ): List<DailyQuiz> {
        val nowMs = System.currentTimeMillis()
        val normalizedEnd = DailyQuizAnalyticsHelper.resolveEffectiveEndDateKey(quiz.publishDateKey, quiz.endDateKey)
        val cleanQuiz = quiz.copy(
            classId = classId,
            title = quiz.title.trim().ifBlank { "Günün Yıldızlı Soruları" },
            endDateKey = normalizedEnd,
            updatedAt = nowMs
        )

        // Önce yeni eklenen görsel/ses varlıklarını önbelleğe ve Firestore'a yükle
        val referencedMediaIds = buildSet {
            cleanQuiz.questions.forEach { q ->
                q.imageMediaId?.let { add(it) }
                q.audioMediaId?.let { add(it) }
                q.options.forEach { opt ->
                    opt.imageMediaId?.let { add(it) }
                    opt.audioMediaId?.let { add(it) }
                }
            }
        }
        referencedMediaIds.forEach { mediaId ->
            pendingMediaAssets[mediaId]?.let { asset ->
                cacheAndUploadMediaAsset(context, classId, asset)
            }
        }

        clearDeletedQuizId(context, classId, cleanQuiz.id)
        val current = loadQuizzes(context, classId).toMutableList()
        val idx = current.indexOfFirst { it.id == cleanQuiz.id }
        val isNewlyCreated = idx < 0
        if (idx >= 0) current[idx] = cleanQuiz else current.add(0, cleanQuiz)
        saveQuizzesLocalOnly(context, classId, current)
        uploadQuizToFirestore(context, classId, cleanQuiz)
        if (isNewlyCreated &&
            DailyQuizAnalyticsHelper.getQuizLifecycleStatus(cleanQuiz) == DailyQuizAnalyticsHelper.QuizLifecycleStatus.ACTIVE_TODAY &&
            classId.isNotBlank() &&
            classId != "default"
        ) {
            CloudflarePushRelayHelper.notifyPush(
                classId = classId,
                targetRole = "parent",
                title = "Günün Yıldızlı Soruları Yayında! ⭐",
                body = "${cleanQuiz.title} (${cleanQuiz.questions.size} soru) — Süresi içinde çöz, yıldızları topla!",
                type = com.example.data.model.NotificationType.ANNOUNCEMENT,
                notifId = "daily_quiz_${cleanQuiz.id}",
                targetSubPage = "DAILY_QUIZ",
                targetId = cleanQuiz.id
            )
        }
        return loadQuizzes(context, classId)
    }

    /**
     * Mevcut ve kısmen cevaplanmış bir Günün Soruları paketinin yalnızca başlangıç/bitiş
     * tarih aralığını güvenle günceller. Mevcut sorulara ve öğrenci yanıtlarına dokunmaz.
     */
    fun updateQuizDateRange(
        context: Context,
        classId: String,
        quizId: String,
        publishDateKey: String,
        endDateKey: String
    ): List<DailyQuiz> {
        if (classId.isBlank() || quizId.isBlank()) return loadQuizzes(context, classId)
        val normalizedEnd = DailyQuizAnalyticsHelper.resolveEffectiveEndDateKey(publishDateKey, endDateKey)
        val nowMs = System.currentTimeMillis()
        val current = loadQuizzes(context, classId).toMutableList()
        val idx = current.indexOfFirst { it.id == quizId }
        if (idx >= 0) {
            current[idx] = current[idx].copy(
                publishDateKey = publishDateKey,
                endDateKey = normalizedEnd,
                updatedAt = nowMs
            )
            saveQuizzesLocalOnly(context, classId, current)
        }

        if (classId != "default") {
            val appCtx = context.applicationContext ?: context
            syncScope.launch {
                val updates = hashMapOf<String, Any>(
                    "publishDateKey" to publishDateKey,
                    "endDateKey" to normalizedEnd,
                    "updatedAt" to nowMs
                )
                val sdkOk = try {
                    val db = getFirestore(appCtx)
                    if (db != null) {
                        withTimeoutOrNull(4500L) {
                            db.collection("classrooms").document(classId)
                                .collection(COLL_QUIZZES).document(quizId)
                                .set(updates, SetOptions.merge())
                                .await()
                            true
                        } == true
                    } else false
                } catch (e: Exception) {
                    Log.w(TAG, "Quiz tarih aralığı SDK ile güncellenemedi ($quizId): ${e.message}")
                    false
                }

                // gRPC takıldıysa veya teyit edilmediyse doğrudan HTTPS REST PATCH ile anında buluta yaz
                if (!sdkOk) {
                    val fields = JSONObject()
                        .put("publishDateKey", FirestoreAuthRestHelper.restStringValue(publishDateKey))
                        .put("endDateKey", FirestoreAuthRestHelper.restStringValue(normalizedEnd))
                        .put("updatedAt", FirestoreAuthRestHelper.restIntValue(nowMs))
                    FirestoreAuthRestHelper.patchDocumentFields(
                        context = appCtx,
                        pathSegments = listOf("classrooms", classId, COLL_QUIZZES, quizId),
                        fieldsJson = fields,
                        updateMaskFieldPaths = listOf("publishDateKey", "endDateKey", "updatedAt"),
                        bearerToken = getQuickBearerToken()
                    )
                }
                ClassActivityPulseHelper.markActivity(appCtx, classId, ActivityPulseDomain.DAILY_QUIZZES)
            }
        }
        return loadQuizzes(context, classId)
    }

    fun deleteQuiz(context: Context, classId: String, quizId: String): List<DailyQuiz> {
        if (classId.isBlank() || quizId.isBlank()) return loadQuizzes(context, classId)
        recordDeletedQuizId(context, classId, quizId)
        val filtered = loadQuizzes(context, classId).filterNot { it.id == quizId }
        saveQuizzesLocalOnly(context, classId, filtered)

        if (classId != "default") {
            val appCtx = context.applicationContext ?: context
            syncScope.launch {
                try {
                    getFirestore(appCtx)
                        ?.collection("classrooms")?.document(classId)
                        ?.collection(COLL_QUIZZES)?.document(quizId)
                        ?.delete()
                    ClassActivityPulseHelper.markActivity(
                        appCtx,
                        classId,
                        ActivityPulseDomain.DAILY_QUIZZES,
                        ActivityPulseDomain.DAILY_QUIZZES_DELETED
                    )
                } catch (e: Exception) {
                    Log.e(TAG, "Quiz Firestore'dan silinemedi ($quizId): ${e.message}")
                }
            }
        }
        return filtered
    }

    private fun uploadQuizToFirestore(context: Context, classId: String, quiz: DailyQuiz) {
        if (classId.isBlank() || classId == "default") return
        val appCtx = context.applicationContext ?: context
        syncScope.launch {
            val normalizedEnd = quiz.effectiveEndDateKey
            val questionsJsonStr = serializeQuestions(quiz.questions).toString()
            val data = hashMapOf<String, Any?>(
                "id" to quiz.id,
                "classId" to classId,
                "title" to quiz.title,
                "publishDateKey" to quiz.publishDateKey,
                "endDateKey" to normalizedEnd,
                "bonusEnabled" to quiz.bonusEnabled,
                "bonusStars" to quiz.bonusStars,
                "bonusCategoryId" to quiz.bonusCategoryId,
                "defaultCategoryId" to quiz.defaultCategoryId,
                "defaultStarReward" to quiz.defaultStarReward,
                "shuffleOptions" to quiz.shuffleOptions,
                "teacherName" to quiz.teacherName,
                "createdAt" to quiz.createdAt,
                "updatedAt" to quiz.updatedAt,
                "questionsJson" to questionsJsonStr
            )
            val sdkOk = try {
                val db = getFirestore(appCtx)
                if (db != null) {
                    withTimeoutOrNull(4500L) {
                        db.collection("classrooms").document(classId)
                            .collection(COLL_QUIZZES).document(quiz.id)
                            .set(data, SetOptions.merge())
                            .await()
                        true
                    } == true
                } else false
            } catch (e: Exception) {
                Log.w(TAG, "Quiz SDK ile yüklenemedi (${quiz.id}): ${e.message}")
                false
            }

            // gRPC gecikmesi/kopmasında doğrudan HTTPS REST PATCH ile yüklemeyi garantile
            if (!sdkOk) {
                val fields = JSONObject()
                    .put("id", FirestoreAuthRestHelper.restStringValue(quiz.id))
                    .put("classId", FirestoreAuthRestHelper.restStringValue(classId))
                    .put("title", FirestoreAuthRestHelper.restStringValue(quiz.title))
                    .put("publishDateKey", FirestoreAuthRestHelper.restStringValue(quiz.publishDateKey))
                    .put("endDateKey", FirestoreAuthRestHelper.restStringValue(normalizedEnd))
                    .put("bonusEnabled", FirestoreAuthRestHelper.restBoolValue(quiz.bonusEnabled))
                    .put("bonusStars", FirestoreAuthRestHelper.restIntValue(quiz.bonusStars.toLong()))
                    .put("bonusCategoryId", FirestoreAuthRestHelper.restStringValue(quiz.bonusCategoryId))
                    .put("defaultCategoryId", FirestoreAuthRestHelper.restStringValue(quiz.defaultCategoryId))
                    .put("defaultStarReward", FirestoreAuthRestHelper.restIntValue(quiz.defaultStarReward.toLong()))
                    .put("shuffleOptions", FirestoreAuthRestHelper.restBoolValue(quiz.shuffleOptions))
                    .put("teacherName", FirestoreAuthRestHelper.restStringValue(quiz.teacherName))
                    .put("createdAt", FirestoreAuthRestHelper.restIntValue(quiz.createdAt))
                    .put("updatedAt", FirestoreAuthRestHelper.restIntValue(quiz.updatedAt))
                    .put("questionsJson", FirestoreAuthRestHelper.restStringValue(questionsJsonStr))
                FirestoreAuthRestHelper.patchDocumentFields(
                    context = appCtx,
                    pathSegments = listOf("classrooms", classId, COLL_QUIZZES, quiz.id),
                    fieldsJson = fields,
                    updateMaskFieldPaths = listOf(
                        "id", "classId", "title", "publishDateKey", "endDateKey",
                        "bonusEnabled", "bonusStars", "bonusCategoryId", "defaultCategoryId",
                        "defaultStarReward", "shuffleOptions", "teacherName",
                        "createdAt", "updatedAt", "questionsJson"
                    ),
                    bearerToken = getQuickBearerToken()
                )
            }
            ClassActivityPulseHelper.markActivity(appCtx, classId, ActivityPulseDomain.DAILY_QUIZZES)
        }
    }

    /**
     * Sunucudan (önce hızlı HTTPS REST v1, gerekirse Firestore SDK Source.SERVER) güncel
     * Günün Soruları listesini çeker.
     * - Tam geçmiş henüz geri yüklenmediyse (`!hasCompletedQuizFullBackfillV2`) veya `force = true` ise
     *   sayfalanmış tam koleksiyonu çeker ve geçmiş paketleri asla kesmez.
     * - Normal pencere yenilemelerinde ise canlı pencereyi yerel geçmişle birleştirerek korur.
     */
    suspend fun refreshQuizzesFromCloud(
        context: Context,
        classId: String,
        force: Boolean = false
    ): Result<List<DailyQuiz>> = withContext(Dispatchers.IO) {
        if (classId.isBlank() || classId == "default") {
            return@withContext Result.success(loadQuizzes(context, classId))
        }
        val appCtx = context.applicationContext ?: context
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return@withContext Result.failure(IllegalStateException(FirestoreQuotaGuard.QUOTA_USER_MESSAGE))
        }
        val now = System.currentTimeMillis()
        val lastAt = lastQuizCloudRefreshAtMs[classId] ?: 0L
        if (!force && (now - lastAt) < MIN_CLOUD_REFRESH_COOLDOWN_MS) {
            return@withContext Result.success(loadQuizzes(appCtx, classId))
        }
        val needsFullBackfill = force || !hasCompletedQuizFullBackfillV2(appCtx, classId)
        val deletedIds = loadDeletedQuizIds(appCtx, classId)
        val cachedLocal = loadQuizzes(appCtx, classId)
        val token = getQuickBearerToken()

        if (needsFullBackfill) {
            // 1A) Tam Geçmiş Kurtarma: HTTPS REST v1 `documents.list` ile tüm sayfaları indeks gerektirmeden çek
            when (
                val restRes = FirestoreAuthRestHelper.listSubcollectionDocumentsPaginated(
                    context = appCtx,
                    pathSegments = listOf("classrooms", classId, COLL_QUIZZES),
                    pageSize = FULL_BACKFILL_PAGE_SIZE,
                    maxPages = FULL_BACKFILL_MAX_PAGES,
                    bearerToken = token
                )
            ) {
                is FirestoreAuthRestHelper.RestFetchResult.Found -> {
                    val parsed = sortQuizzesCanonical(
                        restRes.data.documents.mapNotNull { parseQuizRestDocument(it, classId) }
                            .filterNot { it.id in deletedIds }
                    )
                    val resultList = if (restRes.data.isComplete) {
                        saveQuizzesLocalOnly(appCtx, classId, parsed)
                        markQuizFullBackfillV2Done(appCtx, classId)
                        parsed
                    } else {
                        mergeQuizzesPreservingHistory(parsed, cachedLocal, deletedIds).also {
                            saveQuizzesLocalOnly(appCtx, classId, it)
                        }
                    }
                    val syncedNow = System.currentTimeMillis()
                    lastQuizCloudRefreshAtMs[classId] = syncedNow
                    markQuizSyncMetadata(appCtx, classId, fullSync = true, nowMs = syncedNow)
                    return@withContext Result.success(resultList)
                }
                is FirestoreAuthRestHelper.RestFetchResult.NotFound -> {
                    val preserved = mergeQuizzesPreservingHistory(emptyList(), cachedLocal, deletedIds)
                    return@withContext Result.success(preserved)
                }
                is FirestoreAuthRestHelper.RestFetchResult.Error -> {
                    Log.w(TAG, "REST paginated quiz backfill error (${restRes.httpCode}): ${restRes.detail}")
                    if (FirestoreQuotaGuard.isQuotaRestError(restRes.httpCode, restRes.detail)) {
                        FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.refreshQuizzesBackfillREST")
                        return@withContext Result.failure(IllegalStateException(FirestoreQuotaGuard.QUOTA_USER_MESSAGE))
                    }
                }
            }

            if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
                return@withContext Result.failure(IllegalStateException(FirestoreQuotaGuard.QUOTA_USER_MESSAGE))
            }

            // 1B) Yedek Tam Geçmiş: Firestore SDK `startAfter` imleç sayfalama (Source.SERVER)
            try {
                val db = getFirestore(appCtx) ?: return@withContext Result.failure(IllegalStateException("Firestore hazır değil"))
                val colRef = db.collection("classrooms").document(classId).collection(COLL_QUIZZES)
                val collected = mutableListOf<DailyQuiz>()
                var lastDoc: DocumentSnapshot? = null
                var reachedEnd = false

                for (page in 0 until FULL_BACKFILL_MAX_PAGES) {
                    val query = colRef
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(FULL_BACKFILL_PAGE_SIZE.toLong())
                        .let { q -> if (lastDoc != null) q.startAfter(lastDoc!!) else q }
                    val snap = withTimeoutOrNull(8000L) {
                        query.get(Source.SERVER).await()
                    } ?: break

                    val pageItems = snap.documents.mapNotNull { parseQuizDocument(it, classId) }
                    collected.addAll(pageItems)
                    if (snap.documents.size < FULL_BACKFILL_PAGE_SIZE) {
                        reachedEnd = true
                        break
                    }
                    lastDoc = snap.documents.lastOrNull() ?: break
                }

                if (collected.isNotEmpty() || reachedEnd) {
                    val cleanCloud = sortQuizzesCanonical(collected.filterNot { it.id in deletedIds })
                    val finalQuizzes = if (reachedEnd) {
                        saveQuizzesLocalOnly(appCtx, classId, cleanCloud)
                        markQuizFullBackfillV2Done(appCtx, classId)
                        cleanCloud
                    } else {
                        mergeQuizzesPreservingHistory(cleanCloud, cachedLocal, deletedIds).also {
                            saveQuizzesLocalOnly(appCtx, classId, it)
                        }
                    }
                    val syncedNow = System.currentTimeMillis()
                    lastQuizCloudRefreshAtMs[classId] = syncedNow
                    markQuizSyncMetadata(appCtx, classId, fullSync = true, nowMs = syncedNow)
                    return@withContext Result.success(finalQuizzes)
                }
            } catch (e: Exception) {
                if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.refreshQuizzesBackfillSDK")
                    return@withContext Result.failure(IllegalStateException(FirestoreQuotaGuard.QUOTA_USER_MESSAGE))
                }
                Log.w(TAG, "SDK paginated quiz backfill error: ${e.message}")
            }

            return@withContext Result.failure(IllegalStateException("Sunucuya ulaşılamadı"))
        }

        // 2) Normal Kota Dostu Pencere Yenileme: Yerel geçmişi silmeden son pencereyi birleştir
        when (
            val restRes = FirestoreAuthRestHelper.fetchSubcollectionDocuments(
                context = appCtx,
                pathSegments = listOf("classrooms", classId, COLL_QUIZZES),
                pageSize = LIVE_QUIZZES_WINDOW_LIMIT.toInt(),
                maxPages = 1,
                bearerToken = token,
                orderByField = "createdAt",
                descending = true
            )
        ) {
            is FirestoreAuthRestHelper.RestFetchResult.Found -> {
                val parsed = sortQuizzesCanonical(restRes.data.mapNotNull { parseQuizRestDocument(it, classId) })
                val merged = mergeQuizzesPreservingHistory(parsed, cachedLocal, deletedIds)
                saveQuizzesLocalOnly(appCtx, classId, merged)
                val syncedNow = System.currentTimeMillis()
                lastQuizCloudRefreshAtMs[classId] = syncedNow
                markQuizSyncMetadata(appCtx, classId, fullSync = true, nowMs = syncedNow)
                return@withContext Result.success(merged)
            }
            is FirestoreAuthRestHelper.RestFetchResult.NotFound -> {
                return@withContext Result.success(mergeQuizzesPreservingHistory(emptyList(), cachedLocal, deletedIds))
            }
            is FirestoreAuthRestHelper.RestFetchResult.Error -> {
                Log.w(TAG, "REST quiz fetch error (${restRes.httpCode}): ${restRes.detail}")
                if (FirestoreQuotaGuard.isQuotaRestError(restRes.httpCode, restRes.detail)) {
                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.refreshQuizzesREST")
                    return@withContext Result.failure(IllegalStateException(FirestoreQuotaGuard.QUOTA_USER_MESSAGE))
                }
            }
        }

        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return@withContext Result.failure(IllegalStateException(FirestoreQuotaGuard.QUOTA_USER_MESSAGE))
        }

        // 3) Yedek: Firestore SDK Source.SERVER (sınırlı son pencere — yerel geçmiş korunarak)
        try {
            val db = getFirestore(appCtx) ?: return@withContext Result.failure(IllegalStateException("Firestore hazır değil"))
            val snap = withTimeoutOrNull(6000L) {
                db.collection("classrooms").document(classId)
                    .collection(COLL_QUIZZES)
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(LIVE_QUIZZES_WINDOW_LIMIT)
                    .get(Source.SERVER)
                    .await()
            }
            if (snap != null) {
                val list = sortQuizzesCanonical(snap.documents.mapNotNull { parseQuizDocument(it, classId) })
                val merged = mergeQuizzesPreservingHistory(list, cachedLocal, deletedIds)
                saveQuizzesLocalOnly(appCtx, classId, merged)
                val syncedNow = System.currentTimeMillis()
                lastQuizCloudRefreshAtMs[classId] = syncedNow
                markQuizSyncMetadata(appCtx, classId, fullSync = true, nowMs = syncedNow)
                return@withContext Result.success(merged)
            }
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.refreshQuizzesSDK")
                return@withContext Result.failure(IllegalStateException(FirestoreQuotaGuard.QUOTA_USER_MESSAGE))
            }
            Log.w(TAG, "SDK server quiz fetch error: ${e.message}")
        }

        Result.failure(IllegalStateException("Sunucuya ulaşılamadı"))
    }

    /**
     * Veli Ana Sayfa ve Günün Soruları sekmesi için kalıcı snapshot listener yerine
     * `meta/activity_pulse` + artımlı (delta) + TTL önbellekli yüksek verimli soru senkronizasyonu.
     */
    suspend fun fetchQuizzesIfStale(
        context: Context,
        classId: String,
        ttlMs: Long = PARENT_QUIZZES_HOME_TTL_MS,
        force: Boolean = false
    ): Result<List<DailyQuiz>> = withContext(Dispatchers.IO) {
        if (classId.isBlank() || classId == "default") {
            return@withContext Result.success(loadQuizzes(context, classId))
        }
        val appCtx = context.applicationContext ?: context
        val cached = loadQuizzes(appCtx, classId)
        val backfillDone = hasCompletedQuizFullBackfillV2(appCtx, classId)
        val now = System.currentTimeMillis()
        val persistedLastSync = loadQuizLastSyncMs(appCtx, classId)
        val lastAt = maxOf(lastQuizCloudRefreshAtMs[classId] ?: 0L, persistedLastSync)
        if (!force && backfillDone && lastAt > 0L && now >= lastAt && (now - lastAt) < ttlMs && cached.isNotEmpty()) {
            lastQuizCloudRefreshAtMs[classId] = lastAt
            return@withContext Result.success(cached)
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return@withContext Result.success(cached)
        }
        if (!force) {
            inFlightQuizFetchByClass[classId]?.takeIf { it.isActive }?.let { existing ->
                return@withContext try {
                    existing.await()
                } catch (_: Exception) {
                    Result.success(loadQuizzes(appCtx, classId))
                }
            }
        }
        val deferred = kotlinx.coroutines.CompletableDeferred<Result<List<DailyQuiz>>>()
        val prev = inFlightQuizFetchByClass.putIfAbsent(classId, deferred)
        if (prev != null && prev.isActive && !force) {
            return@withContext try {
                prev.await()
            } catch (_: Exception) {
                Result.success(loadQuizzes(appCtx, classId))
            }
        }
        if (force) {
            inFlightQuizFetchByClass[classId] = deferred
        }
        try {
            val result = executeFetchQuizzesIfStale(
                appCtx = appCtx,
                classId = classId,
                cached = cached,
                backfillDone = backfillDone,
                now = now,
                force = force
            )
            deferred.complete(result)
            result
        } catch (e: CancellationException) {
            deferred.cancel(e)
            throw e
        } catch (e: Exception) {
            val fallback = Result.success(loadQuizzes(appCtx, classId))
            deferred.complete(fallback)
            fallback
        } finally {
            inFlightQuizFetchByClass.remove(classId, deferred)
        }
    }

    private fun recordQuizPulseDomainsSynced(
        appCtx: Context,
        classId: String,
        pulse: ClassActivityPulse?,
        syncedAtMs: Long
    ) {
        val quizDomainTs = pulse?.timestampFor(ActivityPulseDomain.DAILY_QUIZZES) ?: 0L
        val deletedDomainTs = pulse?.timestampFor(ActivityPulseDomain.DAILY_QUIZZES_DELETED) ?: 0L
        ClassActivityPulseHelper.recordDomainSynced(
            context = appCtx,
            classId = classId,
            domain = ActivityPulseDomain.DAILY_QUIZZES,
            pulseDomainTs = quizDomainTs,
            syncedAtMs = syncedAtMs
        )
        if (deletedDomainTs > 0L) {
            ClassActivityPulseHelper.recordDomainSynced(
                context = appCtx,
                classId = classId,
                domain = ActivityPulseDomain.DAILY_QUIZZES_DELETED,
                pulseDomainTs = deletedDomainTs,
                syncedAtMs = syncedAtMs
            )
        }
    }

    private suspend fun executeFetchQuizzesIfStale(
        appCtx: Context,
        classId: String,
        cached: List<DailyQuiz>,
        backfillDone: Boolean,
        now: Long,
        force: Boolean
    ): Result<List<DailyQuiz>> {
        if (!backfillDone) {
            val res = refreshQuizzesFromCloud(appCtx, classId, force = true)
            if (res.isSuccess) {
                val pulseAfter = ClassActivityPulseHelper.fetchActivityPulseCached(
                    context = appCtx,
                    classId = classId,
                    ttlMs = ClassActivityPulseHelper.FOREGROUND_PULSE_CACHE_TTL_MS,
                    force = false
                )
                recordQuizPulseDomainsSynced(appCtx, classId, pulseAfter, System.currentTimeMillis())
            }
            return res
        }

        val lastFullSyncAt = loadQuizFullSyncAtMs(appCtx, classId)
        val lastSyncMs = loadQuizLastSyncMs(appCtx, classId)
        val (lastSyncedQuizDomainTs, _) = ClassActivityPulseHelper.getDomainSyncState(
            context = appCtx,
            classId = classId,
            domain = ActivityPulseDomain.DAILY_QUIZZES
        )
        val (lastSyncedDeletedDomainTs, _) = ClassActivityPulseHelper.getDomainSyncState(
            context = appCtx,
            classId = classId,
            domain = ActivityPulseDomain.DAILY_QUIZZES_DELETED
        )
        val pulse = if (!force && cached.isNotEmpty() && lastFullSyncAt > 0L) {
            ClassActivityPulseHelper.fetchActivityPulseCached(
                context = appCtx,
                classId = classId,
                ttlMs = ClassActivityPulseHelper.FOREGROUND_PULSE_CACHE_TTL_MS,
                force = false
            )
        } else {
            null
        }

        when (
            val strategy = decideQuizFetchStrategy(
                cachedQuizzes = cached,
                lastFullSyncAtMs = lastFullSyncAt,
                lastSyncMs = lastSyncMs,
                pulse = pulse,
                force = force,
                nowMs = now,
                lastSyncedQuizDomainTs = lastSyncedQuizDomainTs,
                lastSyncedDeletedDomainTs = lastSyncedDeletedDomainTs
            )
        ) {
            is QuizFetchStrategy.SkipUnmodified -> {
                lastQuizCloudRefreshAtMs[classId] = now
                markQuizSyncMetadata(appCtx, classId, fullSync = false, nowMs = now)
                recordQuizPulseDomainsSynced(appCtx, classId, pulse, now)
                return Result.success(cached)
            }
            is QuizFetchStrategy.DeltaUpdatedOnly -> {
                val db = getFirestore(appCtx)
                if (db != null) {
                    try {
                        val deltaSnap = withTimeoutOrNull(6000L) {
                            db.collection("classrooms").document(classId)
                                .collection(COLL_QUIZZES)
                                .whereGreaterThan("updatedAt", strategy.updatedAfterMs)
                                .orderBy("updatedAt", Query.Direction.DESCENDING)
                                .limit(LIVE_QUIZZES_WINDOW_LIMIT)
                                .get(Source.SERVER)
                                .await()
                        }
                        if (deltaSnap != null) {
                            val fresh = deltaSnap.documents.mapNotNull { parseQuizDocument(it, classId) }
                            val deletedIds = loadDeletedQuizIds(appCtx, classId)
                            val merged = if (fresh.isNotEmpty()) {
                                mergeQuizzesPreservingHistory(fresh, cached, deletedIds).also {
                                    saveQuizzesLocalOnly(appCtx, classId, it)
                                }
                            } else {
                                cached
                            }
                            val syncedNow = System.currentTimeMillis()
                            lastQuizCloudRefreshAtMs[classId] = syncedNow
                            markQuizSyncMetadata(appCtx, classId, fullSync = false, nowMs = syncedNow)
                            recordQuizPulseDomainsSynced(appCtx, classId, pulse, syncedNow)
                            return Result.success(merged)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                            FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.fetchQuizzesUpdatedDelta")
                            return Result.success(cached)
                        }
                        Log.w(TAG, "Delta updatedAt quiz fetch fallback: ${e.message}")
                    }
                }
                val fallbackRes = refreshQuizzesFromCloud(appCtx, classId, force = false)
                if (fallbackRes.isSuccess) {
                    recordQuizPulseDomainsSynced(appCtx, classId, pulse, System.currentTimeMillis())
                }
                return fallbackRes
            }
            is QuizFetchStrategy.DeltaNewOnly -> {
                val db = getFirestore(appCtx)
                if (db != null) {
                    try {
                        val deltaSnap = withTimeoutOrNull(6000L) {
                            db.collection("classrooms").document(classId)
                                .collection(COLL_QUIZZES)
                                .whereGreaterThan("createdAt", strategy.createdAfterMs)
                                .orderBy("createdAt", Query.Direction.DESCENDING)
                                .limit(LIVE_QUIZZES_WINDOW_LIMIT)
                                .get(Source.SERVER)
                                .await()
                        }
                        if (deltaSnap != null) {
                            val fresh = deltaSnap.documents.mapNotNull { parseQuizDocument(it, classId) }
                            val deletedIds = loadDeletedQuizIds(appCtx, classId)
                            val merged = if (fresh.isNotEmpty()) {
                                mergeQuizzesPreservingHistory(fresh, cached, deletedIds).also {
                                    saveQuizzesLocalOnly(appCtx, classId, it)
                                }
                            } else {
                                cached
                            }
                            val syncedNow = System.currentTimeMillis()
                            lastQuizCloudRefreshAtMs[classId] = syncedNow
                            markQuizSyncMetadata(appCtx, classId, fullSync = false, nowMs = syncedNow)
                            recordQuizPulseDomainsSynced(appCtx, classId, pulse, syncedNow)
                            return Result.success(merged)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                            FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.fetchQuizzesDelta")
                            return Result.success(cached)
                        }
                        Log.w(TAG, "Delta quiz fetch fallback: ${e.message}")
                    }
                }
                val fallbackRes = refreshQuizzesFromCloud(appCtx, classId, force = false)
                if (fallbackRes.isSuccess) {
                    recordQuizPulseDomainsSynced(appCtx, classId, pulse, System.currentTimeMillis())
                }
                return fallbackRes
            }
            is QuizFetchStrategy.FullWindow -> {
                val res = refreshQuizzesFromCloud(appCtx, classId, force = force)
                if (res.isSuccess) {
                    recordQuizPulseDomainsSynced(appCtx, classId, pulse, System.currentTimeMillis())
                }
                return res
            }
        }
    }

    fun observeFirestoreQuizzes(
        context: Context,
        classId: String,
        onUpdate: (List<DailyQuiz>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val appCtx = context.applicationContext ?: context
        val db = getFirestore(appCtx) ?: return null

        // Tam soru kanalı açılırken boştaki dar Ana Sayfa kanalını hemen kapat (çift dinleyici olmasın)
        FirestoreListenerHub.closeChannelIfIdle("daily_quizzes_home:$classId")

        return FirestoreListenerHub.subscribe<List<DailyQuiz>>(
            key = "daily_quizzes:$classId",
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { emit ->
                val cachedAtStart = loadQuizzes(appCtx, classId)
                val backfillDone = hasCompletedQuizFullBackfillV2(appCtx, classId)
                val deltaUpdatedWatermark = if (backfillDone && cachedAtStart.isNotEmpty()) {
                    computeIncrementalQuizUpdatedWatermarkMs(cachedAtStart)
                } else {
                    null
                }
                if (cachedAtStart.isNotEmpty()) {
                    emit(cachedAtStart)
                }

                val receivedServerSnapshot = AtomicBoolean(false)
                val backfillTriggered = AtomicBoolean(false)
                val fallbackJob = syncScope.launch {
                    delay(GRPC_FALLBACK_WAIT_MS)
                    if (!receivedServerSnapshot.get() &&
                        FirestoreListenerHub.isInForeground() &&
                        !FirestoreQuotaGuard.isForegroundCoolingDown()
                    ) {
                        refreshQuizzesFromCloud(appCtx, classId, force = !hasCompletedQuizFullBackfillV2(appCtx, classId))
                            .onSuccess { fetched ->
                                withContext(Dispatchers.Main) { emit(fetched) }
                            }
                    }
                }

                val baseCol = db.collection("classrooms").document(classId)
                    .collection(COLL_QUIZZES)
                val effectiveQuery = if (deltaUpdatedWatermark != null) {
                    baseCol
                        .whereGreaterThan("updatedAt", deltaUpdatedWatermark)
                        .orderBy("updatedAt", Query.Direction.DESCENDING)
                        .limit(LIVE_QUIZZES_WINDOW_LIMIT)
                } else {
                    baseCol
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(LIVE_QUIZZES_WINDOW_LIMIT)
                }
                val upstream = effectiveQuery
                    .addSnapshotListener { snapshot, error ->
                        if (error != null || snapshot == null) {
                            if (error != null) {
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.observeQuizzes")
                                }
                                FirestoreListenerHub.reportUpstreamError("daily_quizzes:$classId", error)
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    return@addSnapshotListener
                                }
                            }
                            Log.w(TAG, "Quiz snapshot hatası ($classId): ${error?.message}")
                            if (FirestoreListenerHub.isInForeground() && !FirestoreQuotaGuard.isForegroundCoolingDown()) {
                                syncScope.launch {
                                    refreshQuizzesFromCloud(appCtx, classId, force = false).onSuccess { fetched ->
                                        withContext(Dispatchers.Main) { emit(fetched) }
                                    }
                                }
                            }
                            return@addSnapshotListener
                        }
                        if (!snapshot.metadata.isFromCache) {
                            receivedServerSnapshot.set(true)
                            fallbackJob.cancel()
                            val syncedNow = System.currentTimeMillis()
                            lastQuizCloudRefreshAtMs[classId] = syncedNow
                            markQuizSyncMetadata(appCtx, classId, fullSync = true, nowMs = syncedNow)

                            if (!hasCompletedQuizFullBackfillV2(appCtx, classId)) {
                                if (snapshot.documents.size < LIVE_QUIZZES_WINDOW_LIMIT.toInt()) {
                                    markQuizFullBackfillV2Done(appCtx, classId)
                                } else if (backfillTriggered.compareAndSet(false, true) &&
                                    FirestoreListenerHub.isInForeground() &&
                                    !FirestoreQuotaGuard.isForegroundCoolingDown()
                                ) {
                                    syncScope.launch {
                                        refreshQuizzesFromCloud(appCtx, classId, force = true).onSuccess { allQuizzes ->
                                            withContext(Dispatchers.Main) { emit(allQuizzes) }
                                        }
                                    }
                                }
                            }
                        }
                        // KRİTİK KORUMA: Firestore SDK çevrimdışı/bağlanırken ilk anda boş bir önbellek
                        // anlık görüntüsü (isFromCache && isEmpty) yayarsa yerel önbelleği ve ekranı SİLME!
                        if (snapshot.metadata.isFromCache && snapshot.documents.isEmpty()) {
                            val cached = loadQuizzes(appCtx, classId)
                            if (cached.isNotEmpty()) {
                                return@addSnapshotListener
                            }
                        }
                        try {
                            val windowList = sortQuizzesCanonical(snapshot.documents.mapNotNull { parseQuizDocument(it, classId) })
                            val deletedIds = loadDeletedQuizIds(appCtx, classId)
                            val merged = mergeQuizzesPreservingHistory(
                                recentCloud = windowList,
                                cachedLocal = loadQuizzes(appCtx, classId),
                                deletedQuizIds = deletedIds
                            )
                            if (!snapshot.metadata.isFromCache || windowList.isNotEmpty()) {
                                saveQuizzesLocalOnly(appCtx, classId, merged)
                            }
                            emit(merged)
                        } catch (e: Exception) {
                            Log.e(TAG, "Quiz snapshot okunamadı: ${e.message}")
                        }
                    }

                ListenerRegistration {
                    fallbackJob.cancel()
                    upstream.remove()
                }
            },
            onUpdate = onUpdate
        )
    }

    /**
     * Veli Ana Sayfa özeti ("Bugün X yeni soru var") için hafif canlı soru dinleyicisi.
     */
    fun observeRecentFirestoreQuizzesForHome(
        context: Context,
        classId: String,
        onUpdate: (List<DailyQuiz>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        if (FirestoreListenerHub.hasWarmCachedValue("daily_quizzes:$classId")) {
            return observeFirestoreQuizzes(context, classId, onUpdate)
        }
        val appCtx = context.applicationContext ?: context
        val db = getFirestore(appCtx) ?: return null

        return FirestoreListenerHub.subscribe<List<DailyQuiz>>(
            key = "daily_quizzes_home:$classId",
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { emit ->
                val upstream = db.collection("classrooms").document(classId)
                    .collection(COLL_QUIZZES)
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(LIVE_HOME_QUIZZES_WINDOW_LIMIT)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null || snapshot == null) {
                            if (error != null) {
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.observeHomeQuizzes")
                                }
                                FirestoreListenerHub.reportUpstreamError("daily_quizzes_home:$classId", error)
                            }
                            return@addSnapshotListener
                        }
                        if (snapshot.metadata.isFromCache && snapshot.documents.isEmpty()) {
                            val cached = loadQuizzes(appCtx, classId)
                            if (cached.isNotEmpty()) {
                                return@addSnapshotListener
                            }
                        }
                        try {
                            val recent = sortQuizzesCanonical(snapshot.documents.mapNotNull { parseQuizDocument(it, classId) })
                            val merged = mergeQuizzesPreservingHistory(
                                recentCloud = recent,
                                cachedLocal = loadQuizzes(appCtx, classId),
                                deletedQuizIds = loadDeletedQuizIds(appCtx, classId)
                            )
                            if (!snapshot.metadata.isFromCache || recent.isNotEmpty()) {
                                saveQuizzesLocalOnly(appCtx, classId, merged)
                            }
                            emit(merged)
                        } catch (e: Exception) {
                            Log.e(TAG, "Ana sayfa quiz özeti okunamadı: ${e.message}")
                        }
                    }

                ListenerRegistration {
                    upstream.remove()
                }
            },
            onUpdate = onUpdate
        )
    }

    // -------------------------------------------------------------------------
    // 2. SUBMISSIONS (Öğrenci Cevapları + Otomatik Yıldız Ödüllendirme)
    // -------------------------------------------------------------------------

    fun loadSubmissions(context: Context, classId: String): List<DailyQuizSubmission> {
        if (classId.isBlank()) return emptyList()
        val jsonStr = synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString("$KEY_SUBMISSIONS_PREFIX$classId", null)
        } ?: return emptyList()

        return try {
            val arr = JSONArray(jsonStr)
            val list = mutableListOf<DailyQuizSubmission>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val sub = deserializeSubmission(obj, classId)
                if (sub.id.isNotBlank() && sub.studentId.isNotBlank()) list.add(sub)
            }
            list.distinctBy { it.id }.sortedByDescending { it.completedAt }
        } catch (e: Exception) {
            Log.e(TAG, "Quiz çözümleri önbellekten okunamadı: ${e.message}")
            emptyList()
        }
    }

    private fun saveSubmissionsLocalOnly(context: Context, classId: String, submissions: List<DailyQuizSubmission>) {
        if (classId.isBlank()) return
        val sorted = submissions.distinctBy { it.id }.sortedByDescending { it.completedAt }
        val arr = JSONArray()
        sorted.forEach { arr.put(serializeSubmission(it)) }
        synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("$KEY_SUBMISSIONS_PREFIX$classId", arr.toString())
                .apply()
        }
    }

    private fun upsertSubmissionLocalOnly(context: Context, classId: String, submission: DailyQuizSubmission) {
        if (classId.isBlank()) return
        val existing = loadSubmissions(context, classId)
        val updated = listOf(submission) + existing.filterNot { it.id == submission.id }
        saveSubmissionsLocalOnly(context, classId, updated)
    }

    fun resolveSubmissionConflict(
        submissionId: String,
        localSubmissions: List<DailyQuizSubmission>,
        cloudExisting: DailyQuizSubmission?
    ): DuplicateSubmissionConflictCheck {
        if (cloudExisting != null) {
            return DuplicateSubmissionConflictCheck(
                isDuplicate = true,
                authoritativeSubmission = cloudExisting
            )
        }
        val localExisting = localSubmissions.firstOrNull { it.id == submissionId }
        if (localExisting != null) {
            return DuplicateSubmissionConflictCheck(
                isDuplicate = true,
                authoritativeSubmission = localExisting
            )
        }
        return DuplicateSubmissionConflictCheck(
            isDuplicate = false,
            authoritativeSubmission = null
        )
    }

    fun buildDuplicateSubmissionResult(existing: DailyQuizSubmission): DailyQuizSubmitResult {
        val solverInfo = existing.submittedByParentName.trim()
            .takeIf { it.isNotBlank() }
            ?.let { " ($it hesabından)" }
            .orEmpty()
        val scoreInfo = if (existing.isLateSubmission) {
            "${existing.correctCount} Doğru / ${existing.wrongCount} Yanlış (%${existing.accuracyPercent} • Telafi)"
        } else {
            "${existing.correctCount} Doğru / ${existing.wrongCount} Yanlış (%${existing.accuracyPercent} • +${existing.totalStarsEarned} ⭐)"
        }
        return DailyQuizSubmitResult(
            success = true,
            alreadySubmitted = true,
            submission = existing,
            awardedStars = existing.totalStarsEarned,
            bonusStars = existing.bonusStarsEarned,
            message = "Bu görev daha önce$solverInfo tamamlanmış. İlk çözüm sonucu ($scoreInfo) korunmaktadır."
        )
    }

    /**
     * Başka bir veli/cihaz aynı öğrenci için bu görevi daha önce tamamlamış mı diye
     * yalnızca TEK BELGELİK (`daily_quiz_submissions/{quizId}_{studentId}`) sunucu kontrolü yapar.
     * Bulunursa yerel önbelleği günceller ve yarım kalan taslağı temizler.
     */
    suspend fun checkSubmissionExistsOnCloud(
        context: Context,
        classId: String,
        quizId: String,
        studentId: String
    ): CloudSubmissionCheckResult = withContext(Dispatchers.IO) {
        if (classId.isBlank() || quizId.isBlank() || studentId.isBlank()) {
            return@withContext CloudSubmissionCheckResult.NotFound
        }
        val appCtx = context.applicationContext ?: context
        val submissionId = "${quizId}_${studentId}"
        val localExisting = loadSubmissions(appCtx, classId).firstOrNull { it.id == submissionId }
        if (localExisting != null) {
            clearQuizDraft(appCtx, classId, quizId, studentId)
            return@withContext CloudSubmissionCheckResult.Found(localExisting)
        }
        if (classId == "default") {
            return@withContext CloudSubmissionCheckResult.NotFound
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return@withContext CloudSubmissionCheckResult.OfflineOrError(FirestoreQuotaGuard.QUOTA_USER_MESSAGE)
        }

        // 1) Doğrudan Firestore SDK Source.SERVER (tek belge)
        var sdkNetworkError: String? = null
        try {
            val db = getFirestore(appCtx)
            if (db != null) {
                val snap = withTimeoutOrNull(4500L) {
                    db.collection("classrooms").document(classId)
                        .collection(COLL_SUBMISSIONS).document(submissionId)
                        .get(Source.SERVER)
                        .await()
                }
                if (snap != null) {
                    if (snap.exists()) {
                        val parsed = parseSubmissionDocument(snap, classId)
                        if (parsed != null) {
                            upsertSubmissionLocalOnly(appCtx, classId, parsed)
                            clearQuizDraft(appCtx, classId, quizId, studentId)
                            return@withContext CloudSubmissionCheckResult.Found(parsed)
                        }
                    } else {
                        return@withContext CloudSubmissionCheckResult.NotFound
                    }
                } else {
                    sdkNetworkError = "timeout"
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.checkSubmissionSDK")
                return@withContext CloudSubmissionCheckResult.OfflineOrError(FirestoreQuotaGuard.QUOTA_USER_MESSAGE)
            }
            sdkNetworkError = e.message ?: "sdk_error"
            Log.w(TAG, "Tekil çözüm kontrolü SDK hatası ($submissionId): $sdkNetworkError")
        }

        // 2) Hızlı HTTPS REST v1 yedek kontrolü
        return@withContext when (
            val restRes = FirestoreAuthRestHelper.fetchDocumentRawJson(
                context = appCtx,
                pathSegments = listOf("classrooms", classId, COLL_SUBMISSIONS, submissionId),
                bearerToken = getQuickBearerToken()
            )
        ) {
            is FirestoreAuthRestHelper.RestFetchResult.Found -> {
                val parsed = parseSubmissionRestDocument(restRes.data, classId)
                if (parsed != null) {
                    upsertSubmissionLocalOnly(appCtx, classId, parsed)
                    clearQuizDraft(appCtx, classId, quizId, studentId)
                    CloudSubmissionCheckResult.Found(parsed)
                } else {
                    CloudSubmissionCheckResult.NotFound
                }
            }
            is FirestoreAuthRestHelper.RestFetchResult.NotFound -> CloudSubmissionCheckResult.NotFound
            is FirestoreAuthRestHelper.RestFetchResult.Error -> {
                if (FirestoreQuotaGuard.isQuotaRestError(restRes.httpCode, restRes.detail)) {
                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.checkSubmissionREST")
                }
                CloudSubmissionCheckResult.OfflineOrError(
                    restRes.detail.ifBlank { sdkNetworkError ?: "HTTP ${restRes.httpCode}" }
                )
            }
        }
    }

    /**
     * Aynı cihazı tanımlamak için kurulum başına kalıcı benzersiz kimlik üretir/okur.
     */
    fun getOrCreateQuizDeviceId(context: Context): String {
        val appCtx = context.applicationContext ?: context
        return synchronized(prefsLock) {
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val existing = prefs.getString(KEY_QUIZ_DEVICE_ID, null)?.trim().orEmpty()
            if (existing.isNotBlank()) {
                existing
            } else {
                val created = "dev_${java.util.UUID.randomUUID().toString().replace("-", "").take(16)}"
                prefs.edit().putString(KEY_QUIZ_DEVICE_ID, created).apply()
                created
            }
        }
    }

    /**
     * Saf kilit değerlendirme kuralı (birim testleri ve Firestore transaction içinde ortak kullanılır):
     * - Başka bir cihazda aktif oturum varsa (leaseExpiresAtMs > nowMs) girişi engeller.
     * - Aktif cihaz oturumu kapattıysa veya görevi tamamladıysa, 1 dakikalık güvenlik beklemesi
     *   (cooldownUntilMs > nowMs) bitene kadar diğer cihazların girişini engeller.
     * - Aynı cihaz, görev henüz tamamlanmadıysa kaldığı yerden hemen devam edebilir.
     * - 4 dakikalık kiralama süresi dolduysa (pil bitmesi / uygulama çökmesi) kilit otomatik serbest kalır.
     */
    fun evaluateQuizDeviceLock(
        existing: QuizDeviceLockSnapshot?,
        requestingDeviceId: String,
        nowMs: Long
    ): QuizDeviceLockResult {
        if (existing == null || existing.lockedByDeviceId.isBlank()) {
            return QuizDeviceLockResult.Acquired(
                deviceId = requestingDeviceId,
                leaseExpiresAtMs = nowMs + QUIZ_LOCK_LEASE_MS
            )
        }
        val isSameDevice = existing.lockedByDeviceId == requestingDeviceId
        return when (existing.status) {
            "COMPLETED" -> {
                if (!isSameDevice && nowMs < existing.cooldownUntilMs) {
                    val remainingSec = (((existing.cooldownUntilMs - nowMs) + 999L) / 1000L)
                        .toInt()
                        .coerceAtLeast(1)
                    QuizDeviceLockResult.BlockedCooldown(
                        holderName = existing.lockedByParentName,
                        completedByOtherDevice = true,
                        remainingCooldownSeconds = remainingSec
                    )
                } else {
                    QuizDeviceLockResult.Acquired(
                        deviceId = requestingDeviceId,
                        leaseExpiresAtMs = nowMs + QUIZ_LOCK_LEASE_MS
                    )
                }
            }
            "ACTIVE" -> {
                if (!isSameDevice && nowMs < existing.leaseExpiresAtMs) {
                    val remainingSec = (((existing.leaseExpiresAtMs - nowMs) + 999L) / 1000L)
                        .toInt()
                        .coerceAtLeast(1)
                    QuizDeviceLockResult.BlockedActiveOnOtherDevice(
                        holderName = existing.lockedByParentName,
                        remainingLeaseSeconds = remainingSec
                    )
                } else {
                    QuizDeviceLockResult.Acquired(
                        deviceId = requestingDeviceId,
                        leaseExpiresAtMs = nowMs + QUIZ_LOCK_LEASE_MS
                    )
                }
            }
            "RELEASED" -> {
                if (!isSameDevice && nowMs < existing.cooldownUntilMs) {
                    val remainingSec = (((existing.cooldownUntilMs - nowMs) + 999L) / 1000L)
                        .toInt()
                        .coerceAtLeast(1)
                    QuizDeviceLockResult.BlockedCooldown(
                        holderName = existing.lockedByParentName,
                        completedByOtherDevice = false,
                        remainingCooldownSeconds = remainingSec
                    )
                } else {
                    QuizDeviceLockResult.Acquired(
                        deviceId = requestingDeviceId,
                        leaseExpiresAtMs = nowMs + QUIZ_LOCK_LEASE_MS
                    )
                }
            }
            else -> QuizDeviceLockResult.Acquired(
                deviceId = requestingDeviceId,
                leaseExpiresAtMs = nowMs + QUIZ_LOCK_LEASE_MS
            )
        }
    }

    private fun quizLockDocId(quizId: String, studentId: String): String {
        val safeQuiz = quizId.trim().replace("/", "_")
        val safeStudent = studentId.trim().replace("/", "_")
        return "${QUIZ_LOCK_DOC_PREFIX}${safeQuiz}_${safeStudent}"
    }

    /**
     * Atomik Firestore Transaction ile tek cihaz kilidi alır.
     * Maliyet: 1 okuma + (kilit alınırsa) 1 yazma. İnternet yoksa OfflineOrError döner.
     */
    suspend fun acquireQuizDeviceLock(
        context: Context,
        classId: String,
        quizId: String,
        studentId: String,
        parentName: String
    ): QuizDeviceLockResult = withContext(Dispatchers.IO) {
        if (classId.isBlank() || quizId.isBlank() || studentId.isBlank()) {
            return@withContext QuizDeviceLockResult.OfflineOrError("Geçersiz görev bilgisi")
        }
        val appCtx = context.applicationContext ?: context
        val deviceId = getOrCreateQuizDeviceId(appCtx)
        if (classId == "default") {
            return@withContext QuizDeviceLockResult.Acquired(deviceId, System.currentTimeMillis() + QUIZ_LOCK_LEASE_MS)
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return@withContext QuizDeviceLockResult.OfflineOrError(FirestoreQuotaGuard.QUOTA_USER_MESSAGE)
        }
        val db = getFirestore(appCtx)
            ?: return@withContext QuizDeviceLockResult.OfflineOrError("Sunucu bağlantısı kurulamadı")
        val lockRef = db.collection("classrooms").document(classId)
            .collection(COLL_META).document(quizLockDocId(quizId, studentId))
        val cleanParentName = parentName.trim()

        try {
            val txResult = withTimeoutOrNull(6_000L) {
                db.runTransaction { tx ->
                    val snap = tx.get(lockRef)
                    val existing = if (snap.exists()) {
                        QuizDeviceLockSnapshot(
                            lockedByDeviceId = snap.getString("lockedByDeviceId").orEmpty(),
                            lockedByParentName = snap.getString("lockedByParentName").orEmpty(),
                            status = snap.getString("status").orEmpty(),
                            leaseExpiresAtMs = snap.getLong("leaseExpiresAtMs") ?: 0L,
                            cooldownUntilMs = snap.getLong("cooldownUntilMs") ?: 0L,
                            updatedAtMs = snap.getLong("updatedAtMs") ?: 0L
                        )
                    } else {
                        null
                    }
                    val nowMs = System.currentTimeMillis()
                    val decision = evaluateQuizDeviceLock(existing, deviceId, nowMs)
                    if (decision is QuizDeviceLockResult.Acquired) {
                        val payload = hashMapOf<String, Any>(
                            "quizId" to quizId,
                            "studentId" to studentId,
                            "lockedByDeviceId" to deviceId,
                            "lockedByParentName" to cleanParentName,
                            "status" to "ACTIVE",
                            "leaseExpiresAtMs" to decision.leaseExpiresAtMs,
                            "cooldownUntilMs" to 0L,
                            "updatedAtMs" to nowMs
                        )
                        tx.set(lockRef, payload)
                    }
                    decision
                }.await()
            }
            txResult ?: QuizDeviceLockResult.OfflineOrError("Sunucu yanıt vermedi. İnternet bağlantınızı kontrol edin.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.acquireDeviceLock")
                return@withContext QuizDeviceLockResult.OfflineOrError(FirestoreQuotaGuard.QUOTA_USER_MESSAGE)
            }
            Log.w(TAG, "Quiz cihaz kilidi alınamadı ($quizId/$studentId): ${e.message}")
            QuizDeviceLockResult.OfflineOrError("İnternet bağlantısı sağlanamadı. Lütfen tekrar deneyin.")
        }
    }

    /**
     * Aktif çözüm sürerken 2 dakikada bir kiralama süresini uzatır (0 okuma, 1 yazma).
     */
    suspend fun renewQuizDeviceLock(
        context: Context,
        classId: String,
        quizId: String,
        studentId: String,
        parentName: String
    ) = withContext(Dispatchers.IO) {
        if (classId.isBlank() || classId == "default" || quizId.isBlank() || studentId.isBlank()) return@withContext
        val appCtx = context.applicationContext ?: context
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return@withContext
        val db = getFirestore(appCtx) ?: return@withContext
        val deviceId = getOrCreateQuizDeviceId(appCtx)
        val nowMs = System.currentTimeMillis()
        try {
            val payload = hashMapOf<String, Any>(
                "quizId" to quizId,
                "studentId" to studentId,
                "lockedByDeviceId" to deviceId,
                "lockedByParentName" to parentName.trim(),
                "status" to "ACTIVE",
                "leaseExpiresAtMs" to (nowMs + QUIZ_LOCK_LEASE_MS),
                "updatedAtMs" to nowMs
            )
            withTimeoutOrNull(4_000L) {
                db.collection("classrooms").document(classId)
                    .collection(COLL_META).document(quizLockDocId(quizId, studentId))
                    .set(payload, SetOptions.merge())
                    .await()
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Görev tamamlandığında veya kapatıldığında diğer cihazlar için 1 dakikalık (60 sn)
     * güvenlik beklemesini (cooldown) başlatır (0 okuma, 1 yazma).
     * Composable kapanışında iptal edilmemesi için uygulama IO kapsamından çalışır.
     */
    fun releaseQuizDeviceLockAsync(
        context: Context,
        classId: String,
        quizId: String,
        studentId: String,
        parentName: String,
        completed: Boolean
    ) {
        if (classId.isBlank() || classId == "default" || quizId.isBlank() || studentId.isBlank()) return
        val appCtx = context.applicationContext ?: context
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return
        syncScope.launch {
            val db = getFirestore(appCtx) ?: return@launch
            val deviceId = getOrCreateQuizDeviceId(appCtx)
            val nowMs = System.currentTimeMillis()
            val payload = hashMapOf<String, Any>(
                "quizId" to quizId,
                "studentId" to studentId,
                "lockedByDeviceId" to deviceId,
                "lockedByParentName" to parentName.trim(),
                "status" to if (completed) "COMPLETED" else "RELEASED",
                "leaseExpiresAtMs" to 0L,
                "cooldownUntilMs" to (nowMs + QUIZ_LOCK_COOLDOWN_MS),
                "updatedAtMs" to nowMs
            )
            try {
                withTimeoutOrNull(5_000L) {
                    db.collection("classrooms").document(classId)
                        .collection(COLL_META).document(quizLockDocId(quizId, studentId))
                        .set(payload, SetOptions.merge())
                        .await()
                }
            } catch (_: Exception) {
            }
        }
    }

    private sealed class CreateSubmissionCloudResult {
        object Created : CreateSubmissionCloudResult()
        data class AlreadyExists(val existing: DailyQuizSubmission?) : CreateSubmissionCloudResult()
        data class OfflineOrError(val reason: String) : CreateSubmissionCloudResult()
    }

    internal fun buildSubmissionFirestoreMap(classId: String, submission: DailyQuizSubmission): HashMap<String, Any?> {
        val answersJsonStr = serializeAnswers(submission.answers).toString()
        val map = hashMapOf<String, Any?>(
            "id" to submission.id,
            "quizId" to submission.quizId,
            "classId" to classId,
            "publishDateKey" to submission.publishDateKey,
            "studentId" to submission.studentId,
            "studentName" to submission.studentName,
            "correctCount" to submission.correctCount,
            "wrongCount" to submission.wrongCount,
            "totalQuestions" to submission.totalQuestions,
            "questionStarsEarned" to submission.questionStarsEarned,
            "bonusStarsEarned" to submission.bonusStarsEarned,
            "totalStarsEarned" to submission.totalStarsEarned,
            "isLateSubmission" to submission.isLateSubmission,
            "completedAt" to submission.completedAt,
            "answersJson" to answersJsonStr
        )
        if (submission.studentNumber.isNotBlank()) map["studentNumber"] = submission.studentNumber
        if (submission.submittedByParentEmail.isNotBlank()) map["submittedByParentEmail"] = submission.submittedByParentEmail
        if (submission.submittedByParentName.isNotBlank()) map["submittedByParentName"] = submission.submittedByParentName
        return map
    }

    private fun buildSubmissionRestFields(classId: String, submission: DailyQuizSubmission): JSONObject {
        val answersJsonStr = serializeAnswers(submission.answers).toString()
        return JSONObject()
            .put("id", FirestoreAuthRestHelper.restStringValue(submission.id))
            .put("quizId", FirestoreAuthRestHelper.restStringValue(submission.quizId))
            .put("classId", FirestoreAuthRestHelper.restStringValue(classId))
            .put("publishDateKey", FirestoreAuthRestHelper.restStringValue(submission.publishDateKey))
            .put("studentId", FirestoreAuthRestHelper.restStringValue(submission.studentId))
            .put("studentName", FirestoreAuthRestHelper.restStringValue(submission.studentName))
            .apply {
                if (submission.studentNumber.isNotBlank()) {
                    put("studentNumber", FirestoreAuthRestHelper.restStringValue(submission.studentNumber))
                }
                if (submission.submittedByParentEmail.isNotBlank()) {
                    put("submittedByParentEmail", FirestoreAuthRestHelper.restStringValue(submission.submittedByParentEmail))
                }
                if (submission.submittedByParentName.isNotBlank()) {
                    put("submittedByParentName", FirestoreAuthRestHelper.restStringValue(submission.submittedByParentName))
                }
            }
            .put("correctCount", FirestoreAuthRestHelper.restIntValue(submission.correctCount.toLong()))
            .put("wrongCount", FirestoreAuthRestHelper.restIntValue(submission.wrongCount.toLong()))
            .put("totalQuestions", FirestoreAuthRestHelper.restIntValue(submission.totalQuestions.toLong()))
            .put("questionStarsEarned", FirestoreAuthRestHelper.restIntValue(submission.questionStarsEarned.toLong()))
            .put("bonusStarsEarned", FirestoreAuthRestHelper.restIntValue(submission.bonusStarsEarned.toLong()))
            .put("totalStarsEarned", FirestoreAuthRestHelper.restIntValue(submission.totalStarsEarned.toLong()))
            .put("isLateSubmission", FirestoreAuthRestHelper.restBoolValue(submission.isLateSubmission))
            .put("completedAt", FirestoreAuthRestHelper.restIntValue(submission.completedAt))
            .put("answersJson", FirestoreAuthRestHelper.restStringValue(answersJsonStr))
    }

    /**
     * Velinin yeni quiz çözümünü YALNIZCA sunucuda henüz yoksa atomik olarak oluşturur;
     * başka bir cihaz/veli daha önce oluşturmuşsa kesinlikle üzerine yazmaz ve mevcut kaydı döndürür.
     */
    private suspend fun createSubmissionInFirestoreIfAbsent(
        context: Context,
        classId: String,
        submission: DailyQuizSubmission
    ): CreateSubmissionCloudResult = withContext(Dispatchers.IO) {
        if (classId.isBlank() || classId == "default") {
            return@withContext CreateSubmissionCloudResult.Created
        }
        val appCtx = context.applicationContext ?: context
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return@withContext CreateSubmissionCloudResult.OfflineOrError(FirestoreQuotaGuard.QUOTA_USER_MESSAGE)
        }

        // 1) Firestore Transaction: Sadece belge yoksa oluştur, varsa mevcut belgeyi döndür
        var sdkError: String? = null
        try {
            val db = getFirestore(appCtx)
            if (db != null) {
                val docRef = db.collection("classrooms").document(classId)
                    .collection(COLL_SUBMISSIONS).document(submission.id)
                val data = buildSubmissionFirestoreMap(classId, submission)
                val existingFromTx = withTimeoutOrNull(5500L) {
                    db.runTransaction { tx ->
                        val snap = tx.get(docRef)
                        if (snap.exists()) {
                            parseSubmissionDocument(snap, classId) to true
                        } else {
                            tx.set(docRef, data)
                            null to false
                        }
                    }.await()
                }
                if (existingFromTx != null) {
                    if (existingFromTx.second) {
                        return@withContext CreateSubmissionCloudResult.AlreadyExists(existingFromTx.first)
                    }
                    return@withContext CreateSubmissionCloudResult.Created
                }
                sdkError = "timeout"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.createSubmissionTx")
                return@withContext CreateSubmissionCloudResult.OfflineOrError(FirestoreQuotaGuard.QUOTA_USER_MESSAGE)
            }
            val code = (e as? FirebaseFirestoreException)?.code
            if (code == FirebaseFirestoreException.Code.ALREADY_EXISTS || code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                val check = checkSubmissionExistsOnCloud(appCtx, classId, submission.quizId, submission.studentId)
                if (check is CloudSubmissionCheckResult.Found) {
                    return@withContext CreateSubmissionCloudResult.AlreadyExists(check.submission)
                }
            }
            sdkError = e.message ?: "tx_error"
            Log.w(TAG, "Quiz çözümü transaction hatası (${submission.id}): $sdkError")
        }

        // 2) REST v1 Create-Only (POST ?documentId=... -> belge varsa HTTP 409 döner, asla üzerine yazmaz)
        val fields = buildSubmissionRestFields(classId, submission)
        return@withContext when (
            val restCreate = FirestoreAuthRestHelper.createDocumentIfAbsent(
                context = appCtx,
                collectionPathSegments = listOf("classrooms", classId, COLL_SUBMISSIONS),
                documentId = submission.id,
                fieldsJson = fields,
                bearerToken = getQuickBearerToken()
            )
        ) {
            is FirestoreAuthRestHelper.RestCreateResult.Created -> CreateSubmissionCloudResult.Created
            is FirestoreAuthRestHelper.RestCreateResult.AlreadyExists -> {
                val fetched = when (
                    val check = checkSubmissionExistsOnCloud(appCtx, classId, submission.quizId, submission.studentId)
                ) {
                    is CloudSubmissionCheckResult.Found -> check.submission
                    else -> null
                }
                CreateSubmissionCloudResult.AlreadyExists(fetched)
            }
            is FirestoreAuthRestHelper.RestCreateResult.Error -> {
                if (restCreate.httpCode == 403) {
                    val check = checkSubmissionExistsOnCloud(appCtx, classId, submission.quizId, submission.studentId)
                    if (check is CloudSubmissionCheckResult.Found) {
                        return@withContext CreateSubmissionCloudResult.AlreadyExists(check.submission)
                    }
                }
                if (FirestoreQuotaGuard.isQuotaRestError(restCreate.httpCode, restCreate.detail)) {
                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.createSubmissionREST")
                }
                CreateSubmissionCloudResult.OfflineOrError(
                    restCreate.detail.ifBlank { sdkError ?: "HTTP ${restCreate.httpCode}" }
                )
            }
        }
    }

    /**
     * Öğrencinin tamamladığı Günün Soruları yanıtlarını bulut kontrolüyle atomik olarak kaydeder.
     * Başka bir cihaz/veli bu öğrenci için aynı görevi daha önce tamamlamışsa kesinlikle üzerine yazmaz,
     * tekrar yıldız eklemez ve ilk çözüme ait sonucu döndürür.
     */
    suspend fun submitStudentQuizCheckingCloud(
        context: Context,
        quiz: DailyQuiz,
        student: Student,
        answers: List<DailyQuestionAnswerRecord>,
        parentEmail: String,
        parentName: String
    ): DailyQuizSubmitResult {
        val appCtx = context.applicationContext ?: context
        val classId = quiz.classId
        val submissionId = "${quiz.id}_${student.id}"

        // 1) Hızlı yerel çakışma kontrolü (sunucu kontrolü aşağıdaki create-only transaction içinde tek okumayla atomik yapılır)
        val localList = loadSubmissions(appCtx, classId)
        val preConflict = resolveSubmissionConflict(
            submissionId = submissionId,
            localSubmissions = localList,
            cloudExisting = null
        )
        if (preConflict.isDuplicate && preConflict.authoritativeSubmission != null) {
            upsertSubmissionLocalOnly(appCtx, classId, preConflict.authoritativeSubmission)
            clearQuizDraft(appCtx, classId, quiz.id, student.id)
            return buildDuplicateSubmissionResult(preConflict.authoritativeSubmission)
        }

        // 2) Çözüm ve yıldız planını hazırla
        val plan = DailyQuizAnalyticsHelper.buildSubmissionAndStarPlan(
            quiz = quiz,
            student = student,
            answers = answers,
            parentEmail = parentEmail,
            parentName = parentName
        )

        // 3) Bulutta create-only atomik yazım (yarış durumunda bile ikinci cihaz üzerine yazamaz)
        when (val createRes = createSubmissionInFirestoreIfAbsent(appCtx, classId, plan.submission)) {
            is CreateSubmissionCloudResult.AlreadyExists -> {
                clearQuizDraft(appCtx, classId, quiz.id, student.id)
                val authSub = createRes.existing
                if (authSub != null) {
                    upsertSubmissionLocalOnly(appCtx, classId, authSub)
                    return buildDuplicateSubmissionResult(authSub)
                }
                return DailyQuizSubmitResult(
                    success = true,
                    alreadySubmitted = true,
                    submission = loadSubmissions(appCtx, classId).firstOrNull { it.id == submissionId },
                    message = "Bu görev başka bir cihazdan daha önce tamamlanmış."
                )
            }
            is CreateSubmissionCloudResult.OfflineOrError -> {
                // Çevrimdışıysa yerel kaydet; yıldızları buluta göndermeden önce create-only kilidi kazanmayı bekle
                upsertSubmissionLocalOnly(appCtx, classId, plan.submission)
                clearQuizDraft(appCtx, classId, quiz.id, student.id)
                if (plan.starRecords.isNotEmpty()) {
                    StarRewardPersistenceHelper.addStarRecordsLocalOnly(appCtx, classId, plan.starRecords)
                }
                syncScope.launch {
                    val retryRes = createSubmissionInFirestoreIfAbsent(appCtx, classId, plan.submission)
                    when (retryRes) {
                        is CreateSubmissionCloudResult.Created -> {
                            ClassActivityPulseHelper.markActivity(appCtx, classId, ActivityPulseDomain.DAILY_QUIZ_SUBMISSIONS)
                            if (plan.starRecords.isNotEmpty()) {
                                StarRewardPersistenceHelper.addStarRecordsAndAwait(appCtx, classId, plan.starRecords)
                            }
                        }
                        is CreateSubmissionCloudResult.AlreadyExists -> {
                            if (plan.starRecords.isNotEmpty()) {
                                StarRewardPersistenceHelper.purgeLocalStarRecordsByIds(
                                    appCtx,
                                    classId,
                                    plan.starRecords.map { it.id }.toSet()
                                )
                            }
                            if (retryRes.existing != null) {
                                upsertSubmissionLocalOnly(appCtx, classId, retryRes.existing)
                            }
                        }
                        is CreateSubmissionCloudResult.OfflineOrError -> {
                            // Çevrimdışı kaldı; sunucu onayı gelmeden başka cihazın ödülünü ezmemek için buluta yazılmaz.
                        }
                    }
                }
            }
            is CreateSubmissionCloudResult.Created -> {
                upsertSubmissionLocalOnly(appCtx, classId, plan.submission)
                clearQuizDraft(appCtx, classId, quiz.id, student.id)
                ClassActivityPulseHelper.markActivity(appCtx, classId, ActivityPulseDomain.DAILY_QUIZ_SUBMISSIONS)
                if (plan.starRecords.isNotEmpty()) {
                    StarRewardPersistenceHelper.addStarRecordsAndAwait(appCtx, classId, plan.starRecords)
                }
            }
        }

        val msg = when {
            plan.submission.isLateSubmission ->
                "Telafi çözümü tamamlandı! Cevapların başarı istatistiklerine işlendi (süresi geçtiği için yıldız eklenmedi)."
            plan.submission.bonusStarsEarned > 0 ->
                "Tebrikler! Tüm soruları doğru bildin ve bonusla birlikte +${plan.submission.totalStarsEarned} ⭐ kazandın!"
            plan.submission.totalStarsEarned > 0 ->
                "Harika! +${plan.submission.totalStarsEarned} ⭐ hesabına eklendi."
            else ->
                "Cevapların kaydedildi. Bir sonraki sorularda başarılar!"
        }

        return DailyQuizSubmitResult(
            success = true,
            alreadySubmitted = false,
            submission = plan.submission,
            awardedStars = plan.submission.totalStarsEarned,
            bonusStars = plan.submission.bonusStarsEarned,
            message = msg
        )
    }

    /**
     * Senkron yerel kaydetme yedeği (yalnızca tek cihaz / test uyumluluğu için).
     */
    fun submitStudentQuiz(
        context: Context,
        quiz: DailyQuiz,
        student: Student,
        answers: List<DailyQuestionAnswerRecord>,
        parentEmail: String,
        parentName: String
    ): DailyQuizSubmitResult {
        val classId = quiz.classId
        val submissionId = "${quiz.id}_${student.id}"
        val existing = loadSubmissions(context, classId).firstOrNull { it.id == submissionId }
        if (existing != null) {
            clearQuizDraft(context, classId, quiz.id, student.id)
            return buildDuplicateSubmissionResult(existing)
        }

        val plan = DailyQuizAnalyticsHelper.buildSubmissionAndStarPlan(
            quiz = quiz,
            student = student,
            answers = answers,
            parentEmail = parentEmail,
            parentName = parentName
        )

        upsertSubmissionLocalOnly(context, classId, plan.submission)
        clearQuizDraft(context, classId, quiz.id, student.id)
        syncScope.launch {
            val res = createSubmissionInFirestoreIfAbsent(context.applicationContext ?: context, classId, plan.submission)
            if (res is CreateSubmissionCloudResult.AlreadyExists && res.existing != null) {
                upsertSubmissionLocalOnly(context.applicationContext ?: context, classId, res.existing)
            }
        }

        // Kazanılan yıldızları ilgili ders/değer kategorilerine + varsa bonus kategorisine işle
        if (plan.starRecords.isNotEmpty()) {
            StarRewardPersistenceHelper.addStarRecords(context, classId, plan.starRecords)
        }

        val msg = when {
            plan.submission.isLateSubmission ->
                "Telafi çözümü tamamlandı! Cevapların başarı istatistiklerine işlendi (süresi geçtiği için yıldız eklenmedi)."
            plan.submission.bonusStarsEarned > 0 ->
                "Tebrikler! Tüm soruları doğru bildin ve bonusla birlikte +${plan.submission.totalStarsEarned} ⭐ kazandın!"
            plan.submission.totalStarsEarned > 0 ->
                "Harika! +${plan.submission.totalStarsEarned} ⭐ hesabına eklendi."
            else ->
                "Cevapların kaydedildi. Bir sonraki sorularda başarılar!"
        }

        return DailyQuizSubmitResult(
            success = true,
            alreadySubmitted = false,
            submission = plan.submission,
            awardedStars = plan.submission.totalStarsEarned,
            bonusStars = plan.submission.bonusStarsEarned,
            message = msg
        )
    }

    data class MissedQuizStarRecoveryResult(
        val repairedItems: List<DailyQuizAnalyticsHelper.MissedQuizStarRecoveryItem>,
        val updatedSubmissions: List<DailyQuizSubmission>,
        val totalStarsAwarded: Int,
        val repairedSubmissionCount: Int
    )

    /**
     * Süresiz veya süresi dolmamış görevlerde yanlışlıkla "Telafi • 0 ⭐" olarak kaydedilmiş
     * çözümleri onarır:
     * 1) Her öğrencinin `DailyQuizSubmission` kaydını yerelde ve Firestore'da günceller (`isLateSubmission = false`).
     * 2) Yalnızca mevcut olmayan deterministik `StarRewardRecord` kayıtlarını (`dqstar_...` / `dqbonus_...`)
     *    `StarRewardPersistenceHelper.addStarRecords` ile hem yıldız geçmişine hem özet belgelere işler.
     */
    fun recoverMissedQuizStars(
        context: Context,
        classId: String,
        items: List<DailyQuizAnalyticsHelper.MissedQuizStarRecoveryItem>
    ): MissedQuizStarRecoveryResult {
        if (classId.isBlank() || items.isEmpty()) {
            return MissedQuizStarRecoveryResult(
                repairedItems = emptyList(),
                updatedSubmissions = loadSubmissions(context, classId),
                totalStarsAwarded = 0,
                repairedSubmissionCount = 0
            )
        }

        // Yerelde mevcut yıldız kayıtlarıyla son bir kez deterministik tekilleştirme yap
        val existingStarIds = StarRewardPersistenceHelper.loadStarRecords(context, classId)
            .map { it.id.trim() }
            .filter { it.isNotBlank() }
            .toSet()

        val repairedById = LinkedHashMap<String, DailyQuizSubmission>()
        val recordsToAdd = mutableListOf<com.example.data.model.StarRewardRecord>()
        val seenNewStarIds = HashSet<String>()
        val appliedItems = mutableListOf<DailyQuizAnalyticsHelper.MissedQuizStarRecoveryItem>()

        items.forEach { item ->
            val freshMissing = item.missingStarRecords.filter { rec ->
                rec.id.isNotBlank() &&
                    rec.id !in existingStarIds &&
                    seenNewStarIds.add(rec.id)
            }
            val repairedSub = item.repairedSubmission
            repairedById[repairedSub.id] = repairedSub
            recordsToAdd.addAll(freshMissing)
            appliedItems.add(
                item.copy(
                    missingStarRecords = freshMissing,
                    totalMissingStars = freshMissing.sumOf { it.starCount }
                )
            )
        }

        // 1) Submission kayıtlarını yerelde ve Firestore'da güncelle
        val currentSubs = loadSubmissions(context, classId)
        val mergedSubs = currentSubs.map { existing ->
            repairedById[existing.id] ?: existing
        }.toMutableList()
        val mergedIds = mergedSubs.map { it.id }.toSet()
        repairedById.values.forEach { repaired ->
            if (repaired.id !in mergedIds) {
                mergedSubs.add(0, repaired)
            }
        }
        saveSubmissionsLocalOnly(context, classId, mergedSubs)

        repairedById.values.forEach { repaired ->
            uploadSubmissionToFirestore(context, classId, repaired)
        }

        // 2) Eksik yıldız kayıtlarını deterministik olarak işle (hem yıldız geçmişi hem özetler)
        if (recordsToAdd.isNotEmpty()) {
            StarRewardPersistenceHelper.addStarRecords(context, classId, recordsToAdd)
        }

        val totalStarsAwarded = recordsToAdd.sumOf { it.starCount }
        return MissedQuizStarRecoveryResult(
            repairedItems = appliedItems,
            updatedSubmissions = loadSubmissions(context, classId),
            totalStarsAwarded = totalStarsAwarded,
            repairedSubmissionCount = appliedItems.size
        )
    }

    private fun uploadSubmissionToFirestore(context: Context, classId: String, submission: DailyQuizSubmission) {
        if (classId.isBlank() || classId == "default") return
        val appCtx = context.applicationContext ?: context
        syncScope.launch {
            val data = buildSubmissionFirestoreMap(classId, submission)
            val sdkOk = try {
                val db = getFirestore(appCtx)
                if (db != null) {
                    withTimeoutOrNull(4500L) {
                        db.collection("classrooms").document(classId)
                            .collection(COLL_SUBMISSIONS).document(submission.id)
                            .set(data, SetOptions.merge())
                            .await()
                        true
                    } == true
                } else false
            } catch (e: Exception) {
                Log.w(TAG, "Quiz çözümü SDK ile yüklenemedi (${submission.id}): ${e.message}")
                false
            }

            if (!sdkOk) {
                val fields = buildSubmissionRestFields(classId, submission)
                FirestoreAuthRestHelper.patchDocumentFields(
                    context = appCtx,
                    pathSegments = listOf("classrooms", classId, COLL_SUBMISSIONS, submission.id),
                    fieldsJson = fields,
                    updateMaskFieldPaths = listOf(
                        "id", "quizId", "classId", "publishDateKey", "studentId",
                        "studentName", "studentNumber", "submittedByParentEmail",
                        "submittedByParentName", "correctCount", "wrongCount",
                        "totalQuestions", "questionStarsEarned", "bonusStarsEarned",
                        "totalStarsEarned", "isLateSubmission", "completedAt", "answersJson"
                    ),
                    bearerToken = getQuickBearerToken()
                )
            }
            ClassActivityPulseHelper.markActivity(appCtx, classId, ActivityPulseDomain.DAILY_QUIZ_SUBMISSIONS)
        }
    }

    suspend fun refreshSubmissionsFromCloud(
        context: Context,
        classId: String,
        force: Boolean = false
    ): Result<List<DailyQuizSubmission>> = withContext(Dispatchers.IO) {
        if (classId.isBlank() || classId == "default") {
            return@withContext Result.success(loadSubmissions(context, classId))
        }
        val appCtx = context.applicationContext ?: context
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return@withContext Result.failure(IllegalStateException(FirestoreQuotaGuard.QUOTA_USER_MESSAGE))
        }
        val now = System.currentTimeMillis()
        val lastAt = lastSubCloudRefreshAtMs[classId] ?: 0L
        if (!force && (now - lastAt) < MIN_CLOUD_REFRESH_COOLDOWN_MS) {
            return@withContext Result.success(loadSubmissions(appCtx, classId))
        }

        val cachedLocal = loadSubmissions(appCtx, classId)
        val needsFullBackfill = force || !hasCompletedSubmissionFullBackfillV2(appCtx, classId)
        val incrementalWatermark = if (!needsFullBackfill) {
            computeIncrementalSubmissionWatermarkMs(cachedLocal)
        } else {
            null
        }

        // Tam geçmiş kurtarma yapılmışsa yalnızca yeni gelen delta çözümleri çek
        if (incrementalWatermark != null) {
            try {
                val db = getFirestore(appCtx)
                if (db != null) {
                    val snap = withTimeoutOrNull(6000L) {
                        db.collection("classrooms").document(classId)
                            .collection(COLL_SUBMISSIONS)
                            .whereGreaterThan("completedAt", incrementalWatermark)
                            .orderBy("completedAt", Query.Direction.DESCENDING)
                            .limit(LIVE_SUBMISSIONS_WINDOW_LIMIT)
                            .get(Source.SERVER)
                            .await()
                    }
                    if (snap != null) {
                        val delta = snap.documents.mapNotNull { parseSubmissionDocument(it, classId) }
                        val merged = mergeSubmissionsPreservingHistory(delta, loadSubmissions(appCtx, classId))
                        if (delta.isNotEmpty()) {
                            saveSubmissionsLocalOnly(appCtx, classId, merged)
                        }
                        lastSubCloudRefreshAtMs[classId] = System.currentTimeMillis()
                        return@withContext Result.success(merged)
                    }
                }
            } catch (e: Exception) {
                if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.refreshSubmissionsDeltaSDK")
                    return@withContext Result.failure(IllegalStateException(FirestoreQuotaGuard.QUOTA_USER_MESSAGE))
                }
                Log.w(TAG, "SDK incremental submissions fetch error: ${e.message}")
            }
        }

        val token = getQuickBearerToken()

        // 1) Tam geçmiş geri yükleme: HTTPS REST v1 `documents.list` sayfalı okuma (45'lik sınır yok!)
        when (
            val restRes = FirestoreAuthRestHelper.listSubcollectionDocumentsPaginated(
                context = appCtx,
                pathSegments = listOf("classrooms", classId, COLL_SUBMISSIONS),
                pageSize = FULL_BACKFILL_PAGE_SIZE,
                maxPages = FULL_BACKFILL_MAX_PAGES,
                bearerToken = token
            )
        ) {
            is FirestoreAuthRestHelper.RestFetchResult.Found -> {
                val parsed = restRes.data.documents.mapNotNull { parseSubmissionRestDocument(it, classId) }
                val merged = mergeSubmissionsPreservingHistory(parsed, loadSubmissions(appCtx, classId))
                saveSubmissionsLocalOnly(appCtx, classId, merged)
                if (restRes.data.isComplete) {
                    markSubmissionFullBackfillV2Done(appCtx, classId)
                }
                lastSubCloudRefreshAtMs[classId] = System.currentTimeMillis()
                return@withContext Result.success(merged)
            }
            is FirestoreAuthRestHelper.RestFetchResult.NotFound -> {
                return@withContext Result.success(cachedLocal)
            }
            is FirestoreAuthRestHelper.RestFetchResult.Error -> {
                Log.w(TAG, "REST paginated submissions fetch error (${restRes.httpCode}): ${restRes.detail}")
                if (FirestoreQuotaGuard.isQuotaRestError(restRes.httpCode, restRes.detail)) {
                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.refreshSubmissionsREST")
                    return@withContext Result.failure(IllegalStateException(FirestoreQuotaGuard.QUOTA_USER_MESSAGE))
                }
            }
        }

        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return@withContext Result.failure(IllegalStateException(FirestoreQuotaGuard.QUOTA_USER_MESSAGE))
        }

        // 2) Yedek Tam Geçmiş: Firestore SDK imleç sayfalama (Source.SERVER)
        try {
            val db = getFirestore(appCtx) ?: return@withContext Result.failure(IllegalStateException("Firestore hazır değil"))
            val colRef = db.collection("classrooms").document(classId).collection(COLL_SUBMISSIONS)
            val collected = mutableListOf<DailyQuizSubmission>()
            var lastDoc: DocumentSnapshot? = null
            var reachedEnd = false

            for (page in 0 until FULL_BACKFILL_MAX_PAGES) {
                val query = colRef
                    .orderBy("completedAt", Query.Direction.DESCENDING)
                    .limit(FULL_BACKFILL_PAGE_SIZE.toLong())
                    .let { q -> if (lastDoc != null) q.startAfter(lastDoc!!) else q }
                val snap = withTimeoutOrNull(8000L) {
                    query.get(Source.SERVER).await()
                } ?: break

                collected.addAll(snap.documents.mapNotNull { parseSubmissionDocument(it, classId) })
                if (snap.documents.size < FULL_BACKFILL_PAGE_SIZE) {
                    reachedEnd = true
                    break
                }
                lastDoc = snap.documents.lastOrNull() ?: break
            }

            if (collected.isNotEmpty() || reachedEnd) {
                val merged = mergeSubmissionsPreservingHistory(collected, loadSubmissions(appCtx, classId))
                saveSubmissionsLocalOnly(appCtx, classId, merged)
                if (reachedEnd) {
                    markSubmissionFullBackfillV2Done(appCtx, classId)
                }
                lastSubCloudRefreshAtMs[classId] = System.currentTimeMillis()
                return@withContext Result.success(merged)
            }
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.refreshSubmissionsSDK")
                return@withContext Result.failure(IllegalStateException(FirestoreQuotaGuard.QUOTA_USER_MESSAGE))
            }
            Log.w(TAG, "SDK paginated server submissions fetch error: ${e.message}")
        }

        Result.failure(IllegalStateException("Çözümler sunucudan alınamadı"))
    }

    /**
     * Yerel geçmişi silmeden son bulut çözümlerini birleştirir.
     */
    fun mergeSubmissionsPreservingHistory(
        recentCloud: List<DailyQuizSubmission>,
        cachedLocal: List<DailyQuizSubmission>
    ): List<DailyQuizSubmission> {
        return (recentCloud + cachedLocal)
            .distinctBy { it.id }
            .sortedByDescending { it.completedAt }
    }

    suspend fun fetchSubmissionsForQuizFromCloud(
        context: Context,
        classId: String,
        quizId: String,
        force: Boolean = false
    ): Result<List<DailyQuizSubmission>> = withContext(Dispatchers.IO) {
        if (classId.isBlank() || classId == "default" || quizId.isBlank()) {
            return@withContext Result.success(loadSubmissions(context, classId))
        }
        val appCtx = context.applicationContext ?: context
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return@withContext Result.success(loadSubmissions(appCtx, classId))
        }
        val cacheKey = "$classId:$quizId"
        val now = System.currentTimeMillis()
        val lastAt = lastQuizSpecificSubFetchAtMs[cacheKey] ?: 0L
        if (!force && (now - lastAt) < QUIZ_SPECIFIC_SUB_FETCH_COOLDOWN_MS) {
            return@withContext Result.success(loadSubmissions(appCtx, classId))
        }
        try {
            val db = getFirestore(appCtx) ?: return@withContext Result.success(loadSubmissions(appCtx, classId))
            val snap = withTimeoutOrNull(6000L) {
                db.collection("classrooms").document(classId)
                    .collection(COLL_SUBMISSIONS)
                    .whereEqualTo("quizId", quizId)
                    .limit(250L)
                    .get(Source.SERVER)
                    .await()
            }
            if (snap != null) {
                val fetched = snap.documents.mapNotNull { parseSubmissionDocument(it, classId) }
                val merged = mergeSubmissionsPreservingHistory(fetched, loadSubmissions(appCtx, classId))
                saveSubmissionsLocalOnly(appCtx, classId, merged)
                lastQuizSpecificSubFetchAtMs[cacheKey] = System.currentTimeMillis()
                return@withContext Result.success(merged)
            }
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.fetchQuizSubmissions")
            }
            Log.w(TAG, "Quiz bazlı çözüm çekme hatası ($quizId): ${e.message}")
        }
        Result.success(loadSubmissions(appCtx, classId))
    }

    fun observeFirestoreSubmissions(
        context: Context,
        classId: String,
        onUpdate: (List<DailyQuizSubmission>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val appCtx = context.applicationContext ?: context
        val db = getFirestore(appCtx) ?: return null

        // Tam çözüm kanalı açılırken boştaki dar Ana Sayfa çözüm kanallarını hemen kapat
        FirestoreListenerHub.closeChannelIfIdle("daily_quiz_submissions_home:$classId")
        FirestoreListenerHub.closeIdleChannelsByPrefix("daily_quiz_submissions_active:$classId:")

        return FirestoreListenerHub.subscribe<List<DailyQuizSubmission>>(
            key = "daily_quiz_submissions:$classId",
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { emit ->
                val cachedAtStart = loadSubmissions(appCtx, classId)
                val backfillDone = hasCompletedSubmissionFullBackfillV2(appCtx, classId)
                val deltaWatermark = if (backfillDone) {
                    computeIncrementalSubmissionWatermarkMs(cachedAtStart)
                } else {
                    null
                }
                if (cachedAtStart.isNotEmpty()) {
                    emit(cachedAtStart)
                }

                val receivedServerSnapshot = AtomicBoolean(false)
                val backfillTriggered = AtomicBoolean(false)
                val fallbackJob = syncScope.launch {
                    delay(GRPC_FALLBACK_WAIT_MS)
                    if (!receivedServerSnapshot.get() &&
                        FirestoreListenerHub.isInForeground() &&
                        !FirestoreQuotaGuard.isForegroundCoolingDown()
                    ) {
                        refreshSubmissionsFromCloud(
                            context = appCtx,
                            classId = classId,
                            force = !hasCompletedSubmissionFullBackfillV2(appCtx, classId)
                        ).onSuccess { fetched ->
                            withContext(Dispatchers.Main) { emit(fetched) }
                        }
                    }
                }

                val baseQuery = db.collection("classrooms").document(classId)
                    .collection(COLL_SUBMISSIONS)
                val effectiveQuery = if (deltaWatermark != null) {
                    baseQuery
                        .whereGreaterThan("completedAt", deltaWatermark)
                        .orderBy("completedAt", Query.Direction.DESCENDING)
                        .limit(LIVE_SUBMISSIONS_WINDOW_LIMIT)
                } else {
                    baseQuery
                        .orderBy("completedAt", Query.Direction.DESCENDING)
                        .limit(LIVE_SUBMISSIONS_WINDOW_LIMIT)
                }

                val upstream = effectiveQuery
                    .addSnapshotListener { snapshot, error ->
                        if (error != null || snapshot == null) {
                            if (error != null) {
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.observeSubmissions")
                                }
                                FirestoreListenerHub.reportUpstreamError("daily_quiz_submissions:$classId", error)
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    return@addSnapshotListener
                                }
                            }
                            Log.w(TAG, "Quiz çözümleri snapshot hatası ($classId): ${error?.message}")
                            if (FirestoreListenerHub.isInForeground() && !FirestoreQuotaGuard.isForegroundCoolingDown()) {
                                syncScope.launch {
                                    refreshSubmissionsFromCloud(appCtx, classId, force = false).onSuccess { fetched ->
                                        withContext(Dispatchers.Main) { emit(fetched) }
                                    }
                                }
                            }
                            return@addSnapshotListener
                        }
                        if (!snapshot.metadata.isFromCache) {
                            receivedServerSnapshot.set(true)
                            fallbackJob.cancel()
                            lastSubCloudRefreshAtMs[classId] = System.currentTimeMillis()
                            if (!hasCompletedSubmissionFullBackfillV2(appCtx, classId)) {
                                if (deltaWatermark == null && snapshot.documents.size < LIVE_SUBMISSIONS_WINDOW_LIMIT.toInt()) {
                                    markSubmissionFullBackfillV2Done(appCtx, classId)
                                } else if (backfillTriggered.compareAndSet(false, true) &&
                                    FirestoreListenerHub.isInForeground() &&
                                    !FirestoreQuotaGuard.isForegroundCoolingDown()
                                ) {
                                    syncScope.launch {
                                        refreshSubmissionsFromCloud(appCtx, classId, force = true).onSuccess { fullSubs ->
                                            withContext(Dispatchers.Main) { emit(fullSubs) }
                                        }
                                    }
                                }
                            }
                        }
                        if (snapshot.metadata.isFromCache && snapshot.documents.isEmpty()) {
                            val cached = loadSubmissions(appCtx, classId)
                            if (cached.isNotEmpty()) {
                                return@addSnapshotListener
                            }
                        }
                        try {
                            val recent = snapshot.documents.mapNotNull { parseSubmissionDocument(it, classId) }
                            val merged = mergeSubmissionsPreservingHistory(recent, loadSubmissions(appCtx, classId))
                            if (!snapshot.metadata.isFromCache || recent.isNotEmpty()) {
                                saveSubmissionsLocalOnly(appCtx, classId, merged)
                            }
                            emit(merged)
                        } catch (e: Exception) {
                            Log.e(TAG, "Quiz çözümleri snapshot okunamadı: ${e.message}")
                        }
                    }

                ListenerRegistration {
                    fallbackJob.cancel()
                    upstream.remove()
                }
            },
            onUpdate = onUpdate
        )
    }

    /**
     * Öğretmen Ana Sayfa kartı ("Bugün X/Y Çözdü") için YALNIZCA bugünün aktif görev ID'lerini
     * dinleyen hedefe odaklı canlı çözüm dinleyicisi.
     */
    fun observeSubmissionsForActiveQuizIds(
        context: Context,
        classId: String,
        activeQuizIds: Collection<String>,
        onUpdate: (List<DailyQuizSubmission>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val cleanQuizIds = activeQuizIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted().take(10)
        if (cleanQuizIds.isEmpty()) return null
        if (FirestoreListenerHub.hasWarmCachedValue("daily_quiz_submissions:$classId")) {
            return observeFirestoreSubmissions(context, classId, onUpdate)
        }
        val appCtx = context.applicationContext ?: context
        val db = getFirestore(appCtx) ?: return null
        val activeKey = "daily_quiz_submissions_active:$classId:${cleanQuizIds.joinToString(",")}"

        return FirestoreListenerHub.subscribe<List<DailyQuizSubmission>>(
            key = activeKey,
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { emit ->
                val upstream = db.collection("classrooms").document(classId)
                    .collection(COLL_SUBMISSIONS)
                    .whereIn("quizId", cleanQuizIds)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null || snapshot == null) {
                            if (error != null) {
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.observeActiveQuizSubmissions")
                                }
                                FirestoreListenerHub.reportUpstreamError(activeKey, error)
                            }
                            return@addSnapshotListener
                        }
                        if (snapshot.metadata.isFromCache && snapshot.documents.isEmpty()) {
                            val cached = loadSubmissions(appCtx, classId)
                            if (cached.isNotEmpty()) {
                                return@addSnapshotListener
                            }
                        }
                        try {
                            val activeSubs = snapshot.documents.mapNotNull { parseSubmissionDocument(it, classId) }
                            val merged = mergeSubmissionsPreservingHistory(activeSubs, loadSubmissions(appCtx, classId))
                            if (!snapshot.metadata.isFromCache || activeSubs.isNotEmpty()) {
                                saveSubmissionsLocalOnly(appCtx, classId, merged)
                            }
                            emit(merged)
                        } catch (e: Exception) {
                            Log.e(TAG, "Aktif günün sorusu çözümleri okunamadı: ${e.message}")
                        }
                    }
                ListenerRegistration {
                    upstream.remove()
                }
            },
            onUpdate = onUpdate
        )
    }

    /**
     * Veli Günün Soruları sekmesi için kalıcı snapshot listener açmak yerine:
     * 1) Kalıcı (SharedPreferences) TTL önbelleğiyle soğuk başlangıçta mükerrer tam taramayı önler.
     * 2) `meta/activity_pulse.dailyQuizSubmissionsAt` değişmediyse 0 okuma ile yerel geçmişi döner.
     * 3) Değişiklik varsa tüm 24+ geçmiş çözümü taramak (`WHERE studentId = ?`) yerine yalnızca son 14 günde
     *    henüz yerelde çözülmemiş en fazla 4 aktif/yeni görev için tek belgelik doğrudan kimlik (`{quizId}_{studentId}`)
     *    sorgusu atar (26 RU -> 0-2 RU, sıfır bileşik indeks).
     */
    suspend fun fetchSubmissionsForStudentsIfStale(
        context: Context,
        classId: String,
        studentIds: Collection<String>,
        ttlMs: Long = PARENT_SUBMISSIONS_TTL_MS,
        force: Boolean = false
    ): Result<List<DailyQuizSubmission>> = withContext(Dispatchers.IO) {
        if (classId.isBlank() || classId == "default") {
            return@withContext Result.success(loadSubmissions(context, classId))
        }
        val appCtx = context.applicationContext ?: context
        val cleanIds = studentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        val scopedSet = cleanIds.toSet()
        val cacheKey = "$classId:${cleanIds.joinToString(",")}"
        val backfillDone = hasCompletedStudentSubmissionFullBackfillV2(appCtx, cacheKey)
        val now = System.currentTimeMillis()
        val persistedLastAt = loadStudentSubLastSyncAtMs(appCtx, cacheKey)
        val lastAt = maxOf(lastSubCloudRefreshAtMs[cacheKey] ?: 0L, persistedLastAt)
        if (!force && backfillDone && lastAt > 0L && now >= lastAt && (now - lastAt) < ttlMs) {
            lastSubCloudRefreshAtMs[cacheKey] = lastAt
            val cached = loadSubmissions(appCtx, classId)
            return@withContext Result.success(if (scopedSet.isNotEmpty()) cached.filter { it.studentId in scopedSet } else cached)
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            val cached = loadSubmissions(appCtx, classId)
            return@withContext Result.success(if (scopedSet.isNotEmpty()) cached.filter { it.studentId in scopedSet } else cached)
        }
        if (!force) {
            inFlightStudentSubFetchByKey[cacheKey]?.takeIf { it.isActive }?.let { existing ->
                return@withContext try {
                    existing.await()
                } catch (_: Exception) {
                    val cached = loadSubmissions(appCtx, classId)
                    Result.success(if (scopedSet.isNotEmpty()) cached.filter { it.studentId in scopedSet } else cached)
                }
            }
        }
        val deferred = kotlinx.coroutines.CompletableDeferred<Result<List<DailyQuizSubmission>>>()
        val prev = inFlightStudentSubFetchByKey.putIfAbsent(cacheKey, deferred)
        if (prev != null && prev.isActive && !force) {
            return@withContext try {
                prev.await()
            } catch (_: Exception) {
                val cached = loadSubmissions(appCtx, classId)
                Result.success(if (scopedSet.isNotEmpty()) cached.filter { it.studentId in scopedSet } else cached)
            }
        }
        if (force) {
            inFlightStudentSubFetchByKey[cacheKey] = deferred
        }
        try {
            val result = executeFetchSubmissionsForStudentsIfStale(
                appCtx = appCtx,
                classId = classId,
                cleanIds = cleanIds,
                scopedSet = scopedSet,
                cacheKey = cacheKey,
                backfillDone = backfillDone,
                lastAt = lastAt,
                now = now,
                force = force
            )
            deferred.complete(result)
            result
        } catch (e: CancellationException) {
            deferred.cancel(e)
            throw e
        } catch (e: Exception) {
            val cached = loadSubmissions(appCtx, classId)
            val fallback = Result.success(if (scopedSet.isNotEmpty()) cached.filter { it.studentId in scopedSet } else cached)
            deferred.complete(fallback)
            fallback
        } finally {
            inFlightStudentSubFetchByKey.remove(cacheKey, deferred)
        }
    }

    private suspend fun executeFetchSubmissionsForStudentsIfStale(
        appCtx: Context,
        classId: String,
        cleanIds: List<String>,
        scopedSet: Set<String>,
        cacheKey: String,
        backfillDone: Boolean,
        lastAt: Long,
        now: Long,
        force: Boolean
    ): Result<List<DailyQuizSubmission>> {
        if (!force && backfillDone && cleanIds.isNotEmpty()) {
            val cachedQuizzes = loadQuizzes(appCtx, classId)
            val cachedSubsAll = loadSubmissions(appCtx, classId)
            val cachedScoped = cachedSubsAll.filter { it.studentId in scopedSet }
            val pulse = ClassActivityPulseHelper.fetchActivityPulseCached(
                context = appCtx,
                classId = classId,
                ttlMs = ClassActivityPulseHelper.FOREGROUND_PULSE_CACHE_TTL_MS,
                force = false
            )
            val (lastSyncedSubDomainTs, lastSubDomainLocalAt) = ClassActivityPulseHelper.getDomainSyncState(
                context = appCtx,
                classId = classId,
                domain = ActivityPulseDomain.DAILY_QUIZ_SUBMISSIONS
            )
            val shouldCheckCloud = ClassActivityPulseHelper.shouldFetchWithPulseAndTtl(
                pulse = pulse,
                domain = ActivityPulseDomain.DAILY_QUIZ_SUBMISSIONS,
                lastSyncedDomainTs = lastSyncedSubDomainTs,
                lastLocalSyncAtMs = maxOf(lastAt, lastSubDomainLocalAt),
                hasLocalData = true,
                nowMs = now,
                fallbackTtlMs = STUDENT_SUBMISSIONS_FALLBACK_TTL_MS,
                force = false
            )
            val subPulseTs = pulse?.timestampFor(ActivityPulseDomain.DAILY_QUIZ_SUBMISSIONS) ?: 0L
            if (!shouldCheckCloud) {
                markStudentSubLastSyncAtMs(appCtx, cacheKey, now)
                ClassActivityPulseHelper.recordDomainSynced(
                    context = appCtx,
                    classId = classId,
                    domain = ActivityPulseDomain.DAILY_QUIZ_SUBMISSIONS,
                    pulseDomainTs = subPulseTs,
                    syncedAtMs = now
                )
                return Result.success(cachedScoped)
            }
            if (cachedQuizzes.isNotEmpty()) {
                val unsolvedPairs = selectUnsolvedRecentQuizStudentPairs(
                    quizzes = cachedQuizzes,
                    submissions = cachedScoped,
                    studentIds = cleanIds,
                    nowMs = now
                )
                if (unsolvedPairs.isEmpty()) {
                    // Son 14 günün tüm görevleri bu cihazda zaten çözülmüş -> 0 okuma!
                    markStudentSubLastSyncAtMs(appCtx, cacheKey, now)
                    ClassActivityPulseHelper.recordDomainSynced(
                        context = appCtx,
                        classId = classId,
                        domain = ActivityPulseDomain.DAILY_QUIZ_SUBMISSIONS,
                        pulseDomainTs = subPulseTs,
                        syncedAtMs = now
                    )
                    return Result.success(cachedScoped)
                }
                if (unsolvedPairs.size <= STUDENT_SUBMISSIONS_DIRECT_LOOKUP_MAX) {
                    var anyLookupFailed = false
                    var foundAny = false
                    for ((quizId, sid) in unsolvedPairs) {
                        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
                            anyLookupFailed = true
                            break
                        }
                        when (val check = checkSubmissionExistsOnCloud(appCtx, classId, quizId, sid)) {
                            is CloudSubmissionCheckResult.Found -> {
                                upsertSubmissionLocalOnly(appCtx, classId, check.submission)
                                foundAny = true
                            }
                            is CloudSubmissionCheckResult.NotFound -> Unit
                            is CloudSubmissionCheckResult.OfflineOrError -> {
                                anyLookupFailed = true
                            }
                        }
                    }
                    if (!anyLookupFailed) {
                        val syncedNow = System.currentTimeMillis()
                        markStudentSubLastSyncAtMs(appCtx, cacheKey, syncedNow)
                        ClassActivityPulseHelper.recordDomainSynced(
                            context = appCtx,
                            classId = classId,
                            domain = ActivityPulseDomain.DAILY_QUIZ_SUBMISSIONS,
                            pulseDomainTs = subPulseTs,
                            syncedAtMs = syncedNow
                        )
                        val updatedScoped = if (foundAny) {
                            loadSubmissions(appCtx, classId).filter { it.studentId in scopedSet }
                        } else {
                            cachedScoped
                        }
                        return Result.success(updatedScoped)
                    }
                }
            }
        }
        val res = refreshSubmissionsForStudentsFromCloud(
            context = appCtx,
            classId = classId,
            studentIds = cleanIds,
            force = true,
            forceFullHistory = !backfillDone
        )
        if (res.isSuccess) {
            val syncedNow = System.currentTimeMillis()
            val pulseAfter = ClassActivityPulseHelper.fetchActivityPulseCached(
                context = appCtx,
                classId = classId,
                ttlMs = ClassActivityPulseHelper.FOREGROUND_PULSE_CACHE_TTL_MS,
                force = false
            )
            ClassActivityPulseHelper.recordDomainSynced(
                context = appCtx,
                classId = classId,
                domain = ActivityPulseDomain.DAILY_QUIZ_SUBMISSIONS,
                pulseDomainTs = pulseAfter?.timestampFor(ActivityPulseDomain.DAILY_QUIZ_SUBMISSIONS) ?: 0L,
                syncedAtMs = syncedNow
            )
        }
        return res
    }

    /**
     * Öğretmen Ana Sayfa özet kartı ("Bugün X/Y Çözdü") için hafif canlı çözüm dinleyicisi.
     */
    fun observeRecentFirestoreSubmissionsForHome(
        context: Context,
        classId: String,
        onUpdate: (List<DailyQuizSubmission>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        if (FirestoreListenerHub.hasWarmCachedValue("daily_quiz_submissions:$classId")) {
            return observeFirestoreSubmissions(context, classId, onUpdate)
        }
        val appCtx = context.applicationContext ?: context
        val db = getFirestore(appCtx) ?: return null
        val homeKey = "daily_quiz_submissions_home:$classId"

        return FirestoreListenerHub.subscribe<List<DailyQuizSubmission>>(
            key = homeKey,
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { emit ->
                val upstream = db.collection("classrooms").document(classId)
                    .collection(COLL_SUBMISSIONS)
                    .orderBy("completedAt", Query.Direction.DESCENDING)
                    .limit(LIVE_HOME_SUBMISSIONS_WINDOW_LIMIT)
                    .addSnapshotListener { snapshot, error ->
                        if (error != null || snapshot == null) {
                            if (error != null) {
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.observeHomeSubmissions")
                                }
                                FirestoreListenerHub.reportUpstreamError(homeKey, error)
                            }
                            return@addSnapshotListener
                        }
                        if (snapshot.metadata.isFromCache && snapshot.documents.isEmpty()) {
                            val cached = loadSubmissions(appCtx, classId)
                            if (cached.isNotEmpty()) {
                                return@addSnapshotListener
                            }
                        }
                        try {
                            val recent = snapshot.documents.mapNotNull { parseSubmissionDocument(it, classId) }
                                .distinctBy { it.id }
                                .sortedByDescending { it.completedAt }
                            val merged = mergeSubmissionsPreservingHistory(recent, loadSubmissions(appCtx, classId))
                            if (!snapshot.metadata.isFromCache || recent.isNotEmpty()) {
                                saveSubmissionsLocalOnly(appCtx, classId, merged)
                            }
                            emit(merged)
                        } catch (e: Exception) {
                            Log.e(TAG, "Ana sayfa quiz çözümleri okunamadı: ${e.message}")
                        }
                    }

                ListenerRegistration {
                    upstream.remove()
                }
            },
            onUpdate = onUpdate
        )
    }

    /**
     * Veli rolü için yalnızca kendi bağlı öğrencilerinin Günün Soruları çözümlerini sunucudan çeker.
     * Tam geçmiş ilk seferinde 45 sınırına takılmadan eksiksiz çekilir ve sonraki açılışlarda delta kullanılır.
     */
    suspend fun refreshSubmissionsForStudentsFromCloud(
        context: Context,
        classId: String,
        studentIds: Collection<String>,
        force: Boolean = false,
        forceFullHistory: Boolean = false
    ): Result<List<DailyQuizSubmission>> = withContext(Dispatchers.IO) {
        if (classId.isBlank() || classId == "default") {
            return@withContext Result.success(loadSubmissions(context, classId))
        }
        val cleanIds = studentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        if (cleanIds.isEmpty() || cleanIds.size > 10) {
            return@withContext refreshSubmissionsFromCloud(context, classId, force = force || forceFullHistory)
        }
        val appCtx = context.applicationContext ?: context
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return@withContext Result.failure(IllegalStateException(FirestoreQuotaGuard.QUOTA_USER_MESSAGE))
        }
        val cacheKey = "$classId:${cleanIds.joinToString(",")}"
        val now = System.currentTimeMillis()
        val lastAt = lastSubCloudRefreshAtMs[cacheKey] ?: 0L
        if (!force && !forceFullHistory && (now - lastAt) < MIN_CLOUD_REFRESH_COOLDOWN_MS) {
            val scopedSet = cleanIds.toSet()
            return@withContext Result.success(loadSubmissions(appCtx, classId).filter { it.studentId in scopedSet })
        }

        val scopedSet = cleanIds.toSet()
        val cachedForStudents = loadSubmissions(appCtx, classId).filter { it.studentId in scopedSet }
        val needsFullBackfill = forceFullHistory || !hasCompletedStudentSubmissionFullBackfillV2(appCtx, cacheKey)
        val deltaWatermark = if (
            !needsFullBackfill &&
            !isScopedSubDeltaIndexMissingCached(appCtx)
        ) {
            computeIncrementalSubmissionWatermarkMs(cachedForStudents)
        } else {
            null
        }

        try {
            val db = getFirestore(appCtx)
            if (db != null) {
                val subCollection = db.collection("classrooms").document(classId)
                    .collection(COLL_SUBMISSIONS)
                val studentFilteredQuery = if (cleanIds.size == 1) {
                    subCollection.whereEqualTo("studentId", cleanIds.first())
                } else {
                    subCollection.whereIn("studentId", cleanIds)
                }

                if (deltaWatermark != null) {
                    try {
                        val deltaSnap = withTimeoutOrNull(6000L) {
                            studentFilteredQuery
                                .whereGreaterThan("completedAt", deltaWatermark)
                                .orderBy("completedAt", Query.Direction.DESCENDING)
                                .limit(LIVE_SUBMISSIONS_WINDOW_LIMIT)
                                .get(Source.SERVER)
                                .await()
                        }
                        if (deltaSnap != null) {
                            val deltaList = deltaSnap.documents.mapNotNull { parseSubmissionDocument(it, classId) }
                            val mergedLocal = mergeSubmissionsPreservingHistory(deltaList, loadSubmissions(appCtx, classId))
                            saveSubmissionsLocalOnly(appCtx, classId, mergedLocal)
                            markStudentSubLastSyncAtMs(appCtx, cacheKey)
                            return@withContext Result.success(mergedLocal.filter { it.studentId in scopedSet })
                        }
                    } catch (deltaEx: CancellationException) {
                        throw deltaEx
                    } catch (deltaEx: Exception) {
                        if (FirestoreQuotaGuard.isQuotaExceededError(deltaEx)) {
                            FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.refreshScopedSubmissionsDelta")
                            return@withContext Result.failure(IllegalStateException(FirestoreQuotaGuard.QUOTA_USER_MESSAGE))
                        }
                        if (FirestoreQuotaGuard.isMissingIndexError(deltaEx)) {
                            markScopedSubDeltaIndexMissing(appCtx)
                        }
                        Log.w(TAG, "Scoped delta submission query fallback: ${deltaEx.message}")
                    }
                }

                val skipCompositeOrder = isScopedSubDeltaIndexMissingCached(appCtx)
                if (skipCompositeOrder) {
                    // Bileşik (studentId + completedAt) indeksi yoksa tek alanlı studentId sorgusunu doğrudan çalıştır
                    val snap = withTimeoutOrNull(7000L) {
                        studentFilteredQuery
                            .limit(FULL_BACKFILL_PAGE_SIZE.toLong())
                            .get(Source.SERVER)
                            .await()
                    }
                    if (snap != null) {
                        val list = snap.documents.mapNotNull { parseSubmissionDocument(it, classId) }
                        val mergedLocal = mergeSubmissionsPreservingHistory(list, loadSubmissions(appCtx, classId))
                        saveSubmissionsLocalOnly(appCtx, classId, mergedLocal)
                        if (snap.documents.size < FULL_BACKFILL_PAGE_SIZE) {
                            markStudentSubmissionFullBackfillV2Done(appCtx, cacheKey)
                        }
                        markStudentSubLastSyncAtMs(appCtx, cacheKey)
                        return@withContext Result.success(mergedLocal.filter { it.studentId in scopedSet })
                    }
                } else {
                    val collected = mutableListOf<DailyQuizSubmission>()
                    var lastDoc: DocumentSnapshot? = null
                    var reachedEnd = false
                    for (page in 0 until 10) {
                        val pageQuery = studentFilteredQuery
                            .orderBy("completedAt", Query.Direction.DESCENDING)
                            .limit(FULL_BACKFILL_PAGE_SIZE.toLong())
                            .let { q -> if (lastDoc != null) q.startAfter(lastDoc!!) else q }
                        val snap = withTimeoutOrNull(7000L) {
                            pageQuery.get(Source.SERVER).await()
                        } ?: break
                        collected.addAll(snap.documents.mapNotNull { parseSubmissionDocument(it, classId) })
                        if (snap.documents.size < FULL_BACKFILL_PAGE_SIZE) {
                            reachedEnd = true
                            break
                        }
                        lastDoc = snap.documents.lastOrNull() ?: break
                    }

                    if (collected.isNotEmpty() || reachedEnd) {
                        val mergedLocal = mergeSubmissionsPreservingHistory(collected, loadSubmissions(appCtx, classId))
                        saveSubmissionsLocalOnly(appCtx, classId, mergedLocal)
                        if (reachedEnd) {
                            markStudentSubmissionFullBackfillV2Done(appCtx, cacheKey)
                        }
                        markStudentSubLastSyncAtMs(appCtx, cacheKey)
                        return@withContext Result.success(mergedLocal.filter { it.studentId in scopedSet })
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.refreshScopedSubmissionsSDK")
                return@withContext Result.failure(IllegalStateException(FirestoreQuotaGuard.QUOTA_USER_MESSAGE))
            }
            if (FirestoreQuotaGuard.isMissingIndexError(e)) {
                markScopedSubDeltaIndexMissing(appCtx)
            }
            Log.w(TAG, "SDK scoped submissions fetch error: ${e.message}")
        }

        // gRPC SDK zaman aşımına uğrarsa HTTPS REST v1 ile öğrencinin çözümlerini çek
        when (
            val restRes = FirestoreAuthRestHelper.fetchSubcollectionFilteredByStringField(
                context = appCtx,
                pathSegments = listOf("classrooms", classId, COLL_SUBMISSIONS),
                fieldPath = "studentId",
                values = cleanIds,
                limit = 300,
                bearerToken = getQuickBearerToken()
            )
        ) {
            is FirestoreAuthRestHelper.RestFetchResult.Found -> {
                val list = restRes.data.mapNotNull { parseSubmissionRestDocument(it, classId) }
                    .distinctBy { it.id }
                    .sortedByDescending { it.completedAt }
                val mergedLocal = mergeSubmissionsPreservingHistory(list, loadSubmissions(appCtx, classId))
                saveSubmissionsLocalOnly(appCtx, classId, mergedLocal)
                if (list.size < 300) {
                    markStudentSubmissionFullBackfillV2Done(appCtx, cacheKey)
                }
                markStudentSubLastSyncAtMs(appCtx, cacheKey)
                return@withContext Result.success(mergedLocal.filter { it.studentId in scopedSet })
            }
            is FirestoreAuthRestHelper.RestFetchResult.NotFound -> {
                return@withContext Result.success(cachedForStudents)
            }
            is FirestoreAuthRestHelper.RestFetchResult.Error -> {
                if (FirestoreQuotaGuard.isQuotaRestError(restRes.httpCode, restRes.detail)) {
                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.refreshScopedSubmissionsREST")
                    return@withContext Result.failure(IllegalStateException(FirestoreQuotaGuard.QUOTA_USER_MESSAGE))
                }
                Log.w(TAG, "REST scoped submissions fetch error (${restRes.httpCode}): ${restRes.detail}")
            }
        }
        Result.failure(IllegalStateException("Çözümler sunucudan alınamadı"))
    }

    /**
     * Veli rolü için yalnızca kendi bağlı öğrencilerinin Günün Soruları çözümlerini canlı dinler.
     */
    fun observeFirestoreSubmissionsForStudents(
        context: Context,
        classId: String,
        studentIds: Collection<String>,
        onUpdate: (List<DailyQuizSubmission>) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val cleanIds = studentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        if (cleanIds.isEmpty() || cleanIds.size > 10) {
            return observeFirestoreSubmissions(context, classId, onUpdate)
        }
        val appCtx = context.applicationContext ?: context
        val db = getFirestore(appCtx) ?: return null
        val scopedKey = "daily_quiz_submissions_students:$classId:${cleanIds.joinToString(",")}"
        val scopedSet = cleanIds.toSet()

        return FirestoreListenerHub.subscribe<List<DailyQuizSubmission>>(
            key = scopedKey,
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { emit ->
                val cacheKey = "$classId:${cleanIds.joinToString(",")}"
                val cachedScoped = loadSubmissions(appCtx, classId).filter { it.studentId in scopedSet }
                val backfillDone = hasCompletedStudentSubmissionFullBackfillV2(appCtx, cacheKey)
                val deltaWatermark = if (
                    backfillDone &&
                    !isScopedSubDeltaIndexMissingCached(appCtx)
                ) {
                    computeIncrementalSubmissionWatermarkMs(cachedScoped)
                } else {
                    null
                }
                if (cachedScoped.isNotEmpty()) {
                    emit(cachedScoped)
                }

                val receivedServerSnapshot = AtomicBoolean(false)
                val backfillTriggered = AtomicBoolean(false)
                val fallbackJob = syncScope.launch {
                    delay(GRPC_FALLBACK_WAIT_MS)
                    if (!receivedServerSnapshot.get() &&
                        FirestoreListenerHub.isInForeground() &&
                        !FirestoreQuotaGuard.isForegroundCoolingDown()
                    ) {
                        refreshSubmissionsForStudentsFromCloud(
                            context = appCtx,
                            classId = classId,
                            studentIds = cleanIds,
                            force = !hasCompletedStudentSubmissionFullBackfillV2(appCtx, cacheKey),
                            forceFullHistory = !hasCompletedStudentSubmissionFullBackfillV2(appCtx, cacheKey)
                        ).onSuccess { fetched ->
                            withContext(Dispatchers.Main) { emit(fetched) }
                        }
                    }
                }

                val subColl = db.collection("classrooms").document(classId).collection(COLL_SUBMISSIONS)
                val baseScopedQuery = if (cleanIds.size == 1) {
                    subColl.whereEqualTo("studentId", cleanIds.first())
                } else {
                    subColl.whereIn("studentId", cleanIds)
                }
                val effectiveScopedQuery = if (deltaWatermark != null) {
                    baseScopedQuery
                        .whereGreaterThan("completedAt", deltaWatermark)
                        .orderBy("completedAt", Query.Direction.DESCENDING)
                        .limit(LIVE_SUBMISSIONS_WINDOW_LIMIT)
                } else {
                    baseScopedQuery
                        .orderBy("completedAt", Query.Direction.DESCENDING)
                        .limit(LIVE_SUBMISSIONS_WINDOW_LIMIT)
                }

                val upstream = effectiveScopedQuery
                    .addSnapshotListener { snapshot, error ->
                        if (error != null || snapshot == null) {
                            if (error != null) {
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "DailyQuiz.observeScopedSubmissions")
                                }
                                if (FirestoreQuotaGuard.isMissingIndexError(error)) {
                                    markScopedSubDeltaIndexMissing(appCtx)
                                }
                                FirestoreListenerHub.reportUpstreamError(scopedKey, error)
                            }
                            Log.w(TAG, "Scoped quiz çözümleri snapshot hatası ($classId): ${error?.message}")
                            return@addSnapshotListener
                        }
                        if (!snapshot.metadata.isFromCache) {
                            receivedServerSnapshot.set(true)
                            fallbackJob.cancel()
                            lastSubCloudRefreshAtMs[cacheKey] = System.currentTimeMillis()
                            if (!hasCompletedStudentSubmissionFullBackfillV2(appCtx, cacheKey)) {
                                if (deltaWatermark == null && snapshot.documents.size < LIVE_SUBMISSIONS_WINDOW_LIMIT.toInt()) {
                                    markStudentSubmissionFullBackfillV2Done(appCtx, cacheKey)
                                } else if (backfillTriggered.compareAndSet(false, true) &&
                                    FirestoreListenerHub.isInForeground() &&
                                    !FirestoreQuotaGuard.isForegroundCoolingDown()
                                ) {
                                    syncScope.launch {
                                        refreshSubmissionsForStudentsFromCloud(
                                            context = appCtx,
                                            classId = classId,
                                            studentIds = cleanIds,
                                            force = true,
                                            forceFullHistory = true
                                        ).onSuccess { fullScoped ->
                                            withContext(Dispatchers.Main) { emit(fullScoped) }
                                        }
                                    }
                                }
                            }
                        }
                        if (snapshot.metadata.isFromCache && snapshot.documents.isEmpty()) {
                            val cached = loadSubmissions(appCtx, classId).filter { it.studentId in scopedSet }
                            if (cached.isNotEmpty()) {
                                return@addSnapshotListener
                            }
                        }
                        try {
                            val incoming = snapshot.documents.mapNotNull { parseSubmissionDocument(it, classId) }
                            val mergedLocal = mergeSubmissionsPreservingHistory(incoming, loadSubmissions(appCtx, classId))
                            if (!snapshot.metadata.isFromCache || incoming.isNotEmpty()) {
                                saveSubmissionsLocalOnly(appCtx, classId, mergedLocal)
                            }
                            emit(mergedLocal.filter { it.studentId in scopedSet })
                        } catch (e: Exception) {
                            Log.e(TAG, "Scoped quiz çözümleri snapshot okunamadı: ${e.message}")
                        }
                    }

                ListenerRegistration {
                    fallbackJob.cancel()
                    upstream.remove()
                }
            },
            onUpdate = onUpdate
        )
    }

    // -------------------------------------------------------------------------
    // 3. MEDIA ASSETS (Fotoğraf & Ses Kayıtları — Bellek + Disk + Çift Kanallı Bulut)
    // -------------------------------------------------------------------------

    fun cacheAndUploadMediaAsset(context: Context, classId: String, asset: QuizMediaAsset) {
        mediaMemoryCache[asset.id] = asset
        QuizMediaHelper.writeAssetToLocalCache(context, asset)
        if (classId.isBlank() || classId == "default") return
        val appCtx = context.applicationContext ?: context
        syncScope.launch {
            val payload = hashMapOf<String, Any?>(
                "id" to asset.id,
                "classId" to classId,
                "kind" to asset.kind.name,
                "mimeType" to asset.mimeType,
                "base64Data" to asset.base64Data,
                "durationMs" to asset.durationMs,
                "createdAt" to asset.createdAt
            )
            val sdkOk = try {
                val db = getFirestore(appCtx)
                if (db != null) {
                    withTimeoutOrNull(5000L) {
                        db.collection("classrooms").document(classId)
                            .collection(COLL_MEDIA).document(asset.id)
                            .set(payload, SetOptions.merge())
                            .await()
                        true
                    } == true
                } else false
            } catch (e: Exception) {
                Log.w(TAG, "Quiz medyası SDK ile yüklenemedi (${asset.id}): ${e.message}")
                false
            }

            if (!sdkOk) {
                val fields = JSONObject()
                    .put("id", FirestoreAuthRestHelper.restStringValue(asset.id))
                    .put("classId", FirestoreAuthRestHelper.restStringValue(classId))
                    .put("kind", FirestoreAuthRestHelper.restStringValue(asset.kind.name))
                    .put("mimeType", FirestoreAuthRestHelper.restStringValue(asset.mimeType))
                    .put("base64Data", FirestoreAuthRestHelper.restStringValue(asset.base64Data))
                    .put("durationMs", FirestoreAuthRestHelper.restIntValue(asset.durationMs))
                    .put("createdAt", FirestoreAuthRestHelper.restIntValue(asset.createdAt))
                FirestoreAuthRestHelper.patchDocumentFields(
                    context = appCtx,
                    pathSegments = listOf("classrooms", classId, COLL_MEDIA, asset.id),
                    fieldsJson = fields,
                    updateMaskFieldPaths = listOf("id", "classId", "kind", "mimeType", "base64Data", "durationMs", "createdAt"),
                    bearerToken = getQuickBearerToken()
                )
            }
        }
    }

    fun loadMediaAsset(
        context: Context,
        classId: String,
        mediaId: String,
        expectedKind: QuizMediaKind,
        onResult: (QuizMediaAsset?) -> Unit
    ) {
        if (mediaId.isBlank()) {
            onResult(null)
            return
        }
        mediaMemoryCache[mediaId]?.let { cached ->
            onResult(cached)
            return
        }

        val appCtx = context.applicationContext ?: context
        val fetchKey = "$classId|$mediaId"
        val isFetchOwner = synchronized(mediaFetchLock) {
            val waiting = inFlightMediaCallbacks[fetchKey]
            if (waiting != null) {
                waiting.add(onResult)
                false
            } else {
                inFlightMediaCallbacks[fetchKey] = mutableListOf(onResult)
                true
            }
        }
        if (!isFetchOwner) return

        syncScope.launch {
            var resolvedAsset: QuizMediaAsset? = null
            try {
                // 1) Yerel disk önbelleğini kontrol et
                val localFile = QuizMediaHelper.getCachedMediaFile(appCtx, mediaId, expectedKind)
                if (localFile.exists() && localFile.length() > 0L) {
                    try {
                        val bytes = localFile.readBytes()
                        val asset = QuizMediaAsset(
                            id = mediaId,
                            classId = classId,
                            kind = expectedKind,
                            mimeType = if (expectedKind == QuizMediaKind.IMAGE) "image/jpeg" else "audio/mp4",
                            base64Data = Base64.encodeToString(bytes, Base64.NO_WRAP),
                            durationMs = 0L
                        )
                        mediaMemoryCache[mediaId] = asset
                        resolvedAsset = asset
                        return@launch
                    } catch (_: Exception) {}
                }

                if (classId.isBlank() || classId == "default") {
                    return@launch
                }

                val missingAt = missingMediaCacheMs[mediaId]
                if (missingAt != null && (System.currentTimeMillis() - missingAt) < MISSING_MEDIA_CACHE_MS) {
                    return@launch
                }

                if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
                    return@launch
                }

                // 2) Hızlı HTTPS REST v1 ile doğrudan indir (gRPC kanalı takılı olsa bile çalışır)
                var shouldSkipSdkFallback = false
                val restAsset = when (
                    val restRes = FirestoreAuthRestHelper.fetchDocumentRawJson(
                        context = appCtx,
                        pathSegments = listOf("classrooms", classId, COLL_MEDIA, mediaId),
                        bearerToken = getQuickBearerToken()
                    )
                ) {
                    is FirestoreAuthRestHelper.RestFetchResult.Found -> {
                        missingMediaCacheMs.remove(mediaId)
                        parseMediaRestDocument(restRes.data, classId, mediaId, expectedKind)
                    }
                    is FirestoreAuthRestHelper.RestFetchResult.NotFound -> {
                        // Sunucu belgenin olmadığını doğruladı; SDK ile aynı belgeyi ikinci kez okuma
                        missingMediaCacheMs[mediaId] = System.currentTimeMillis()
                        shouldSkipSdkFallback = true
                        null
                    }
                    is FirestoreAuthRestHelper.RestFetchResult.Error -> {
                        if (FirestoreQuotaGuard.isQuotaHttpCode(restRes.httpCode)) {
                            FirestoreQuotaGuard.recordQuotaExceeded("DailyQuiz.loadMediaAsset")
                            shouldSkipSdkFallback = true
                        }
                        null
                    }
                }
                if (restAsset != null) {
                    mediaMemoryCache[mediaId] = restAsset
                    QuizMediaHelper.writeAssetToLocalCache(appCtx, restAsset)
                    resolvedAsset = restAsset
                    return@launch
                }
                if (shouldSkipSdkFallback) {
                    return@launch
                }

                // 3) Yedek: Firestore SDK'dan indir (yalnızca geçici REST ağ hatasında)
                val sdkAsset = try {
                    val db = getFirestore(appCtx)
                    val doc = if (db != null) {
                        withTimeoutOrNull(5000L) {
                            db.collection("classrooms").document(classId)
                                .collection(COLL_MEDIA).document(mediaId)
                                .get()
                                .await()
                        }
                    } else null
                    if (doc != null && doc.exists()) {
                        val b64 = doc.getString("base64Data") ?: ""
                        if (b64.isNotBlank()) {
                            val kindStr = doc.getString("kind") ?: expectedKind.name
                            val kind = QuizMediaKind.entries.firstOrNull { it.name == kindStr } ?: expectedKind
                            QuizMediaAsset(
                                id = mediaId,
                                classId = classId,
                                kind = kind,
                                mimeType = doc.getString("mimeType")
                                    ?: if (kind == QuizMediaKind.IMAGE) "image/jpeg" else "audio/mp4",
                                base64Data = b64,
                                durationMs = doc.getLong("durationMs") ?: 0L,
                                createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis()
                            )
                        } else null
                    } else null
                } catch (e: Exception) {
                    if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                        FirestoreQuotaGuard.recordQuotaExceeded("DailyQuiz.loadMediaAssetSDK")
                    }
                    Log.w(TAG, "Quiz medyası SDK ile indirilemedi ($mediaId): ${e.message}")
                    null
                }

                if (sdkAsset != null) {
                    mediaMemoryCache[mediaId] = sdkAsset
                    QuizMediaHelper.writeAssetToLocalCache(appCtx, sdkAsset)
                    resolvedAsset = sdkAsset
                }
            } finally {
                val callbacks = synchronized(mediaFetchLock) {
                    inFlightMediaCallbacks.remove(fetchKey) ?: emptyList()
                }
                withContext(Dispatchers.Main) {
                    callbacks.forEach { cb ->
                        try {
                            cb(resolvedAsset)
                        } catch (_: Exception) {}
                    }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // 4. SERIALIZATION / DESERIALIZATION
    // -------------------------------------------------------------------------

    private fun serializeQuestions(questions: List<DailyQuizQuestion>): JSONArray {
        val arr = JSONArray()
        questions.forEach { q ->
            val optArr = JSONArray()
            q.options.forEach { opt ->
                optArr.put(
                    JSONObject().apply {
                        put("id", opt.id)
                        put("text", opt.text)
                        opt.imageMediaId?.let { put("imageMediaId", it) }
                        opt.audioMediaId?.let { put("audioMediaId", it) }
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", q.id)
                    put("type", q.type.name)
                    put("prompt", q.prompt)
                    q.imageMediaId?.let { put("imageMediaId", it) }
                    q.audioMediaId?.let { put("audioMediaId", it) }
                    put("options", optArr)
                    q.correctOptionId?.let { put("correctOptionId", it) }
                    put("correctTextAnswer", q.correctTextAnswer)
                    put("explanation", q.explanation)
                    put("categoryId", q.categoryId)
                    put("starReward", q.starReward)
                }
            )
        }
        return arr
    }

    private fun deserializeQuestions(arr: JSONArray?): List<DailyQuizQuestion> {
        if (arr == null) return emptyList()
        val list = mutableListOf<DailyQuizQuestion>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val typeStr = obj.optString("type", DailyQuestionType.MULTIPLE_CHOICE.name)
            val qType = DailyQuestionType.entries.firstOrNull { it.name == typeStr } ?: DailyQuestionType.MULTIPLE_CHOICE
            val optArr = obj.optJSONArray("options")
            val options = mutableListOf<DailyQuizOption>()
            if (optArr != null) {
                for (j in 0 until optArr.length()) {
                    val o = optArr.optJSONObject(j) ?: continue
                    options.add(
                        DailyQuizOption(
                            id = o.optString("id", "opt_$j"),
                            text = o.optString("text", ""),
                            imageMediaId = o.optString("imageMediaId", "").takeIf { it.isNotBlank() && it != "null" },
                            audioMediaId = o.optString("audioMediaId", "").takeIf { it.isNotBlank() && it != "null" }
                        )
                    )
                }
            }
            list.add(
                DailyQuizQuestion(
                    id = obj.optString("id", "q_$i"),
                    type = qType,
                    prompt = obj.optString("prompt", ""),
                    imageMediaId = obj.optString("imageMediaId", "").takeIf { it.isNotBlank() && it != "null" },
                    audioMediaId = obj.optString("audioMediaId", "").takeIf { it.isNotBlank() && it != "null" },
                    options = options,
                    correctOptionId = obj.optString("correctOptionId", "").takeIf { it.isNotBlank() && it != "null" },
                    correctTextAnswer = obj.optString("correctTextAnswer", ""),
                    explanation = obj.optString("explanation", ""),
                    categoryId = obj.optString("categoryId", "matematik").ifBlank { "matematik" },
                    starReward = obj.optInt("starReward", 1).coerceAtLeast(1)
                )
            )
        }
        return list
    }

    private fun serializeQuiz(quiz: DailyQuiz): JSONObject {
        return JSONObject().apply {
            put("id", quiz.id)
            put("classId", quiz.classId)
            put("title", quiz.title)
            put("publishDateKey", quiz.publishDateKey)
            put("endDateKey", quiz.effectiveEndDateKey)
            put("questions", serializeQuestions(quiz.questions))
            put("bonusEnabled", quiz.bonusEnabled)
            put("bonusStars", quiz.bonusStars)
            put("bonusCategoryId", quiz.bonusCategoryId)
            put("defaultCategoryId", quiz.defaultCategoryId)
            put("defaultStarReward", quiz.defaultStarReward)
            put("shuffleOptions", quiz.shuffleOptions)
            put("teacherName", quiz.teacherName)
            put("createdAt", quiz.createdAt)
            put("updatedAt", quiz.updatedAt)
        }
    }

    private fun deserializeQuiz(obj: JSONObject, fallbackClassId: String): DailyQuiz {
        val publishDate = obj.optString("publishDateKey", DailyQuizAnalyticsHelper.todayDateKey())
        val rawEndDate = obj.optString("endDateKey", "")
        return DailyQuiz(
            id = obj.optString("id", ""),
            classId = obj.optString("classId", fallbackClassId).ifBlank { fallbackClassId },
            title = obj.optString("title", "Günün Yıldızlı Soruları"),
            publishDateKey = publishDate,
            endDateKey = DailyQuizAnalyticsHelper.resolveEffectiveEndDateKey(publishDate, rawEndDate),
            questions = deserializeQuestions(obj.optJSONArray("questions")),
            bonusEnabled = obj.optBoolean("bonusEnabled", false),
            bonusStars = obj.optInt("bonusStars", 2).coerceAtLeast(0),
            bonusCategoryId = obj.optString("bonusCategoryId", "ogretmen_ozel").ifBlank { "ogretmen_ozel" },
            defaultCategoryId = obj.optString("defaultCategoryId", "matematik").ifBlank { "matematik" },
            defaultStarReward = obj.optInt("defaultStarReward", 1).coerceAtLeast(1),
            shuffleOptions = obj.optBoolean("shuffleOptions", false),
            teacherName = obj.optString("teacherName", ""),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
        )
    }

    private fun parseQuizDocument(doc: DocumentSnapshot, classId: String): DailyQuiz? {
        val id = doc.getString("id")?.takeIf { it.isNotBlank() } ?: doc.id
        if (id.isBlank()) return null
        val questionsJson = doc.getString("questionsJson") ?: "[]"
        val questions = try {
            deserializeQuestions(JSONArray(questionsJson))
        } catch (_: Exception) {
            emptyList()
        }
        val publishDate = doc.getString("publishDateKey") ?: DailyQuizAnalyticsHelper.todayDateKey()
        val rawEndDate = doc.getString("endDateKey").orEmpty()
        return DailyQuiz(
            id = id,
            classId = doc.getString("classId")?.takeIf { it.isNotBlank() } ?: classId,
            title = doc.getString("title") ?: "Günün Yıldızlı Soruları",
            publishDateKey = publishDate,
            endDateKey = DailyQuizAnalyticsHelper.resolveEffectiveEndDateKey(publishDate, rawEndDate),
            questions = questions,
            bonusEnabled = doc.getBoolean("bonusEnabled") ?: false,
            bonusStars = (doc.getLong("bonusStars") ?: 2L).toInt().coerceAtLeast(0),
            bonusCategoryId = doc.getString("bonusCategoryId")?.takeIf { it.isNotBlank() } ?: "ogretmen_ozel",
            defaultCategoryId = doc.getString("defaultCategoryId")?.takeIf { it.isNotBlank() } ?: "matematik",
            defaultStarReward = (doc.getLong("defaultStarReward") ?: 1L).toInt().coerceAtLeast(1),
            shuffleOptions = doc.getBoolean("shuffleOptions") ?: false,
            teacherName = doc.getString("teacherName") ?: "",
            createdAt = doc.getLong("createdAt") ?: System.currentTimeMillis(),
            updatedAt = doc.getLong("updatedAt") ?: System.currentTimeMillis()
        )
    }

    internal fun parseQuizRestDocument(docObj: JSONObject, fallbackClassId: String): DailyQuiz? {
        return try {
            val fields = docObj.optJSONObject("fields") ?: return null
            val docId = FirestoreAuthRestHelper.extractDocumentId(docObj.optString("name"))
            val id = FirestoreAuthRestHelper.readStringField(fields, "id")?.takeIf { it.isNotBlank() } ?: docId
            if (id.isBlank()) return null
            val questionsJson = FirestoreAuthRestHelper.readStringField(fields, "questionsJson") ?: "[]"
            val questions = try {
                deserializeQuestions(JSONArray(questionsJson))
            } catch (_: Exception) {
                emptyList()
            }
            val publishDate = FirestoreAuthRestHelper.readStringField(fields, "publishDateKey")
                ?.takeIf { it.isNotBlank() } ?: DailyQuizAnalyticsHelper.todayDateKey()
            val rawEndDate = FirestoreAuthRestHelper.readStringField(fields, "endDateKey").orEmpty()
            DailyQuiz(
                id = id,
                classId = FirestoreAuthRestHelper.readStringField(fields, "classId")?.takeIf { it.isNotBlank() } ?: fallbackClassId,
                title = FirestoreAuthRestHelper.readStringField(fields, "title")?.takeIf { it.isNotBlank() } ?: "Günün Yıldızlı Soruları",
                publishDateKey = publishDate,
                endDateKey = DailyQuizAnalyticsHelper.resolveEffectiveEndDateKey(publishDate, rawEndDate),
                questions = questions,
                bonusEnabled = FirestoreAuthRestHelper.readBooleanField(fields, "bonusEnabled") ?: false,
                bonusStars = (FirestoreAuthRestHelper.readLongField(fields, "bonusStars") ?: 2L).toInt().coerceAtLeast(0),
                bonusCategoryId = FirestoreAuthRestHelper.readStringField(fields, "bonusCategoryId")?.takeIf { it.isNotBlank() } ?: "ogretmen_ozel",
                defaultCategoryId = FirestoreAuthRestHelper.readStringField(fields, "defaultCategoryId")?.takeIf { it.isNotBlank() } ?: "matematik",
                defaultStarReward = (FirestoreAuthRestHelper.readLongField(fields, "defaultStarReward") ?: 1L).toInt().coerceAtLeast(1),
                shuffleOptions = FirestoreAuthRestHelper.readBooleanField(fields, "shuffleOptions") ?: false,
                teacherName = FirestoreAuthRestHelper.readStringField(fields, "teacherName") ?: "",
                createdAt = FirestoreAuthRestHelper.readLongField(fields, "createdAt") ?: System.currentTimeMillis(),
                updatedAt = FirestoreAuthRestHelper.readLongField(fields, "updatedAt") ?: System.currentTimeMillis()
            )
        } catch (_: Exception) {
            null
        }
    }

    internal fun parseSubmissionRestDocument(docObj: JSONObject, fallbackClassId: String): DailyQuizSubmission? {
        return try {
            val fields = docObj.optJSONObject("fields") ?: return null
            val docId = FirestoreAuthRestHelper.extractDocumentId(docObj.optString("name"))
            val id = FirestoreAuthRestHelper.readStringField(fields, "id")?.takeIf { it.isNotBlank() } ?: docId
            val studentId = FirestoreAuthRestHelper.readStringField(fields, "studentId").orEmpty()
            if (id.isBlank() || studentId.isBlank()) return null
            val answersJson = FirestoreAuthRestHelper.readStringField(fields, "answersJson") ?: "[]"
            val answers = try {
                deserializeAnswers(JSONArray(answersJson))
            } catch (_: Exception) {
                emptyList()
            }
            DailyQuizSubmission(
                id = id,
                quizId = FirestoreAuthRestHelper.readStringField(fields, "quizId") ?: "",
                classId = FirestoreAuthRestHelper.readStringField(fields, "classId")?.takeIf { it.isNotBlank() } ?: fallbackClassId,
                publishDateKey = FirestoreAuthRestHelper.readStringField(fields, "publishDateKey") ?: "",
                studentId = studentId,
                studentName = FirestoreAuthRestHelper.readStringField(fields, "studentName") ?: "",
                studentNumber = FirestoreAuthRestHelper.readStringField(fields, "studentNumber") ?: "",
                submittedByParentEmail = FirestoreAuthRestHelper.readStringField(fields, "submittedByParentEmail") ?: "",
                submittedByParentName = FirestoreAuthRestHelper.readStringField(fields, "submittedByParentName") ?: "",
                answers = answers,
                correctCount = (FirestoreAuthRestHelper.readLongField(fields, "correctCount") ?: 0L).toInt(),
                wrongCount = (FirestoreAuthRestHelper.readLongField(fields, "wrongCount") ?: 0L).toInt(),
                totalQuestions = (FirestoreAuthRestHelper.readLongField(fields, "totalQuestions") ?: answers.size.toLong()).toInt(),
                questionStarsEarned = (FirestoreAuthRestHelper.readLongField(fields, "questionStarsEarned") ?: 0L).toInt(),
                bonusStarsEarned = (FirestoreAuthRestHelper.readLongField(fields, "bonusStarsEarned") ?: 0L).toInt(),
                totalStarsEarned = (FirestoreAuthRestHelper.readLongField(fields, "totalStarsEarned") ?: 0L).toInt(),
                isLateSubmission = FirestoreAuthRestHelper.readBooleanField(fields, "isLateSubmission") ?: false,
                completedAt = FirestoreAuthRestHelper.readLongField(fields, "completedAt") ?: System.currentTimeMillis()
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseMediaRestDocument(
        docObj: JSONObject,
        classId: String,
        mediaId: String,
        expectedKind: QuizMediaKind
    ): QuizMediaAsset? {
        return try {
            val fields = docObj.optJSONObject("fields") ?: return null
            val b64 = FirestoreAuthRestHelper.readStringField(fields, "base64Data").orEmpty()
            if (b64.isBlank()) return null
            val kindStr = FirestoreAuthRestHelper.readStringField(fields, "kind") ?: expectedKind.name
            val kind = QuizMediaKind.entries.firstOrNull { it.name == kindStr } ?: expectedKind
            QuizMediaAsset(
                id = mediaId,
                classId = classId,
                kind = kind,
                mimeType = FirestoreAuthRestHelper.readStringField(fields, "mimeType")
                    ?: if (kind == QuizMediaKind.IMAGE) "image/jpeg" else "audio/mp4",
                base64Data = b64,
                durationMs = FirestoreAuthRestHelper.readLongField(fields, "durationMs") ?: 0L,
                createdAt = FirestoreAuthRestHelper.readLongField(fields, "createdAt") ?: System.currentTimeMillis()
            )
        } catch (_: Exception) {
            null
        }
    }

    internal fun serializeAnswers(answers: List<DailyQuestionAnswerRecord>): JSONArray {
        val arr = JSONArray()
        answers.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("questionId", a.questionId)
                    put("categoryId", a.categoryId)
                    a.selectedOptionId?.takeIf { it.isNotBlank() }?.let { put("selectedOptionId", it) }
                    if (a.typedAnswer.isNotEmpty()) put("typedAnswer", a.typedAnswer)
                    if (a.isCorrect) put("isCorrect", true)
                    if (a.earnedStars > 0) put("earnedStars", a.earnedStars)
                    put("answeredAt", a.answeredAt)
                }
            )
        }
        return arr
    }

    private fun deserializeAnswers(arr: JSONArray?): List<DailyQuestionAnswerRecord> {
        if (arr == null) return emptyList()
        val list = mutableListOf<DailyQuestionAnswerRecord>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(
                DailyQuestionAnswerRecord(
                    questionId = o.optString("questionId", ""),
                    categoryId = o.optString("categoryId", "matematik").ifBlank { "matematik" },
                    selectedOptionId = o.optString("selectedOptionId", "").takeIf { it.isNotBlank() && it != "null" },
                    typedAnswer = o.optString("typedAnswer", ""),
                    isCorrect = o.optBoolean("isCorrect", false),
                    earnedStars = o.optInt("earnedStars", 0).coerceAtLeast(0),
                    answeredAt = o.optLong("answeredAt", System.currentTimeMillis())
                )
            )
        }
        return list
    }

    private fun serializeSubmission(sub: DailyQuizSubmission): JSONObject {
        return JSONObject().apply {
            put("id", sub.id)
            put("quizId", sub.quizId)
            put("classId", sub.classId)
            put("publishDateKey", sub.publishDateKey)
            put("studentId", sub.studentId)
            put("studentName", sub.studentName)
            put("studentNumber", sub.studentNumber)
            put("submittedByParentEmail", sub.submittedByParentEmail)
            put("submittedByParentName", sub.submittedByParentName)
            put("answers", serializeAnswers(sub.answers))
            put("correctCount", sub.correctCount)
            put("wrongCount", sub.wrongCount)
            put("totalQuestions", sub.totalQuestions)
            put("questionStarsEarned", sub.questionStarsEarned)
            put("bonusStarsEarned", sub.bonusStarsEarned)
            put("totalStarsEarned", sub.totalStarsEarned)
            put("isLateSubmission", sub.isLateSubmission)
            put("completedAt", sub.completedAt)
        }
    }

    private fun deserializeSubmission(obj: JSONObject, fallbackClassId: String): DailyQuizSubmission {
        return DailyQuizSubmission(
            id = obj.optString("id", ""),
            quizId = obj.optString("quizId", ""),
            classId = obj.optString("classId", fallbackClassId).ifBlank { fallbackClassId },
            publishDateKey = obj.optString("publishDateKey", ""),
            studentId = obj.optString("studentId", ""),
            studentName = obj.optString("studentName", ""),
            studentNumber = obj.optString("studentNumber", ""),
            submittedByParentEmail = obj.optString("submittedByParentEmail", ""),
            submittedByParentName = obj.optString("submittedByParentName", ""),
            answers = deserializeAnswers(obj.optJSONArray("answers")),
            correctCount = obj.optInt("correctCount", 0),
            wrongCount = obj.optInt("wrongCount", 0),
            totalQuestions = obj.optInt("totalQuestions", 0),
            questionStarsEarned = obj.optInt("questionStarsEarned", 0),
            bonusStarsEarned = obj.optInt("bonusStarsEarned", 0),
            totalStarsEarned = obj.optInt("totalStarsEarned", 0),
            isLateSubmission = obj.optBoolean("isLateSubmission", false),
            completedAt = obj.optLong("completedAt", System.currentTimeMillis())
        )
    }

    private fun parseSubmissionDocument(doc: DocumentSnapshot, classId: String): DailyQuizSubmission? {
        val id = doc.getString("id")?.takeIf { it.isNotBlank() } ?: doc.id
        val studentId = doc.getString("studentId") ?: ""
        if (id.isBlank() || studentId.isBlank()) return null
        val answersJson = doc.getString("answersJson") ?: "[]"
        val answers = try {
            deserializeAnswers(JSONArray(answersJson))
        } catch (_: Exception) {
            emptyList()
        }
        return DailyQuizSubmission(
            id = id,
            quizId = doc.getString("quizId") ?: "",
            classId = doc.getString("classId")?.takeIf { it.isNotBlank() } ?: classId,
            publishDateKey = doc.getString("publishDateKey") ?: "",
            studentId = studentId,
            studentName = doc.getString("studentName") ?: "",
            studentNumber = doc.getString("studentNumber") ?: "",
            submittedByParentEmail = doc.getString("submittedByParentEmail") ?: "",
            submittedByParentName = doc.getString("submittedByParentName") ?: "",
            answers = answers,
            correctCount = (doc.getLong("correctCount") ?: 0L).toInt(),
            wrongCount = (doc.getLong("wrongCount") ?: 0L).toInt(),
            totalQuestions = (doc.getLong("totalQuestions") ?: answers.size.toLong()).toInt(),
            questionStarsEarned = (doc.getLong("questionStarsEarned") ?: 0L).toInt(),
            bonusStarsEarned = (doc.getLong("bonusStarsEarned") ?: 0L).toInt(),
            totalStarsEarned = (doc.getLong("totalStarsEarned") ?: 0L).toInt(),
            isLateSubmission = doc.getBoolean("isLateSubmission") ?: false,
            completedAt = doc.getLong("completedAt") ?: System.currentTimeMillis()
        )
    }

    // -------------------------------------------------------------------------
    // 4. YEREL İLERLEME TASLAĞI (0 Firestore Okuma/Yazma — Kazara Çıkış Koruması)
    // -------------------------------------------------------------------------

    data class RestoredQuizDraftState(
        val currentIndex: Int = 0,
        val selectedOptionId: String? = null,
        val typedAnswer: String = "",
        val isAnswerChecked: Boolean = false,
        val currentIsCorrect: Boolean = false,
        val answers: List<DailyQuestionAnswerRecord> = emptyList(),
        val wasRestored: Boolean = false
    )

    private fun draftKey(classId: String, quizId: String, studentId: String): String =
        "$KEY_DRAFT_PREFIX${classId.trim()}_${quizId.trim()}_${studentId.trim()}"

    fun resolveRestoredQuizDraftState(
        quiz: DailyQuiz,
        draft: DailyQuizDraftProgress?
    ): RestoredQuizDraftState {
        val questions = quiz.questions
        if (questions.isEmpty() || draft == null) return RestoredQuizDraftState()

        val validQIds = questions.map { it.id }.toSet()
        val validAnswers = draft.answers
            .filter { it.questionId in validQIds }
            .distinctBy { it.questionId }
        val answeredIds = validAnswers.map { it.questionId }.toSet()

        val matchedIndex = if (draft.currentQuestionId.isNotBlank()) {
            questions.indexOfFirst { it.id == draft.currentQuestionId }
        } else {
            -1
        }
        val safeIndex = when {
            matchedIndex in questions.indices -> matchedIndex
            draft.currentIndex in questions.indices -> draft.currentIndex
            else -> questions.indexOfFirst { it.id !in answeredIds }.takeIf { it >= 0 } ?: 0
        }
        val activeQuestion = questions[safeIndex]
        val isSameQuestion = draft.currentQuestionId.isBlank() || draft.currentQuestionId == activeQuestion.id
        val existingAnswerForActive = validAnswers.firstOrNull { it.questionId == activeQuestion.id }

        val validOptionIds = activeQuestion.options.map { it.id }.toSet()
        val restoredOptionId = when {
            isSameQuestion && draft.selectedOptionId != null && draft.selectedOptionId in validOptionIds -> draft.selectedOptionId
            existingAnswerForActive?.selectedOptionId != null && existingAnswerForActive.selectedOptionId in validOptionIds -> existingAnswerForActive.selectedOptionId
            else -> null
        }
        val restoredTyped = when {
            isSameQuestion && draft.typedAnswer.isNotEmpty() -> draft.typedAnswer
            existingAnswerForActive != null -> existingAnswerForActive.typedAnswer
            else -> ""
        }
        val restoredChecked = when {
            isSameQuestion && draft.isAnswerChecked -> true
            existingAnswerForActive != null -> true
            else -> false
        }
        val restoredCorrect = when {
            isSameQuestion && draft.isAnswerChecked -> draft.currentIsCorrect
            existingAnswerForActive != null -> existingAnswerForActive.isCorrect
            else -> false
        }

        val hasProgress = validAnswers.isNotEmpty() ||
            safeIndex > 0 ||
            !restoredOptionId.isNullOrBlank() ||
            restoredTyped.isNotBlank() ||
            restoredChecked

        return RestoredQuizDraftState(
            currentIndex = safeIndex,
            selectedOptionId = restoredOptionId,
            typedAnswer = restoredTyped,
            isAnswerChecked = restoredChecked,
            currentIsCorrect = restoredCorrect,
            answers = validAnswers,
            wasRestored = hasProgress
        )
    }

    fun loadQuizDraft(
        context: Context,
        classId: String,
        quizId: String,
        studentId: String
    ): DailyQuizDraftProgress? {
        if (classId.isBlank() || quizId.isBlank() || studentId.isBlank()) return null
        val jsonStr = synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(draftKey(classId, quizId, studentId), null)
        } ?: return null
        return try {
            val obj = JSONObject(jsonStr)
            DailyQuizDraftProgress(
                classId = obj.optString("classId", classId).ifBlank { classId },
                quizId = obj.optString("quizId", quizId).ifBlank { quizId },
                studentId = obj.optString("studentId", studentId).ifBlank { studentId },
                currentIndex = obj.optInt("currentIndex", 0).coerceAtLeast(0),
                currentQuestionId = obj.optString("currentQuestionId", ""),
                selectedOptionId = obj.optString("selectedOptionId", "").takeIf { it.isNotBlank() && it != "null" },
                typedAnswer = obj.optString("typedAnswer", ""),
                isAnswerChecked = obj.optBoolean("isAnswerChecked", false),
                currentIsCorrect = obj.optBoolean("currentIsCorrect", false),
                answers = deserializeAnswers(obj.optJSONArray("answers")),
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            )
        } catch (_: Exception) {
            null
        }
    }

    fun saveQuizDraft(context: Context, draft: DailyQuizDraftProgress) {
        if (draft.classId.isBlank() || draft.quizId.isBlank() || draft.studentId.isBlank()) return
        val hasProgress = draft.answers.isNotEmpty() ||
            draft.currentIndex > 0 ||
            !draft.selectedOptionId.isNullOrBlank() ||
            draft.typedAnswer.isNotBlank() ||
            draft.isAnswerChecked
        if (!hasProgress) {
            clearQuizDraft(context, draft.classId, draft.quizId, draft.studentId)
            return
        }
        val obj = JSONObject().apply {
            put("classId", draft.classId)
            put("quizId", draft.quizId)
            put("studentId", draft.studentId)
            put("currentIndex", draft.currentIndex)
            put("currentQuestionId", draft.currentQuestionId)
            draft.selectedOptionId?.let { put("selectedOptionId", it) }
            put("typedAnswer", draft.typedAnswer)
            put("isAnswerChecked", draft.isAnswerChecked)
            put("currentIsCorrect", draft.currentIsCorrect)
            put("answers", serializeAnswers(draft.answers))
            put("updatedAt", draft.updatedAt)
        }
        synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(draftKey(draft.classId, draft.quizId, draft.studentId), obj.toString())
                .apply()
        }
    }

    fun clearQuizDraft(
        context: Context,
        classId: String,
        quizId: String,
        studentId: String
    ) {
        if (classId.isBlank() || quizId.isBlank() || studentId.isBlank()) return
        synchronized(prefsLock) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(draftKey(classId, quizId, studentId))
                .apply()
        }
    }

    fun loadQuizDraftsForStudent(
        context: Context,
        classId: String,
        studentId: String,
        quizIds: Collection<String>
    ): Map<String, DailyQuizDraftProgress> {
        if (classId.isBlank() || studentId.isBlank() || quizIds.isEmpty()) return emptyMap()
        val result = linkedMapOf<String, DailyQuizDraftProgress>()
        quizIds.distinct().forEach { qId ->
            loadQuizDraft(context, classId, qId, studentId)?.let { result[qId] = it }
        }
        return result
    }
}
