package com.example.util

import android.content.Context
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Firestore günlük kota aşımı (RESOURCE_EXHAUSTED / HTTP 429) durumlarını algılayan,
 * uygulama kapatılıp açılsa dahi kota kesintisini hatırlayan ve kota yenilendiğinde
 * (Pasifik gece yarısı / TR 10:00-11:00 veya soğuma bitimi) eksik verilerin geri kazanılmasını
 * koordine eden merkezi koruma katmanı.
 */
object FirestoreQuotaGuard {

    private const val TAG = "FirestoreQuotaGuard"
    private const val PREFS_NAME = "biriz_quota_guard_prefs"
    private const val KEY_LAST_QUOTA_HIT_MS = "last_quota_hit_ms"
    private const val KEY_NEEDS_RECOVERY_PREFIX = "needs_recovery_"
    private const val KEY_LAST_RECOVERY_ATTEMPT_PREFIX = "last_recovery_attempt_"
    private const val KEY_MISSING_INDEX_PREFIX = "missing_index_"

    const val FOREGROUND_COOLDOWN_MS = 2 * 60_000L
    const val BACKGROUND_COOLDOWN_MS = 60 * 60_000L
    const val AUTO_RECOVERY_RETRY_COOLDOWN_MS = 3 * 60_000L
    const val MISSING_INDEX_BACKOFF_MS = 7L * 24L * 60L * 60_000L

    const val QUOTA_USER_MESSAGE =
        "Sunucu günlük kullanım kotası geçici olarak doldu. İşlemleriniz cihazınızda güvenle saklanıyor; kota yenilenince otomatik eşitleme yapılacaktır."

    private val lastQuotaHitAtMs = AtomicLong(0L)
    private val hydratedFromPrefs = AtomicBoolean(false)
    private val missingIndexHitAtMsByScope = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val prefsLock = Any()

    fun isQuotaHttpCode(httpCode: Int): Boolean = httpCode == 429

    fun isQuotaRestError(httpCode: Int, detail: String? = null): Boolean {
        if (httpCode == 429) return true
        val msg = detail?.lowercase().orEmpty()
        return msg.contains("resource_exhausted") ||
            msg.contains("quota exceeded") ||
            msg.contains("daily usage limits")
    }

    fun isQuotaExceededError(error: Throwable?): Boolean {
        if (error == null) return false
        var cursor: Throwable? = error
        var depth = 0
        while (cursor != null && depth < 6) {
            if (cursor is FirebaseFirestoreException &&
                cursor.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED
            ) {
                return true
            }
            val msg = cursor.message?.lowercase().orEmpty()
            if (msg.contains("resource_exhausted") ||
                msg.contains("quota exceeded") ||
                msg.contains("daily usage limits") ||
                msg.contains("http 429")
            ) {
                return true
            }
            cursor = cursor.cause
            depth++
        }
        return false
    }

    /**
     * Firestore Enterprise veya standart veritabanında eksik Collection Group / bileşik indeks
     * nedeniyle başarısız olan sorguları (`FAILED_PRECONDITION`) algılar.
     */
    fun isMissingIndexError(error: Throwable?): Boolean {
        if (error == null) return false
        var cursor: Throwable? = error
        var depth = 0
        while (cursor != null && depth < 6) {
            if (cursor is FirebaseFirestoreException &&
                cursor.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION
            ) {
                return true
            }
            val msg = cursor.message?.lowercase().orEmpty()
            if (msg.contains("requires an index") ||
                msg.contains("missing an index") ||
                msg.contains("no matching index") ||
                msg.contains("create_index") ||
                (msg.contains("failed_precondition") && msg.contains("index"))
            ) {
                return true
            }
            cursor = cursor.cause
            depth++
        }
        return false
    }

    fun isMissingIndexRestError(httpCode: Int, detail: String? = null): Boolean {
        if (httpCode != 400 && httpCode != 409) return false
        val msg = detail?.lowercase().orEmpty()
        return msg.contains("failed_precondition") ||
            msg.contains("requires an index") ||
            msg.contains("missing an index") ||
            msg.contains("no matching index") ||
            msg.contains("create_index") ||
            msg.contains("index")
    }

