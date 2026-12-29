package com.example.util

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.model.Announcement
import com.example.data.model.BirizNotification
import com.example.data.model.Book
import com.example.data.model.ChatMessage
import com.example.data.model.GroupMakerState
import com.example.data.model.MessageStatus
import com.example.data.model.NotificationType
import com.example.data.model.ReadingRecord
import com.example.data.model.ScheduleConfig
import com.example.data.model.ScheduleLesson
import com.example.data.model.SeatingPlanState
import com.example.data.model.StarRewardRecord
import com.example.data.model.Student
import com.example.data.model.Tournament
import com.example.data.model.TournamentMatch
import com.example.data.model.TournamentStatus
import com.example.data.model.UserRole
import com.example.data.repository.ClassRegistryRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Uygulama kapalıyken dahi WorkManager üzerinden dönemsel bulut taraması yapan,
 * Sessiz Saatler (Gece Koruması) sonrası sabah özeti çıkaran ve
 * üretilen bildirimleri akıllı gruplama ile sisteme ileten arka plan yöneticisi.
 */
object BackgroundNotificationSyncHelper {

    private const val TAG = "BirizBgNotifSync"
    private const val PERIODIC_WORK_NAME = "biriz_bg_notification_sync"
    private const val SLOT_WORK_NAME = "biriz_bg_slot_notification_sync"
    private const val QUIET_FLUSH_WORK_NAME = "biriz_quiet_hours_digest_flush"
    private const val PERIODIC_INTERVAL_HOURS = 4L
    private const val BG_SYNC_GUARD_PREFS = "biriz_bg_sync_guard"
    private const val KEY_LAST_BG_SYNC_PREFIX = "last_bg_sync_ms_"
    private const val KEY_COMPLETED_SLOT_PREFIX = "completed_slot_key_"
    private const val KEY_LAST_FOREGROUND_MS = "last_foreground_seen_ms"
    private const val KEY_DEVICE_JITTER_MS = "device_jitter_ms"
    private const val KEY_TOURNEY_UPDATED_PREFIX = "last_tourney_updated_at_"
    private const val KEY_DEFERRAL_FETCHED_PREFIX = "last_deferral_fetched_ms_"
    private const val KEY_LAST_PULSE_SYNC_PREFIX = "last_pulse_sync_ms_"
    private const val KEY_LAST_OVERDUE_CHECK_DAY_PREFIX = "last_overdue_check_day_"
    private const val MIN_BG_SYNC_INTERVAL_MS = 180L * 60_000L
    private const val FOREGROUND_FRESHNESS_SKIP_MS = 120L * 60_000L
    private const val DEFERRAL_CACHE_TTL_MS = 12L * 60L * 60_000L
    private const val MAX_JITTER_MS = 7L * 60_000L
    internal const val INPUT_VIEWER_KEY = "input_viewer_key"

    /**
     * Günde en fazla 3 sabit tarama penceresi (12:00, 16:00, 20:00).
     * Her pencere Doze gecikmeleri için 3 saat tolerans tanır; gün içinde aynı pencere iki kez çalışmaz.
     */
    val DAILY_SYNC_SLOT_HOURS: List<Int> = listOf(12, 16, 20)

    private const val DELTA_CLOCK_SKEW_TOLERANCE_MS = 2L * 60_000L

    internal fun shouldSkipQuietPulseForRecovery(
        hasAnyNewActivity: Boolean,
        needsDailyOverdueBookCheck: Boolean,
        needsLibraryRecovery: Boolean,
        needsStarsRecovery: Boolean = false
    ): Boolean {
        return !hasAnyNewActivity && !needsDailyOverdueBookCheck && !needsLibraryRecovery && !needsStarsRecovery
    }

    /**
     * Önceki eşitleme imlecinden (pulseCursorMs) itibaren tek alanlı delta sorgusu alt sınırını hesaplar.
     * Cihazlar arası küçük saat kaymalarını kaçırmamak için [skewToleranceMs] kadar geriye pay bırakır.
     */
    fun computeDeltaQueryCutoffMs(
        pulseCursorMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        skewToleranceMs: Long = DELTA_CLOCK_SKEW_TOLERANCE_MS
    ): Long {
        if (pulseCursorMs <= 0L) return 0L
        return (pulseCursorMs - skewToleranceMs).coerceAtLeast(1L).coerceAtMost(nowMs.coerceAtLeast(1L))
    }

    /**
     * Anlık Cloudflare FCM push kaydı aktif olan cihazlarda gün içi 12:00 ve 16:00 taramalarını atlayıp
     * yalnızca akşam 20:00 emniyet taramasını çalıştırır. Kota geri kazanımı gerekiyorsa veya push aktif
     * değilse tüm pencereler normal şekilde çalışır.
     */
    fun shouldRunSlotWithActivePush(
        activeSlotKey: String,
        isPushActive: Boolean,
        needsAnyRecovery: Boolean
    ): Boolean {
        if (needsAnyRecovery) return true
        if (!isPushActive) return true
        return activeSlotKey.endsWith("_20")
    }

    fun markAppForegroundActive(context: Context, nowMillis: Long = System.currentTimeMillis()) {
        val appCtx = context.applicationContext ?: context
        try {
            appCtx.getSharedPreferences(BG_SYNC_GUARD_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_FOREGROUND_MS, nowMillis)
                .apply()
        } catch (_: Exception) {
        }
    }

    private fun getOrCreateDeviceJitterMs(context: Context): Long {
        val prefs = context.getSharedPreferences(BG_SYNC_GUARD_PREFS, Context.MODE_PRIVATE)
        val existing = prefs.getLong(KEY_DEVICE_JITTER_MS, -1L)
        if (existing in 0L..MAX_JITTER_MS) return existing
        val generated = (Math.random() * MAX_JITTER_MS).toLong().coerceIn(0L, MAX_JITTER_MS)
        prefs.edit().putLong(KEY_DEVICE_JITTER_MS, generated).apply()
        return generated
    }

    /**
     * Bir sonraki 12:00 / 16:00 / 20:00 tarama penceresine kalan milisaniyeyi hesaplar.
     */
    fun computeNextBackgroundSlotDelayMs(
        nowMillis: Long,
        slotHours: List<Int> = DAILY_SYNC_SLOT_HOURS,
        jitterMillis: Long = 0L
    ): Long {
        val sortedHours = slotHours.filter { it in 0..23 }.distinct().sorted()
            .ifEmpty { DAILY_SYNC_SLOT_HOURS }
        val safeJitter = jitterMillis.coerceIn(0L, MAX_JITTER_MS)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }

        for (hour in sortedHours) {
            val candidate = (cal.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                add(Calendar.MILLISECOND, safeJitter.toInt())
            }
            if (candidate.timeInMillis > nowMillis + 60_000L) {
                return (candidate.timeInMillis - nowMillis).coerceAtLeast(60_000L)
            }
        }

