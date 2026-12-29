package com.example.util

import android.content.Context
import android.util.Log
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

/**
 * Sınıf düzeyinde tek belgelik aktivite damgası (`classrooms/{classId}/meta/activity_pulse`).
 *
 * Arka plan bildirim tarayıcısı (WorkManager) 10+ koleksiyonu körü körüne taramak yerine
 * önce yalnızca bu 1 belgeyi okur:
 * - Son taramadan (veya son ön plan kullanımından) beri sınıfta hiçbir değişiklik olmadıysa
 *   tüm koleksiyon sorgularını atlar (1 okuma ile tamamlar -> %95+ arka plan okuma tasarrufu).
 * - Yalnızca değişiklik olan modüllerin (ör. sadece duyurular veya sadece yıldızlar) sorgularını çalıştırır.
 * - Belge henüz oluşturulmamış eski sınıflarda (`initialized == false`) otomatik olarak
 *   standart sınırlı sorgulara geri düşerek %100 geriye dönük uyumluluk sağlar.
 */
enum class ActivityPulseDomain(val fieldName: String) {
    ANNOUNCEMENTS("announcementsAt"),
    MESSAGES("messagesAt"),
    STARS("starsAt"),
    BOOKS("booksAt"),
    READING("readingAt"),
    LIBRARY_REQUESTS("libraryRequestsAt"),
    TOURNAMENTS("tournamentsAt"),
    SCHEDULE("scheduleAt"),
    SEATING("seatingAt"),
    GROUPS("groupsAt"),
    STUDENTS("studentsAt"),
    DAILY_QUIZZES("dailyQuizzesAt"),
    DAILY_QUIZZES_DELETED("dailyQuizzesDeletedAt"),
    DAILY_QUIZ_SUBMISSIONS("dailyQuizSubmissionsAt"),
    OPTICAL_EXAMS("opticalExamsAt"),
    BADGE_CONFIG("badgeConfigAt"),
    GIFT_EVENT("giftEventsAt"),
    BIRTHDAY_GIFT("birthdayGiftsAt")
}

data class ClassActivityPulse(
    val initialized: Boolean = false,
    val updatedAt: Long = 0L,
    val domainTimestamps: Map<ActivityPulseDomain, Long> = emptyMap()
) {
    fun timestampFor(domain: ActivityPulseDomain): Long = domainTimestamps[domain] ?: 0L
}

object ClassActivityPulseHelper {
    private const val TAG = "ClassActivityPulse"
    private const val META_COLLECTION = "meta"
    private const val PULSE_DOC_ID = "activity_pulse"
    private const val PREFS_NAME = "biriz_activity_pulse_prefs"
    private const val KEY_VERIFIED_AT_PREFIX = "pulse_verified_at_"
    private const val WRITE_DEBOUNCE_MS = 1_500L
    const val FOREGROUND_PULSE_CACHE_TTL_MS = 90_000L
    const val TEACHER_BOOTSTRAP_TTL_MS = 24L * 60L * 60_000L
    const val DEFAULT_CLOCK_SKEW_TOLERANCE_MS = 10_000L

    private val syncScope = CoroutineScope(Dispatchers.IO)
    private val pendingDomainsByClass = ConcurrentHashMap<String, MutableSet<ActivityPulseDomain>>()
    private val debounceJobs = ConcurrentHashMap<String, Job>()
    private val cachedPulseByClass = ConcurrentHashMap<String, Pair<Long, ClassActivityPulse?>>()
    private val inFlightPulseJobs = ConcurrentHashMap<String, kotlinx.coroutines.Deferred<ClassActivityPulse?>>()
    private const val KEY_SYNCED_DOMAIN_TS_PREFIX = "synced_domain_ts_"
    private const val KEY_SYNCED_LOCAL_AT_PREFIX = "synced_local_at_"