    fun recordMissingCollectionGroupIndex(
        context: Context?,
        scope: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val cleanScope = scope.trim()
        if (cleanScope.isBlank()) return
        val prev = missingIndexHitAtMsByScope.put(cleanScope, nowMs) ?: 0L
        if (nowMs - prev > 60_000L) {
            try {
                Log.w(TAG, "Missing Firestore index detected for [$cleanScope]; skipping repeated retries for 12h.")
            } catch (_: Throwable) {
            }
        }
        val appCtx = context?.applicationContext ?: context ?: return
        try {
            synchronized(prefsLock) {
                appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putLong("$KEY_MISSING_INDEX_PREFIX$cleanScope", nowMs)
                    .apply()
            }
        } catch (_: Throwable) {
        }
    }

    fun shouldSkipCollectionGroupQuery(
        context: Context?,
        scope: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val cleanScope = scope.trim()
        if (cleanScope.isBlank()) return false
        var lastHit = missingIndexHitAtMsByScope[cleanScope] ?: 0L
        if (lastHit <= 0L && context != null) {
            val appCtx = context.applicationContext ?: context
            lastHit = try {
                synchronized(prefsLock) {
                    appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .getLong("$KEY_MISSING_INDEX_PREFIX$cleanScope", 0L)
                }
            } catch (_: Throwable) {
                0L
            }
            if (lastHit > 0L) {
                missingIndexHitAtMsByScope[cleanScope] = lastHit
            }
        }
        if (lastHit <= 0L || nowMs < lastHit) return false
        return (nowMs - lastHit) < MISSING_INDEX_BACKOFF_MS
    }