        // Bugünün tüm pencereleri geçti -> yarının ilk penceresi (12:00 + jitter)
        val tomorrowFirst = (cal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, sortedHours.first())
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MILLISECOND, safeJitter.toInt())
        }
        return (tomorrowFirst.timeInMillis - nowMillis).coerceAtLeast(60_000L)
    }

    /**
     * Şu anki saatin 12:00 (12-14), 16:00 (16-18) veya 20:00 (20-22) pencerelerinden
     * hangisinde olduğunu döndürür. Pencere dışındaysa null döner (gereksiz taramayı engeller).
     */
    fun resolveActiveDailySlotKey(
        nowMillis: Long,
        slotHours: List<Int> = DAILY_SYNC_SLOT_HOURS
    ): String? {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val matchedSlot = slotHours.firstOrNull { slot -> hour in slot..(slot + 2) } ?: return null
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(java.util.Locale.US, "%04d-%02d-%02d_%02d", y, m, d, matchedSlot)
    }

    fun scheduleNextDailySlot(context: Context, replaceExisting: Boolean = false) {
        val appCtx = context.applicationContext ?: context
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val jitterMs = getOrCreateDeviceJitterMs(appCtx)
        val delayMs = computeNextBackgroundSlotDelayMs(
            nowMillis = System.currentTimeMillis(),
            slotHours = DAILY_SYNC_SLOT_HOURS,
            jitterMillis = jitterMs
        )
        val request = OneTimeWorkRequestBuilder<BirizBackgroundNotificationWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .build()
        try {
            WorkManager.getInstance(appCtx).enqueueUniqueWork(
                SLOT_WORK_NAME,
                if (replaceExisting) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                request
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to schedule next daily notification slot", e)
        }
    }

    fun schedulePeriodicSync(context: Context) {
        val appCtx = context.applicationContext ?: context
        scheduleNextDailySlot(appCtx, replaceExisting = false)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<BirizBackgroundNotificationWorker>(
            PERIODIC_INTERVAL_HOURS, TimeUnit.HOURS
        )
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
            .build()

        try {
            WorkManager.getInstance(appCtx).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to schedule periodic notification sync", e)
        }
    }

    fun scheduleQuietHoursFlush(
        context: Context,
        config: QuietHoursConfig,
        viewerKey: String,
        nowMillis: Long = System.currentTimeMillis(),
        teacherDeferral: ParentNotificationDeferralConfig = ParentNotificationDeferralConfig()
    ) {
        val hasPersonal = config.enabled
        val hasTeacher = teacherDeferral.enabled && viewerKey != "teacher"
        if (!hasPersonal && !hasTeacher) {
            cancelQuietHoursFlush(context)
            return
        }
        val targetAt = if (viewerKey == "teacher") {
            NotificationPreferencesHelper.nextQuietHoursEndMillis(config, nowMillis)
        } else {
            NotificationPreferencesHelper.nextEffectiveParentDeliveryMillis(config, teacherDeferral, nowMillis)
        }
        val delayMs = (targetAt - nowMillis).coerceAtLeast(10_000L)
        val appCtx = context.applicationContext ?: context
        val inputData = Data.Builder()
            .putString(INPUT_VIEWER_KEY, viewerKey.ifBlank { "default" })
            .build()
        val request = OneTimeWorkRequestBuilder<BirizQuietHoursFlushWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(inputData)
            .build()

        try {
            WorkManager.getInstance(appCtx).enqueueUniqueWork(
                QUIET_FLUSH_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to schedule quiet hours digest flush", e)
        }
    }

    fun cancelQuietHoursFlush(context: Context) {
        val appCtx = context.applicationContext ?: context
        try {
            WorkManager.getInstance(appCtx).cancelUniqueWork(QUIET_FLUSH_WORK_NAME)
        } catch (_: Exception) {
        }
    }

    fun cancelAllBackgroundSync(context: Context) {
        val appCtx = context.applicationContext ?: context
        try {
            val wm = WorkManager.getInstance(appCtx)
            wm.cancelUniqueWork(PERIODIC_WORK_NAME)
            wm.cancelUniqueWork(SLOT_WORK_NAME)
            wm.cancelUniqueWork(QUIET_FLUSH_WORK_NAME)
        } catch (_: Exception) {
        }
    }

    fun flushQuietHoursDigestIfDue(
        context: Context,
        viewerKey: String,
        forceFlushEvenIfWithinWindow: Boolean = false,
        nowMillis: Long = System.currentTimeMillis(),
        teacherDeferralOverride: ParentNotificationDeferralConfig? = null
    ): Int {
        val appCtx = context.applicationContext ?: context
        val scope = viewerKey.ifBlank { "default" }
        val quietConfig = NotificationPreferencesHelper.loadQuietHours(appCtx, scope)
        val teacherDeferral = if (scope == "teacher") {
            ParentNotificationDeferralConfig(enabled = false)
        } else {
            teacherDeferralOverride ?: run {
                val appPrefs = appCtx.getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
                val savedClassId = appPrefs.getString("key_linked_classroom_id", "")?.trim().orEmpty()
                if (savedClassId.isNotBlank() && savedClassId != "default") {
                    NotificationPreferencesHelper.loadTeacherParentDeferral(appCtx, savedClassId)
                } else {
                    ParentNotificationDeferralConfig(enabled = false)
                }
            }
        }
        val blockedByPersonal = NotificationPreferencesHelper.isWithinQuietHours(quietConfig, nowMillis)
        val blockedByTeacher = scope != "teacher" &&
            NotificationPreferencesHelper.isWithinDeferralWindow(teacherDeferral, nowMillis)
        if (!forceFlushEvenIfWithinWindow && (blockedByPersonal || blockedByTeacher)) {
            if (NotificationPreferencesHelper.peekDeferredCount(appCtx, scope) > 0) {
                scheduleQuietHoursFlush(appCtx, quietConfig, scope, nowMillis, teacherDeferral)
            }
            return 0
        }
        val deferred = NotificationPreferencesHelper.drainDeferredNotifications(appCtx, scope)
        if (deferred.isEmpty()) return 0

        val isTeacher = deferred.any { it.isRecipientTeacher }
        SystemActivityNotificationHelper.showNotificationsBatch(
            context = appCtx,
            notifications = deferred.map { it.notification },
            isRecipientTeacher = isTeacher,
            isMorningDigest = true
        )
        return deferred.size
    }

    suspend fun runSyncOnce(context: Context, allowWhenForeground: Boolean = false) {
        val appCtx = context.applicationContext ?: context
        if (!allowWhenForeground && AppUpdateDownloadController.isAppInForeground) {
            return
        }

        val fbUser = Firebase.auth.currentUser ?: return
        val appPrefs = appCtx.getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
        val savedRoleCode = appPrefs.getString("key_saved_role", "")?.trim().orEmpty()
        val classId = appPrefs.getString("key_linked_classroom_id", "")?.trim().orEmpty()
        if (classId.isBlank() || classId == "default") return

        val role = UserRole.fromCode(savedRoleCode)
        if (role != UserRole.TEACHER && role != UserRole.PARENT) return

        val userEmail = (appPrefs.getString("key_user_email", "")?.trim().orEmpty())
            .ifBlank { fbUser.email?.trim().orEmpty() }
        val linkedIds = appPrefs.getString("key_linked_student_ids", "")
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            ?.toSet()
            .orEmpty()
        if (role == UserRole.PARENT && linkedIds.isEmpty()) return

        val viewerKey = when (role) {
            UserRole.TEACHER -> "teacher"
            UserRole.PARENT -> ChatVisibilityHelper.viewerDocumentKey(
                viewerIsTeacher = false,
                userEmail = userEmail
            )
            else -> return
        }

        val nowMs = System.currentTimeMillis()
        FirestoreQuotaGuard.hydrateFromPrefs(appCtx)
        val guardPrefs = appCtx.getSharedPreferences(BG_SYNC_GUARD_PREFS, Context.MODE_PRIVATE)
        val pendingLibraryOutbox = LibraryRequestPersistenceHelper.getPendingOutboxCount(appCtx, classId)
        val pendingStarsOutbox = com.example.data.repository.StarRewardPersistenceHelper.getPendingOutboxCount(appCtx, classId)
        val rawNeedsLibRecovery = FirestoreQuotaGuard.hasDomainNeedsRecovery(
            appCtx,
            classId,
            LibraryRequestPersistenceHelper.DOMAIN_LIBRARY_REQUESTS
        )
        val rawNeedsStarsRecovery = FirestoreQuotaGuard.hasDomainNeedsRecovery(
            appCtx,
            classId,
            com.example.data.repository.StarRewardPersistenceHelper.DOMAIN_STARS
        )
        // Veli cihazlarında bekleyen giden kutusu yoksa eski okuma-kota bayrakları arka plan atlama
        // korumalarını (aktif push / 2 saat ön plan / sessiz nabız) devre dışı bırakmamalıdır.
        if (role == UserRole.PARENT) {
            if (rawNeedsLibRecovery && pendingLibraryOutbox == 0) {
                FirestoreQuotaGuard.clearDomainRecovery(appCtx, classId, LibraryRequestPersistenceHelper.DOMAIN_LIBRARY_REQUESTS)
            }
            if (rawNeedsStarsRecovery && pendingStarsOutbox == 0) {
                FirestoreQuotaGuard.clearDomainRecovery(appCtx, classId, com.example.data.repository.StarRewardPersistenceHelper.DOMAIN_STARS)
            }
        }
        val needsLibraryRecovery = if (role == UserRole.PARENT) {
            pendingLibraryOutbox > 0
        } else {
            rawNeedsLibRecovery || pendingLibraryOutbox > 0
        }
        val needsStarsRecovery = if (role == UserRole.PARENT) {
            pendingStarsOutbox > 0
        } else {
            rawNeedsStarsRecovery || pendingStarsOutbox > 0
        }
        val needsAnyRecovery = needsLibraryRecovery || needsStarsRecovery
        var activeSlotToCommit: String? = null

        if (!allowWhenForeground) {
            // Kota dolduğunda Firestore'a hiç dokunma
            if (FirestoreQuotaGuard.isBackgroundCoolingDown(nowMs)) {
                flushQuietHoursDigestIfDue(appCtx, viewerKey, nowMillis = nowMs)
                return
            }
            // Yalnızca günde 3 sabit pencerede (12:00, 16:00, 20:00) çalış
            val activeSlotKey = resolveActiveDailySlotKey(nowMs)
            if (activeSlotKey == null) {
                flushQuietHoursDigestIfDue(appCtx, viewerKey, nowMillis = nowMs)
                return
            }
            val completedSlot = guardPrefs.getString("$KEY_COMPLETED_SLOT_PREFIX$classId", "")
            if (completedSlot == activeSlotKey && !needsAnyRecovery) {
                flushQuietHoursDigestIfDue(appCtx, viewerKey, nowMillis = nowMs)
                return
            }
            // Anlık FCM push kaydı aktifse ve bekleyen kota geri kazanımı yoksa gün içi 12/16 taramalarını
            // atla (yalnızca 20:00 akşam emniyet taramasını çalıştır -> arka plan okumalarında %67 tasarruf).
            val isPushActive = CloudflarePushRelayHelper.isPushRelayRecentlyRegistered(appCtx, classId, nowMs)
            if (!shouldRunSlotWithActivePush(
                    activeSlotKey = activeSlotKey,
                    isPushActive = isPushActive,
                    needsAnyRecovery = needsAnyRecovery
                )
            ) {
                guardPrefs.edit()
                    .putString("$KEY_COMPLETED_SLOT_PREFIX$classId", activeSlotKey)
                    .apply()
                flushQuietHoursDigestIfDue(appCtx, viewerKey, nowMillis = nowMs)
                return
            }
            // Kullanıcı son 2 saat içinde uygulamayı zaten açtıysa canlı veriyi gördü — arka plan okuması yapma!
            // Ancak kota kesintisi nedeniyle geri kazanım bekliyorsa taramayı atlama.
            val lastFgMs = guardPrefs.getLong(KEY_LAST_FOREGROUND_MS, 0L)
            if (lastFgMs > 0L && (nowMs - lastFgMs) < FOREGROUND_FRESHNESS_SKIP_MS && !needsAnyRecovery) {
                guardPrefs.edit()
                    .putString("$KEY_COMPLETED_SLOT_PREFIX$classId", activeSlotKey)
                    .apply()
                flushQuietHoursDigestIfDue(appCtx, viewerKey, nowMillis = nowMs)
                return
            }
            val lastSyncMs = guardPrefs.getLong("$KEY_LAST_BG_SYNC_PREFIX$classId", 0L)
            if (lastSyncMs > 0L && (nowMs - lastSyncMs) < MIN_BG_SYNC_INTERVAL_MS && !needsAnyRecovery) {
                flushQuietHoursDigestIfDue(appCtx, viewerKey, nowMillis = nowMs)
                return
            }
            activeSlotToCommit = activeSlotKey
            guardPrefs.edit()
                .putLong("$KEY_LAST_BG_SYNC_PREFIX$classId", nowMs)
                .apply()
        }

        val db = try {
            FirestoreProvider.get(appCtx)
        } catch (_: Exception) {
            flushQuietHoursDigestIfDue(appCtx, viewerKey, nowMillis = nowMs)
            return
        }

        val notificationPrefs = NotificationPreferencesHelper.loadPreferences(appCtx, viewerKey)
        val quietConfig = NotificationPreferencesHelper.loadQuietHours(appCtx, viewerKey)

        // Yalnızca kullanıcının açık tuttuğu bildirim kategorilerinin koleksiyonlarını sorgula (gereksiz okuma yok)
        val wantsAnnouncements = NotificationPreferencesHelper.isCategoryEnabled(notificationPrefs, NotificationCategory.ANNOUNCEMENTS)
        val wantsMessages = NotificationPreferencesHelper.isCategoryEnabled(notificationPrefs, NotificationCategory.MESSAGES) ||
            NotificationPreferencesHelper.isCategoryEnabled(notificationPrefs, NotificationCategory.MESSAGE_REACTIONS)
        val wantsStars = NotificationPreferencesHelper.isCategoryEnabled(notificationPrefs, NotificationCategory.STAR_REWARDS)
        val wantsLibrary = NotificationPreferencesHelper.isCategoryEnabled(notificationPrefs, NotificationCategory.LIBRARY)
        val wantsTournaments = NotificationPreferencesHelper.isCategoryEnabled(notificationPrefs, NotificationCategory.TOURNAMENTS)
        val wantsClassroomLayout = NotificationPreferencesHelper.isCategoryEnabled(notificationPrefs, NotificationCategory.SCHEDULE_AND_CLASSROOM)
        val wantsParentRegs = NotificationPreferencesHelper.isCategoryEnabled(notificationPrefs, NotificationCategory.PARENT_REGISTRATIONS)
        val wantsParentSecurity = NotificationPreferencesHelper.isCategoryEnabled(notificationPrefs, NotificationCategory.PARENT_SECURITY)

        // Aşama 2: Tek belgelik sınıf aktivite nabzı (`meta/activity_pulse` -> 1 okuma).
        // Son tarama veya son ön plan kullanımından bu yana sınıfta hareket yoksa 10+ koleksiyonu taramadan çık!
        val lastPulseSyncMs = guardPrefs.getLong("$KEY_LAST_PULSE_SYNC_PREFIX$classId", 0L)
        val lastFgSeenMs = guardPrefs.getLong(KEY_LAST_FOREGROUND_MS, 0L)
        val pulseCursorMs = maxOf(lastPulseSyncMs, lastFgSeenMs)
        val calNow = Calendar.getInstance().apply { timeInMillis = nowMs }
        val todayDayKey = String.format(
            java.util.Locale.US,
            "%04d-%02d-%02d",
            calNow.get(Calendar.YEAR),
            calNow.get(Calendar.MONTH) + 1,
            calNow.get(Calendar.DAY_OF_MONTH)
        )
        val cachedBooksForOverdue = if (wantsLibrary) {
            LibraryPersistenceHelper.loadBooks(appCtx, classId)
        } else {
            emptyList()
        }
        val hasRelevantActiveLoan = when {
            cachedBooksForOverdue.isEmpty() -> false
            role == UserRole.PARENT -> cachedBooksForOverdue.any { book ->
                book.activeAssignments.any { it.studentId in linkedIds } ||
                    (!book.currentStudentId.isNullOrBlank() && book.currentStudentId in linkedIds)
            }
            else -> cachedBooksForOverdue.any { book ->
                book.activeAssignments.isNotEmpty() || !book.currentStudentId.isNullOrBlank()
            }
        }
        val needsDailyOverdueBookCheck = wantsLibrary &&
            hasRelevantActiveLoan &&
            guardPrefs.getString("$KEY_LAST_OVERDUE_CHECK_DAY_PREFIX$classId", "") != todayDayKey

        val activityPulse = if (!FirestoreQuotaGuard.isBackgroundCoolingDown()) {
            ClassActivityPulseHelper.fetchActivityPulse(db, classId, appCtx)
        } else {
            null
        }
        if (FirestoreQuotaGuard.isBackgroundCoolingDown()) {
            if (wantsLibrary && role == UserRole.TEACHER) {
                FirestoreQuotaGuard.markDomainNeedsRecovery(
                    appCtx,
                    classId,
                    LibraryRequestPersistenceHelper.DOMAIN_LIBRARY_REQUESTS
                )
            }
            return
        }

        if (needsStarsRecovery && !FirestoreQuotaGuard.isBackgroundCoolingDown()) {
            com.example.data.repository.StarRewardPersistenceHelper.flushPendingSyncToFirestore(
                context = appCtx,
                classId = classId,
                force = false
            )
        }

        // Yalnızca arka plan bildirim motorunun izlediği ve kullanıcının açık tuttuğu modüllerin nabzını denetle;
        // Günün Soruları cevapları, optik sınavlar, rozet/hediye güncellemeleri gereksiz bildirim okuması tetiklemesin.
        val fetchAnnouncementsNeeded = wantsAnnouncements &&
            ClassActivityPulseHelper.shouldFetchDomain(activityPulse, ActivityPulseDomain.ANNOUNCEMENTS, pulseCursorMs)
        val fetchMessagesNeeded = wantsMessages &&
            ClassActivityPulseHelper.shouldFetchDomain(activityPulse, ActivityPulseDomain.MESSAGES, pulseCursorMs)
        val fetchStarsNeeded = wantsStars &&
            ClassActivityPulseHelper.shouldFetchDomain(activityPulse, ActivityPulseDomain.STARS, pulseCursorMs)
        val fetchBooksNeeded = wantsLibrary && (
            needsDailyOverdueBookCheck ||
                ClassActivityPulseHelper.shouldFetchDomain(activityPulse, ActivityPulseDomain.BOOKS, pulseCursorMs)
            )
        val fetchReadingNeeded = wantsLibrary &&
            ClassActivityPulseHelper.shouldFetchDomain(activityPulse, ActivityPulseDomain.READING, pulseCursorMs)
        val fetchRequestsNeeded = needsLibraryRecovery || (
            wantsLibrary &&
                ClassActivityPulseHelper.shouldFetchDomain(activityPulse, ActivityPulseDomain.LIBRARY_REQUESTS, pulseCursorMs)
            )
        val fetchTournamentsNeeded = wantsTournaments &&
            ClassActivityPulseHelper.shouldFetchDomain(activityPulse, ActivityPulseDomain.TOURNAMENTS, pulseCursorMs)
        val fetchScheduleNeeded = wantsClassroomLayout &&
            ClassActivityPulseHelper.shouldFetchDomain(activityPulse, ActivityPulseDomain.SCHEDULE, pulseCursorMs)
        val fetchSeatingNeeded = wantsClassroomLayout &&
            ClassActivityPulseHelper.shouldFetchDomain(activityPulse, ActivityPulseDomain.SEATING, pulseCursorMs)
        val fetchGroupsNeeded = wantsClassroomLayout &&
            ClassActivityPulseHelper.shouldFetchDomain(activityPulse, ActivityPulseDomain.GROUPS, pulseCursorMs)
        val fetchStudentLinkChangesNeeded =
            ((role == UserRole.PARENT && wantsParentSecurity) || (role == UserRole.TEACHER && wantsParentRegs)) &&
                ClassActivityPulseHelper.shouldFetchDomain(activityPulse, ActivityPulseDomain.STUDENTS, pulseCursorMs)

        val anyMonitoredDomainChanged = fetchAnnouncementsNeeded ||
            fetchMessagesNeeded ||
            fetchStarsNeeded ||
            fetchBooksNeeded ||
            fetchReadingNeeded ||
            fetchRequestsNeeded ||
            fetchTournamentsNeeded ||
            fetchScheduleNeeded ||
            fetchSeatingNeeded ||
            fetchGroupsNeeded ||
            fetchStudentLinkChangesNeeded

        val pulseHasNew = ClassActivityPulseHelper.hasAnyNewActivity(activityPulse, pulseCursorMs) && anyMonitoredDomainChanged
        if (activityPulse != null &&
            activityPulse.initialized &&
            pulseCursorMs > 0L &&
            shouldSkipQuietPulseForRecovery(
                hasAnyNewActivity = pulseHasNew,
                needsDailyOverdueBookCheck = needsDailyOverdueBookCheck,
                needsLibraryRecovery = needsLibraryRecovery,
                needsStarsRecovery = needsStarsRecovery
            )
        ) {
            val cachedDeferral = if (role == UserRole.PARENT) {
                NotificationPreferencesHelper.loadTeacherParentDeferral(appCtx, classId)
            } else {
                null
            }
            flushQuietHoursDigestIfDue(
                context = appCtx,
                viewerKey = viewerKey,
                nowMillis = nowMs,
                teacherDeferralOverride = cachedDeferral
            )
            val quietEditor = guardPrefs.edit()
                .putLong("$KEY_LAST_PULSE_SYNC_PREFIX$classId", maxOf(nowMs, activityPulse.updatedAt))
            if (activeSlotToCommit != null) {
                quietEditor.putString("$KEY_COMPLETED_SLOT_PREFIX$classId", activeSlotToCommit)
            }
            quietEditor.apply()
            return
        }

        val teacherDeferral = if (role == UserRole.PARENT) {
            fetchAndCacheTeacherDeferral(db, appCtx, classId, nowMs)
        } else {
            ParentNotificationDeferralConfig(enabled = false)
        }
        if (FirestoreQuotaGuard.isBackgroundCoolingDown()) {
            if (wantsLibrary && role == UserRole.TEACHER) {
                FirestoreQuotaGuard.markDomainNeedsRecovery(
                    appCtx,
                    classId,
                    LibraryRequestPersistenceHelper.DOMAIN_LIBRARY_REQUESTS
                )
            }
            return
        }

        val clearDocKey = ChatVisibilityHelper.viewerDocumentKey(
            viewerIsTeacher = role == UserRole.TEACHER,
            userEmail = userEmail
        )
        val (cloudReadExists, cloudReadState) = CommunicationPersistenceHelper.fetchNotificationReadSyncStateFromFirestore(
            db = db,
            context = appCtx,
            classId = classId,
            viewerDocKey = clearDocKey
        )
        // Başka cihazda okunmuş/temizlenmiş bildirimleri sessiz saatler kuyruğundan da düşür
        NotificationPreferencesHelper.pruneDeferredNotifications(appCtx, viewerKey, cloudReadState)

        // Güncel öğretmen erteleme ayarı ve okundu eşitlemesi alındıktan sonra süresi dolan bildirimleri teslim et
        flushQuietHoursDigestIfDue(
            context = appCtx,
            viewerKey = viewerKey,
            nowMillis = nowMs,
            teacherDeferralOverride = if (role == UserRole.PARENT) teacherDeferral else null
        )
        val hadLocalActivityState = CommunicationPersistenceHelper.hasSavedActivityNotificationState(appCtx, classId, viewerKey)
        val (rawBaselineMs, seenKeysInitial) = CommunicationPersistenceHelper.loadActivityNotificationState(
            context = appCtx,
            classId = classId,
            viewerKey = viewerKey
        )
        val baselineMs = if (!cloudReadExists && !hadLocalActivityState) {
            maxOf(rawBaselineMs, NotificationLifecycleHelper.effectiveBaselineMs(cloudReadState), nowMs)
        } else {
            maxOf(rawBaselineMs, NotificationLifecycleHelper.effectiveBaselineMs(cloudReadState))
        }
        var updatedSeenKeys = seenKeysInitial + cloudReadState.seenEventKeys

        val students = when {
            FirestoreQuotaGuard.isBackgroundCoolingDown() -> emptyList()
            role == UserRole.PARENT && linkedIds.isNotEmpty() && (
                (wantsParentSecurity && fetchStudentLinkChangesNeeded) ||
                    fetchStarsNeeded || fetchBooksNeeded || fetchReadingNeeded ||
                    fetchTournamentsNeeded || fetchScheduleNeeded || fetchSeatingNeeded || fetchGroupsNeeded
                ) ->
                fetchLinkedStudentsOnly(db, appCtx, classId, linkedIds)
            role == UserRole.TEACHER && wantsParentRegs && fetchStudentLinkChangesNeeded ->
                fetchStudents(db, appCtx, classId)
            else -> emptyList()
        }
        val deltaSinceMs = computeDeltaQueryCutoffMs(pulseCursorMs, nowMs)
        val announcements = if (fetchAnnouncementsNeeded && !FirestoreQuotaGuard.isBackgroundCoolingDown()) {
            fetchAnnouncements(db, appCtx, classId, deltaSinceMs)
        } else {
            emptyList()
        }
        val clearMap = CommunicationPersistenceHelper.loadChatClearTimestamps(appCtx, classId, clearDocKey)
        val chatMessages = if (fetchMessagesNeeded && !FirestoreQuotaGuard.isBackgroundCoolingDown()) {
            if (role == UserRole.PARENT && linkedIds.isNotEmpty()) {
                fetchChatMessagesForStudents(db, appCtx, classId, linkedIds, deltaSinceMs)
            } else {
                fetchChatMessages(db, appCtx, classId, deltaSinceMs)
            }
        } else {
            emptyList()
        }

        val generatedNotifications = mutableListOf<BirizNotification>()

        val libraryRequests = if (fetchRequestsNeeded && !FirestoreQuotaGuard.isBackgroundCoolingDown()) {
            if (role == UserRole.PARENT && linkedIds.isNotEmpty()) {
                if (needsLibraryRecovery) {
                    LibraryRequestPersistenceHelper.syncPendingAndRecoverIfNeeded(appCtx, classId, force = false)
                }
                LibraryRequestPersistenceHelper.fetchFirestoreRequestsForStudentsOnce(
                    db = db,
                    classId = classId,
                    studentIds = linkedIds,
                    context = appCtx
                )
            } else if (needsLibraryRecovery) {
                LibraryRequestPersistenceHelper.syncPendingAndRecoverIfNeeded(appCtx, classId, force = false)
                LibraryRequestPersistenceHelper.loadRequests(appCtx, classId)
            } else {
                LibraryRequestPersistenceHelper.fetchFirestoreRequestsOnce(
                    db = db,
                    classId = classId,
                    maxLimit = 10L,
                    context = appCtx
                )
            }
        } else {
            emptyList()
        }

        if (role == UserRole.TEACHER) {
            val books = if (fetchBooksNeeded && !FirestoreQuotaGuard.isBackgroundCoolingDown()) {
                fetchBorrowedBooks(db, appCtx, classId)
            } else {
                emptyList()
            }
            if (students.isNotEmpty()) {
                val teacherRes = ActivityNotificationHelper.evaluateTeacherNotifications(
                    previousStudents = null,
                    currentStudents = students,
                    seenEventKeys = updatedSeenKeys,
                    baselineTimestampMs = baselineMs,
                    nowMs = nowMs
                )
                generatedNotifications.addAll(teacherRes.newNotifications)
                updatedSeenKeys = teacherRes.updatedSeenKeys
            }
            val opRes = ActivityNotificationHelper.evaluateTeacherOperationalNotifications(
                previousAnnouncements = null,
                currentAnnouncements = announcements,
                books = books,
                seenEventKeys = updatedSeenKeys,
                baselineTimestampMs = baselineMs,
                nowMs = nowMs,
                previousLibraryRequests = null,
                currentLibraryRequests = libraryRequests,
                students = students
            )
            generatedNotifications.addAll(opRes.newNotifications)
            updatedSeenKeys = opRes.updatedSeenKeys
        } else {
            val books = if (fetchBooksNeeded && !FirestoreQuotaGuard.isBackgroundCoolingDown()) {
                fetchBorrowedBooks(db, appCtx, classId)
            } else {
                emptyList()
            }
            val stars = if (fetchStarsNeeded && !FirestoreQuotaGuard.isBackgroundCoolingDown()) {
                fetchStarsForStudents(db, appCtx, classId, linkedIds, deltaSinceMs)
            } else {
                emptyList()
            }
            val readingRecords = if (fetchReadingNeeded && !FirestoreQuotaGuard.isBackgroundCoolingDown()) {
                fetchReadingRecordsForStudents(db, appCtx, classId, linkedIds, deltaSinceMs)
            } else {
                emptyList()
            }
            val tournaments = if (fetchTournamentsNeeded && !FirestoreQuotaGuard.isBackgroundCoolingDown()) {
                fetchTournaments(db, appCtx, classId)
            } else {
                emptyList()
            }
            val matchesByTournament = mutableMapOf<String, List<TournamentMatch>>()
            if (fetchTournamentsNeeded && tournaments.isNotEmpty() && !FirestoreQuotaGuard.isBackgroundCoolingDown()) {
                val tournamentsNeedingMatches = tournaments.filter { t ->
                    val isOngoing = t.status == TournamentStatus.DEVAM_EDIYOR
                    val needsFinishNotif = t.status == TournamentStatus.TAMAMLANDI &&
                        linkedIds.any { sId -> sId in t.participants && "tourney_finish_${t.id}_$sId" !in updatedSeenKeys }
                    isOngoing || needsFinishNotif
                }.sortedByDescending { it.updatedAt }.take(1)
                tournamentsNeedingMatches.forEach { t ->
                    val lastSeenUpdatedAt = guardPrefs.getLong("$KEY_TOURNEY_UPDATED_PREFIX${t.id}", -1L)
                    if (t.updatedAt > lastSeenUpdatedAt) {
                        matchesByTournament[t.id] = fetchTournamentMatches(db, appCtx, t.id)
                        guardPrefs.edit().putLong("$KEY_TOURNEY_UPDATED_PREFIX${t.id}", t.updatedAt).apply()
                    }
                }
            }
            val (schedConfig, schedLessons, schedUpdatedAt) = if (fetchScheduleNeeded && !FirestoreQuotaGuard.isBackgroundCoolingDown()) {
                fetchSchedule(db, appCtx, classId)
            } else {
                Triple(null, emptyList(), 0L)
            }
            val (seatingState, seatingUpdatedAt) = if (fetchSeatingNeeded && !FirestoreQuotaGuard.isBackgroundCoolingDown()) {
                fetchSeating(db, appCtx, classId)
            } else {
                null to 0L
            }
            val (groupState, groupsUpdatedAt) = if (fetchGroupsNeeded && !FirestoreQuotaGuard.isBackgroundCoolingDown()) {
                fetchGroups(db, appCtx, classId)
            } else {
                null to 0L
            }

            val snapshot = ActivityNotificationHelper.ActivitySnapshot(
                announcements = announcements,
                starRecords = stars,
                books = books,
                readingRecords = readingRecords,
                libraryRequests = libraryRequests,
                tournaments = tournaments,
                matchesByTournament = matchesByTournament,
                students = students,
                scheduleConfig = schedConfig,
                scheduleLessons = schedLessons,
                scheduleUpdatedAtMs = schedUpdatedAt,
                seatingPlanState = seatingState,
                seatingUpdatedAtMs = seatingUpdatedAt,
                groupMakerState = groupState,
                groupsUpdatedAtMs = groupsUpdatedAt,
                hasAnnouncements = fetchAnnouncementsNeeded,
                hasStars = fetchStarsNeeded,
                hasBooks = fetchBooksNeeded,
                hasReadingRecords = fetchReadingNeeded,
                hasLibraryRequests = fetchRequestsNeeded,
                hasTournaments = fetchTournamentsNeeded,
                hasSchedule = fetchScheduleNeeded && (schedConfig != null || schedLessons.isNotEmpty()),
                hasSeating = fetchSeatingNeeded && seatingState != null,
                hasGroups = fetchGroupsNeeded && groupState != null
            )

            val parentRes = ActivityNotificationHelper.evaluateParentNotifications(
                previous = null,
                current = snapshot,
                linkedStudentIds = linkedIds,
                seenEventKeys = updatedSeenKeys,
                baselineTimestampMs = baselineMs,
                nowMs = nowMs,
                currentUserEmail = userEmail
            )
            generatedNotifications.addAll(parentRes.newNotifications)
            updatedSeenKeys = parentRes.updatedSeenKeys
        }

        if (updatedSeenKeys != seenKeysInitial) {
            CommunicationPersistenceHelper.saveActivityNotificationState(
                context = appCtx,
                classId = classId,
                viewerKey = viewerKey,
                baselineMs = baselineMs,
                seenKeys = updatedSeenKeys
            )
        }
        val hasRemainingRecovery = FirestoreQuotaGuard.hasDomainNeedsRecovery(
            appCtx,
            classId,
            LibraryRequestPersistenceHelper.DOMAIN_LIBRARY_REQUESTS
        )
        if (!FirestoreQuotaGuard.isBackgroundCoolingDown() && !hasRemainingRecovery) {
            val editor = guardPrefs.edit()
                .putLong("$KEY_LAST_PULSE_SYNC_PREFIX$classId", maxOf(nowMs, activityPulse?.updatedAt ?: 0L))
            if (fetchBooksNeeded) {
                editor.putString("$KEY_LAST_OVERDUE_CHECK_DAY_PREFIX$classId", todayDayKey)
            }
            if (activeSlotToCommit != null) {
                editor.putString("$KEY_COMPLETED_SLOT_PREFIX$classId", activeSlotToCommit)
            }
            editor.apply()
        } else if (FirestoreQuotaGuard.isBackgroundCoolingDown() && wantsLibrary && role == UserRole.TEACHER) {
            FirestoreQuotaGuard.markDomainNeedsRecovery(
                appCtx,
                classId,
                LibraryRequestPersistenceHelper.DOMAIN_LIBRARY_REQUESTS
            )
        }

        // Kapalı uygulama sırasında gelen okunmamış sohbet mesajlarını kontrol et
        val isTeacher = role == UserRole.TEACHER
        val visibleMessages = ChatVisibilityHelper.filterVisibleMessages(
            messages = chatMessages,
            viewerIsTeacher = isTeacher,
            viewerIsParent = !isTeacher,
            currentParentEmail = userEmail,
            clearTimestamps = clearMap,
            nowMillis = nowMs,
            linkedParentStudentIds = if (isTeacher) null else linkedIds
        )

        val processedMsgIds = (CommunicationPersistenceHelper.loadNotifiedMessageIds(appCtx, classId) +
            cloudReadState.dismissedMessageIds).toMutableSet()
        val incomingUnread = visibleMessages.filter { msg ->
            msg.status != MessageStatus.READ &&
                !msg.isDeletedForEveryone &&
                msg.id !in processedMsgIds &&
                !NotificationLifecycleHelper.isChatMessageNotificationDismissed(msg, cloudReadState) &&
                NotificationLifecycleHelper.isIncomingMessageForViewer(
                    msg = msg,
                    viewerIsTeacher = isTeacher,
                    viewerIsParent = !isTeacher,
                    linkedParentStudentIds = linkedIds.toList(),
                    currentUserEmail = userEmail,
                    nowMillis = nowMs
                )
        }

        val chatAlertPairs = mutableListOf<Pair<ChatMessage, BirizNotification>>()
        if (incomingUnread.isNotEmpty()) {
            processedMsgIds.addAll(incomingUnread.map { it.id })
            CommunicationPersistenceHelper.saveNotifiedMessageIds(appCtx, classId, processedMsgIds)

            if (NotificationPreferencesHelper.isCategoryEnabled(notificationPrefs, NotificationCategory.MESSAGES)) {
                incomingUnread.groupBy { it.studentId }.forEach { (studentId, msgs) ->
                    val latestMsg = msgs.maxByOrNull { it.timestamp } ?: return@forEach
                    val totalUnread = visibleMessages.count {
                        it.studentId == studentId &&
                            it.status != MessageStatus.READ &&
                            !it.isDeletedForEveryone &&
                            NotificationLifecycleHelper.isIncomingMessageForViewer(
                                msg = it,
                                viewerIsTeacher = isTeacher,
                                viewerIsParent = !isTeacher,
                                linkedParentStudentIds = linkedIds.toList(),
                                currentUserEmail = userEmail,
                                nowMillis = nowMs
                            )
                    }.coerceAtLeast(msgs.size)
                    val notifTitle = if (isTeacher) {
                        if (totalUnread > 1) "Yeni Veli Mesajları ($totalUnread) 💬" else "Yeni Veli Mesajı 💬"
                    } else {
                        if (totalUnread > 1) "Öğretmenden Yeni Mesajlar ($totalUnread) 💬" else "Öğretmenden Yeni Mesaj 💬"
                    }
                    val notifBody = if (isTeacher) {
                        "${latestMsg.parentName} (${latestMsg.studentNumber} ${latestMsg.studentName}): ${latestMsg.text}"
                    } else {
                        "${latestMsg.senderName}: ${latestMsg.text}"
                    }
                    val chatNotif = BirizNotification(
                        id = "msg_notif_$studentId",
                        title = notifTitle,
                        message = notifBody,
                        timestamp = latestMsg.timestamp,
                        type = NotificationType.MESSAGE,
                        targetSubPageName = if (isTeacher) "ILETISIM_MESAJLAR" else "COMMUNICATION",
                        targetId = studentId,
                        isRead = false
                    )
                    chatAlertPairs.add(latestMsg to chatNotif)
                }
            }
        }

        val allowedActivityNew = generatedNotifications.filter {
            NotificationPreferencesHelper.isNotificationEnabled(notificationPrefs, it) &&
                !NotificationLifecycleHelper.isNotificationDismissed(it, cloudReadState)
        }
        val rawExistingStored = CommunicationPersistenceHelper.loadNotifications(appCtx, classId, viewerKey)
        val existingDismissFiltered = NotificationLifecycleHelper.pruneDismissedNotifications(rawExistingStored, cloudReadState)
        val existingStored = NotificationLifecycleHelper.sanitizeNotificationsForViewer(
            notifications = existingDismissFiltered,
            viewerIsTeacher = isTeacher,
            viewerIsParent = !isTeacher,
            linkedParentStudentIds = linkedIds,
            currentUserEmail = userEmail,
            messagesById = chatMessages.associateBy { it.id }
        )
        val prunedOnOtherDevice = rawExistingStored.filterNot { kept -> existingStored.any { it.id == kept.id } }
        if (prunedOnOtherDevice.isNotEmpty()) {
            CommunicationPersistenceHelper.saveNotifications(appCtx, classId, existingStored, viewerKey)
            SystemActivityNotificationHelper.cancelNotifications(appCtx, prunedOnOtherDevice.map { it.id })
            prunedOnOtherDevice
                .filter { it.type == NotificationType.MESSAGE && !it.targetId.isNullOrBlank() }
                .mapNotNull { it.targetId }
                .distinct()
                .forEach { sId -> ChatNotificationHelper.cancelMessageNotification(appCtx, sId) }
        }
        val existingIds = existingStored.map { it.id }.toSet()
        val uniqueActivityNew = allowedActivityNew.filter { it.id !in existingIds }

        val allNewBellNotifs = (chatAlertPairs.map { it.second } + uniqueActivityNew)
        if (allNewBellNotifs.isNotEmpty()) {
            val chatStudentIdsUpdated = chatAlertPairs.mapNotNull { it.second.targetId }.toSet()
            val cleanedExisting = existingStored.filterNot { prev ->
                prev.type == NotificationType.MESSAGE &&
                    !prev.id.startsWith("msg_react_") &&
                    !prev.id.startsWith("sched_confirm_") &&
                    prev.targetId in chatStudentIdsUpdated
            }
            val mergedStored = (allNewBellNotifs + cleanedExisting)
                .distinctBy { it.id }
                .sortedByDescending { it.timestamp }
                .take(150)
            CommunicationPersistenceHelper.saveNotifications(appCtx, classId, mergedStored, viewerKey)
        }

        // Sessiz Saatler ve Öğretmen Gece Erteleme kontrolü ile sistem bildirim çubuğuna iletim
        val toDefer = mutableListOf<DeferredSystemNotification>()
        val immediateActivities = mutableListOf<BirizNotification>()
        val immediateChats = mutableListOf<Pair<ChatMessage, Int>>()

        uniqueActivityNew.forEach { notif ->
            val shouldDefer = if (isTeacher) {
                NotificationPreferencesHelper.shouldDeferForQuietHours(quietConfig, notif, nowMs)
            } else {
                NotificationPreferencesHelper.shouldDeferForParent(quietConfig, teacherDeferral, notif, nowMs)
            }
            if (shouldDefer) {
                toDefer.add(DeferredSystemNotification(notif, isTeacher))
            } else {
                immediateActivities.add(notif)
            }
        }

        chatAlertPairs.forEach { (msg, chatNotif) ->
            val shouldDefer = if (isTeacher) {
                NotificationPreferencesHelper.shouldDeferForQuietHours(quietConfig, chatNotif, nowMs)
            } else {
                NotificationPreferencesHelper.shouldDeferForParent(quietConfig, teacherDeferral, chatNotif, nowMs)
            }
            if (shouldDefer) {
                toDefer.add(DeferredSystemNotification(chatNotif, isTeacher))
            } else {
                val countForStudent = incomingUnread.count { it.studentId == msg.studentId }.coerceAtLeast(1)
                immediateChats.add(msg to countForStudent)
            }
        }

        if (toDefer.isNotEmpty()) {
            NotificationPreferencesHelper.enqueueDeferredNotifications(appCtx, viewerKey, toDefer)
            scheduleQuietHoursFlush(appCtx, quietConfig, viewerKey, nowMs, teacherDeferral)
        }
        if (immediateActivities.isNotEmpty()) {
            SystemActivityNotificationHelper.showNotificationsBatch(
                context = appCtx,
                notifications = immediateActivities,
                isRecipientTeacher = isTeacher
            )
        }
        immediateChats.forEach { (msg, count) ->
            ChatNotificationHelper.showIncomingMessageNotification(
                context = appCtx,
                message = msg,
                isRecipientTeacher = isTeacher,
                unreadCountForStudent = count
            )
        }
    }

    private suspend fun fetchAndCacheTeacherDeferral(
        db: FirebaseFirestore,
        context: Context,
        classId: String,
        nowMs: Long = System.currentTimeMillis()
    ): ParentNotificationDeferralConfig {
        val fallback = NotificationPreferencesHelper.loadTeacherParentDeferral(context, classId)
        val prefs = context.getSharedPreferences(BG_SYNC_GUARD_PREFS, Context.MODE_PRIVATE)
        val lastFetched = prefs.getLong("$KEY_DEFERRAL_FETCHED_PREFIX$classId", 0L)
        if (lastFetched > 0L && (nowMs - lastFetched) < DEFERRAL_CACHE_TTL_MS) {
            return fallback
        }
        return try {
            val doc = db.collection("classrooms").document(classId).get().await()
            if (!doc.exists()) return fallback
            val fetched = ParentNotificationDeferralConfig(
                enabled = doc.getBoolean("parentNotifDeferralEnabled") ?: false,
                startHour = (doc.getLong("parentNotifDeferralStartHour") ?: 21L).toInt().coerceIn(0, 23),
                startMinute = (doc.getLong("parentNotifDeferralStartMinute") ?: 0L).toInt().coerceIn(0, 59),
                deliverHour = (doc.getLong("parentNotifDeferralDeliverHour") ?: 10L).toInt().coerceIn(0, 23),
                deliverMinute = (doc.getLong("parentNotifDeferralDeliverMinute") ?: 0L).toInt().coerceIn(0, 59)
            )
            NotificationPreferencesHelper.saveTeacherParentDeferral(context, classId, fetched)
            prefs.edit().putLong("$KEY_DEFERRAL_FETCHED_PREFIX$classId", nowMs).apply()
            fetched
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(context, "BgSync.deferral")
            }
            fallback
        }
    }

    private suspend fun fetchStudents(db: FirebaseFirestore, context: Context, classId: String): List<Student> {
        return try {
            val snap = db.collection("classrooms").document(classId).collection("students").get().await()
            snap.documents.map { doc ->
                ClassRegistryRepository.parseStudentFromDoc(doc)
            }.sortedBy { it.studentNumber.toIntOrNull() ?: 9999 }
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(context, "BgSync.students")
            }
            emptyList()
        }
    }

    private suspend fun fetchLinkedStudentsOnly(
        db: FirebaseFirestore,
        context: Context,
        classId: String,
        linkedIds: Set<String>
    ): List<Student> {
        if (linkedIds.isEmpty()) return emptyList()
        return try {
            val studentsCol = db.collection("classrooms").document(classId).collection("students")
            linkedIds.mapNotNull { sId ->
                if (FirestoreQuotaGuard.isBackgroundCoolingDown()) return@mapNotNull null
                try {
                    val doc = studentsCol.document(sId).get().await()
                    if (doc.exists()) ClassRegistryRepository.parseStudentFromDoc(doc) else null
                } catch (e: Exception) {
                    if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                        FirestoreQuotaGuard.recordQuotaExceeded(context, "BgSync.linkedStudent")
                    }
                    null
                }
            }.sortedBy { it.studentNumber.toIntOrNull() ?: 9999 }
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(context, "BgSync.linkedStudents")
            }
            emptyList()
        }
    }

    private suspend fun fetchAnnouncements(
        db: FirebaseFirestore,
        context: Context,
        classId: String,
        sinceMs: Long = 0L
    ): List<Announcement> {
        return try {
            val baseCol = db.collection("classrooms").document(classId).collection("announcements")
            val query = if (sinceMs > 0L) {
                baseCol.whereGreaterThan("createdAt", sinceMs)
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(5L)
            } else {
                baseCol.orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(5L)
            }
            val snap = query.get().await()
            snap.documents.mapNotNull { doc ->
                val raw = doc.getString("json") ?: return@mapNotNull null
                try {
                    val ann = CommunicationPersistenceHelper.parseAnnouncementJson(JSONObject(raw))
                    if (ann.id == "ann_1" || ann.id == "ann_2") null else ann
                } catch (_: Exception) {
                    null
                }
            }.sortedByDescending { it.createdAt }
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(context, "BgSync.announcements")
            }
            emptyList()
        }
    }

    private suspend fun fetchChatMessages(
        db: FirebaseFirestore,
        context: Context,
        classId: String,
        sinceMs: Long = 0L
    ): List<ChatMessage> {
        return try {
            val baseCol = db.collection("classrooms").document(classId).collection("messages")
            val query = if (sinceMs > 0L) {
                baseCol.whereGreaterThan("timestamp", sinceMs)
                    .orderBy("timestamp", Query.Direction.DESCENDING)
                    .limit(12L)
            } else {
                baseCol.orderBy("timestamp", Query.Direction.DESCENDING)
                    .limit(12L)
            }
            val snap = query.get().await()
            snap.documents.mapNotNull { doc ->
                val raw = doc.getString("json") ?: return@mapNotNull null
                try {
                    val msg = CommunicationPersistenceHelper.parseChatMessageJson(JSONObject(raw))
                    val serverStatus = doc.getString("status")?.let {
                        try { MessageStatus.valueOf(it) } catch (_: Exception) { null }
                    }
                    val serverDeliveredAt = doc.getLong("deliveredAt")
                    val serverReadAt = doc.getLong("readAt")
                    val mergedStatus = when {
                        serverStatus == MessageStatus.READ || msg.status == MessageStatus.READ -> MessageStatus.READ
                        serverStatus == MessageStatus.DELIVERED || msg.status == MessageStatus.DELIVERED -> MessageStatus.DELIVERED
                        else -> msg.status
                    }
                    msg.copy(
                        status = mergedStatus,
                        deliveredAt = serverDeliveredAt ?: msg.deliveredAt,
                        readAt = serverReadAt ?: msg.readAt
                    )
                } catch (_: Exception) {
                    null
                }
            }.filterNot { CommunicationPersistenceHelper.isSampleChatMessage(it) }
                .sortedBy { it.timestamp }
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(context, "BgSync.messages")
            }
            emptyList()
        }
    }

    private suspend fun fetchChatMessagesForStudents(
        db: FirebaseFirestore,
        context: Context,
        classId: String,
        linkedIds: Set<String>,
        sinceMs: Long = 0L
    ): List<ChatMessage> {
        val cleanIds = linkedIds.map { it.trim() }.filter { it.isNotBlank() }.toSet()
        if (cleanIds.isEmpty()) {
            return fetchChatMessages(db, context, classId, sinceMs)
        }
        return try {
            // Tek alanlı timestamp indeksiyle yalnızca delta penceresindeki son mesajları oku, bellekte öğrenciye göre süz
            val baseCol = db.collection("classrooms").document(classId).collection("messages")
            val query = if (sinceMs > 0L) {
                baseCol.whereGreaterThan("timestamp", sinceMs)
                    .orderBy("timestamp", Query.Direction.DESCENDING)
                    .limit(20L)
            } else {
                baseCol.orderBy("timestamp", Query.Direction.DESCENDING)
                    .limit(20L)
            }
            val snap = query.get().await()
            snap.documents.mapNotNull { doc ->
                val docStudentId = doc.getString("studentId")?.trim()
                if (!docStudentId.isNullOrBlank() && docStudentId !in cleanIds) return@mapNotNull null
                val raw = doc.getString("json") ?: return@mapNotNull null
                try {
                    val msg = CommunicationPersistenceHelper.parseChatMessageJson(JSONObject(raw))
                    if (msg.studentId !in cleanIds) return@mapNotNull null
                    val serverStatus = doc.getString("status")?.let {
                        try { MessageStatus.valueOf(it) } catch (_: Exception) { null }
                    }
                    val serverDeliveredAt = doc.getLong("deliveredAt")
                    val serverReadAt = doc.getLong("readAt")
                    val mergedStatus = when {
                        serverStatus == MessageStatus.READ || msg.status == MessageStatus.READ -> MessageStatus.READ
                        serverStatus == MessageStatus.DELIVERED || msg.status == MessageStatus.DELIVERED -> MessageStatus.DELIVERED
                        else -> msg.status
                    }
                    msg.copy(
                        status = mergedStatus,
                        deliveredAt = serverDeliveredAt ?: msg.deliveredAt,
                        readAt = serverReadAt ?: msg.readAt
                    )
                } catch (_: Exception) {
                    null
                }
            }.filterNot { CommunicationPersistenceHelper.isSampleChatMessage(it) }
                .sortedBy { it.timestamp }
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(context, "BgSync.scopedMessages")
            }
            emptyList()
        }
    }

    private suspend fun fetchBorrowedBooks(db: FirebaseFirestore, context: Context, classId: String): List<Book> {
        return try {
            // Önce 1 belgelik kitaplık kataloğunu (`meta/library_catalog`) dene (25 yerine 1 okuma)
            val summaryDoc = try {
                db.collection("classrooms").document(classId)
                    .collection("meta").document("library_catalog")
                    .get()
                    .await()
            } catch (e: Exception) {
                if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                    FirestoreQuotaGuard.recordQuotaExceeded(context, "BgSync.booksSummary")
                    return emptyList()
                }
                null
            }
            if (summaryDoc != null &&
                summaryDoc.exists() &&
                summaryDoc.getBoolean("initializedByTeacher") == true &&
                summaryDoc.getBoolean("overflow") != true
            ) {
                val parsed = LibraryPersistenceHelper.parseBooksCatalogSummaryJson(summaryDoc.getString("booksJson"))
                return parsed.filter { it.status == "Okunuyor" }
            }

            // Eski sınıf / özet belge henüz yoksa sınırlı koleksiyon sorgusuna düş
            val snap = db.collection("classrooms").document(classId).collection("library_books")
                .whereEqualTo("status", "Okunuyor")
                .limit(20L)
                .get()
                .await()
            snap.documents.mapNotNull { doc ->
                val raw = doc.getString("json")
                if (!raw.isNullOrBlank()) {
                    try {
                        LibraryPersistenceHelper.deserializeBook(JSONObject(raw), fallbackId = doc.id)
                    } catch (_: Exception) {
                        null
                    }
                } else null
            }
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(context, "BgSync.books")
            }
            emptyList()
        }
    }

    private suspend fun fetchStarsForStudents(
        db: FirebaseFirestore,
        context: Context,
        classId: String,
        linkedIds: Set<String>,
        sinceMs: Long = 0L
    ): List<StarRewardRecord> {
        val col = db.collection("classrooms").document(classId).collection("stars")
        return try {
            // Tek alanlı yerleşik timestamp indeksiyle yalnızca delta penceresindeki son yıldızları oku
            val query = if (sinceMs > 0L) {
                col.whereGreaterThan("timestamp", sinceMs)
                    .orderBy("timestamp", Query.Direction.DESCENDING)
                    .limit(12L)
            } else {
                col.orderBy("timestamp", Query.Direction.DESCENDING)
                    .limit(12L)
            }
            val docs = query.get().await().documents
            docs.mapNotNull { doc ->
                val sId = doc.getString("studentId")?.trim() ?: return@mapNotNull null
                if (linkedIds.isNotEmpty() && sId !in linkedIds) return@mapNotNull null
                val count = (doc.getLong("starCount") ?: 0L).toInt()
                if (sId.isBlank() || count == 0) return@mapNotNull null
                StarRewardRecord(
                    id = doc.id,
                    classId = classId,
                    studentId = sId,
                    studentName = doc.getString("studentName") ?: "",
                    studentNumber = doc.getString("studentNumber") ?: "",
                    categoryId = doc.getString("categoryId") ?: "",
                    categoryName = doc.getString("categoryName") ?: "",
                    starCount = count,
                    note = doc.getString("note") ?: "",
                    isLuckyBonus = doc.getBoolean("isLuckyBonus") ?: false,
                    timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
                )
            }.sortedByDescending { it.timestamp }
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(context, "BgSync.stars", classId, "stars")
            }
            emptyList()
        }
    }

    private suspend fun fetchReadingRecordsForStudents(
        db: FirebaseFirestore,
        context: Context,
        classId: String,
        linkedIds: Set<String>,
        sinceMs: Long = 0L
    ): List<ReadingRecord> {
        val col = db.collection("classrooms").document(classId).collection("reading_records")
        return try {
            // Tek alanlı yerleşik endDate indeksiyle yalnızca delta penceresindeki son okuma kayıtlarını oku
            val query = if (sinceMs > 0L) {
                col.whereGreaterThan("endDate", sinceMs)
                    .orderBy("endDate", Query.Direction.DESCENDING)
                    .limit(10L)
            } else {
                col.orderBy("endDate", Query.Direction.DESCENDING)
                    .limit(10L)
            }
            val docs = query.get().await().documents
            docs.mapNotNull { doc ->
                val raw = doc.getString("json") ?: return@mapNotNull null
                try {
                    val rec = LibraryPersistenceHelper.deserializeReadingRecord(JSONObject(raw), fallbackId = doc.id)
                    if (linkedIds.isNotEmpty() && rec.studentId !in linkedIds) null else rec
                } catch (_: Exception) {
                    null
                }
            }
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(context, "BgSync.readingRecords")
            }
            emptyList()
        }
    }

    private suspend fun fetchTournaments(db: FirebaseFirestore, context: Context, classId: String): List<Tournament> {
        return try {
            val snap = db.collection("classrooms").document(classId).collection("tournaments")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(2L)
                .get()
                .await()
            snap.documents.mapNotNull { doc ->
                val raw = doc.getString("json") ?: return@mapNotNull null
                try {
                    TournamentPersistenceHelper.deserializeTournament(JSONObject(raw), classId)
                } catch (_: Exception) {
                    null
                }
            }
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(context, "BgSync.tournaments")
            }
            emptyList()
        }
    }

    private suspend fun fetchTournamentMatches(db: FirebaseFirestore, context: Context, tournamentId: String): List<TournamentMatch> {
        return try {
            val snap = db.collection("tournaments").document(tournamentId).collection("matches")
                .limit(25L)
                .get()
                .await()
            snap.documents.mapNotNull { doc ->
                val raw = doc.getString("json") ?: return@mapNotNull null
                try {
                    TournamentPersistenceHelper.deserializeMatch(JSONObject(raw), tournamentId)
                } catch (_: Exception) {
                    null
                }
            }
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(context, "BgSync.matches")
            }
            emptyList()
        }
    }

    private suspend fun fetchSchedule(
        db: FirebaseFirestore,
        context: Context,
        classId: String
    ): Triple<ScheduleConfig?, List<ScheduleLesson>, Long> {
        return try {
            val doc = db.collection("classrooms").document(classId)
                .collection("schedule").document("current").get().await()
            if (!doc.exists()) return Triple(null, emptyList(), 0L)
            val updatedAt = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            val cfgStr = doc.getString("configJson")
            val cfg = if (!cfgStr.isNullOrBlank()) {
                SchedulePersistenceHelper.decodeScheduleConfigFromJson(JSONObject(cfgStr))
            } else null

            val lessonsStr = doc.getString("lessonsJson")
            val lessons = mutableListOf<ScheduleLesson>()
            if (!lessonsStr.isNullOrBlank()) {
                val arr = JSONArray(lessonsStr)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    lessons.add(
                        ScheduleLesson(
                            dayOfWeek = obj.optString("dayOfWeek", "PZT"),
                            lessonIndex = obj.optInt("lessonIndex", 1),
                            subjectName = obj.optString("subjectName", ""),
                            topicOrNotes = obj.optString("topicOrNotes", "")
                        )
                    )
                }
            }
            Triple(cfg, lessons, updatedAt)
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(context, "BgSync.schedule")
            }
            Triple(null, emptyList(), 0L)
        }
    }

    private suspend fun fetchSeating(db: FirebaseFirestore, context: Context, classId: String): Pair<SeatingPlanState?, Long> {
        return try {
            val doc = db.collection("classrooms").document(classId)
                .collection("seating").document("current").get().await()
            if (!doc.exists()) return null to 0L
            val seatsJson = doc.getString("seatsJson") ?: return null to 0L
            val state = SeatingPlanPersistenceHelper.deserializePlanState(JSONObject(seatsJson))
            val updatedAt = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            state to updatedAt
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(context, "BgSync.seating")
            }
            null to 0L
        }
    }

    private suspend fun fetchGroups(db: FirebaseFirestore, context: Context, classId: String): Pair<GroupMakerState?, Long> {
        return try {
            val doc = db.collection("classrooms").document(classId)
                .collection("groups").document("current").get().await()
            if (!doc.exists()) return null to 0L
            val groupsJson = doc.getString("groupsJson") ?: return null to 0L
            val state = GroupMakerPersistenceHelper.deserializeState(JSONObject(groupsJson))
            val updatedAt = doc.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
            state to updatedAt
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(context, "BgSync.groups")
            }
            null to 0L
        }
    }
}

class BirizBackgroundNotificationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        return try {
            BackgroundNotificationSyncHelper.runSyncOnce(applicationContext)
            Result.success()
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(applicationContext, "BirizBackgroundNotificationWorker")
                // Kota dolduğunda sonsuz yeniden deneme döngüsüne girme!
                Result.success()
            } else if (runAttemptCount >= 1) {
                Result.success()
            } else {
                Result.retry()
            }
        } finally {
            BackgroundNotificationSyncHelper.scheduleNextDailySlot(applicationContext, replaceExisting = true)
        }
    }
}

class BirizQuietHoursFlushWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        return try {
            val viewerKey = inputData.getString(BackgroundNotificationSyncHelper.INPUT_VIEWER_KEY)
                ?.takeIf { it.isNotBlank() }
                ?: resolveSavedViewerKey(applicationContext)
            BackgroundNotificationSyncHelper.flushQuietHoursDigestIfDue(
                context = applicationContext,
                viewerKey = viewerKey
            )
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun resolveSavedViewerKey(context: Context): String {
        val prefs = context.getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
        val roleCode = prefs.getString("key_saved_role", "") ?: ""
        return when (UserRole.fromCode(roleCode)) {
            UserRole.TEACHER -> "teacher"
            UserRole.PARENT -> {
                val email = prefs.getString("key_user_email", "").orEmpty()
                ChatVisibilityHelper.viewerDocumentKey(viewerIsTeacher = false, userEmail = email)
            }
            else -> "default"
        }
    }
}
