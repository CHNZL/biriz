package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.model.BirthdayGiftClaim
import com.example.data.model.BirthdayGiftEntry
import com.example.data.model.BirthdayGiftScheduleConfig
import com.example.data.model.GiftEventClaim
import com.example.data.model.GiftEventEngine
import com.example.data.model.StarRewardRecord
import com.example.data.model.Student
import com.example.util.FirestoreProvider
import com.example.util.FirestoreQuotaGuard
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await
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
    private const val KEY_BDAY_CLAIM_PREFIX = "bday_claim_"
    private const val KEY_BDAY_ALL_CLAIMS_PREFIX = "bday_all_claims_"
    private const val KEY_RECEIVED_GIFTS_PREFIX = "recv_gifts_"
    private const val KEY_SENT_CLAIMS_PREFIX = "sent_claims_"
    private const val KEY_BDAY_NOTIFIED_PREFIX = "bday_notified_"

    private const val COLL_CONFIG = "gift_event_config"
    private const val DOC_BIRTHDAYS = "birthdays"
    private const val COLL_CLAIMS = "gift_event_claims"

    const val CONFIG_TTL_MS = 30L * 60_000L
    const val HISTORY_TTL_MS = 10L * 60_000L
    const val TEACHER_REFRESH_COOLDOWN_MS = 30_000L

    private val lastBdayCfgFetchMs = ConcurrentHashMap<String, Long>()
    private val lastBdayClaimFetchMs = ConcurrentHashMap<String, Long>()
    private val lastTeacherBdayClaimsFetchMs = ConcurrentHashMap<String, Long>()
    private val lastHistoryFetchMs = ConcurrentHashMap<String, Long>()
    private val prefsLock = Any()

    data class BirthdayOpenResult(
        val success: Boolean,
        val claim: BirthdayGiftClaim? = null,
        val alreadyOpened: Boolean = false,
        val message: String = ""
    )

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

    suspend fun fetchBirthdayConfigIfStale(
        context: Context,
        classId: String,
        force: Boolean = false,
        ttlMs: Long = CONFIG_TTL_MS
    ): BirthdayGiftScheduleConfig? {
        if (classId.isBlank() || classId == "default") return null
        val appCtx = context.applicationContext ?: context
        val local = loadBirthdayConfigLocal(appCtx, classId)
        val nowMs = System.currentTimeMillis()
        if (!force && !shouldFetch(lastBdayCfgFetchMs[classId] ?: 0L, nowMs, ttlMs)) {
            return local
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return local
        val db = getFirestore(appCtx) ?: return local

        return try {
            val snap = db.collection("classrooms").document(classId)
                .collection(COLL_CONFIG).document(DOC_BIRTHDAYS)
                .get()
                .await()
            lastBdayCfgFetchMs[classId] = System.currentTimeMillis()
            if (!snap.exists()) return local
            val parsed = parseBirthdayConfigFromSnapshot(snap)
            if (parsed != null) {
                saveBirthdayConfigLocal(appCtx, classId, parsed)
                parsed
            } else {
                local
            }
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
        val stamped = config.copy(updatedAt = System.currentTimeMillis())
        saveBirthdayConfigLocal(appCtx, classId, stamped)
        val db = getFirestore(appCtx) ?: return false
        return try {
            db.collection("classrooms").document(classId)
                .collection(COLL_CONFIG).document(DOC_BIRTHDAYS)
                .set(birthdayConfigToFirestoreMap(stamped), SetOptions.merge())
                .await()
            lastBdayCfgFetchMs[classId] = System.currentTimeMillis()
            true
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "bday_save:$classId", classId, "gift_event")
            } else {
                Log.w(TAG, "saveBirthdayConfig hatası: ${e.message}")
            }
            false
        }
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
        if (!force && !shouldFetch(lastBdayClaimFetchMs[cacheKey] ?: 0L, nowMs, HISTORY_TTL_MS)) {
            return local
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return local
        val db = getFirestore(appCtx) ?: return local

        val docId = GiftEventEngine.birthdayClaimDocId(studentId, scheduledDateYmd)
        return try {
            val snap = db.collection("classrooms").document(classId)
                .collection(COLL_CLAIMS).document(docId)
                .get()
                .await()
            lastBdayClaimFetchMs[cacheKey] = System.currentTimeMillis()
            if (!snap.exists()) return local
            val parsed = parseBirthdayClaimFromSnapshot(snap)
            if (parsed != null) {
                saveBirthdayClaimLocal(appCtx, classId, parsed)
                parsed
            } else {
                local
            }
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
        val nowMs = System.currentTimeMillis()
        val targetStars = entry.starCount.coerceIn(1, 500)

        return try {
            val pair = db.runTransaction { tx ->
                val existing = tx.get(claimRef)
                if (existing.exists()) {
                    val parsed = parseBirthdayClaimFromSnapshot(existing)
                    if (parsed != null && parsed.isOpened) {
                        return@runTransaction parsed to true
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
                tx.set(claimRef, birthdayClaimToFirestoreMap(fresh))
                fresh to false
            }.await()

            val (claim, wasAlreadyOpened) = pair
            saveBirthdayClaimLocal(appCtx, classId, claim)
            lastBdayClaimFetchMs["${classId}_${student.id}_${entry.scheduledDateYmd}"] = System.currentTimeMillis()

            // Deterministik ID ile yıldız kaydını ekle (çift yıldız riski sıfır!)
            val starRec = GiftEventEngine.buildBirthdayGiftStarRecord(
                classId = classId,
                student = student,
                entry = entry.copy(starCount = claim.awardedStars),
                timestampMs = claim.openedAt
            )
            StarRewardPersistenceHelper.addStarRecords(appCtx, classId, listOf(starRec))

            BirthdayOpenResult(
                success = true,
                claim = claim,
                alreadyOpened = wasAlreadyOpened,
                message = if (wasAlreadyOpened) {
                    "Doğum günü hediyen (+${claim.awardedStars} ⭐) zaten açılmıştı!"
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
     * Veli "Hediyelerim" sekmesine girdiğinde tek seferlik (10 dk TTL korumalı) olarak:
     * - Çocuğa gelen tüm hediye yıldız kayıtlarını (Doğum günü + Öğretmen sürprizleri + Arkadaş hediyeleri)
     * - Çocuğun tüm kampanyalarda arkadaşlarına gönderdiği hediyeleri
     * buluttan tazeler ve yerel önbelleğe yazar.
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
            // 1. Çocuğun yıldız kayıtlarından yalnızca hediye kategorisini süz (composite index gerektirmez!)
            val starsSnap = db.collection("classrooms").document(classId)
                .collection("stars")
                .whereEqualTo("studentId", studentId)
                .get()
                .await()
            val received = starsSnap.documents.mapNotNull { doc ->
                val catId = doc.getString("categoryId").orEmpty()
                val count = (doc.getLong("starCount") ?: 0L).toInt()
                if (catId != GiftEventEngine.GIFT_CATEGORY_ID || count <= 0) return@mapNotNull null
                StarRewardRecord(
                    id = doc.id,
                    classId = classId,
                    studentId = studentId,
                    studentName = doc.getString("studentName").orEmpty(),
                    studentNumber = doc.getString("studentNumber").orEmpty(),
                    categoryId = catId,
                    categoryName = doc.getString("categoryName").orEmpty(),
                    starCount = count,
                    note = doc.getString("note").orEmpty(),
                    isLuckyBonus = doc.getBoolean("isLuckyBonus") ?: false,
                    timestamp = doc.getLong("timestamp") ?: 0L
                )
            }.sortedByDescending { it.timestamp }

            // 2. Çocuğun tüm kampanyalardaki gönderim kayıtları (yıl boyu en fazla 1-6 belge!)
            val claimsSnap = db.collection("classrooms").document(classId)
                .collection(COLL_CLAIMS)
                .whereEqualTo("studentId", studentId)
                .get()
                .await()
            val sentClaims = claimsSnap.documents.mapNotNull { doc ->
                if (doc.getString("claimType") == "birthday") return@mapNotNull null
                GiftEventPersistenceHelper.parseClaimSnapshotPublic(doc)
                    ?.takeIf { it.sharedAllocations.isNotEmpty() }
            }.sortedByDescending { it.lastSharedAt.takeIf { ts -> ts > 0L } ?: it.openedAt }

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
}
