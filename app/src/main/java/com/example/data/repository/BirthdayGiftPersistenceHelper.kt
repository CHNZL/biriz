package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.model.BirthdayGiftClaim
import com.example.data.model.BirthdayGiftEntry
import com.example.data.model.BirthdayGiftScheduleConfig
import com.example.data.model.BirthdayPeerGiftRecord
import com.example.data.model.GiftEventClaim
import com.example.data.model.GiftEventEngine
import com.example.data.model.NotificationType
import com.example.data.model.StarRewardRecord
import com.example.data.model.Student
import com.example.data.model.TeacherGiftTrackingSnapshot
import com.example.util.CloudflarePushRelayHelper
import com.example.util.FirestoreProvider
import com.example.util.FirestoreQuotaGuard
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Doğum Günü Hediyeleri (gizli önceden planlama + günü gelince sürpriz açılış) ve
 * Veli "Yıldızlar -> Hediyelerim" (Gelen & Gönderdiğim Hediyeler) için ULTRA KOTA DOSTU depolama katmanı.
 *
 * Kota Koruması:
 * 1. Sıfır kalıcı Snapshot Listener.
 * 2. Tüm sınıfın doğum günü planı TEK Firestore belgesinde (`gift_event_config/birthdays`) tutulur (30 dk TTL).
 * 3. Öğrenci doğum günü açılımı mevcut `gift_event_claims/bday_{studentId}_{ymd}` belgesinde atomik Transaction ile kaydedilir.
 * 4. Veli "Hediyelerim" sekmesi yalnızca kullanıcı sekmeye dokunduğunda (10 dk TTL) tek seferlik okur.
 */
object BirthdayGiftPersistenceHelper {

    private const val TAG = "BirthdayGiftPersist"
    private const val PREFS_NAME = "biriz_birthday_gift_prefs"
    private const val KEY_BDAY_CFG_PREFIX = "bday_cfg_"
    private const val KEY_BDAY_PENDING_SYNC_PREFIX = "bday_pending_sync_"
    private const val KEY_BDAY_CLAIM_PREFIX = "bday_claim_"
    private const val KEY_BDAY_CLAIM_SYNC_AT_PREFIX = "bday_claim_sync_at_"
    private const val KEY_BDAY_ALL_CLAIMS_PREFIX = "bday_all_claims_"
    private const val KEY_RECEIVED_GIFTS_PREFIX = "recv_gifts_"
    private const val KEY_SENT_CLAIMS_PREFIX = "sent_claims_"
    private const val KEY_BDAY_NOTIFIED_PREFIX = "bday_notified_"
    private const val KEY_SENT_BDAY_PEERS_PREFIX = "sent_bday_peers_"
    private const val KEY_SENT_BDAY_PEERS_SYNC_AT_PREFIX = "sent_bday_peers_sync_at_"
    private const val KEY_UNIFIED_TRACKING_PREFIX = "unified_track_"
    private const val KEY_VERIFIED_BDAY_STAR_IDS_PREFIX = "verified_bday_star_ids_"
    private const val KEY_LAST_BDAY_RECONCILE_AT_PREFIX = "last_bday_reconcile_at_"
    private const val MAX_VERIFIED_BDAY_STAR_IDS = 500

    private const val COLL_CONFIG = "gift_event_config"
    private const val DOC_BIRTHDAYS = "birthdays"
    private const val COLL_CLAIMS = "gift_event_claims"

    const val CONFIG_TTL_MS = 30L * 60_000L
    const val HISTORY_TTL_MS = 30L * 60_000L
    const val TEACHER_REFRESH_COOLDOWN_MS = 3L * 60_000L

    private val lastBdayCfgFetchMs = ConcurrentHashMap<String, Long>()
    private val lastBdayClaimFetchMs = ConcurrentHashMap<String, Long>()
    private val lastTeacherBdayClaimsFetchMs = ConcurrentHashMap<String, Long>()
    private val lastTeacherUnifiedTrackFetchMs = ConcurrentHashMap<String, Long>()
    private val lastSentBdayPeersFetchMs = ConcurrentHashMap<String, Long>()
    private val lastHistoryFetchMs = ConcurrentHashMap<String, Long>()
    private val lastBirthdayStarReconcileMs = ConcurrentHashMap<String, Long>()
    private val prefsLock = Any()
    private val appSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private const val BIRTHDAY_STAR_RECONCILE_COOLDOWN_MS = 6L * 60L * 60_000L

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

    data class BirthdayOpenResult(
        val success: Boolean,
        val claim: BirthdayGiftClaim? = null,
        val alreadyOpened: Boolean = false,
        val message: String = ""
    )

    data class BirthdayPeerSendResult(
        val success: Boolean,
        val record: BirthdayPeerGiftRecord? = null,
        val alreadySent: Boolean = false,
        val message: String = ""
    )

    data class BirthdayStarReconcileResult(
        val recoveredCount: Int = 0,
        val syncedFromCloudCount: Int = 0,
        val alreadyPresentCount: Int = 0,
        val candidateCount: Int = 0,
        val failedCount: Int = 0,
        val errorMessage: String? = null
    ) {
        val totalVisibleRestored: Int get() = recoveredCount + syncedFromCloudCount
        val actuallyRepairedOnServer: Boolean get() = recoveredCount > 0

        fun buildUserFeedbackMessage(): String {
            return when {
                recoveredCount > 0 && syncedFromCloudCount > 0 ->
                    "🎂 $recoveredCount eksik doğum günü hediyesi aktarıldı, $syncedFromCloudCount kayıt buluttan eşitlendi!"
                recoveredCount > 0 ->
                    "🎂 $recoveredCount eksik doğum günü hediyesi yıldız geçmişine aktarıldı!"
                syncedFromCloudCount > 0 ->
                    "⭐ $syncedFromCloudCount doğum günü hediyesi buluttan yıldız geçmişine eşitlendi!"
                failedCount > 0 && errorMessage?.contains("kota", ignoreCase = true) == true ->
                    "⚠️ Günlük bulut kotası dolduğu için aktarım bekliyor. Hiçbir hediye kaybolmadı; kota sıfırlandığında otomatik aktarılacak."
                failedCount > 0 ->
                    "⚠️ Yıldız aktarımı tamamlanamadı: ${errorMessage ?: "Bağlantıyı kontrol edip tekrar deneyin."}"
                !errorMessage.isNullOrBlank() ->
                    "⚠️ $errorMessage"
                else ->
                    "✅ Tüm doğum günü hediyeleri yıldız geçmişinde zaten mevcut."
            }
        }
    }

    private fun getFirestore(context: Context): FirebaseFirestore? {
        return try {
            FirestoreProvider.get(context)
        } catch (_: Exception) {
            null
        }
    }

    private fun shouldFetch(lastMs: Long, nowMs: Long, ttlMs: Long): Boolean {
        if (lastMs <= 0L || nowMs < lastMs) return true
        return (nowMs - lastMs) >= ttlMs.coerceAtLeast(0L)
    }

    // =========================================================================
    // 1. Doğum Günü Planı (Tek Belge: gift_event_config/birthdays)
    // =========================================================================

    fun loadBirthdayConfigLocal(context: Context, classId: String): BirthdayGiftScheduleConfig? {
        if (classId.isBlank() || classId == "default") return null
        return synchronized(prefsLock) {
            try {
                val raw = context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString("$KEY_BDAY_CFG_PREFIX$classId", null)
                    ?: return@synchronized null
                parseBirthdayConfigFromJson(JSONObject(raw))
            } catch (_: Exception) {
                null
            }
        }
    }

    fun saveBirthdayConfigLocal(context: Context, classId: String, config: BirthdayGiftScheduleConfig) {
        if (classId.isBlank() || classId == "default") return
        synchronized(prefsLock) {
            try {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString("$KEY_BDAY_CFG_PREFIX$classId", birthdayConfigToJson(config).toString())
                    .apply()
            } catch (_: Exception) {
            }
        }
    }

    fun hasPendingBirthdayConfigSync(context: Context, classId: String): Boolean {
        if (classId.isBlank() || classId == "default") return false
        return synchronized(prefsLock) {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean("$KEY_BDAY_PENDING_SYNC_PREFIX$classId", false)
        }
    }

    private fun setPendingBirthdayConfigSync(context: Context, classId: String, pending: Boolean) {
        if (classId.isBlank() || classId == "default") return
        synchronized(prefsLock) {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("$KEY_BDAY_PENDING_SYNC_PREFIX$classId", pending)
                .apply()
        }
    }

    /**
     * Uzak sunucu anlık görüntüsü ile yerel önbellek arasında hangisinin korunacağını belirler.
     * Yerelde henüz buluta gönderilmemiş bir değişiklik varsa veya yerel timestamp daha yeniyse
     * sunucudan gelen eski kayıt yerel planı ASLA ezmez.
     */
    fun chooseAuthoritativeBirthdayConfig(
        local: BirthdayGiftScheduleConfig?,
        remote: BirthdayGiftScheduleConfig?,
        hasPendingLocalSync: Boolean
    ): BirthdayGiftScheduleConfig? {
        if (remote == null) return local
        if (local == null) return remote
        if (hasPendingLocalSync && local.updatedAt >= remote.updatedAt) return local
        if (local.updatedAt > remote.updatedAt) return local
        return remote
    }

    private fun stampMonotonicConfig(
        context: Context,
        classId: String,
        config: BirthdayGiftScheduleConfig
    ): BirthdayGiftScheduleConfig {
        val prevLocalTs = loadBirthdayConfigLocal(context, classId)?.updatedAt ?: 0L
        val nextTs = maxOf(System.currentTimeMillis(), maxOf(config.updatedAt, prevLocalTs + 1L))
        return config.copy(updatedAt = nextTs)
    }