    fun shouldRunTeacherBootstrap(
        lastVerifiedAtMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (lastVerifiedAtMs <= 0L) return true
        if (nowMs < lastVerifiedAtMs) return true
        return (nowMs - lastVerifiedAtMs) >= TEACHER_BOOTSTRAP_TTL_MS
    }

    /**
     * Öğretmen uygulamayı açtığında (24 saatte en fazla 1 kez, kota soğuması yoksa)
     * `classrooms/{classId}/meta/activity_pulse` belgesinin sunucuda başlatılmış olduğunu doğrular.
     * Belge yoksa mevcut alan damgalarını bozmadan yalnızca `initialized = true` kaydını oluşturur;
     * böylece tüm velilerin arka plan bildirim taramaları 10+ koleksiyon yerine 1 belge okuyarak
     * sessiz günlerde kota tasarrufu yapabilir.
     */
    suspend fun ensureInitializedForTeacher(
        context: Context,
        classId: String
    ): Boolean {
        if (classId.isBlank() || classId == "default") return false
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return false
        val appCtx = context.applicationContext ?: context
        val prefs = try {
            appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        } catch (_: Exception) {
            null
        }
        val nowMs = System.currentTimeMillis()
        val verifiedKey = "$KEY_VERIFIED_AT_PREFIX$classId"
        val lastVerifiedAt = prefs?.getLong(verifiedKey, 0L) ?: 0L
        if (!shouldRunTeacherBootstrap(lastVerifiedAt, nowMs)) return true

        return try {
            val db = FirestoreProvider.get(appCtx)
            val docRef = db.collection("classrooms").document(classId)
                .collection(META_COLLECTION).document(PULSE_DOC_ID)
            val snap = docRef.get().await()
            if (snap.exists() && snap.getBoolean("initialized") == true) {
                prefs?.edit()?.putLong(verifiedKey, nowMs)?.apply()
                return true
            }
            val payload = mapOf(
                "initialized" to true,
                "updatedAt" to nowMs
            )
            docRef.set(payload, SetOptions.merge()).await()
            prefs?.edit()?.putLong(verifiedKey, nowMs)?.apply()
            true
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "ActivityPulse.ensureInit", classId)
            } else {
                Log.w(TAG, "Failed ensuring activity pulse for $classId: ${e.message}")
            }
            false
        }
    }

    /**
     * Bir veya daha fazla modüldeki yazma işlemini 1.5 saniyelik debounce ile birleştirerek
     * `classrooms/{classId}/meta/activity_pulse` belgesine tek bir merge yazımı olarak gönderir.
     */
    fun markActivity(
        context: Context,
        classId: String,
        vararg domains: ActivityPulseDomain
    ) {
        if (classId.isBlank() || classId == "default" || domains.isEmpty()) return
        val appCtx = context.applicationContext ?: context
        val bucket = pendingDomainsByClass.computeIfAbsent(classId) {
            java.util.Collections.synchronizedSet(mutableSetOf())
        }
        synchronized(bucket) {
            bucket.addAll(domains)
        }

        debounceJobs[classId]?.cancel()
        debounceJobs[classId] = syncScope.launch {
            delay(WRITE_DEBOUNCE_MS)
            val flushedDomains = synchronized(bucket) {
                val copy = bucket.toSet()
                bucket.clear()
                copy
            }
            if (flushedDomains.isEmpty()) return@launch
            try {
                val db = FirestoreProvider.get(appCtx)
                writePulseNow(db, classId, flushedDomains)
            } catch (e: Exception) {
                Log.w(TAG, "Failed writing activity pulse for $classId: ${e.message}")
            }
        }
    }

    fun markActivityWithDb(
        db: FirebaseFirestore,
        classId: String,
        vararg domains: ActivityPulseDomain
    ) {
        if (classId.isBlank() || classId == "default" || domains.isEmpty()) return
        val bucket = pendingDomainsByClass.computeIfAbsent(classId) {
            java.util.Collections.synchronizedSet(mutableSetOf())
        }
        synchronized(bucket) {
            bucket.addAll(domains)
        }

        debounceJobs[classId]?.cancel()
        debounceJobs[classId] = syncScope.launch {
            delay(WRITE_DEBOUNCE_MS)
            val flushedDomains = synchronized(bucket) {
                val copy = bucket.toSet()
                bucket.clear()
                copy
            }
            if (flushedDomains.isEmpty()) return@launch
            try {
                writePulseNow(db, classId, flushedDomains)
            } catch (e: Exception) {
                Log.w(TAG, "Failed writing activity pulse for $classId: ${e.message}")
            }
        }
    }

    private fun writePulseNow(
        db: FirebaseFirestore,
        classId: String,
        domains: Set<ActivityPulseDomain>
    ) {
        val nowMs = System.currentTimeMillis()
        val payload = buildPulseMergePayload(domains, nowMs)
        db.collection("classrooms").document(classId)
            .collection(META_COLLECTION).document(PULSE_DOC_ID)
            .set(payload, SetOptions.merge())
    }

    /**
     * `classrooms/{classId}/meta/activity_pulse` belgesini tek okuma ile getirir.
     * Belge yoksa veya okuma başarısız olursa `null` döner (çağıran taraf standart akışa düşer).
     */
    suspend fun fetchActivityPulse(
        db: FirebaseFirestore,
        classId: String,
        context: Context? = null
    ): ClassActivityPulse? {
        if (classId.isBlank() || classId == "default") return null
        return try {
            val snap = db.collection("classrooms").document(classId)
                .collection(META_COLLECTION).document(PULSE_DOC_ID)
                .get()
                .await()
            val parsed = parsePulseSnapshot(snap)
            cachedPulseByClass[classId] = System.currentTimeMillis() to parsed
            parsed
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(context, "BgSync.activityPulse")
            }
            null
        }
    }

    /**
     * Ön plan ekranları (örn. Veli Günün Soruları) için kısa süreli bellek önbellekli
     * 1 belgelik `meta/activity_pulse` okuyucusu. 90 saniye içinde birden fazla ekran/sekme
     * aynı nabız belgesini tekrar okumaz.
     */
    suspend fun fetchActivityPulseCached(
        context: Context,
        classId: String,
        ttlMs: Long = FOREGROUND_PULSE_CACHE_TTL_MS,
        force: Boolean = false
    ): ClassActivityPulse? {
        if (classId.isBlank() || classId == "default") return null
        val now = System.currentTimeMillis()
        if (!force) {
            val cached = cachedPulseByClass[classId]
            if (cached != null && (now - cached.first) < ttlMs) {
                return cached.second
            }
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return cachedPulseByClass[classId]?.second
        val appCtx = context.applicationContext ?: context
        val db = try {
            FirestoreProvider.get(appCtx)
        } catch (_: Exception) {
            return cachedPulseByClass[classId]?.second
        }
        if (!force) {
            inFlightPulseJobs[classId]?.takeIf { it.isActive }?.let { existing ->
                return try {
                    existing.await()
                } catch (_: Exception) {
                    cachedPulseByClass[classId]?.second
                }
            }
        }
        val deferred = kotlinx.coroutines.CompletableDeferred<ClassActivityPulse?>()
        val prev = inFlightPulseJobs.putIfAbsent(classId, deferred)
        if (prev != null && prev.isActive && !force) {
            return try {
                prev.await()
            } catch (_: Exception) {
                cachedPulseByClass[classId]?.second
            }
        }
        if (force) {
            inFlightPulseJobs[classId] = deferred
        }
        return try {
            val result = fetchActivityPulse(db, classId, appCtx)
            deferred.complete(result)
            result
        } catch (e: Exception) {
            deferred.complete(null)
            cachedPulseByClass[classId]?.second
        } finally {
            inFlightPulseJobs.remove(classId, deferred)
        }
    }

    /**
     * Bir modül için son senkronize edilen nabız damgası (`domainTs`) ve yerel kontrol zamanını okur.
     */
    fun getDomainSyncState(
        context: Context,
        classId: String,
        domain: ActivityPulseDomain
    ): Pair<Long, Long> {
        if (classId.isBlank() || classId == "default") return 0L to 0L
        return try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val syncedDomainTs = prefs.getLong("${KEY_SYNCED_DOMAIN_TS_PREFIX}${classId}_${domain.fieldName}", 0L)
            val syncedLocalAt = prefs.getLong("${KEY_SYNCED_LOCAL_AT_PREFIX}${classId}_${domain.fieldName}", 0L)
            syncedDomainTs to syncedLocalAt
        } catch (_: Exception) {
            0L to 0L
        }
    }

    /**
     * Bir modül sunucudan başarıyla okunduğunda (veya öğretmen yeni kaydettiğinde)
     * son eşleşen nabız damgasını ve yerel kontrol zamanını kalıcı olarak kaydeder.
     */
    fun recordDomainSynced(
        context: Context,
        classId: String,
        domain: ActivityPulseDomain,
        pulseDomainTs: Long,
        syncedAtMs: Long = System.currentTimeMillis()
    ) {
        if (classId.isBlank() || classId == "default") return
        try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val editor = prefs.edit()
                .putLong("${KEY_SYNCED_LOCAL_AT_PREFIX}${classId}_${domain.fieldName}", syncedAtMs)
            if (pulseDomainTs > 0L) {
                editor.putLong("${KEY_SYNCED_DOMAIN_TS_PREFIX}${classId}_${domain.fieldName}", pulseDomainTs)
            }
            editor.apply()
        } catch (_: Exception) {
        }
    }

    /**
     * Nadiren değişen modüller (Ders Programı, Oturma Planı, Gruplar, Hediye Etkinliği, Doğum Günü)
     * için saat kaymasına dayanıklı nabız + TTL okuma kararı:
     * - [force] == true -> her zaman oku.
     * - [pulse] başlatılmış ve `domainTs > 0L` ise:
     *   - `domainTs != lastSyncedDomainTs` -> öğretmen yeni güncelleme yaptı, TTL beklemeden HEMEN oku!
     *   - `domainTs == lastSyncedDomainTs` ve yerel veri mevcut (veya son kontrol yapılmış) -> ATLA (0 okuma)!
     * - [pulse] yok/başlatılmamış veya bu modülün damgası henüz 0 (eski APK uyumluluğu) ise:
     *   - Standart [fallbackTtlMs] süresine göre karar ver.
     */
    fun shouldFetchWithPulseAndTtl(
        pulse: ClassActivityPulse?,
        domain: ActivityPulseDomain,
        lastSyncedDomainTs: Long,
        lastLocalSyncAtMs: Long,
        hasLocalData: Boolean,
        nowMs: Long = System.currentTimeMillis(),
        fallbackTtlMs: Long = 30L * 60_000L,
        force: Boolean = false
    ): Boolean {
        if (force) return true
        if (pulse != null && pulse.initialized) {
            val domainTs = pulse.timestampFor(domain)
            if (domainTs > 0L) {
                if (lastSyncedDomainTs != domainTs) return true
                return !hasLocalData && lastLocalSyncAtMs <= 0L
            }
        }
        if (lastLocalSyncAtMs <= 0L) return true
        if (nowMs < lastLocalSyncAtMs) return true
        return (nowMs - lastLocalSyncAtMs) >= fallbackTtlMs.coerceAtLeast(0L)
    }

    /**
     * Belirli bir modülün (`domain`) yerel son senkronizasyon zamanı (`lastLocalSyncMs`)
     * göz önüne alındığında sunucudan yeniden okunması gerekip gerekmediğini hesaplar.
     * - [requirePositiveDomainStamp] = true iken (örn. yeni eklenen `DAILY_QUIZZES` alanı),
     *   sunucudaki nabız belgesinde bu alan henüz hiç yazılmamışsa (`domainTs <= 0`) geriye dönük
     *   uyumluluk adına `null` (bilinmiyor -> delta/TTL akışına düş) döner.
     */
    fun hasDomainChangedSince(
        pulse: ClassActivityPulse?,
        domain: ActivityPulseDomain,
        lastLocalSyncMs: Long,
        requirePositiveDomainStamp: Boolean = true,
        skewToleranceMs: Long = DEFAULT_CLOCK_SKEW_TOLERANCE_MS
    ): Boolean? {
        if (pulse == null || !pulse.initialized || lastLocalSyncMs <= 0L) return null
        val domainTs = pulse.timestampFor(domain)
        if (domainTs <= 0L) {
            return if (requirePositiveDomainStamp) null else false
        }
        val threshold = (lastLocalSyncMs - skewToleranceMs.coerceAtLeast(0L)).coerceAtLeast(0L)
        return domainTs > threshold
    }

    fun parsePulseSnapshot(snapshot: DocumentSnapshot?): ClassActivityPulse? {
        if (snapshot == null || !snapshot.exists()) return null
        val initialized = snapshot.getBoolean("initialized") == true
        if (!initialized) return null
        val updatedAt = snapshot.getLong("updatedAt") ?: 0L
        val domainMap = mutableMapOf<ActivityPulseDomain, Long>()
        ActivityPulseDomain.entries.forEach { domain ->
            val ts = snapshot.getLong(domain.fieldName) ?: 0L
            if (ts > 0L) {
                domainMap[domain] = ts
            }
        }
        val effectiveUpdatedAt = maxOf(updatedAt, domainMap.values.maxOrNull() ?: 0L)
        return ClassActivityPulse(
            initialized = true,
            updatedAt = effectiveUpdatedAt,
            domainTimestamps = domainMap
        )
    }

    fun buildPulseMergePayload(
        domains: Set<ActivityPulseDomain>,
        nowMs: Long
    ): Map<String, Any> {
        val map = LinkedHashMap<String, Any>(domains.size + 2)
        map["initialized"] = true
        map["updatedAt"] = nowMs
        domains.forEach { domain ->
            map[domain.fieldName] = nowMs
        }
        return map
    }

    /**
     * Son senkronizasyon imlecinden (`sinceMs`) bu yana sınıfta herhangi bir hareket olup olmadığını belirler.
     * [pulse] yoksa veya `sinceMs <= 0` ise güvenli varsayılan olarak `true` döner.
     */
    fun hasAnyNewActivity(
        pulse: ClassActivityPulse?,
        sinceMs: Long,
        skewToleranceMs: Long = DEFAULT_CLOCK_SKEW_TOLERANCE_MS
    ): Boolean {
        if (pulse == null || !pulse.initialized || sinceMs <= 0L) return true
        val threshold = (sinceMs - skewToleranceMs.coerceAtLeast(0L)).coerceAtLeast(0L)
        return pulse.updatedAt > threshold
    }

    /**
     * Belirli bir modülün (`domain`) son taramadan bu yana güncellenip güncellenmediğini belirler.
     * [pulse] başlatılmamışsa veya `sinceMs <= 0` ise güvenli varsayılan olarak `true` döner.
     */
    fun shouldFetchDomain(
        pulse: ClassActivityPulse?,
        domain: ActivityPulseDomain,
        sinceMs: Long,
        skewToleranceMs: Long = DEFAULT_CLOCK_SKEW_TOLERANCE_MS
    ): Boolean {
        if (pulse == null || !pulse.initialized || sinceMs <= 0L) return true
        val domainTs = pulse.timestampFor(domain)
        if (domainTs <= 0L) return false
        val threshold = (sinceMs - skewToleranceMs.coerceAtLeast(0L)).coerceAtLeast(0L)
        return domainTs > threshold
    }
}