    /**
     * Firebase Spark/Blaze günlük kotası Pasifik saatiyle (America/Los_Angeles) 00:00'da yenilenir
     * (Türkiye saatine göre kışın ~11:00, yazın ~10:00). Gün değiştiğinde soğuma anında kalkar.
     */
    fun quotaResetDayKey(timeMs: Long): String {
        if (timeMs <= 0L) return ""
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("America/Los_Angeles")
        }
        return fmt.format(Date(timeMs))
    }

    fun hasQuotaResetDayChanged(
        previousHitMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (previousHitMs <= 0L || nowMs <= previousHitMs) return false
        return quotaResetDayKey(previousHitMs) != quotaResetDayKey(nowMs)
    }

    @Volatile
    private var cachedAppContext: Context? = null

    fun hydrateFromPrefs(context: Context?) {
        if (context == null) return
        val appCtx = context.applicationContext ?: context
        cachedAppContext = appCtx
        if (hydratedFromPrefs.get()) return
        try {
            val persisted = synchronized(prefsLock) {
                appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getLong(KEY_LAST_QUOTA_HIT_MS, 0L)
            }
            if (persisted > 0L) {
                val current = lastQuotaHitAtMs.get()
                if (persisted > current) {
                    lastQuotaHitAtMs.compareAndSet(current, persisted)
                }
            }
            hydratedFromPrefs.set(true)
        } catch (_: Throwable) {
        }
    }

    fun recordQuotaExceeded(source: String, nowMs: Long = System.currentTimeMillis()) {
        val prev = lastQuotaHitAtMs.getAndSet(nowMs)
        if (nowMs - prev > 15_000L) {
            try {
                Log.w(TAG, "Firestore quota exceeded detected at [$source]; activating cooldown guard.")
            } catch (_: Throwable) {
            }
        }
        val appCtx = cachedAppContext ?: return
        try {
            synchronized(prefsLock) {
                appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putLong(KEY_LAST_QUOTA_HIT_MS, nowMs)
                    .apply()
            }
            hydratedFromPrefs.set(true)
        } catch (_: Throwable) {
        }
    }

    fun recordQuotaExceeded(
        context: Context?,
        source: String,
        classId: String = "",
        domain: String = "",
        nowMs: Long = System.currentTimeMillis()
    ) {
        val appCtx = context?.applicationContext ?: context ?: cachedAppContext
        if (appCtx != null) {
            cachedAppContext = appCtx
        }
        val prev = lastQuotaHitAtMs.getAndSet(nowMs)
        if (nowMs - prev > 15_000L) {
            try {
                Log.w(TAG, "Firestore quota exceeded detected at [$source]; activating cooldown guard.")
            } catch (_: Throwable) {
            }
        }
        if (appCtx == null) return
        try {
            synchronized(prefsLock) {
                val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val editor = prefs.edit().putLong(KEY_LAST_QUOTA_HIT_MS, nowMs)
                if (classId.isNotBlank() && classId != "default" && domain.isNotBlank()) {
                    editor.putBoolean(recoveryKey(classId, domain), true)
                }
                editor.apply()
            }
            hydratedFromPrefs.set(true)
        } catch (_: Throwable) {
        }
    }

    private fun recoveryKey(classId: String, domain: String): String {
        return "${KEY_NEEDS_RECOVERY_PREFIX}${classId.trim()}_${domain.trim()}"
    }

    private fun recoveryAttemptKey(classId: String, domain: String): String {
        return "${KEY_LAST_RECOVERY_ATTEMPT_PREFIX}${classId.trim()}_${domain.trim()}"
    }

    fun markDomainNeedsRecovery(context: Context?, classId: String, domain: String) {
        if (context == null || classId.isBlank() || classId == "default" || domain.isBlank()) return
        val appCtx = context.applicationContext ?: context
        try {
            synchronized(prefsLock) {
                appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(recoveryKey(classId, domain), true)
                    .apply()
            }
        } catch (_: Throwable) {
        }
    }

    fun hasDomainNeedsRecovery(context: Context?, classId: String, domain: String): Boolean {
        if (context == null || classId.isBlank() || classId == "default" || domain.isBlank()) return false
        val appCtx = context.applicationContext ?: context
        return try {
            synchronized(prefsLock) {
                appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getBoolean(recoveryKey(classId, domain), false)
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun clearDomainRecovery(context: Context?, classId: String, domain: String) {
        if (context == null || classId.isBlank() || domain.isBlank()) return
        val appCtx = context.applicationContext ?: context
        try {
            synchronized(prefsLock) {
                appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .remove(recoveryKey(classId, domain))
                    .remove(recoveryAttemptKey(classId, domain))
                    .apply()
            }
        } catch (_: Throwable) {
        }
    }

    fun shouldAttemptAutoRecovery(
        context: Context?,
        classId: String,
        domain: String,
        nowMs: Long = System.currentTimeMillis(),
        force: Boolean = false
    ): Boolean {
        if (force) return true
        if (isForegroundCoolingDown(nowMs)) return false
        if (context == null || classId.isBlank() || domain.isBlank()) return true
        val appCtx = context.applicationContext ?: context
        val lastAttempt = try {
            synchronized(prefsLock) {
                appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getLong(recoveryAttemptKey(classId, domain), 0L)
            }
        } catch (_: Throwable) {
            0L
        }
        if (lastAttempt <= 0L) return true
        if (hasQuotaResetDayChanged(lastAttempt, nowMs)) return true
        return (nowMs - lastAttempt) >= AUTO_RECOVERY_RETRY_COOLDOWN_MS
    }

    fun markRecoveryAttempted(
        context: Context?,
        classId: String,
        domain: String,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (context == null || classId.isBlank() || domain.isBlank()) return
        val appCtx = context.applicationContext ?: context
        try {
            synchronized(prefsLock) {
                appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putLong(recoveryAttemptKey(classId, domain), nowMs)
                    .apply()
            }
        } catch (_: Throwable) {
        }
    }

    fun isForegroundCoolingDown(nowMs: Long = System.currentTimeMillis()): Boolean {
        val last = lastQuotaHitAtMs.get()
        if (last <= 0L) return false
        if (hasQuotaResetDayChanged(last, nowMs)) return false
        return (nowMs - last) in 0L until FOREGROUND_COOLDOWN_MS
    }

    fun isBackgroundCoolingDown(nowMs: Long = System.currentTimeMillis()): Boolean {
        val last = lastQuotaHitAtMs.get()
        if (last <= 0L) return false
        if (hasQuotaResetDayChanged(last, nowMs)) return false
        return (nowMs - last) in 0L until BACKGROUND_COOLDOWN_MS
    }

    fun lastQuotaHitTimestampMs(): Long = lastQuotaHitAtMs.get()

    fun reset() {
        lastQuotaHitAtMs.set(0L)
        hydratedFromPrefs.set(false)
        missingIndexHitAtMsByScope.clear()
    }
}