    private suspend fun writeBirthdayConfigToFirestoreOnly(
        appCtx: Context,
        classId: String,
        stamped: BirthdayGiftScheduleConfig
    ): Boolean = withContext(NonCancellable + Dispatchers.IO) {
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return@withContext false
        val db = getFirestore(appCtx) ?: return@withContext false
        try {
            val completed = withTimeoutOrNull(8000L) {
                // SetOptions.merge() kullanılmaz; silinen öğrenci girdilerinin de bulutta silinmesi gerekir.
                db.collection("classrooms").document(classId)
                    .collection(COLL_CONFIG).document(DOC_BIRTHDAYS)
                    .set(birthdayConfigToFirestoreMap(stamped))
                    .await()
                true
            } ?: false
            if (completed) {
                val currentLocalTs = loadBirthdayConfigLocal(appCtx, classId)?.updatedAt ?: 0L
                if (currentLocalTs <= stamped.updatedAt) {
                    setPendingBirthdayConfigSync(appCtx, classId, false)
                }
                val savedAt = System.currentTimeMillis()
                lastBdayCfgFetchMs[classId] = savedAt
                com.example.util.ClassActivityPulseHelper.markActivity(
                    appCtx, classId, com.example.util.ActivityPulseDomain.BIRTHDAY_GIFT
                )
                com.example.util.ClassActivityPulseHelper.recordDomainSynced(
                    appCtx, classId, com.example.util.ActivityPulseDomain.BIRTHDAY_GIFT, 0L, savedAt
                )
            }
            completed
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "bday_save:$classId", classId, "gift_event")
            } else {
                Log.w(TAG, "writeBirthdayConfigToFirestoreOnly hatası: ${e.message}")
            }
            false
        }
    }

    /**
     * Doğum günü planını anında yerelde kaydeder ve sekme/ekran kapansa bile
     * iptal edilmeyen uygulama kapsamı içinde buluta yazar.
     */
    fun scheduleBirthdayConfigSave(
        context: Context,
        classId: String,
        config: BirthdayGiftScheduleConfig,
        onFinished: ((Boolean) -> Unit)? = null
    ): BirthdayGiftScheduleConfig {
        if (classId.isBlank() || classId == "default") {
            onFinished?.invoke(false)
            return config
        }
        val appCtx = context.applicationContext ?: context
        val stamped = stampMonotonicConfig(appCtx, classId, config)
        saveBirthdayConfigLocal(appCtx, classId, stamped)
        setPendingBirthdayConfigSync(appCtx, classId, true)
        appSyncScope.launch {
            val ok = writeBirthdayConfigToFirestoreOnly(appCtx, classId, stamped)
            if (onFinished != null) {
                withContext(Dispatchers.Main) { onFinished(ok) }
            }
        }
        return stamped
    }

    suspend fun fetchBirthdayConfigIfStale(
        context: Context,
        classId: String,
        force: Boolean = false,
        ttlMs: Long = CONFIG_TTL_MS
    ): BirthdayGiftScheduleConfig? {
        if (classId.isBlank() || classId == "default") return null
        val appCtx = context.applicationContext ?: context
        var local = loadBirthdayConfigLocal(appCtx, classId)
        if (hasPendingBirthdayConfigSync(appCtx, classId) && local != null) {
            writeBirthdayConfigToFirestoreOnly(appCtx, classId, local)
            local = loadBirthdayConfigLocal(appCtx, classId)
        }
        val nowMs = System.currentTimeMillis()
        val (lastDomainTs, persistedSyncAt) = com.example.util.ClassActivityPulseHelper.getDomainSyncState(
            appCtx, classId, com.example.util.ActivityPulseDomain.BIRTHDAY_GIFT
        )
        val effectiveLastMs = maxOf(lastBdayCfgFetchMs[classId] ?: 0L, persistedSyncAt)
        val pulse = if (force) null else com.example.util.ClassActivityPulseHelper.fetchActivityPulseCached(appCtx, classId)
        val shouldFetchNow = com.example.util.ClassActivityPulseHelper.shouldFetchWithPulseAndTtl(
            pulse = pulse,
            domain = com.example.util.ActivityPulseDomain.BIRTHDAY_GIFT,
            lastSyncedDomainTs = lastDomainTs,
            lastLocalSyncAtMs = effectiveLastMs,
            hasLocalData = local != null,
            nowMs = nowMs,
            fallbackTtlMs = ttlMs,
            force = force
        )
        if (!shouldFetchNow) {
            return local
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return local
        val db = getFirestore(appCtx) ?: return local
        val pulseDomainTs = pulse?.timestampFor(com.example.util.ActivityPulseDomain.BIRTHDAY_GIFT) ?: 0L

        return try {
            val snap = db.collection("classrooms").document(classId)
                .collection(COLL_CONFIG).document(DOC_BIRTHDAYS)
                .get()
                .await()
            val syncedAt = System.currentTimeMillis()
            lastBdayCfgFetchMs[classId] = syncedAt
            com.example.util.ClassActivityPulseHelper.recordDomainSynced(
                appCtx, classId, com.example.util.ActivityPulseDomain.BIRTHDAY_GIFT, pulseDomainTs, syncedAt
            )
            if (!snap.exists()) return local
            val parsed = parseBirthdayConfigFromSnapshot(snap)
            val chosen = chooseAuthoritativeBirthdayConfig(
                local = local,
                remote = parsed,
                hasPendingLocalSync = hasPendingBirthdayConfigSync(appCtx, classId)
            )
            if (chosen != null && chosen == parsed && chosen != local) {
                saveBirthdayConfigLocal(appCtx, classId, chosen)
                setPendingBirthdayConfigSync(appCtx, classId, false)
            }
            chosen
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "bday_cfg:$classId", classId, "gift_event")
            } else {
                Log.w(TAG, "fetchBirthdayConfigIfStale hatası: ${e.message}")
            }
            local
        }
    }

    suspend fun saveBirthdayConfig(
        context: Context,
        classId: String,
        config: BirthdayGiftScheduleConfig
    ): Boolean {
        if (classId.isBlank() || classId == "default") return false
        val appCtx = context.applicationContext ?: context
        val stamped = stampMonotonicConfig(appCtx, classId, config)
        saveBirthdayConfigLocal(appCtx, classId, stamped)
        setPendingBirthdayConfigSync(appCtx, classId, true)
        return writeBirthdayConfigToFirestoreOnly(appCtx, classId, stamped)
    }

    // =========================================================================
    // 2. Doğum Günü Hediye Açılımı (Atomik & Çift Açılıma Karşı Korumalı)
    // =========================================================================

    fun loadBirthdayClaimLocal(
        context: Context,
        classId: String,
        studentId: String,
        scheduledDateYmd: String
    ): BirthdayGiftClaim? {
        if (classId.isBlank() || studentId.isBlank() || scheduledDateYmd.isBlank()) return null
        return synchronized(prefsLock) {
            try {
                val key = "$KEY_BDAY_CLAIM_PREFIX${classId}_${studentId}_$scheduledDateYmd"
                val raw = context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString(key, null)
                    ?: return@synchronized null
                parseBirthdayClaimFromJson(JSONObject(raw))
            } catch (_: Exception) {
                null
            }
        }
    }

    fun saveBirthdayClaimLocal(context: Context, classId: String, claim: BirthdayGiftClaim) {
        if (classId.isBlank() || claim.studentId.isBlank() || claim.scheduledDateYmd.isBlank()) return
        synchronized(prefsLock) {
            try {
                val key = "$KEY_BDAY_CLAIM_PREFIX${classId}_${claim.studentId}_${claim.scheduledDateYmd}"
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(key, birthdayClaimToJson(claim).toString())
                    .apply()
            } catch (_: Exception) {
            }
        }
    }

    fun hasNotifiedBirthdayLocally(context: Context, classId: String, studentId: String, ymd: String): Boolean {
        if (classId.isBlank() || studentId.isBlank() || ymd.isBlank()) return true
        return synchronized(prefsLock) {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean("$KEY_BDAY_NOTIFIED_PREFIX${classId}_${studentId}_$ymd", false)
        }
    }

    fun markBirthdayNotifiedLocally(context: Context, classId: String, studentId: String, ymd: String) {
        if (classId.isBlank() || studentId.isBlank() || ymd.isBlank()) return
        synchronized(prefsLock) {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("$KEY_BDAY_NOTIFIED_PREFIX${classId}_${studentId}_$ymd", true)
                .apply()
        }
    }

    private fun loadBdayClaimLastSyncAtMs(context: Context, cacheKey: String): Long {
        if (cacheKey.isBlank()) return 0L
        return synchronized(prefsLock) {
            try {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getLong("$KEY_BDAY_CLAIM_SYNC_AT_PREFIX$cacheKey", 0L)
            } catch (_: Exception) {
                0L
            }
        }
    }

    private fun saveBdayClaimLastSyncAtMs(context: Context, cacheKey: String, syncedAtMs: Long) {
        if (cacheKey.isBlank()) return
        synchronized(prefsLock) {
            try {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putLong("$KEY_BDAY_CLAIM_SYNC_AT_PREFIX$cacheKey", syncedAtMs)
                    .apply()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun fetchBirthdayClaimIfStale(
        context: Context,
        classId: String,
        studentId: String,
        scheduledDateYmd: String,
        force: Boolean = false
    ): BirthdayGiftClaim? {
        if (classId.isBlank() || studentId.isBlank() || scheduledDateYmd.isBlank()) return null
        val appCtx = context.applicationContext ?: context
        val local = loadBirthdayClaimLocal(appCtx, classId, studentId, scheduledDateYmd)
        if (local?.isOpened == true && !force) return local
        val cacheKey = "${classId}_${studentId}_$scheduledDateYmd"
        val nowMs = System.currentTimeMillis()
        val lastSyncMs = maxOf(
            lastBdayClaimFetchMs[cacheKey] ?: 0L,
            loadBdayClaimLastSyncAtMs(appCtx, cacheKey)
        )
        if (!force && !shouldFetch(lastSyncMs, nowMs, HISTORY_TTL_MS)) {
            lastBdayClaimFetchMs[cacheKey] = lastSyncMs
            return local
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return local
        val db = getFirestore(appCtx) ?: return local

        val docId = GiftEventEngine.birthdayClaimDocId(studentId, scheduledDateYmd)
        return try {
            val docRef = db.collection("classrooms").document(classId)
                .collection(COLL_CLAIMS).document(docId)
            val snap = if (force || local?.isOpened != true) {
                try {
                    docRef.get(Source.SERVER).await()
                } catch (serverErr: Exception) {
                    if (serverErr is CancellationException) throw serverErr
                    if (FirestoreQuotaGuard.isQuotaExceededError(serverErr)) throw serverErr
                    docRef.get().await()
                }
            } else {
                docRef.get().await()
            }
            val syncedNow = System.currentTimeMillis()
            lastBdayClaimFetchMs[cacheKey] = syncedNow
            saveBdayClaimLastSyncAtMs(appCtx, cacheKey, syncedNow)
            if (!snap.exists()) return local
            val parsed = parseBirthdayClaimFromSnapshot(snap)
            if (parsed != null) {
                saveBirthdayClaimLocal(appCtx, classId, parsed)
                parsed
            } else {
                local
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "bday_claim:$cacheKey", classId, "gift_event")
            }
            local
        }
    }

    fun loadAllBirthdayClaimsLocal(context: Context, classId: String): List<BirthdayGiftClaim> {
        if (classId.isBlank()) return emptyList()
        return synchronized(prefsLock) {
            try {
                val raw = context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString("$KEY_BDAY_ALL_CLAIMS_PREFIX$classId", null)
                    ?: return@synchronized emptyList()
                val arr = JSONArray(raw)
                val list = mutableListOf<BirthdayGiftClaim>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { parseBirthdayClaimFromJson(it)?.let(list::add) }
                }
                list
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    private fun saveAllBirthdayClaimsLocal(context: Context, classId: String, claims: List<BirthdayGiftClaim>) {
        if (classId.isBlank()) return
        synchronized(prefsLock) {
            try {
                val arr = JSONArray()
                claims.forEach { arr.put(birthdayClaimToJson(it)) }
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString("$KEY_BDAY_ALL_CLAIMS_PREFIX$classId", arr.toString())
                    .apply()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun fetchAllBirthdayClaimsForTeacher(
        context: Context,
        classId: String,
        force: Boolean = false
    ): List<BirthdayGiftClaim> {
        if (classId.isBlank() || classId == "default") return emptyList()
        val appCtx = context.applicationContext ?: context
        val local = loadAllBirthdayClaimsLocal(appCtx, classId)
        val nowMs = System.currentTimeMillis()
        if (!force && !shouldFetch(lastTeacherBdayClaimsFetchMs[classId] ?: 0L, nowMs, TEACHER_REFRESH_COOLDOWN_MS)) {
            return local
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return local
        val db = getFirestore(appCtx) ?: return local

        return try {
            val snap = db.collection("classrooms").document(classId)
                .collection(COLL_CLAIMS)
                .whereEqualTo("claimType", "birthday")
                .get()
                .await()
            lastTeacherBdayClaimsFetchMs[classId] = System.currentTimeMillis()
            val list = snap.documents.mapNotNull { parseBirthdayClaimFromSnapshot(it) }
            saveAllBirthdayClaimsLocal(appCtx, classId, list)
            list
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "bday_tclaims:$classId", classId, "gift_event")
            }
            local
        }
    }

    /**
     * Öğretmen Birleşik Takip Merkezi için TEK Firestore koleksiyon okuması (`gift_event_claims`).
     * Tüm özel gün etkinlikleri (aktif + geçmiş turlar), öğretmen doğum günü açılışları ve
     * arkadaş doğum günü hediyeleşmelerini 30 sn soğuma koruması ve yerel önbellekle getirir.
     */
    fun loadTeacherTrackingSnapshotLocal(context: Context, classId: String): TeacherGiftTrackingSnapshot {
        if (classId.isBlank() || classId == "default") return TeacherGiftTrackingSnapshot()
        return synchronized(prefsLock) {
            try {
                val raw = context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString("$KEY_UNIFIED_TRACKING_PREFIX$classId", null)
                    ?: return@synchronized TeacherGiftTrackingSnapshot(
                        birthdayClaims = loadAllBirthdayClaimsLocal(context, classId)
                    )
                val obj = JSONObject(raw)
                val byCampaign = mutableMapOf<String, List<GiftEventClaim>>()
                val campObj = obj.optJSONObject("campaigns")
                if (campObj != null) {
                    val keys = campObj.keys()
                    while (keys.hasNext()) {
                        val cid = keys.next()
                        val arr = campObj.optJSONArray(cid) ?: continue
                        val list = mutableListOf<GiftEventClaim>()
                        for (i in 0 until arr.length()) {
                            arr.optJSONObject(i)?.let {
                                GiftEventPersistenceHelper.parseClaimJsonPublic(it)?.let(list::add)
                            }
                        }
                        if (cid.isNotBlank()) byCampaign[cid] = list
                    }
                }
                val bdayClaims = mutableListOf<BirthdayGiftClaim>()
                val bdayArr = obj.optJSONArray("birthdayClaims")
                if (bdayArr != null) {
                    for (i in 0 until bdayArr.length()) {
                        bdayArr.optJSONObject(i)?.let { parseBirthdayClaimFromJson(it)?.let(bdayClaims::add) }
                    }
                }
                val peerGifts = mutableListOf<BirthdayPeerGiftRecord>()
                val peerArr = obj.optJSONArray("birthdayPeerGifts")
                if (peerArr != null) {
                    for (i in 0 until peerArr.length()) {
                        peerArr.optJSONObject(i)?.let { parseBirthdayPeerGiftFromJson(it)?.let(peerGifts::add) }
                    }
                }
                TeacherGiftTrackingSnapshot(
                    campaignClaimsById = byCampaign,
                    birthdayClaims = bdayClaims,
                    birthdayPeerGifts = peerGifts.sortedByDescending { it.sentAt }
                )
            } catch (_: Exception) {
                TeacherGiftTrackingSnapshot(birthdayClaims = loadAllBirthdayClaimsLocal(context, classId))
            }
        }
    }

    private fun saveTeacherTrackingSnapshotLocal(
        context: Context,
        classId: String,
        snapshot: TeacherGiftTrackingSnapshot
    ) {
        if (classId.isBlank() || classId == "default") return
        synchronized(prefsLock) {
            try {
                val root = JSONObject()
                val campObj = JSONObject()
                snapshot.campaignClaimsById.forEach { (cid, list) ->
                    val arr = JSONArray()
                    list.forEach { arr.put(GiftEventPersistenceHelper.claimToJsonPublic(it)) }
                    campObj.put(cid, arr)
                }
                root.put("campaigns", campObj)
                val bdayArr = JSONArray()
                snapshot.birthdayClaims.forEach { bdayArr.put(birthdayClaimToJson(it)) }
                root.put("birthdayClaims", bdayArr)
                val peerArr = JSONArray()
                snapshot.birthdayPeerGifts.forEach { peerArr.put(birthdayPeerGiftToJson(it)) }
                root.put("birthdayPeerGifts", peerArr)

                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString("$KEY_UNIFIED_TRACKING_PREFIX$classId", root.toString())
                    .apply()
            } catch (_: Exception) {
            }
        }
        saveAllBirthdayClaimsLocal(context, classId, snapshot.birthdayClaims)
    }

    suspend fun fetchUnifiedTeacherGiftTracking(
        context: Context,
        classId: String,
        force: Boolean = false,
        ignoreCooldown: Boolean = false
    ): TeacherGiftTrackingSnapshot {
        if (classId.isBlank() || classId == "default") return TeacherGiftTrackingSnapshot()
        val appCtx = context.applicationContext ?: context
        val local = loadTeacherTrackingSnapshotLocal(appCtx, classId)
        val nowMs = System.currentTimeMillis()
        if (!force && !shouldFetch(lastTeacherUnifiedTrackFetchMs[classId] ?: 0L, nowMs, TEACHER_REFRESH_COOLDOWN_MS)) {
            return local
        }
        if (!ignoreCooldown && FirestoreQuotaGuard.isForegroundCoolingDown()) return local
        val db = getFirestore(appCtx) ?: return local

        return try {
            val collRef = db.collection("classrooms").document(classId).collection(COLL_CLAIMS)
            val snap = if (force) {
                try {
                    collRef.get(Source.SERVER).await()
                } catch (serverErr: Exception) {
                    if (serverErr is CancellationException) throw serverErr
                    if (FirestoreQuotaGuard.isQuotaExceededError(serverErr)) throw serverErr
                    collRef.get().await()
                }
            } else {
                collRef.get().await()
            }
            lastTeacherUnifiedTrackFetchMs[classId] = System.currentTimeMillis()
            lastTeacherBdayClaimsFetchMs[classId] = System.currentTimeMillis()

            val byCampaign = mutableMapOf<String, MutableList<GiftEventClaim>>()
            val bdayClaims = mutableListOf<BirthdayGiftClaim>()
            val peerGifts = mutableListOf<BirthdayPeerGiftRecord>()

            snap.documents.forEach { doc ->
                when (doc.getString("claimType")) {
                    "birthday" -> parseBirthdayClaimFromSnapshot(doc)?.let(bdayClaims::add)
                    "birthday_peer" -> parseBirthdayPeerGiftFromSnapshot(doc)?.let(peerGifts::add)
                    else -> {
                        val claim = GiftEventPersistenceHelper.parseClaimSnapshotPublic(doc)
                        if (claim != null && claim.campaignId.isNotBlank()) {
                            byCampaign.getOrPut(claim.campaignId) { mutableListOf() }.add(claim)
                        }
                    }
                }
            }

            val snapshot = TeacherGiftTrackingSnapshot(
                campaignClaimsById = byCampaign.mapValues { it.value.toList() },
                birthdayClaims = bdayClaims,
                birthdayPeerGifts = peerGifts.sortedByDescending { it.sentAt }
            )
            saveTeacherTrackingSnapshotLocal(appCtx, classId, snapshot)
            snapshot
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "unified_track:$classId", classId, "gift_event")
            } else {
                Log.w(TAG, "fetchUnifiedTeacherGiftTracking hatası: ${e.message}")
            }
            local
        }
    }

    /**
     * Doğum günü tarihi GELMİŞ fakat hediyesini henüz açmamış öğrencilerin velilerine
     * sıfır Firestore maliyetli nazik hatırlatma bildirimi gönderir.
     * Tarihi henüz gelmemiş gizli doğum günleri için asla çağrılmamalıdır.
     */
    fun sendBirthdayReminderPush(
        classId: String,
        targetStudentIds: List<String>
    ): Int {
        val cleanIds = targetStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (classId.isBlank() || cleanIds.isEmpty()) return 0
        CloudflarePushRelayHelper.notifyPush(
            classId = classId,
            targetRole = "parent",
            targetStudentIds = cleanIds,
            title = "🎂 Doğum Günü Sürprizin Seni Bekliyor!",
            body = "Öğretmeninden sana özel sürpriz doğum günü hediyen hazır! Uygulamayı açıp mumları üfle ve yıldızlarını al.",
            type = NotificationType.STAR_REWARD,
            notifId = "bday_rem_${System.currentTimeMillis() / 60_000L}",
            targetSubPage = "BIRTHDAY_GIFT",
            targetId = if (cleanIds.size == 1) cleanIds.first() else ""
        )
        return cleanIds.size
    }

    suspend fun openBirthdayGiftAtomic(
        context: Context,
        classId: String,
        student: Student,
        entry: BirthdayGiftEntry
    ): BirthdayOpenResult {
        if (classId.isBlank() || student.id.isBlank() || !entry.isScheduled) {
            return BirthdayOpenResult(false, message = "Doğum günü hediyesi bilgisi geçersiz.")
        }
        val appCtx = context.applicationContext ?: context
        val db = getFirestore(appCtx)
            ?: return BirthdayOpenResult(false, message = "Bulut bağlantısı şu an kullanılamıyor.")

        val docId = GiftEventEngine.birthdayClaimDocId(student.id, entry.scheduledDateYmd)
        val claimRef = db.collection("classrooms").document(classId)
            .collection(COLL_CLAIMS).document(docId)
        val starDocId = GiftEventEngine.birthdayStarRecordId(student.id, entry.scheduledDateYmd)
        val starRef = db.collection("classrooms").document(classId)
            .collection("stars").document(starDocId)
        val studentSummaryRef = db.collection("classrooms").document(classId)
            .collection(StarRewardPersistenceHelper.STUDENT_STAR_SUMMARIES_COLLECTION)
            .document(student.id)
        val nowMs = System.currentTimeMillis()
        val targetStars = entry.starCount.coerceIn(1, 500)

        data class BirthdayOpenTxOutcome(
            val claim: BirthdayGiftClaim,
            val wasAlreadyOpened: Boolean,
            val starRecord: StarRewardRecord,
            val starWrittenInTx: Boolean,
            val updatedStudentSummary: StudentStarSummary? = null
        )

        return try {
            val txResult = db.runTransaction { tx ->
                val existing = tx.get(claimRef)
                val existingStar = tx.get(starRef)
                val summarySnap = tx.get(studentSummaryRef)
                val parsedSummary = if (summarySnap.exists() &&
                    summarySnap.getBoolean("initializedByTeacher") == true
                ) {
                    StarRewardPersistenceHelper.parseStudentStarSummaryFromDoc(summarySnap, classId)
                } else {
                    null
                }
                if (existing.exists()) {
                    val parsed = parseBirthdayClaimFromSnapshot(existing)
                    if (parsed != null && parsed.isOpened) {
                        val healedStar = GiftEventEngine.buildBirthdayGiftStarRecord(
                            classId = classId,
                            student = student,
                            entry = entry.copy(starCount = parsed.awardedStars),
                            timestampMs = parsed.openedAt.takeIf { it > 0L } ?: nowMs
                        )
                        var healedWritten = false
                        var updatedSummary: StudentStarSummary? = null
                        if (!existingStar.exists()) {
                            tx.set(
                                starRef,
                                StarRewardPersistenceHelper.buildStarRecordFirestoreMap(classId, healedStar)
                            )
                            healedWritten = true
                            if (parsedSummary != null) {
                                val next = StarRewardPersistenceHelper.applyIdempotentStarDeltaToSummary(
                                    parsedSummary,
                                    listOf(healedStar),
                                    nowMs
                                )
                                if (next != parsedSummary) {
                                    tx.set(
                                        studentSummaryRef,
                                        StarRewardPersistenceHelper.buildStudentStarSummaryFirestoreMap(classId, next)
                                    )
                                }
                                updatedSummary = next
                            }
                        }
                        return@runTransaction BirthdayOpenTxOutcome(parsed, true, healedStar, healedWritten, updatedSummary)
                    }
                }
                val fresh = BirthdayGiftClaim(
                    id = docId,
                    studentId = student.id,
                    studentName = student.fullName,
                    scheduledDateYmd = entry.scheduledDateYmd,
                    awardedStars = targetStars,
                    openedAt = nowMs
                )
                val starRec = GiftEventEngine.buildBirthdayGiftStarRecord(
                    classId = classId,
                    student = student,
                    entry = entry.copy(starCount = fresh.awardedStars),
                    timestampMs = fresh.openedAt
                )
                val updatedSummary = if (parsedSummary != null) {
                    val next = StarRewardPersistenceHelper.applyIdempotentStarDeltaToSummary(
                        parsedSummary,
                        listOf(starRec),
                        nowMs
                    )
                    if (next != parsedSummary) {
                        tx.set(
                            studentSummaryRef,
                            StarRewardPersistenceHelper.buildStudentStarSummaryFirestoreMap(classId, next)
                        )
                    }
                    next
                } else {
                    null
                }
                tx.set(claimRef, birthdayClaimToFirestoreMap(fresh))
                tx.set(starRef, StarRewardPersistenceHelper.buildStarRecordFirestoreMap(classId, starRec))
                BirthdayOpenTxOutcome(fresh, false, starRec, true, updatedSummary)
            }.await()

            val claim = txResult.claim
            val wasAlreadyOpened = txResult.wasAlreadyOpened
            val starRec = txResult.starRecord
            saveBirthdayClaimLocal(appCtx, classId, claim)
            lastBdayClaimFetchMs["${classId}_${student.id}_${entry.scheduledDateYmd}"] = System.currentTimeMillis()
            txResult.updatedStudentSummary?.let {
                StarRewardPersistenceHelper.saveStudentStarSummaryLocal(appCtx, classId, it)
            }

            if (txResult.starWrittenInTx) {
                StarRewardPersistenceHelper.recordUploadedStarRecordsLocallyAndSyncSummariesAwait(
                    context = appCtx,
                    classId = classId,
                    uploadedRecords = listOf(starRec),
                    alreadySyncedStudentSummaries = txResult.updatedStudentSummary?.let { mapOf(it.studentId to it) } ?: emptyMap()
                )
            } else {
                StarRewardPersistenceHelper.mergeExistingCloudStarRecordsLocally(
                    context = appCtx,
                    classId = classId,
                    cloudRecords = listOf(starRec)
                )
            }

            BirthdayOpenResult(
                success = true,
                claim = claim,
                alreadyOpened = wasAlreadyOpened,
                message = if (wasAlreadyOpened) {
                    "Doğum günü hediyen (+${claim.awardedStars} ⭐) başka bir cihazdan/veliden zaten açılmıştı!"
                } else {
                    "İyi ki doğdun! +${claim.awardedStars} ⭐ yıldız hanene eklendi!"
                }
            )
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "bday_open:$docId", classId, "gift_event")
            }
            BirthdayOpenResult(false, message = "Hediye açılırken bağlantı hatası oluştu, tekrar deneyebilirsin.")
        }
    }

    // =========================================================================
    // 2b. Arkadaş Doğum Günü Hediyeleşmesi (Kendi Yıldızlarından Max 50, 7 Gün, 1 Kez)
    // =========================================================================

    fun loadCachedSentBirthdayPeerGifts(
        context: Context,
        classId: String,
        senderId: String
    ): List<BirthdayPeerGiftRecord> {
        if (classId.isBlank() || senderId.isBlank()) return emptyList()
        return synchronized(prefsLock) {
            try {
                val raw = context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString("$KEY_SENT_BDAY_PEERS_PREFIX${classId}_$senderId", null)
                    ?: return@synchronized emptyList()
                val arr = JSONArray(raw)
                val out = mutableListOf<BirthdayPeerGiftRecord>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { obj ->
                        parseBirthdayPeerGiftFromJson(obj)?.let(out::add)
                    }
                }
                out.sortedByDescending { it.sentAt }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    private fun saveCachedSentBirthdayPeerGifts(
        context: Context,
        classId: String,
        senderId: String,
        records: List<BirthdayPeerGiftRecord>
    ) {
        if (classId.isBlank() || senderId.isBlank()) return
        synchronized(prefsLock) {
            try {
                val arr = JSONArray()
                records.distinctBy { it.id }.forEach { arr.put(birthdayPeerGiftToJson(it)) }
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString("$KEY_SENT_BDAY_PEERS_PREFIX${classId}_$senderId", arr.toString())
                    .apply()
            } catch (_: Exception) {
            }
        }
    }

    private fun loadSentBdayPeersLastSyncAtMs(context: Context, classId: String, senderId: String): Long {
        if (classId.isBlank() || senderId.isBlank()) return 0L
        return synchronized(prefsLock) {
            try {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getLong("$KEY_SENT_BDAY_PEERS_SYNC_AT_PREFIX${classId}_$senderId", 0L)
            } catch (_: Exception) {
                0L
            }
        }
    }

    private fun saveSentBdayPeersLastSyncAtMs(
        context: Context,
        classId: String,
        senderId: String,
        syncedAtMs: Long = System.currentTimeMillis()
    ) {
        if (classId.isBlank() || senderId.isBlank()) return
        synchronized(prefsLock) {
            try {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putLong("$KEY_SENT_BDAY_PEERS_SYNC_AT_PREFIX${classId}_$senderId", syncedAtMs)
                    .apply()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun fetchSentBirthdayPeerGiftsIfStale(
        context: Context,
        classId: String,
        senderId: String,
        force: Boolean = false
    ): List<BirthdayPeerGiftRecord> {
        if (classId.isBlank() || senderId.isBlank()) return emptyList()
        val appCtx = context.applicationContext ?: context
        val local = loadCachedSentBirthdayPeerGifts(appCtx, classId, senderId)
        val cacheKey = "${classId}_$senderId"
        val nowMs = System.currentTimeMillis()
        val lastSyncedAt = maxOf(
            lastSentBdayPeersFetchMs[cacheKey] ?: 0L,
            loadSentBdayPeersLastSyncAtMs(appCtx, classId, senderId)
        )
        if (!force && !shouldFetch(lastSyncedAt, nowMs, HISTORY_TTL_MS)) {
            lastSentBdayPeersFetchMs[cacheKey] = lastSyncedAt
            return local
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return local
        val db = getFirestore(appCtx) ?: return local

        return try {
            val snap = db.collection("classrooms").document(classId)
                .collection(COLL_CLAIMS)
                .whereEqualTo("senderId", senderId)
                .get()
                .await()
            val syncedNow = System.currentTimeMillis()
            lastSentBdayPeersFetchMs[cacheKey] = syncedNow
            saveSentBdayPeersLastSyncAtMs(appCtx, classId, senderId, syncedNow)
            val list = snap.documents.mapNotNull { doc ->
                if (doc.getString("claimType") != "birthday_peer") return@mapNotNull null
                parseBirthdayPeerGiftFromSnapshot(doc)
            }.sortedByDescending { it.sentAt }
            saveCachedSentBirthdayPeerGifts(appCtx, classId, senderId, list)
            list
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "bday_peer_list:$cacheKey", classId, "gift_event")
            } else {
                Log.w(TAG, "fetchSentBirthdayPeerGiftsIfStale hatası: ${e.message}")
            }
            local
        }
    }

    /**
     * Tek bir arkadaş doğum günü hediye belgesini sunucudan (`Source.SERVER` öncelikli) sorgular;
     * aynı öğrenciye bağlı diğer veli/cihaz daha önce gönderdiyse anında yerelde eşitler.
     */
    suspend fun fetchSingleBirthdayPeerGiftFromServer(
        context: Context,
        classId: String,
        scheduledDateYmd: String,
        recipientId: String,
        senderId: String
    ): BirthdayPeerGiftRecord? {
        if (classId.isBlank() || scheduledDateYmd.isBlank() || recipientId.isBlank() || senderId.isBlank()) {
            return null
        }
        val appCtx = context.applicationContext ?: context
        val docId = GiftEventEngine.birthdayPeerClaimDocId(scheduledDateYmd, recipientId, senderId)
        val local = loadCachedSentBirthdayPeerGifts(appCtx, classId, senderId).firstOrNull { it.id == docId }
        if (local != null) return local
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return null
        val db = getFirestore(appCtx) ?: return null

        return try {
            val docRef = db.collection("classrooms").document(classId)
                .collection(COLL_CLAIMS).document(docId)
            val snap = try {
                docRef.get(Source.SERVER).await()
            } catch (serverErr: Exception) {
                if (serverErr is CancellationException) throw serverErr
                if (FirestoreQuotaGuard.isQuotaExceededError(serverErr)) throw serverErr
                docRef.get().await()
            }
            if (!snap.exists()) return null
            val parsed = parseBirthdayPeerGiftFromSnapshot(snap) ?: return null
            val merged = (listOf(parsed) + loadCachedSentBirthdayPeerGifts(appCtx, classId, senderId))
                .distinctBy { it.id }
                .sortedByDescending { it.sentAt }
            saveCachedSentBirthdayPeerGifts(appCtx, classId, senderId, merged)
            parsed
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "bday_peer_single:$docId", classId, "gift_event")
            }
            null
        }
    }

    suspend fun sendBirthdayPeerGiftAtomic(
        context: Context,
        classId: String,
        scheduleConfig: BirthdayGiftScheduleConfig,
        entry: BirthdayGiftEntry,
        sender: Student,
        recipient: Student,
        currentAvailableStars: Int,
        amount: Int,
        wishNote: String
    ): BirthdayPeerSendResult {
        val localValidationError = GiftEventEngine.validateBirthdayPeerGiftSend(
            senderId = sender.id,
            recipientId = recipient.id,
            senderAvailableStars = currentAvailableStars,
            amount = amount,
            maxAllowedPerFriend = scheduleConfig.maxPeerGiftStars,
            alreadySent = false,
            entry = entry,
            scheduleConfig = scheduleConfig
        )
        if (localValidationError != null) {
            return BirthdayPeerSendResult(false, message = localValidationError)
        }
        val appCtx = context.applicationContext ?: context
        val db = getFirestore(appCtx)
            ?: return BirthdayPeerSendResult(false, message = "Bulut bağlantısı şu an kullanılamıyor.")

        val docId = GiftEventEngine.birthdayPeerClaimDocId(entry.scheduledDateYmd, recipient.id, sender.id)
        val claimRef = db.collection("classrooms").document(classId)
            .collection(COLL_CLAIMS).document(docId)
        val starsColl = db.collection("classrooms").document(classId).collection("stars")
        val creditStarId = GiftEventEngine.birthdayPeerRecipientStarId(entry.scheduledDateYmd, recipient.id, sender.id)
        val debitStarId = GiftEventEngine.birthdayPeerSenderSpendStarId(entry.scheduledDateYmd, recipient.id, sender.id)
        val creditStarRef = starsColl.document(creditStarId)
        val debitStarRef = starsColl.document(debitStarId)
        val senderSummaryRef = db.collection("classrooms").document(classId)
            .collection(StarRewardPersistenceHelper.STUDENT_STAR_SUMMARIES_COLLECTION)
            .document(sender.id)
        val nowMs = System.currentTimeMillis()
        val cleanWish = wishNote.trim().take(120)

        data class PeerTxOutcome(
            val ok: Boolean,
            val record: BirthdayPeerGiftRecord?,
            val errMsg: String,
            val writtenStars: List<StarRewardRecord> = emptyList(),
            val updatedSenderSummary: StudentStarSummary? = null
        )

        return try {
            val txResult = db.runTransaction { tx ->
                // Firestore kuralı: tüm tx.get(...) okumaları tx.set(...) yazımlarından ÖNCE yapılır
                val existingClaim = tx.get(claimRef)
                val existingCreditStar = tx.get(creditStarRef)
                val existingDebitStar = tx.get(debitStarRef)
                val senderSummarySnap = tx.get(senderSummaryRef)
                val parsedSenderSummary = if (senderSummarySnap.exists() &&
                    senderSummarySnap.getBoolean("initializedByTeacher") == true
                ) {
                    StarRewardPersistenceHelper.parseStudentStarSummaryFromDoc(senderSummarySnap, classId)
                } else {
                    null
                }

                if (existingClaim.exists()) {
                    val parsedExisting = parseBirthdayPeerGiftFromSnapshot(existingClaim)
                    val healedStars = mutableListOf<StarRewardRecord>()
                    if (parsedExisting != null && (!existingCreditStar.exists() || !existingDebitStar.exists())) {
                        val (healCredit, healDebit) = GiftEventEngine.buildBirthdayPeerGiftStarRecords(
                            classId = classId,
                            sender = sender,
                            recipient = recipient,
                            scheduledDateYmd = entry.scheduledDateYmd,
                            stars = parsedExisting.stars,
                            wishNote = parsedExisting.wishNote,
                            timestampMs = parsedExisting.sentAt.takeIf { it > 0L } ?: nowMs
                        )
                        if (!existingCreditStar.exists()) {
                            tx.set(
                                creditStarRef,
                                StarRewardPersistenceHelper.buildStarRecordFirestoreMap(classId, healCredit)
                            )
                            healedStars.add(healCredit)
                        }
                        if (!existingDebitStar.exists()) {
                            tx.set(
                                debitStarRef,
                                StarRewardPersistenceHelper.buildStarRecordFirestoreMap(classId, healDebit)
                            )
                            healedStars.add(healDebit)
                        }
                    }
                    return@runTransaction PeerTxOutcome(
                        ok = false,
                        record = parsedExisting,
                        errMsg = "ALREADY_SENT",
                        writtenStars = healedStars
                    )
                }

                // Sunucu özet belgesi varsa güncel bakiyeyi bulut tarafında da doğrula
                val authoritativeBalance = parsedSenderSummary?.totalStars ?: currentAvailableStars
                val serverErr = GiftEventEngine.validateBirthdayPeerGiftSend(
                    senderId = sender.id,
                    recipientId = recipient.id,
                    senderAvailableStars = authoritativeBalance,
                    amount = amount,
                    maxAllowedPerFriend = scheduleConfig.maxPeerGiftStars,
                    alreadySent = false,
                    entry = entry,
                    scheduleConfig = scheduleConfig,
                    nowMs = nowMs
                )
                if (serverErr != null) {
                    return@runTransaction PeerTxOutcome(false, null, serverErr)
                }

                val fresh = BirthdayPeerGiftRecord(
                    id = docId,
                    recipientId = recipient.id,
                    recipientName = recipient.fullName,
                    senderId = sender.id,
                    senderName = sender.fullName,
                    scheduledDateYmd = entry.scheduledDateYmd,
                    stars = amount,
                    wishNote = cleanWish,
                    sentAt = nowMs
                )
                val (creditRecord, debitRecord) = GiftEventEngine.buildBirthdayPeerGiftStarRecords(
                    classId = classId,
                    sender = sender,
                    recipient = recipient,
                    scheduledDateYmd = entry.scheduledDateYmd,
                    stars = amount,
                    wishNote = cleanWish,
                    timestampMs = nowMs
                )
                // Eşzamanlı çoklu cihaz çift harcamasını önlemek için gönderen bakiyesini de aynı transaction'da düşür!
                val updatedSenderSummary = if (parsedSenderSummary != null) {
                    val nextSummary = StarRewardPersistenceHelper.applyIdempotentStarDeltaToSummary(
                        parsedSenderSummary,
                        listOf(debitRecord),
                        nowMs
                    )
                    if (nextSummary != parsedSenderSummary) {
                        tx.set(
                            senderSummaryRef,
                            StarRewardPersistenceHelper.buildStudentStarSummaryFirestoreMap(classId, nextSummary)
                        )
                    }
                    nextSummary
                } else {
                    null
                }
                // Claim + Alıcı (+amount ⭐) + Gönderen (-amount ⭐) + Gönderen Özet Bakiyesi TEK ATOMİK TRANSACTION içinde yazılır!
                tx.set(claimRef, birthdayPeerGiftToFirestoreMap(fresh))
                tx.set(creditStarRef, StarRewardPersistenceHelper.buildStarRecordFirestoreMap(classId, creditRecord))
                tx.set(debitStarRef, StarRewardPersistenceHelper.buildStarRecordFirestoreMap(classId, debitRecord))
                PeerTxOutcome(true, fresh, "", listOf(creditRecord, debitRecord), updatedSenderSummary)
            }.await()

            val ok = txResult.ok
            val record = txResult.record
            val errMsg = txResult.errMsg
            if (!ok || record == null) {
                val already = errMsg == "ALREADY_SENT"
                if (already && record != null) {
                    val updatedList = (listOf(record) + loadCachedSentBirthdayPeerGifts(appCtx, classId, sender.id))
                        .distinctBy { it.id }
                    saveCachedSentBirthdayPeerGifts(appCtx, classId, sender.id, updatedList)
                }
                if (txResult.writtenStars.isNotEmpty()) {
                    StarRewardPersistenceHelper.recordUploadedStarRecordsLocallyAndSyncSummariesAwait(
                        context = appCtx,
                        classId = classId,
                        uploadedRecords = txResult.writtenStars
                    )
                }
                return BirthdayPeerSendResult(
                    success = false,
                    record = record,
                    alreadySent = already,
                    message = if (already) {
                        "${recipient.fullName} için bu doğum gününde zaten hediye göndermiştin."
                    } else {
                        errMsg.ifBlank { "Hediye gönderilemedi." }
                    }
                )
            }

            val updatedCached = (listOf(record) + loadCachedSentBirthdayPeerGifts(appCtx, classId, sender.id))
                .distinctBy { it.id }
                .sortedByDescending { it.sentAt }
            saveCachedSentBirthdayPeerGifts(appCtx, classId, sender.id, updatedCached)
            val sentSyncNow = System.currentTimeMillis()
            lastSentBdayPeersFetchMs["${classId}_${sender.id}"] = sentSyncNow
            saveSentBdayPeersLastSyncAtMs(appCtx, classId, sender.id, sentSyncNow)
            txResult.updatedSenderSummary?.let {
                StarRewardPersistenceHelper.saveStudentStarSummaryLocal(appCtx, classId, it)
            }

            // Alıcı (+amount ⭐) ve gönderen (-amount ⭐) kayıtları transaction ile buluta yazıldı;
            // gönderen özeti zaten TX içinde güncellendiği için ikinci kez TX açmadan alıcı özetini + meta özeti eşitle
            StarRewardPersistenceHelper.recordUploadedStarRecordsLocallyAndSyncSummariesAwait(
                context = appCtx,
                classId = classId,
                uploadedRecords = txResult.writtenStars,
                alreadySyncedStudentSummaries = txResult.updatedSenderSummary?.let { mapOf(it.studentId to it) } ?: emptyMap()
            )

            // Doğum günü olan arkadaşın velisine nazik bildirim gönder
            val wishPart = if (cleanWish.isNotBlank()) " — $cleanWish" else ""
            CloudflarePushRelayHelper.notifyPush(
                classId = classId,
                targetRole = "parent",
                targetStudentIds = listOf(recipient.id),
                title = "🎂 Doğum Günü Hediyen Geldi!",
                body = "${sender.fullName} sana kendi yıldızlarından +$amount ⭐ gönderdi$wishPart",
                type = NotificationType.STAR_REWARD,
                notifId = docId,
                targetSubPage = "STARS",
                targetId = recipient.id
            )

            BirthdayPeerSendResult(
                success = true,
                record = record,
                message = "${recipient.fullName}'a +$amount ⭐ doğum günü hediyesi gönderildi!"
            )
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "bday_peer_send:$docId", classId, "gift_event")
            }
            BirthdayPeerSendResult(
                success = false,
                message = "Bağlantı hatası oluştu, hediye gönderilemedi. Tekrar deneyebilirsin."
            )
        }
    }

    // =========================================================================
    // 2c. Eksik Doğum Günü & Arkadaş Hediyesi Yıldız Kayıtlarını Otomatik Kurtarma
    // =========================================================================

    /**
     * Takip (`gift_event_claims`) koleksiyonunda mevcut olan açılmış öğretmen doğum günü
     * hediyeleri ile arkadaş doğum günü hediyelerini mevcut `stars` ID kümesiyle karşılaştırır.
     * - Yalnızca `existingStarIds` ve `manuallyDeletedIds` içinde OLMAYAN eksik yıldız kayıtlarını üretir.
     * - Deterministik ID'ler kullanıldığı için çift kayıt (duplicate) riski sıfırdır.
     */
    fun computeMissingBirthdayGiftStarRecords(
        classId: String,
        trackingSnapshot: TeacherGiftTrackingSnapshot,
        existingStarIds: Set<String>,
        studentsById: Map<String, Student>,
        manuallyDeletedIds: Set<String> = emptySet()
    ): List<StarRewardRecord> {
        if (classId.isBlank() || classId == "default") return emptyList()
        val missing = LinkedHashMap<String, StarRewardRecord>()
        val normalizedStudents = studentsById.entries
            .mapNotNull { (k, v) -> k.trim().takeIf { it.isNotBlank() }?.let { it to v } }
            .toMap()
        val normalizedExisting = existingStarIds.map { it.trim() }.toSet()
        val normalizedDeleted = manuallyDeletedIds.map { it.trim() }.toSet()
        val hasRoster = normalizedStudents.isNotEmpty()

        trackingSnapshot.birthdayClaims.forEach { claim ->
            val sid = claim.studentId.trim()
            val ymd = claim.scheduledDateYmd.trim()
            if (!claim.isOpened || sid.isBlank() || ymd.isBlank() || claim.awardedStars <= 0) {
                return@forEach
            }
            if (hasRoster && sid !in normalizedStudents) return@forEach
            val starId = GiftEventEngine.birthdayStarRecordId(sid, ymd)
            if (starId in normalizedExisting || starId in normalizedDeleted || starId in missing) {
                return@forEach
            }
            val student = normalizedStudents[sid] ?: Student(
                id = sid,
                studentNumber = "",
                fullName = claim.studentName.trim().ifBlank { "Öğrenci" },
                gender = ""
            )
            val entry = BirthdayGiftEntry(
                studentId = student.id,
                scheduledDateYmd = ymd,
                starCount = claim.awardedStars
            )
            val rec = GiftEventEngine.buildBirthdayGiftStarRecord(
                classId = classId,
                student = student,
                entry = entry,
                timestampMs = claim.openedAt.takeIf { it > 0L } ?: System.currentTimeMillis()
            )
            missing[rec.id] = rec
        }

        trackingSnapshot.birthdayPeerGifts.forEach { peer ->
            val recipientId = peer.recipientId.trim()
            val senderId = peer.senderId.trim()
            val ymd = peer.scheduledDateYmd.trim()
            if (recipientId.isBlank() || senderId.isBlank() || ymd.isBlank() || peer.stars <= 0) {
                return@forEach
            }
            val recipientValid = !hasRoster || recipientId in normalizedStudents
            val senderValid = !hasRoster || senderId in normalizedStudents
            if (!recipientValid && !senderValid) return@forEach

            val senderStudent = normalizedStudents[senderId] ?: Student(
                id = senderId,
                studentNumber = "",
                fullName = peer.senderName.trim().ifBlank { "Öğrenci" },
                gender = ""
            )
            val recipientStudent = normalizedStudents[recipientId] ?: Student(
                id = recipientId,
                studentNumber = "",
                fullName = peer.recipientName.trim().ifBlank { "Öğrenci" },
                gender = ""
            )
            val (creditRecord, debitRecord) = GiftEventEngine.buildBirthdayPeerGiftStarRecords(
                classId = classId,
                sender = senderStudent,
                recipient = recipientStudent,
                scheduledDateYmd = ymd,
                stars = peer.stars,
                wishNote = peer.wishNote,
                timestampMs = peer.sentAt.takeIf { it > 0L } ?: System.currentTimeMillis()
            )

            if (recipientValid &&
                creditRecord.id !in normalizedExisting &&
                creditRecord.id !in normalizedDeleted &&
                creditRecord.id !in missing
            ) {
                missing[creditRecord.id] = creditRecord
            }
            if (senderValid &&
                debitRecord.id !in normalizedExisting &&
                debitRecord.id !in normalizedDeleted &&
                debitRecord.id !in missing
            ) {
                missing[debitRecord.id] = debitRecord
            }
        }

        return missing.values.sortedByDescending { it.timestamp }
    }

    /**
     * Mevcut bir Firestore `stars` belgesinin beklenen doğum günü hediyesi kaydıyla tutarlı olup
     * olmadığını denetler. Tutarlıysa `StarRewardRecord` döner; eksik/bozuksa `null` döner (onarım tetiklenir).
     */
    internal fun isExistingStarDocValidForCandidate(
        docId: String,
        studentId: String,
        categoryId: String,
        starCount: Int,
        timestampMs: Long,
        candidate: StarRewardRecord
    ): Boolean {
        val cleanSid = studentId.trim()
        val sameSign = (starCount > 0 && candidate.starCount > 0) || (starCount < 0 && candidate.starCount < 0)
        if (cleanSid != candidate.studentId.trim() || !sameSign) {
            return false
        }
        val effectiveCatId = categoryId.trim().ifBlank { candidate.categoryId }
        if (!GiftEventEngine.isValidStarDelta(docId, effectiveCatId, starCount)) {
            return false
        }
        return timestampMs >= 0L
    }

    internal fun parseValidExistingStarForCandidate(
        classId: String,
        candidate: StarRewardRecord,
        snap: DocumentSnapshot
    ): StarRewardRecord? {
        if (!snap.exists()) return null
        val sId = snap.getString("studentId")?.trim().orEmpty()
        val catId = snap.getString("categoryId")?.trim().orEmpty()
        val count = (snap.getLong("starCount") ?: 0L).toInt()
        val rawTs = snap.get("timestamp")
        val ts = when (rawTs) {
            is Number -> rawTs.toLong()
            is com.google.firebase.Timestamp -> rawTs.toDate().time
            else -> candidate.timestamp
        }.takeIf { it > 0L } ?: candidate.timestamp.coerceAtLeast(1L)
        if (!isExistingStarDocValidForCandidate(snap.id, sId, catId, count, ts, candidate)) {
            return null
        }
        return StarRewardRecord(
            id = snap.id,
            classId = classId,
            studentId = sId,
            studentName = snap.getString("studentName")?.ifBlank { candidate.studentName } ?: candidate.studentName,
            studentNumber = snap.getString("studentNumber") ?: candidate.studentNumber,
            categoryId = catId.ifBlank { candidate.categoryId },
            categoryName = snap.getString("categoryName")?.ifBlank { candidate.categoryName } ?: candidate.categoryName,
            starCount = count,
            note = snap.getString("note")?.ifBlank { candidate.note } ?: candidate.note,
            isLuckyBonus = snap.getBoolean("isLuckyBonus") ?: candidate.isLuckyBonus,
            timestamp = ts
        )
    }

    /**
     * Öğretmen `📊 Takip` veya `⭐ Yıldızlar Sınıfı` ekranını açtığında, daha önceki sürümlerden
     * veya bağlantı kesintilerinden dolayı `gift_event_claims`'te kayıtlı olup `stars` koleksiyonuna
     * ulaşamamış doğum günü ve arkadaş hediyesi yıldız kayıtlarını tek seferde ve sıfır kopyayla
     * Firestore'a ve özet belgelere kurtarır.
     */
    suspend fun reconcileMissingBirthdayGiftStarRecordsForTeacher(
        context: Context,
        classId: String,
        students: List<Student>,
        trackingSnapshotOverride: TeacherGiftTrackingSnapshot? = null,
        authoritativeExistingStarIds: Set<String>? = null,
        force: Boolean = false
    ): Int {
        return reconcileMissingBirthdayGiftStarRecordsForTeacherDetailed(
            context = context,
            classId = classId,
            students = students,
            trackingSnapshotOverride = trackingSnapshotOverride,
            authoritativeExistingStarIds = authoritativeExistingStarIds,
            force = force
        ).totalVisibleRestored
    }

    internal fun loadVerifiedBirthdayStarIds(context: Context, classId: String): Set<String> {
        if (classId.isBlank() || classId == "default") return emptySet()
        return synchronized(prefsLock) {
            try {
                val raw = context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString("$KEY_VERIFIED_BDAY_STAR_IDS_PREFIX$classId", null)
                    ?: return@synchronized emptySet()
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

    internal fun recordVerifiedBirthdayStarIds(context: Context, classId: String, ids: Collection<String>) {
        if (classId.isBlank() || classId == "default" || ids.isEmpty()) return
        val cleanNew = ids.map { it.trim() }.filter { it.isNotBlank() }
        if (cleanNew.isEmpty()) return
        synchronized(prefsLock) {
            try {
                val existing = loadVerifiedBirthdayStarIds(context, classId).toMutableList()
                val newSet = cleanNew.toSet()
                existing.removeAll { it in newSet }
                existing.addAll(cleanNew)
                val trimmed = if (existing.size > MAX_VERIFIED_BDAY_STAR_IDS) {
                    existing.takeLast(MAX_VERIFIED_BDAY_STAR_IDS)
                } else {
                    existing
                }
                val arr = JSONArray()
                trimmed.forEach { arr.put(it) }
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString("$KEY_VERIFIED_BDAY_STAR_IDS_PREFIX$classId", arr.toString())
                    .apply()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun reconcileMissingBirthdayGiftStarRecordsForTeacherDetailed(
        context: Context,
        classId: String,
        students: List<Student>,
        trackingSnapshotOverride: TeacherGiftTrackingSnapshot? = null,
        authoritativeExistingStarIds: Set<String>? = null,
        force: Boolean = false,
        ignoreCooldown: Boolean = false
    ): BirthdayStarReconcileResult {
        if (classId.isBlank() || classId == "default") return BirthdayStarReconcileResult()
        val appCtx = context.applicationContext ?: context
        if (isLocalParentRole(appCtx)) return BirthdayStarReconcileResult()
        if (!ignoreCooldown && FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return BirthdayStarReconcileResult(
                errorMessage = if (force) FirestoreQuotaGuard.QUOTA_USER_MESSAGE else null
            )
        }

        val nowMs = System.currentTimeMillis()
        val persistedLastReconcile = try {
            appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong("$KEY_LAST_BDAY_RECONCILE_AT_PREFIX$classId", 0L)
        } catch (_: Exception) {
            0L
        }
        val effectiveLastReconcile = maxOf(lastBirthdayStarReconcileMs[classId] ?: 0L, persistedLastReconcile)
        if (!force && !ignoreCooldown && trackingSnapshotOverride == null &&
            !shouldFetch(effectiveLastReconcile, nowMs, BIRTHDAY_STAR_RECONCILE_COOLDOWN_MS)
        ) {
            return BirthdayStarReconcileResult()
        }

        val tracking = trackingSnapshotOverride ?: fetchUnifiedTeacherGiftTracking(
            context = appCtx,
            classId = classId,
            force = force,
            ignoreCooldown = ignoreCooldown
        )
        fun markReconcileCompletedNow() {
            val doneAt = System.currentTimeMillis()
            lastBirthdayStarReconcileMs[classId] = doneAt
            try {
                appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putLong("$KEY_LAST_BDAY_RECONCILE_AT_PREFIX$classId", doneAt)
                    .apply()
            } catch (_: Exception) {
            }
        }
        if (tracking.birthdayClaims.isEmpty() && tracking.birthdayPeerGifts.isEmpty()) {
            markReconcileCompletedNow()
            return BirthdayStarReconcileResult()
        }

        val studentsById = students.filter { it.id.isNotBlank() }.associateBy { it.id.trim() }
        val manuallyDeletedIds = StarRewardPersistenceHelper.loadManuallyDeletedStarIds(appCtx, classId)
        val localStarIds = StarRewardPersistenceHelper.loadStarRecords(appCtx, classId)
            .map { it.id.trim() }
            .filter { it.isNotBlank() }
            .toSet()
        // Manuel zorla kontrol (ignoreCooldown=true) değilse, daha önce sunucuda doğrulanan ID'leri tekrar sorgulama
        val verifiedCloudIds = if (ignoreCooldown) {
            emptySet()
        } else {
            loadVerifiedBirthdayStarIds(appCtx, classId)
        }
        val knownExistingIds = buildSet {
            addAll(localStarIds)
            authoritativeExistingStarIds?.forEach { if (it.isNotBlank()) add(it.trim()) }
            addAll(verifiedCloudIds)
        }

        val candidates = computeMissingBirthdayGiftStarRecords(
            classId = classId,
            trackingSnapshot = tracking,
            existingStarIds = knownExistingIds,
            studentsById = studentsById,
            manuallyDeletedIds = manuallyDeletedIds
        )
        if (candidates.isEmpty()) {
            markReconcileCompletedNow()
            return BirthdayStarReconcileResult(alreadyPresentCount = knownExistingIds.size)
        }

        val db = getFirestore(appCtx) ?: return BirthdayStarReconcileResult(
            candidateCount = candidates.size,
            failedCount = candidates.size,
            errorMessage = "Bulut veritabanı bağlantısı başlatılamadı."
        )

        val toUpload = mutableListOf<StarRewardRecord>()
        val existingValidCloudRecords = mutableListOf<StarRewardRecord>()
        var checkQuotaError: String? = null
        var checkErrorCount = 0

        // KRİTİK KORUMA: Yerel / delta önbelleğe güvenip sunucu kontrolünü ASLA atlama!
        // Her aday kayıt için önce Firestore sunucusunda belge gerçekten eksik mi diye doğrula.
        val starsColl = db.collection("classrooms").document(classId).collection("stars")
        for (chunk in candidates.chunked(8)) {
            val results = coroutineScope {
                chunk.map { candidate ->
                    async(Dispatchers.IO) {
                        try {
                            val docRef = starsColl.document(candidate.id)
                            val snap = try {
                                docRef.get(Source.SERVER).await()
                            } catch (serverErr: Exception) {
                                if (serverErr is CancellationException) throw serverErr
                                if (FirestoreQuotaGuard.isQuotaExceededError(serverErr)) throw serverErr
                                docRef.get().await()
                            }
                            if (!snap.exists()) {
                                Triple(candidate, null as StarRewardRecord?, null as Exception?)
                            } else {
                                val validExisting = parseValidExistingStarForCandidate(classId, candidate, snap)
                                if (validExisting != null) {
                                    Triple(null as StarRewardRecord?, validExisting, null as Exception?)
                                } else {
                                    // Belge bozuk/eksik alanlı: deterministik doğru kayıtla onar
                                    Triple(candidate, null as StarRewardRecord?, null as Exception?)
                                }
                            }
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            Triple(null as StarRewardRecord?, null as StarRewardRecord?, e)
                        }
                    }
                }.awaitAll()
            }
            for ((missingCandidate, validCloud, err) in results) {
                if (err != null) {
                    checkErrorCount++
                    if (FirestoreQuotaGuard.isQuotaExceededError(err)) {
                        FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "bday_reconcile:$classId", classId, "gift_event")
                        checkQuotaError = FirestoreQuotaGuard.QUOTA_USER_MESSAGE
                    } else {
                        Log.w(TAG, "reconcile candidate check error: ${err.message}")
                    }
                } else if (missingCandidate != null) {
                    toUpload.add(missingCandidate)
                } else if (validCloud != null) {
                    existingValidCloudRecords.add(validCloud)
                }
            }
            if (checkQuotaError != null) break
        }

        if (existingValidCloudRecords.isNotEmpty()) {
            recordVerifiedBirthdayStarIds(appCtx, classId, existingValidCloudRecords.map { it.id })
            StarRewardPersistenceHelper.mergeExistingCloudStarRecordsLocally(
                context = appCtx,
                classId = classId,
                cloudRecords = existingValidCloudRecords
            )
        }

        if (checkQuotaError != null && toUpload.isEmpty()) {
            return BirthdayStarReconcileResult(
                syncedFromCloudCount = existingValidCloudRecords.size,
                candidateCount = candidates.size,
                failedCount = checkErrorCount,
                errorMessage = checkQuotaError
            )
        }

        markReconcileCompletedNow()
        if (toUpload.isEmpty()) {
            return BirthdayStarReconcileResult(
                syncedFromCloudCount = existingValidCloudRecords.size,
                alreadyPresentCount = existingValidCloudRecords.size,
                candidateCount = candidates.size,
                failedCount = checkErrorCount,
                errorMessage = if (checkErrorCount > 0) "Bazı hediye kayıtları buluttan doğrulanamadı." else null
            )
        }

        val uploadResult = StarRewardPersistenceHelper.addStarRecordsAndAwaitResult(appCtx, classId, toUpload)
        if (uploadResult.uploadedCount > 0) {
            recordVerifiedBirthdayStarIds(appCtx, classId, toUpload.take(uploadResult.uploadedCount).map { it.id })
        }
        val failedUploads = (toUpload.size - uploadResult.uploadedCount).coerceAtLeast(0)
        return BirthdayStarReconcileResult(
            recoveredCount = uploadResult.uploadedCount,
            syncedFromCloudCount = existingValidCloudRecords.size,
            candidateCount = candidates.size,
            failedCount = failedUploads + checkErrorCount,
            errorMessage = uploadResult.errorMessage ?: checkQuotaError
        )
    }

    // =========================================================================
    // 3. Veli Yıldızlar -> Hediyelerim (Gelen & Gönderdiğim Hediyeler, TTL Önbellekli)
    // =========================================================================

    fun loadCachedReceivedGiftStars(context: Context, classId: String, studentId: String): List<StarRewardRecord> {
        if (classId.isBlank() || studentId.isBlank()) return emptyList()
        return synchronized(prefsLock) {
            try {
                val raw = context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString("$KEY_RECEIVED_GIFTS_PREFIX${classId}_$studentId", null)
                    ?: return@synchronized emptyList()
                val arr = JSONArray(raw)
                val out = mutableListOf<StarRewardRecord>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    out.add(
                        StarRewardRecord(
                            id = o.optString("id"),
                            classId = classId,
                            studentId = studentId,
                            studentName = o.optString("studentName"),
                            studentNumber = o.optString("studentNumber"),
                            categoryId = o.optString("categoryId"),
                            categoryName = o.optString("categoryName"),
                            starCount = o.optInt("starCount", 0),
                            note = o.optString("note"),
                            isLuckyBonus = o.optBoolean("isLuckyBonus", false),
                            timestamp = o.optLong("timestamp", 0L)
                        )
                    )
                }
                out
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    private fun saveCachedReceivedGiftStars(
        context: Context,
        classId: String,
        studentId: String,
        records: List<StarRewardRecord>
    ) {
        synchronized(prefsLock) {
            try {
                val arr = JSONArray()
                records.forEach { r ->
                    arr.put(
                        JSONObject().apply {
                            put("id", r.id)
                            put("studentName", r.studentName)
                            put("studentNumber", r.studentNumber)
                            put("categoryId", r.categoryId)
                            put("categoryName", r.categoryName)
                            put("starCount", r.starCount)
                            put("note", r.note)
                            put("isLuckyBonus", r.isLuckyBonus)
                            put("timestamp", r.timestamp)
                        }
                    )
                }
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString("$KEY_RECEIVED_GIFTS_PREFIX${classId}_$studentId", arr.toString())
                    .apply()
            } catch (_: Exception) {
            }
        }
    }

    fun loadCachedSentClaims(context: Context, classId: String, studentId: String): List<GiftEventClaim> {
        if (classId.isBlank() || studentId.isBlank()) return emptyList()
        return synchronized(prefsLock) {
            try {
                val raw = context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString("$KEY_SENT_CLAIMS_PREFIX${classId}_$studentId", null)
                    ?: return@synchronized emptyList()
                val arr = JSONArray(raw)
                val out = mutableListOf<GiftEventClaim>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { obj ->
                        GiftEventPersistenceHelper.parseClaimJsonPublic(obj)?.let(out::add)
                    }
                }
                out
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    private fun saveCachedSentClaims(
        context: Context,
        classId: String,
        studentId: String,
        claims: List<GiftEventClaim>
    ) {
        synchronized(prefsLock) {
            try {
                val arr = JSONArray()
                claims.forEach { arr.put(GiftEventPersistenceHelper.claimToJsonPublic(it)) }
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString("$KEY_SENT_CLAIMS_PREFIX${classId}_$studentId", arr.toString())
                    .apply()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Saf birim test edilebilir birleştirici:
     * Öğrencinin `stars` alt koleksiyonundaki yüzlerce yıllık ders/ödev kaydını okumadan,
     * yalnızca küçük `gift_event_claims` belgelerinden ve yerel önbellekten
     * "Gelen Hediyeler" (`StarRewardRecord`) listesini deterministik kimliklerle oluşturur.
     */
    fun buildReceivedGiftStarsFromClaims(
        classId: String,
        studentId: String,
        birthdayClaims: List<BirthdayGiftClaim>,
        receivedBirthdayPeers: List<BirthdayPeerGiftRecord>,
        campaignClaims: List<GiftEventClaim>,
        existingReceivedRecords: List<StarRewardRecord> = emptyList(),
        summaryRecentStars: List<StarRewardRecord> = emptyList()
    ): List<StarRewardRecord> {
        val cleanStudentId = studentId.trim()
        if (classId.isBlank() || cleanStudentId.isBlank()) return emptyList()
        val byId = LinkedHashMap<String, StarRewardRecord>()

        existingReceivedRecords
            .filter {
                it.categoryId == GiftEventEngine.GIFT_CATEGORY_ID &&
                    it.starCount > 0 &&
                    it.studentId.trim() == cleanStudentId
            }
            .forEach { byId[it.id] = it }

        summaryRecentStars
            .filter {
                it.categoryId == GiftEventEngine.GIFT_CATEGORY_ID &&
                    it.starCount > 0 &&
                    it.studentId.trim() == cleanStudentId
            }
            .forEach { byId[it.id] = it }

        birthdayClaims
            .filter { it.studentId.trim() == cleanStudentId && it.awardedStars > 0 && it.scheduledDateYmd.isNotBlank() }
            .forEach { claim ->
                val studentStub = Student(
                    id = cleanStudentId,
                    studentNumber = "",
                    fullName = claim.studentName.trim().ifBlank { "Öğrenci" },
                    gender = ""
                )
                val entryStub = BirthdayGiftEntry(
                    studentId = cleanStudentId,
                    scheduledDateYmd = claim.scheduledDateYmd.trim(),
                    starCount = claim.awardedStars
                )
                val rec = GiftEventEngine.buildBirthdayGiftStarRecord(
                    classId = classId,
                    student = studentStub,
                    entry = entryStub,
                    timestampMs = claim.openedAt
                )
                byId[rec.id] = rec
            }

        receivedBirthdayPeers
            .filter {
                it.recipientId.trim() == cleanStudentId &&
                    it.stars > 0 &&
                    it.scheduledDateYmd.isNotBlank() &&
                    it.senderId.isNotBlank()
            }
            .forEach { peer ->
                val senderStub = Student(
                    id = peer.senderId.trim(),
                    studentNumber = "",
                    fullName = peer.senderName.trim().ifBlank { "Sınıf Arkadaşın" },
                    gender = ""
                )
                val recipientStub = Student(
                    id = cleanStudentId,
                    studentNumber = "",
                    fullName = peer.recipientName.trim().ifBlank { "Öğrenci" },
                    gender = ""
                )
                val (recipientCredit, _) = GiftEventEngine.buildBirthdayPeerGiftStarRecords(
                    classId = classId,
                    sender = senderStub,
                    recipient = recipientStub,
                    scheduledDateYmd = peer.scheduledDateYmd.trim(),
                    stars = peer.stars,
                    wishNote = peer.wishNote,
                    timestampMs = peer.sentAt
                )
                byId[recipientCredit.id] = recipientCredit
            }

        campaignClaims
            .filter {
                it.studentId.trim() == cleanStudentId &&
                    it.isOpened &&
                    it.wonStars > 0 &&
                    it.campaignId.isNotBlank()
            }
            .forEach { claim ->
                val recId = GiftEventEngine.teacherGiftStarRecordId(claim.campaignId, cleanStudentId)
                if (!byId.containsKey(recId)) {
                    val label = claim.eventLabel.trim().ifBlank { "🎁 Sürpriz Hediye" }
                    byId[recId] = StarRewardRecord(
                        id = recId,
                        classId = classId,
                        studentId = cleanStudentId,
                        studentName = claim.studentName,
                        studentNumber = "",
                        categoryId = GiftEventEngine.GIFT_CATEGORY_ID,
                        categoryName = label,
                        starCount = claim.wonStars,
                        note = "$label (Öğretmen Sürpriz Kutusu)",
                        isLuckyBonus = true,
                        timestamp = claim.openedAt
                    )
                }
            }

        return byId.values.sortedByDescending { it.timestamp }
    }

    /**
     * Veli "Hediyelerim" sekmesine girdiğinde tek seferlik (30 dk TTL korumalı) olarak:
     * - Çocuğa gelen tüm hediye kayıtlarını (Doğum günü öğretmen + arkadaş hediyeleri + kampanya sürprizleri)
     * - Çocuğun tüm kampanyalarda arkadaşlarına gönderdiği hediyeleri
     * KOTA DOSTU şekilde yalnızca küçük `gift_event_claims` koleksiyonundan (2 hafif sorgu,
     * composite index gerektirmez; ~160+ yıllık `stars` belgesini TARAMAZ!) tazeler ve önbelleğe yazar.
     */
    suspend fun fetchParentGiftHistoryIfStale(
        context: Context,
        classId: String,
        studentId: String,
        force: Boolean = false
    ): Pair<List<StarRewardRecord>, List<GiftEventClaim>> {
        if (classId.isBlank() || studentId.isBlank()) return emptyList<StarRewardRecord>() to emptyList()
        val appCtx = context.applicationContext ?: context
        val localReceived = loadCachedReceivedGiftStars(appCtx, classId, studentId)
        val localSent = loadCachedSentClaims(appCtx, classId, studentId)
        val cacheKey = "${classId}_$studentId"
        val nowMs = System.currentTimeMillis()
        if (!force && !shouldFetch(lastHistoryFetchMs[cacheKey] ?: 0L, nowMs, HISTORY_TTL_MS)) {
            return localReceived to localSent
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return localReceived to localSent
        }
        val db = getFirestore(appCtx) ?: return localReceived to localSent

        return try {
            val collClaims = db.collection("classrooms").document(classId).collection(COLL_CLAIMS)

            // 1. Çocuğun aldığı arkadaş doğum günü hediyeleri (yıl boyu en fazla ~0-25 küçük belge!)
            val receivedPeersSnap = collClaims
                .whereEqualTo("recipientId", studentId)
                .get()
                .await()
            val receivedBirthdayPeers = receivedPeersSnap.documents.mapNotNull { doc ->
                if (doc.getString("claimType") != "birthday_peer") return@mapNotNull null
                parseBirthdayPeerGiftFromSnapshot(doc)
            }

            // 2. Çocuğun kendi açtığı doğum günü ve kampanya kayıtları (yıl boyu en fazla ~1-8 belge!)
            val ownClaimsSnap = collClaims
                .whereEqualTo("studentId", studentId)
                .get()
                .await()
            val birthdayClaims = mutableListOf<BirthdayGiftClaim>()
            val allOwnCampaignClaims = mutableListOf<GiftEventClaim>()
            ownClaimsSnap.documents.forEach { doc ->
                when (doc.getString("claimType")) {
                    "birthday" -> parseBirthdayClaimFromSnapshot(doc)?.let { birthdayClaims.add(it) }
                    "birthday_peer" -> Unit
                    else -> GiftEventPersistenceHelper.parseClaimSnapshotPublic(doc)?.let {
                        allOwnCampaignClaims.add(it)
                    }
                }
            }
            val sentClaims = allOwnCampaignClaims
                .filter { it.sharedAllocations.isNotEmpty() }
                .sortedByDescending { it.lastSharedAt.takeIf { ts -> ts > 0L } ?: it.openedAt }

            val summaryRecentStars = StarRewardPersistenceHelper
                .loadStudentStarSummary(appCtx, classId, studentId)
                ?.recentStars
                .orEmpty()

            val received = buildReceivedGiftStarsFromClaims(
                classId = classId,
                studentId = studentId,
                birthdayClaims = birthdayClaims,
                receivedBirthdayPeers = receivedBirthdayPeers,
                campaignClaims = allOwnCampaignClaims,
                existingReceivedRecords = localReceived,
                summaryRecentStars = summaryRecentStars
            )

            lastHistoryFetchMs[cacheKey] = System.currentTimeMillis()
            saveCachedReceivedGiftStars(appCtx, classId, studentId, received)
            saveCachedSentClaims(appCtx, classId, studentId, sentClaims)
            received to sentClaims
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "gift_hist:$cacheKey", classId, "gift_event")
            } else {
                Log.w(TAG, "fetchParentGiftHistoryIfStale hatası: ${e.message}")
            }
            localReceived to localSent
        }
    }

    // =========================================================================
    // JSON & Firestore Dönüştürücüler
    // =========================================================================

    private fun birthdayConfigToJson(c: BirthdayGiftScheduleConfig): JSONObject {
        return JSONObject().apply {
            put("defaultStarCount", c.defaultStarCount)
            put("defaultMessageTemplate", c.defaultMessageTemplate)
            put("peerGiftingEnabled", c.peerGiftingEnabled)
            put("maxPeerGiftStars", c.maxPeerGiftStars)
            put("peerWindowDays", c.peerWindowDays)
            put("updatedAt", c.updatedAt)
            val entriesObj = JSONObject()
            c.entries.forEach { (sid, entry) ->
                if (entry.isScheduled) {
                    entriesObj.put(
                        sid,
                        JSONObject().apply {
                            put("studentId", entry.studentId.ifBlank { sid })
                            put("scheduledDateYmd", entry.scheduledDateYmd)
                            put("starCount", entry.starCount)
                            put("customMessage", entry.customMessage)
                            put("updatedAt", entry.updatedAt)
                        }
                    )
                }
            }
            put("entries", entriesObj)
        }
    }

    private fun parseBirthdayConfigFromJson(obj: JSONObject): BirthdayGiftScheduleConfig {
        val defStars = obj.optInt("defaultStarCount", GiftEventEngine.DEFAULT_BIRTHDAY_STARS).coerceIn(1, 500)
        val defMsg = obj.optString("defaultMessageTemplate", "")
            .ifBlank { BirthdayGiftScheduleConfig().defaultMessageTemplate }
        val peerEnabled = obj.optBoolean("peerGiftingEnabled", true)
        val maxPeer = obj.optInt("maxPeerGiftStars", GiftEventEngine.DEFAULT_PEER_BIRTHDAY_MAX_STARS)
            .coerceIn(1, GiftEventEngine.DEFAULT_PEER_BIRTHDAY_MAX_STARS)
        val windowDays = obj.optInt("peerWindowDays", GiftEventEngine.DEFAULT_PEER_BIRTHDAY_WINDOW_DAYS)
            .coerceIn(1, 30)
        val entries = mutableMapOf<String, BirthdayGiftEntry>()
        val entriesObj = obj.optJSONObject("entries")
        if (entriesObj != null) {
            val keys = entriesObj.keys()
            while (keys.hasNext()) {
                val sid = keys.next()
                val eObj = entriesObj.optJSONObject(sid) ?: continue
                val ymd = eObj.optString("scheduledDateYmd", "").trim()
                if (ymd.length == 10) {
                    entries[sid] = BirthdayGiftEntry(
                        studentId = eObj.optString("studentId", sid).ifBlank { sid },
                        scheduledDateYmd = ymd,
                        starCount = eObj.optInt("starCount", defStars).coerceIn(1, 500),
                        customMessage = eObj.optString("customMessage", ""),
                        updatedAt = eObj.optLong("updatedAt", 0L)
                    )
                }
            }
        }
        return BirthdayGiftScheduleConfig(
            defaultStarCount = defStars,
            defaultMessageTemplate = defMsg,
            entries = entries,
            peerGiftingEnabled = peerEnabled,
            maxPeerGiftStars = maxPeer,
            peerWindowDays = windowDays,
            updatedAt = obj.optLong("updatedAt", 0L)
        )
    }

    private fun birthdayConfigToFirestoreMap(c: BirthdayGiftScheduleConfig): Map<String, Any> {
        val entriesMap = mutableMapOf<String, Map<String, Any>>()
        c.entries.forEach { (sid, entry) ->
            if (sid.isNotBlank() && entry.isScheduled) {
                entriesMap[sid] = mapOf(
                    "studentId" to entry.studentId.ifBlank { sid },
                    "scheduledDateYmd" to entry.scheduledDateYmd.trim(),
                    "starCount" to entry.starCount.coerceIn(1, 500),
                    "customMessage" to entry.customMessage.trim(),
                    "updatedAt" to entry.updatedAt
                )
            }
        }
        return mapOf(
            "defaultStarCount" to c.defaultStarCount.coerceIn(1, 500),
            "defaultMessageTemplate" to c.defaultMessageTemplate,
            "peerGiftingEnabled" to c.peerGiftingEnabled,
            "maxPeerGiftStars" to c.maxPeerGiftStars.coerceIn(1, GiftEventEngine.DEFAULT_PEER_BIRTHDAY_MAX_STARS),
            "peerWindowDays" to c.peerWindowDays.coerceIn(1, 30),
            "entries" to entriesMap,
            "updatedAt" to c.updatedAt
        )
    }

    private fun parseBirthdayConfigFromSnapshot(snap: DocumentSnapshot): BirthdayGiftScheduleConfig? {
        if (!snap.exists()) return null
        val defStars = (snap.getLong("defaultStarCount")?.toInt() ?: GiftEventEngine.DEFAULT_BIRTHDAY_STARS).coerceIn(1, 500)
        val defMsg = snap.getString("defaultMessageTemplate")
            ?.takeIf { it.isNotBlank() }
            ?: BirthdayGiftScheduleConfig().defaultMessageTemplate
        val peerEnabled = snap.getBoolean("peerGiftingEnabled") ?: true
        val maxPeer = (snap.getLong("maxPeerGiftStars")?.toInt() ?: GiftEventEngine.DEFAULT_PEER_BIRTHDAY_MAX_STARS)
            .coerceIn(1, GiftEventEngine.DEFAULT_PEER_BIRTHDAY_MAX_STARS)
        val windowDays = (snap.getLong("peerWindowDays")?.toInt() ?: GiftEventEngine.DEFAULT_PEER_BIRTHDAY_WINDOW_DAYS)
            .coerceIn(1, 30)
        val entries = mutableMapOf<String, BirthdayGiftEntry>()
        val rawEntries = snap.get("entries") as? Map<*, *>
        rawEntries?.forEach { (k, v) ->
            val sid = k as? String ?: return@forEach
            val m = v as? Map<*, *> ?: return@forEach
            val ymd = (m["scheduledDateYmd"] as? String)?.trim().orEmpty()
            if (sid.isNotBlank() && ymd.length == 10) {
                entries[sid] = BirthdayGiftEntry(
                    studentId = (m["studentId"] as? String)?.ifBlank { sid } ?: sid,
                    scheduledDateYmd = ymd,
                    starCount = ((m["starCount"] as? Number)?.toInt() ?: defStars).coerceIn(1, 500),
                    customMessage = (m["customMessage"] as? String).orEmpty(),
                    updatedAt = (m["updatedAt"] as? Number)?.toLong() ?: 0L
                )
            }
        }
        return BirthdayGiftScheduleConfig(
            defaultStarCount = defStars,
            defaultMessageTemplate = defMsg,
            entries = entries,
            peerGiftingEnabled = peerEnabled,
            maxPeerGiftStars = maxPeer,
            peerWindowDays = windowDays,
            updatedAt = snap.getLong("updatedAt") ?: 0L
        )
    }

    private fun birthdayClaimToJson(c: BirthdayGiftClaim): JSONObject {
        return JSONObject().apply {
            put("id", c.id)
            put("studentId", c.studentId)
            put("studentName", c.studentName)
            put("scheduledDateYmd", c.scheduledDateYmd)
            put("awardedStars", c.awardedStars)
            put("openedAt", c.openedAt)
        }
    }

    private fun parseBirthdayClaimFromJson(obj: JSONObject): BirthdayGiftClaim? {
        val sid = obj.optString("studentId", "").trim()
        val ymd = obj.optString("scheduledDateYmd", "").trim()
        if (sid.isBlank() || ymd.isBlank()) return null
        return BirthdayGiftClaim(
            id = obj.optString("id", GiftEventEngine.birthdayClaimDocId(sid, ymd)),
            studentId = sid,
            studentName = obj.optString("studentName", ""),
            scheduledDateYmd = ymd,
            awardedStars = obj.optInt("awardedStars", 0),
            openedAt = obj.optLong("openedAt", 0L)
        )
    }

    private fun birthdayClaimToFirestoreMap(c: BirthdayGiftClaim): Map<String, Any> {
        return mapOf(
            "id" to c.id,
            "claimType" to "birthday",
            "studentId" to c.studentId,
            "studentName" to c.studentName,
            "scheduledDateYmd" to c.scheduledDateYmd,
            "awardedStars" to c.awardedStars,
            "openedAt" to c.openedAt
        )
    }

    private fun parseBirthdayClaimFromSnapshot(snap: DocumentSnapshot): BirthdayGiftClaim? {
        val sid = snap.getString("studentId")?.trim().orEmpty()
        val ymd = snap.getString("scheduledDateYmd")?.trim().orEmpty()
        if (sid.isBlank() || ymd.isBlank()) return null
        return BirthdayGiftClaim(
            id = snap.getString("id") ?: snap.id,
            studentId = sid,
            studentName = snap.getString("studentName").orEmpty(),
            scheduledDateYmd = ymd,
            awardedStars = snap.getLong("awardedStars")?.toInt() ?: 0,
            openedAt = snap.getLong("openedAt") ?: 0L
        )
    }

    private fun birthdayPeerGiftToJson(r: BirthdayPeerGiftRecord): JSONObject {
        return JSONObject().apply {
            put("id", r.id)
            put("recipientId", r.recipientId)
            put("recipientName", r.recipientName)
            put("senderId", r.senderId)
            put("senderName", r.senderName)
            put("scheduledDateYmd", r.scheduledDateYmd)
            put("stars", r.stars)
            put("wishNote", r.wishNote)
            put("sentAt", r.sentAt)
        }
    }

    private fun parseBirthdayPeerGiftFromJson(obj: JSONObject): BirthdayPeerGiftRecord? {
        val sid = obj.optString("senderId", "").trim()
        val rid = obj.optString("recipientId", "").trim()
        val ymd = obj.optString("scheduledDateYmd", "").trim()
        val stars = obj.optInt("stars", 0)
        if (sid.isBlank() || rid.isBlank() || ymd.isBlank() || stars <= 0) return null
        return BirthdayPeerGiftRecord(
            id = obj.optString("id", GiftEventEngine.birthdayPeerClaimDocId(ymd, rid, sid)),
            recipientId = rid,
            recipientName = obj.optString("recipientName", ""),
            senderId = sid,
            senderName = obj.optString("senderName", ""),
            scheduledDateYmd = ymd,
            stars = stars,
            wishNote = obj.optString("wishNote", ""),
            sentAt = obj.optLong("sentAt", 0L)
        )
    }

    private fun birthdayPeerGiftToFirestoreMap(r: BirthdayPeerGiftRecord): Map<String, Any> {
        return mapOf(
            "id" to r.id,
            "claimType" to "birthday_peer",
            "recipientId" to r.recipientId,
            "recipientName" to r.recipientName,
            "senderId" to r.senderId,
            "senderName" to r.senderName,
            "scheduledDateYmd" to r.scheduledDateYmd,
            "stars" to r.stars,
            "wishNote" to r.wishNote,
            "sentAt" to r.sentAt
        )
    }

    private fun parseBirthdayPeerGiftFromSnapshot(snap: DocumentSnapshot): BirthdayPeerGiftRecord? {
        val sid = snap.getString("senderId")?.trim().orEmpty()
        val rid = snap.getString("recipientId")?.trim().orEmpty()
        val ymd = snap.getString("scheduledDateYmd")?.trim().orEmpty()
        val stars = (snap.getLong("stars") ?: 0L).toInt()
        if (sid.isBlank() || rid.isBlank() || ymd.isBlank() || stars <= 0) return null
        return BirthdayPeerGiftRecord(
            id = snap.getString("id") ?: snap.id,
            recipientId = rid,
            recipientName = snap.getString("recipientName").orEmpty(),
            senderId = sid,
            senderName = snap.getString("senderName").orEmpty(),
            scheduledDateYmd = ymd,
            stars = stars,
            wishNote = snap.getString("wishNote").orEmpty(),
            sentAt = snap.getLong("sentAt") ?: 0L
        )
    }
}
