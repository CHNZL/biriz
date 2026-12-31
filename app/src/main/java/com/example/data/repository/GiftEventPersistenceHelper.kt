package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.model.GiftEventClaim
import com.example.data.model.GiftEventConfig
import com.example.data.model.GiftEventEngine
import com.example.data.model.GiftEventTheme
import com.example.data.model.GiftSharingRule
import com.example.data.model.NotificationType
import com.example.data.model.Student
import com.example.util.CloudflarePushRelayHelper
import com.example.util.FirestoreProvider
import com.example.util.FirestoreQuotaGuard
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Sürpriz Hediye & Paylaşım Etkinliği için ULTRA KOTA DOSTU kalıcı depolama ve Firestore yöneticisi.
 *
 * Kota Koruma Garantileri:
 * 1. Sıfır kalıcı Snapshot Listener (boştayken 0 gerçek zamanlı dinleyici yükü).
 * 2. Kampanya ayarı tek belgedir (`gift_event_config/active`) ve 30 dk TTL önbellekle tek seferlik okunur.
 * 3. Öğrenci katılım kaydı öğrenci başına ayrı belgedir (`gift_event_claims/{campaignId}_{studentId}`)
 *    — 30 öğrenci aynı anda açsa bile yazma çakışması olmaz; veli yalnızca kendi çocuğunun 1 belgesini okur.
 * 4. Kutu açma ve kısmi/tam paylaşım işlemleri atomik Firestore Transaction + deterministik yıldız ID'leri ile
 *    çift açılımı ve çift yıldızı kesin olarak önler.
 */
object GiftEventPersistenceHelper {

    private const val TAG = "GiftEventPersistence"
    private const val PREFS_NAME = "biriz_gift_event_prefs"
    private const val KEY_CONFIG_PREFIX = "gift_cfg_"
    private const val KEY_CLAIM_PREFIX = "gift_claim_"
    private const val KEY_CLASS_CLAIMS_PREFIX = "gift_class_claims_"
    private const val KEY_NOTIFIED_CAMPAIGN_PREFIX = "gift_notified_"
    private const val KEY_CLAIM_FETCH_AT_PREFIX = "gift_claim_fetch_at_"

    private const val COLL_CONFIG = "gift_event_config"
    private const val DOC_ACTIVE_CONFIG = "active"
    private const val COLL_CLAIMS = "gift_event_claims"

    const val CONFIG_SYNC_TTL_MS = 30L * 60_000L
    const val CLAIM_SYNC_TTL_MS = 10L * 60_000L
    const val OPENED_CLAIM_SYNC_TTL_MS = 6L * 60L * 60_000L
    const val TEACHER_CLAIMS_REFRESH_COOLDOWN_MS = 30_000L

    private val lastConfigFetchMs = ConcurrentHashMap<String, Long>()
    private val lastClaimFetchMs = ConcurrentHashMap<String, Long>()
    private val lastTeacherClaimsFetchMs = ConcurrentHashMap<String, Long>()
    private val prefsLock = Any()

    data class BoxOpenResult(
        val success: Boolean,
        val claim: GiftEventClaim? = null,
        val alreadyOpened: Boolean = false,
        val message: String = ""
    )

    data class PeerGiftSendResult(
        val success: Boolean,
        val claim: GiftEventClaim? = null,
        val sentStarsCount: Int = 0,
        val recipientCount: Int = 0,
        val message: String = ""
    )

    private fun getFirestore(context: Context): FirebaseFirestore? {
        return try {
            FirestoreProvider.get(context)
        } catch (_: Exception) {
            null
        }
    }

    fun shouldRunTtlFetch(lastMs: Long, nowMs: Long, ttlMs: Long): Boolean {
        if (lastMs <= 0L || nowMs < lastMs) return true
        return (nowMs - lastMs) >= ttlMs.coerceAtLeast(0L)
    }

    // =========================================================================
    // Yerel Önbellek (SharedPreferences)
    // =========================================================================

    fun loadConfigLocal(context: Context, classId: String): GiftEventConfig? {
        if (classId.isBlank() || classId == "default") return null
        return synchronized(prefsLock) {
            try {
                val raw = context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString("$KEY_CONFIG_PREFIX$classId", null)
                    ?: return@synchronized null
                parseConfigFromJson(JSONObject(raw))
            } catch (_: Exception) {
                null
            }
        }
    }

    fun saveConfigLocal(context: Context, classId: String, config: GiftEventConfig) {
        if (classId.isBlank() || classId == "default") return
        synchronized(prefsLock) {
            try {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString("$KEY_CONFIG_PREFIX$classId", configToJson(config).toString())
                    .apply()
            } catch (_: Exception) {
            }
        }
    }

    fun loadStudentClaimLocal(
        context: Context,
        classId: String,
        campaignId: String,
        studentId: String
    ): GiftEventClaim? {
        if (classId.isBlank() || campaignId.isBlank() || studentId.isBlank()) return null
        return synchronized(prefsLock) {
            try {
                val key = "$KEY_CLAIM_PREFIX${classId}_${campaignId}_$studentId"
                val raw = context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString(key, null)
                    ?: return@synchronized null
                parseClaimFromJson(JSONObject(raw))
            } catch (_: Exception) {
                null
            }
        }
    }

    fun saveStudentClaimLocal(context: Context, classId: String, claim: GiftEventClaim) {
        if (classId.isBlank() || claim.campaignId.isBlank() || claim.studentId.isBlank()) return
        synchronized(prefsLock) {
            try {
                val key = "$KEY_CLAIM_PREFIX${classId}_${claim.campaignId}_${claim.studentId}"
                val cacheKey = "${classId}_${claim.campaignId}_${claim.studentId}"
                val nowMs = System.currentTimeMillis()
                lastClaimFetchMs[cacheKey] = nowMs
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(key, claimToJson(claim).toString())
                    .putLong("$KEY_CLAIM_FETCH_AT_PREFIX$cacheKey", nowMs)
                    .apply()
            } catch (_: Exception) {
            }
        }
    }

    fun loadClassClaimsLocal(context: Context, classId: String, campaignId: String): List<GiftEventClaim> {
        if (classId.isBlank() || campaignId.isBlank()) return emptyList()
        return synchronized(prefsLock) {
            try {
                val raw = context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString("$KEY_CLASS_CLAIMS_PREFIX${classId}_$campaignId", null)
                    ?: return@synchronized emptyList()
                val arr = JSONArray(raw)
                val list = mutableListOf<GiftEventClaim>()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { obj ->
                        parseClaimFromJson(obj)?.let { list.add(it) }
                    }
                }
                list
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    fun saveClassClaimsLocal(
        context: Context,
        classId: String,
        campaignId: String,
        claims: List<GiftEventClaim>
    ) {
        if (classId.isBlank() || campaignId.isBlank()) return
        synchronized(prefsLock) {
            try {
                val arr = JSONArray()
                claims.forEach { arr.put(claimToJson(it)) }
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString("$KEY_CLASS_CLAIMS_PREFIX${classId}_$campaignId", arr.toString())
                    .apply()
            } catch (_: Exception) {
            }
        }
    }

    fun hasNotifiedCampaignLocally(context: Context, classId: String, campaignId: String): Boolean {
        if (classId.isBlank() || campaignId.isBlank()) return true
        return synchronized(prefsLock) {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean("$KEY_NOTIFIED_CAMPAIGN_PREFIX${classId}_$campaignId", false)
        }
    }

    fun markCampaignNotifiedLocally(context: Context, classId: String, campaignId: String) {
        if (classId.isBlank() || campaignId.isBlank()) return
        synchronized(prefsLock) {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("$KEY_NOTIFIED_CAMPAIGN_PREFIX${classId}_$campaignId", true)
                .apply()
        }
    }

    // =========================================================================
    // Bulut Okuma (Tek Seferlik + TTL Önbellek -> 0 Kalıcı Listener!)
    // =========================================================================

    suspend fun fetchConfigIfStale(
        context: Context,
        classId: String,
        force: Boolean = false,
        ttlMs: Long = CONFIG_SYNC_TTL_MS
    ): GiftEventConfig? {
        if (classId.isBlank() || classId == "default") return null
        val appCtx = context.applicationContext ?: context
        val local = loadConfigLocal(appCtx, classId)
        val nowMs = System.currentTimeMillis()
        val (lastDomainTs, persistedSyncAt) = com.example.util.ClassActivityPulseHelper.getDomainSyncState(
            appCtx, classId, com.example.util.ActivityPulseDomain.GIFT_EVENT
        )
        val effectiveLastMs = maxOf(lastConfigFetchMs[classId] ?: 0L, persistedSyncAt)
        val pulse = if (force) null else com.example.util.ClassActivityPulseHelper.fetchActivityPulseCached(appCtx, classId)
        val shouldFetch = com.example.util.ClassActivityPulseHelper.shouldFetchWithPulseAndTtl(
            pulse = pulse,
            domain = com.example.util.ActivityPulseDomain.GIFT_EVENT,
            lastSyncedDomainTs = lastDomainTs,
            lastLocalSyncAtMs = effectiveLastMs,
            hasLocalData = local != null,
            nowMs = nowMs,
            fallbackTtlMs = ttlMs,
            force = force
        )
        if (!shouldFetch) {
            return local
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return local
        }
        val db = getFirestore(appCtx) ?: return local
        val docRef = db.collection("classrooms").document(classId)
            .collection(COLL_CONFIG).document(DOC_ACTIVE_CONFIG)
        val pulseDomainTs = pulse?.timestampFor(com.example.util.ActivityPulseDomain.GIFT_EVENT) ?: 0L
        return try {
            val snap = docRef.get().await()
            val syncedAt = System.currentTimeMillis()
            lastConfigFetchMs[classId] = syncedAt
            com.example.util.ClassActivityPulseHelper.recordDomainSynced(
                appCtx, classId, com.example.util.ActivityPulseDomain.GIFT_EVENT, pulseDomainTs, syncedAt
            )
            if (!snap.exists()) {
                return local
            }
            val parsed = parseConfigFromSnapshot(snap)
            if (parsed != null) {
                saveConfigLocal(appCtx, classId, parsed)
                parsed
            } else {
                local
            }
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "gift_cfg:$classId", classId, "gift_event")
            } else {
                Log.w(TAG, "fetchConfigIfStale hatası: ${e.message}")
            }
            local
        }
    }

    suspend fun saveConfig(
        context: Context,
        classId: String,
        config: GiftEventConfig,
        notifyParentsNow: Boolean = false
    ): Boolean {
        if (classId.isBlank() || classId == "default") return false
        val appCtx = context.applicationContext ?: context
        val stamped = config.copy(updatedAt = System.currentTimeMillis())
        saveConfigLocal(appCtx, classId, stamped)
        val db = getFirestore(appCtx) ?: return false
        val docRef = db.collection("classrooms").document(classId)
            .collection(COLL_CONFIG).document(DOC_ACTIVE_CONFIG)
        return try {
            docRef.set(configToFirestoreMap(stamped), SetOptions.merge()).await()
            val savedAt = System.currentTimeMillis()
            lastConfigFetchMs[classId] = savedAt
            com.example.util.ClassActivityPulseHelper.markActivity(
                appCtx, classId, com.example.util.ActivityPulseDomain.GIFT_EVENT
            )
            com.example.util.ClassActivityPulseHelper.recordDomainSynced(
                appCtx, classId, com.example.util.ActivityPulseDomain.GIFT_EVENT, 0L, savedAt
            )

            if (notifyParentsNow && stamped.isEnabled && stamped.openImmediately) {
                val targetIds = stamped.testOnlyStudentId.trim()
                    .takeIf { it.isNotBlank() }
                    ?.let { listOf(it) }
                    ?: emptyList()
                CloudflarePushRelayHelper.notifyPush(
                    classId = classId,
                    targetRole = "parent",
                    targetStudentIds = targetIds,
                    title = stamped.theme.notificationOpenTitle,
                    body = stamped.theme.notificationOpenBody,
                    type = NotificationType.STAR_REWARD,
                    notifId = "gift_open_${stamped.campaignId}",
                    targetSubPage = "GIFT_EVENT",
                    targetId = stamped.testOnlyStudentId.trim()
                )
            }
            true
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            false
        }
    }

    suspend fun fetchStudentClaimIfStale(
        context: Context,
        classId: String,
        campaignId: String,
        studentId: String,
        force: Boolean = false,
        ttlMs: Long = CLAIM_SYNC_TTL_MS
    ): GiftEventClaim? {
        if (classId.isBlank() || campaignId.isBlank() || studentId.isBlank()) return null
        val appCtx = context.applicationContext ?: context
        val local = loadStudentClaimLocal(appCtx, classId, campaignId, studentId)
        val cacheKey = "${classId}_${campaignId}_$studentId"
        val prefs = try {
            appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        } catch (_: Exception) {
            null
        }
        val nowMs = System.currentTimeMillis()
        val persistedLastMs = synchronized(prefsLock) {
            prefs?.getLong("$KEY_CLAIM_FETCH_AT_PREFIX$cacheKey", 0L) ?: 0L
        }
        val lastMs = maxOf(lastClaimFetchMs[cacheKey] ?: 0L, persistedLastMs)
        val effectiveTtlMs = if (local?.isOpened == true) maxOf(ttlMs, OPENED_CLAIM_SYNC_TTL_MS) else ttlMs
        if (!force && !shouldRunTtlFetch(lastMs, nowMs, effectiveTtlMs)) {
            lastClaimFetchMs[cacheKey] = lastMs
            return local
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return local
        }
        val db = getFirestore(appCtx) ?: return local
        val docId = "${campaignId}_$studentId"
        val docRef = db.collection("classrooms").document(classId)
            .collection(COLL_CLAIMS).document(docId)
        return try {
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
            val fetchedAt = System.currentTimeMillis()
            lastClaimFetchMs[cacheKey] = fetchedAt
            synchronized(prefsLock) {
                prefs?.edit()?.putLong("$KEY_CLAIM_FETCH_AT_PREFIX$cacheKey", fetchedAt)?.apply()
            }
            if (!snap.exists()) return local
            val parsed = parseClaimFromSnapshot(snap)
            if (parsed != null) {
                saveStudentClaimLocal(appCtx, classId, parsed)
                parsed
            } else {
                local
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "gift_claim:$cacheKey", classId, "gift_event")
            } else {
                Log.w(TAG, "fetchStudentClaimIfStale hatası: ${e.message}")
            }
            local
        }
    }

    suspend fun fetchClassClaimsForTeacher(
        context: Context,
        classId: String,
        campaignId: String,
        force: Boolean = false
    ): List<GiftEventClaim> {
        if (classId.isBlank() || campaignId.isBlank()) return emptyList()
        val appCtx = context.applicationContext ?: context
        val local = loadClassClaimsLocal(appCtx, classId, campaignId)
        val cacheKey = "${classId}_$campaignId"
        val nowMs = System.currentTimeMillis()
        val lastMs = lastTeacherClaimsFetchMs[cacheKey] ?: 0L
        if (!force && !shouldRunTtlFetch(lastMs, nowMs, TEACHER_CLAIMS_REFRESH_COOLDOWN_MS)) {
            return local
        }
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return local
        }
        val db = getFirestore(appCtx) ?: return local
        return try {
            val querySnap = db.collection("classrooms").document(classId)
                .collection(COLL_CLAIMS)
                .whereEqualTo("campaignId", campaignId)
                .get()
                .await()
            lastTeacherClaimsFetchMs[cacheKey] = System.currentTimeMillis()
            val claims = querySnap.documents.mapNotNull { parseClaimFromSnapshot(it) }
            saveClassClaimsLocal(appCtx, classId, campaignId, claims)
            claims
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "gift_teacher_claims:$cacheKey", classId, "gift_event")
            } else {
                Log.w(TAG, "fetchClassClaimsForTeacher hatası: ${e.message}")
            }
            local
        }
    }

    // =========================================================================
    // Atomik Kutu Açma & Kısmi/Tam Arkadaş Paylaşımı (Çift Yıldız Korumalı)
    // =========================================================================

    suspend fun openGiftBoxAtomic(
        context: Context,
        classId: String,
        config: GiftEventConfig,
        student: Student,
        selectedBoxIndex: Int
    ): BoxOpenResult {
        if (classId.isBlank() || config.campaignId.isBlank() || student.id.isBlank()) {
            return BoxOpenResult(false, message = "Geçersiz kampanya veya öğrenci bilgisi.")
        }
        if (selectedBoxIndex !in 0..3) {
            return BoxOpenResult(false, message = "Lütfen 4 hediye kutusundan birini seçin.")
        }
        val appCtx = context.applicationContext ?: context
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return BoxOpenResult(false, message = FirestoreQuotaGuard.QUOTA_USER_MESSAGE)
        }
        val db = getFirestore(appCtx)
            ?: return BoxOpenResult(false, message = "Bulut bağlantısı şu an kullanılamıyor.")

        val docId = "${config.campaignId}_${student.id}"
        val claimRef = db.collection("classrooms").document(classId)
            .collection(COLL_CLAIMS).document(docId)
        val starDocId = GiftEventEngine.teacherGiftStarRecordId(config.campaignId, student.id)
        val starRef = db.collection("classrooms").document(classId)
            .collection("stars").document(starDocId)
        val studentSummaryRef = db.collection("classrooms").document(classId)
            .collection(StarRewardPersistenceHelper.STUDENT_STAR_SUMMARIES_COLLECTION)
            .document(student.id)
        val shuffled = GiftEventEngine.shuffleBoxesForStudent(
            boxValues = config.safeBoxValues,
            campaignId = config.campaignId,
            studentId = student.id
        )
        val chosenStars = shuffled[selectedBoxIndex]
        val nowMs = System.currentTimeMillis()

        data class GiftBoxOpenOutcome(
            val claim: GiftEventClaim,
            val wasAlreadyOpened: Boolean,
            val starRecord: com.example.data.model.StarRewardRecord,
            val starWrittenInTx: Boolean,
            val updatedStudentSummary: StudentStarSummary? = null
        )

        return try {
            val outcome = db.runTransaction { tx ->
                // Tüm tx.get okumaları yazımlardan önce yapılır
                val snap = tx.get(claimRef)
                val existingStar = tx.get(starRef)
                val summarySnap = tx.get(studentSummaryRef)
                val parsedSummary = if (summarySnap.exists() &&
                    summarySnap.getBoolean("initializedByTeacher") == true
                ) {
                    StarRewardPersistenceHelper.parseStudentStarSummaryFromDoc(summarySnap, classId)
                } else {
                    null
                }
                val existing = if (snap.exists()) parseClaimFromSnapshot(snap) else null
                if (existing != null && existing.isOpened) {
                    val healedStar = GiftEventEngine.buildTeacherGiftStarRecord(
                        classId = classId,
                        config = config,
                        student = student,
                        wonStars = existing.wonStars,
                        timestampMs = existing.openedAt.takeIf { it > 0L } ?: nowMs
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
                    GiftBoxOpenOutcome(existing, true, healedStar, healedWritten, updatedSummary)
                } else {
                    val created = GiftEventClaim(
                        id = docId,
                        campaignId = config.campaignId,
                        studentId = student.id,
                        studentName = student.fullName,
                        selectedBoxIndex = selectedBoxIndex,
                        shuffledBoxValues = shuffled,
                        wonStars = chosenStars,
                        openedAt = nowMs,
                        sharedAllocations = emptyMap(),
                        sharedWishTags = emptyMap(),
                        sendBatchCount = 0,
                        lastSharedAt = 0L,
                        eventLabel = "${config.theme.emoji} ${config.theme.peerGiftNoun}"
                    )
                    val starRec = GiftEventEngine.buildTeacherGiftStarRecord(
                        classId = classId,
                        config = config,
                        student = student,
                        wonStars = created.wonStars,
                        timestampMs = created.openedAt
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
                    tx.set(claimRef, claimToFirestoreMap(created))
                    tx.set(starRef, StarRewardPersistenceHelper.buildStarRecordFirestoreMap(classId, starRec))
                    GiftBoxOpenOutcome(created, false, starRec, true, updatedSummary)
                }
            }.await()

            val finalClaim = outcome.claim
            val wasAlreadyOpened = outcome.wasAlreadyOpened
            saveStudentClaimLocal(appCtx, classId, finalClaim)
            lastClaimFetchMs["${classId}_${config.campaignId}_${student.id}"] = System.currentTimeMillis()
            outcome.updatedStudentSummary?.let {
                StarRewardPersistenceHelper.saveStudentStarSummaryLocal(appCtx, classId, it)
            }

            if (outcome.starWrittenInTx) {
                StarRewardPersistenceHelper.recordUploadedStarRecordsLocallyAndSyncSummariesAwait(
                    context = appCtx,
                    classId = classId,
                    uploadedRecords = listOf(outcome.starRecord),
                    alreadySyncedStudentSummaries = outcome.updatedStudentSummary?.let { mapOf(it.studentId to it) } ?: emptyMap(),
                    skipActivityPulse = true
                )
            } else {
                StarRewardPersistenceHelper.mergeExistingCloudStarRecordsLocally(
                    context = appCtx,
                    classId = classId,
                    cloudRecords = listOf(outcome.starRecord)
                )
            }

            BoxOpenResult(
                success = true,
                claim = finalClaim,
                alreadyOpened = wasAlreadyOpened,
                message = if (wasAlreadyOpened) {
                    "Hediye kutun başka bir cihazdan/veliden daha önce açılmıştı (+${finalClaim.wonStars} ⭐)."
                } else {
                    "Tebrikler! +${finalClaim.wonStars} hediye yıldız kazandın!"
                }
            )
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "gift_open:$docId", classId, "gift_event")
            }
            BoxOpenResult(
                success = false,
                message = "Bağlantı sorunu oluştu, lütfen tekrar dene."
            )
        }
    }

    suspend fun sendPeerGiftBatchAtomic(
        context: Context,
        classId: String,
        config: GiftEventConfig,
        sender: Student,
        allStudents: List<Student>,
        draftDeltaMap: Map<String, Int>,
        wishTag: String
    ): PeerGiftSendResult {
        if (classId.isBlank() || config.campaignId.isBlank() || sender.id.isBlank()) {
            return PeerGiftSendResult(false, message = "Geçersiz kampanya bilgisi.")
        }
        val cleanDelta = draftDeltaMap.filterValues { it > 0 }
        val classmates = allStudents.filter { it.id.isNotBlank() && it.id != sender.id }
        val classmateIds = classmates.map { it.id }

        val appCtx = context.applicationContext ?: context
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return PeerGiftSendResult(false, message = FirestoreQuotaGuard.QUOTA_USER_MESSAGE)
        }
        val db = getFirestore(appCtx)
            ?: return PeerGiftSendResult(false, message = "Bulut bağlantısı şu an kullanılamıyor.")

        val docId = "${config.campaignId}_${sender.id}"
        val claimRef = db.collection("classrooms").document(classId)
            .collection(COLL_CLAIMS).document(docId)
        val nowMs = System.currentTimeMillis()
        val cleanWish = wishTag.trim()

        return try {
            val txResult = db.runTransaction { tx ->
                val snap = tx.get(claimRef)
                val current = if (snap.exists()) parseClaimFromSnapshot(snap) else null
                if (current == null || !current.isOpened) {
                    return@runTransaction Triple(false, current, "Önce kendi hediye kutunu açmalısın.")
                }
                val err = GiftEventEngine.validateSendBatch(
                    senderId = sender.id,
                    classmateIds = classmateIds,
                    wonStars = current.wonStars,
                    alreadySentMap = current.sharedAllocations,
                    draftDeltaMap = cleanDelta,
                    sharingRule = config.sharingRule,
                    maxPerFriend = config.maxStarsPerFriend
                )
                if (err != null) {
                    return@runTransaction Triple(false, current, err)
                }

                val mergedAllocations = current.sharedAllocations.toMutableMap()
                val mergedWishes = current.sharedWishTags.toMutableMap()
                cleanDelta.forEach { (rid, delta) ->
                    mergedAllocations[rid] = (mergedAllocations[rid] ?: 0) + delta
                    if (cleanWish.isNotBlank()) {
                        mergedWishes[rid] = cleanWish
                    }
                }
                val nextBatchSeq = current.sendBatchCount + 1
                val updated = current.copy(
                    sharedAllocations = mergedAllocations,
                    sharedWishTags = mergedWishes,
                    sendBatchCount = nextBatchSeq,
                    lastSharedAt = nowMs,
                    eventLabel = current.eventLabel.ifBlank { "${config.theme.emoji} ${config.theme.peerGiftNoun}" }
                )
                tx.set(claimRef, claimToFirestoreMap(updated))
                Triple(true, updated, "")
            }.await()

            val (ok, updatedClaim, errMsg) = txResult
            if (!ok || updatedClaim == null) {
                if (updatedClaim != null) {
                    saveStudentClaimLocal(appCtx, classId, updatedClaim)
                    lastClaimFetchMs["${classId}_${config.campaignId}_${sender.id}"] = System.currentTimeMillis()
                }
                return PeerGiftSendResult(false, claim = updatedClaim, message = errMsg.ifBlank { "Gönderim onaylanamadı." })
            }

            saveStudentClaimLocal(appCtx, classId, updatedClaim)
            lastClaimFetchMs["${classId}_${config.campaignId}_${sender.id}"] = System.currentTimeMillis()

            val recipientsById = classmates.associateBy { it.id }
            val peerStarRecords = GiftEventEngine.buildPeerGiftStarRecords(
                classId = classId,
                config = config,
                sender = sender,
                recipientsById = recipientsById,
                deltaAllocations = cleanDelta,
                wishTag = cleanWish,
                batchSeq = updatedClaim.sendBatchCount,
                timestampMs = nowMs
            )

            // Tek toplu batch ile yıldız kayıtlarını yaz; özet güncellemelerini TX yerine 0-okumalı
            // FieldValue.increment WriteBatch ile yap ve activity_pulse fırtınasını önle (bildirimler FCM'den gidiyor).
            if (peerStarRecords.isNotEmpty()) {
                StarRewardPersistenceHelper.addStarRecordsAndAwait(
                    context = appCtx,
                    classId = classId,
                    newRecords = peerStarRecords,
                    useBatchIncrementForBulk = true,
                    skipActivityPulse = true
                )
            }

            // Sessiz tek-öğrenci test modunda DEĞİLSE alıcı arkadaşlara nazik FCM bildirimi gönder
            if (config.testOnlyStudentId.isBlank() && peerStarRecords.isNotEmpty()) {
                val recipientIds = peerStarRecords.map { it.studentId }.distinct()
                val wishPart = if (cleanWish.isNotBlank()) " • $cleanWish" else ""
                CloudflarePushRelayHelper.notifyPush(
                    classId = classId,
                    targetRole = "parent",
                    targetStudentIds = recipientIds,
                    title = "${config.theme.emoji} Arkadaşından ${config.theme.peerGiftNoun}!",
                    body = "${sender.fullName} sana hediye yıldız gönderdi$wishPart",
                    type = NotificationType.STAR_REWARD,
                    notifId = "giftshare_${config.campaignId}_${sender.id}_b${updatedClaim.sendBatchCount}",
                    targetSubPage = "STARS",
                    targetId = ""
                )
            }

            val totalSentThisBatch = cleanDelta.values.sum()
            PeerGiftSendResult(
                success = true,
                claim = updatedClaim,
                sentStarsCount = totalSentThisBatch,
                recipientCount = cleanDelta.size,
                message = "${cleanDelta.size} arkadaşına toplam $totalSentThisBatch ⭐ hediye gönderildi!"
            )
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "gift_share:$docId", classId, "gift_event")
            }
            PeerGiftSendResult(
                success = false,
                message = "Hediyeler gönderilirken bağlantı hatası oluştu, tekrar deneyebilirsin."
            )
        }
    }

    /**
     * Öğretmen Canlı Takip ekranından henüz kutusunu açmayan veya paylaşım hakkı kalan öğrencilere
     * sıfır Firestore kotası tüketen hedefli hatırlatma bildirimi gönderir.
     */
    fun sendTargetedReminderPush(
        classId: String,
        config: GiftEventConfig,
        targetStudentIds: List<String>,
        isForSharing: Boolean
    ): Int {
        val cleanIds = targetStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (classId.isBlank() || cleanIds.isEmpty()) return 0
        val scopedIds = if (config.testOnlyStudentId.isNotBlank()) {
            cleanIds.filter { it == config.testOnlyStudentId.trim() }
        } else {
            cleanIds
        }
        if (scopedIds.isEmpty()) return 0
        val title = if (isForSharing) {
            "${config.theme.emoji} Paylaşım Yıldızların Bekliyor!"
        } else {
            config.theme.notificationOpenTitle
        }
        val body = if (isForSharing) {
            config.theme.reminderUnsharedBody
        } else {
            config.theme.reminderUnopenedBody
        }
        CloudflarePushRelayHelper.notifyPush(
            classId = classId,
            targetRole = "parent",
            targetStudentIds = scopedIds,
            title = title,
            body = body,
            type = NotificationType.STAR_REWARD,
            notifId = "gift_rem_${config.campaignId}_${if (isForSharing) "share" else "open"}_${System.currentTimeMillis() / 60_000L}",
            targetSubPage = "GIFT_EVENT",
            targetId = if (scopedIds.size == 1) scopedIds.first() else ""
        )
        return scopedIds.size
    }

    // =========================================================================
    // JSON & Firestore Dönüştürücüler
    // =========================================================================

    private fun configToJson(c: GiftEventConfig): JSONObject {
        return JSONObject().apply {
            put("campaignId", c.campaignId)
            put("isEnabled", c.isEnabled)
            put("openImmediately", c.openImmediately)
            put("scheduledRevealAtMs", c.scheduledRevealAtMs)
            put("hasEndTime", c.hasEndTime)
            put("endAtMs", c.endAtMs)
            put("theme", c.theme.name)
            put("customTitle", c.customTitle)
            put("boxStarValues", JSONArray(c.safeBoxValues))
            put("sharingRule", c.sharingRule.name)
            put("maxStarsPerFriend", c.maxStarsPerFriend)
            put("teacherGreetingMessage", c.teacherGreetingMessage)
            put("testOnlyStudentId", c.testOnlyStudentId)
            put("updatedAt", c.updatedAt)
        }
    }

    private fun parseConfigFromJson(obj: JSONObject): GiftEventConfig? {
        val campaignId = obj.optString("campaignId", "").trim()
        if (campaignId.isBlank()) return null
        val boxesArr = obj.optJSONArray("boxStarValues")
        val boxes = mutableListOf<Int>()
        if (boxesArr != null) {
            for (i in 0 until boxesArr.length()) {
                val v = boxesArr.optInt(i, 0)
                if (v > 0) boxes.add(v)
            }
        }
        val theme = GiftEventTheme.fromNameSafe(obj.optString("theme", ""))
        return GiftEventConfig(
            campaignId = campaignId,
            isEnabled = obj.optBoolean("isEnabled", false),
            openImmediately = obj.optBoolean("openImmediately", false),
            scheduledRevealAtMs = obj.optLong("scheduledRevealAtMs", GiftEventConfig.defaultNewYearRevealAtMs()),
            hasEndTime = obj.optBoolean("hasEndTime", false),
            endAtMs = obj.optLong("endAtMs", 0L),
            theme = theme,
            customTitle = obj.optString("customTitle", ""),
            boxStarValues = if (boxes.size == 4) boxes else listOf(30, 35, 40, 45),
            sharingRule = GiftSharingRule.fromNameSafe(obj.optString("sharingRule", "")),
            maxStarsPerFriend = obj.optInt("maxStarsPerFriend", 10).coerceIn(1, 50),
            teacherGreetingMessage = obj.optString("teacherGreetingMessage", theme.defaultGreetingTemplate),
            testOnlyStudentId = obj.optString("testOnlyStudentId", ""),
            updatedAt = obj.optLong("updatedAt", 0L)
        )
    }

    private fun configToFirestoreMap(c: GiftEventConfig): Map<String, Any> {
        return mapOf(
            "campaignId" to c.campaignId,
            "isEnabled" to c.isEnabled,
            "openImmediately" to c.openImmediately,
            "scheduledRevealAtMs" to c.scheduledRevealAtMs,
            "hasEndTime" to c.hasEndTime,
            "endAtMs" to c.endAtMs,
            "theme" to c.theme.name,
            "customTitle" to c.customTitle,
            "boxStarValues" to c.safeBoxValues,
            "sharingRule" to c.sharingRule.name,
            "maxStarsPerFriend" to c.maxStarsPerFriend,
            "teacherGreetingMessage" to c.teacherGreetingMessage,
            "testOnlyStudentId" to c.testOnlyStudentId,
            "updatedAt" to c.updatedAt
        )
    }

    private fun parseConfigFromSnapshot(snap: DocumentSnapshot): GiftEventConfig? {
        val campaignId = snap.getString("campaignId")?.trim().orEmpty()
        if (campaignId.isBlank()) return null
        val rawBoxes = (snap.get("boxStarValues") as? List<*>)
            ?.mapNotNull { (it as? Number)?.toInt() }
            ?.filter { it > 0 }
            .orEmpty()
        val theme = GiftEventTheme.fromNameSafe(snap.getString("theme"))
        return GiftEventConfig(
            campaignId = campaignId,
            isEnabled = snap.getBoolean("isEnabled") ?: false,
            openImmediately = snap.getBoolean("openImmediately") ?: false,
            scheduledRevealAtMs = snap.getLong("scheduledRevealAtMs") ?: GiftEventConfig.defaultNewYearRevealAtMs(),
            hasEndTime = snap.getBoolean("hasEndTime") ?: false,
            endAtMs = snap.getLong("endAtMs") ?: 0L,
            theme = theme,
            customTitle = snap.getString("customTitle").orEmpty(),
            boxStarValues = if (rawBoxes.size == 4) rawBoxes else listOf(30, 35, 40, 45),
            sharingRule = GiftSharingRule.fromNameSafe(snap.getString("sharingRule")),
            maxStarsPerFriend = (snap.getLong("maxStarsPerFriend")?.toInt() ?: 10).coerceIn(1, 50),
            teacherGreetingMessage = snap.getString("teacherGreetingMessage") ?: theme.defaultGreetingTemplate,
            testOnlyStudentId = snap.getString("testOnlyStudentId").orEmpty(),
            updatedAt = snap.getLong("updatedAt") ?: 0L
        )
    }

    fun claimToJsonPublic(c: GiftEventClaim): JSONObject = claimToJson(c)
    fun parseClaimJsonPublic(obj: JSONObject): GiftEventClaim? = parseClaimFromJson(obj)
    fun parseClaimSnapshotPublic(snap: DocumentSnapshot): GiftEventClaim? = parseClaimFromSnapshot(snap)

    private fun claimToJson(c: GiftEventClaim): JSONObject {
        return JSONObject().apply {
            put("id", c.id)
            put("campaignId", c.campaignId)
            put("studentId", c.studentId)
            put("studentName", c.studentName)
            put("selectedBoxIndex", c.selectedBoxIndex)
            put("shuffledBoxValues", JSONArray(c.shuffledBoxValues))
            put("wonStars", c.wonStars)
            put("openedAt", c.openedAt)
            put("sendBatchCount", c.sendBatchCount)
            put("lastSharedAt", c.lastSharedAt)
            put("eventLabel", c.eventLabel)
            val allocObj = JSONObject()
            c.sharedAllocations.forEach { (k, v) -> allocObj.put(k, v) }
            put("sharedAllocations", allocObj)
            val wishObj = JSONObject()
            c.sharedWishTags.forEach { (k, v) -> wishObj.put(k, v) }
            put("sharedWishTags", wishObj)
        }
    }

    private fun parseClaimFromJson(obj: JSONObject): GiftEventClaim? {
        val campaignId = obj.optString("campaignId", "").trim()
        val studentId = obj.optString("studentId", "").trim()
        if (campaignId.isBlank() || studentId.isBlank()) return null
        val shuffledArr = obj.optJSONArray("shuffledBoxValues")
        val shuffled = mutableListOf<Int>()
        if (shuffledArr != null) {
            for (i in 0 until shuffledArr.length()) {
                val v = shuffledArr.optInt(i, 0)
                if (v > 0) shuffled.add(v)
            }
        }
        val allocs = mutableMapOf<String, Int>()
        val allocObj = obj.optJSONObject("sharedAllocations")
        if (allocObj != null) {
            val keys = allocObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = allocObj.optInt(k, 0)
                if (v > 0) allocs[k] = v
            }
        }
        val wishes = mutableMapOf<String, String>()
        val wishObj = obj.optJSONObject("sharedWishTags")
        if (wishObj != null) {
            val keys = wishObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = wishObj.optString(k, "")
                if (v.isNotBlank()) wishes[k] = v
            }
        }
        return GiftEventClaim(
            id = obj.optString("id", "${campaignId}_$studentId"),
            campaignId = campaignId,
            studentId = studentId,
            studentName = obj.optString("studentName", ""),
            selectedBoxIndex = obj.optInt("selectedBoxIndex", -1),
            shuffledBoxValues = shuffled,
            wonStars = obj.optInt("wonStars", 0),
            openedAt = obj.optLong("openedAt", 0L),
            sharedAllocations = allocs,
            sharedWishTags = wishes,
            sendBatchCount = obj.optInt("sendBatchCount", 0),
            lastSharedAt = obj.optLong("lastSharedAt", 0L),
            eventLabel = obj.optString("eventLabel", "")
        )
    }

    private fun claimToFirestoreMap(c: GiftEventClaim): Map<String, Any> {
        return mapOf(
            "id" to c.id,
            "campaignId" to c.campaignId,
            "studentId" to c.studentId,
            "studentName" to c.studentName,
            "selectedBoxIndex" to c.selectedBoxIndex,
            "shuffledBoxValues" to c.shuffledBoxValues,
            "wonStars" to c.wonStars,
            "openedAt" to c.openedAt,
            "sharedAllocations" to c.sharedAllocations,
            "sharedWishTags" to c.sharedWishTags,
            "sendBatchCount" to c.sendBatchCount,
            "lastSharedAt" to c.lastSharedAt,
            "eventLabel" to c.eventLabel
        )
    }

    private fun parseClaimFromSnapshot(snap: DocumentSnapshot): GiftEventClaim? {
        val campaignId = snap.getString("campaignId")?.trim().orEmpty()
        val studentId = snap.getString("studentId")?.trim().orEmpty()
        if (campaignId.isBlank() || studentId.isBlank()) return null
        val shuffled = (snap.get("shuffledBoxValues") as? List<*>)
            ?.mapNotNull { (it as? Number)?.toInt() }
            ?.filter { it > 0 }
            .orEmpty()
        val allocs = mutableMapOf<String, Int>()
        val rawAllocs = snap.get("sharedAllocations") as? Map<*, *>
        rawAllocs?.forEach { (k, v) ->
            val key = k as? String ?: return@forEach
            val num = (v as? Number)?.toInt() ?: return@forEach
            if (key.isNotBlank() && num > 0) allocs[key] = num
        }
        val wishes = mutableMapOf<String, String>()
        val rawWishes = snap.get("sharedWishTags") as? Map<*, *>
        rawWishes?.forEach { (k, v) ->
            val key = k as? String ?: return@forEach
            val str = v as? String ?: return@forEach
            if (key.isNotBlank() && str.isNotBlank()) wishes[key] = str
        }
        return GiftEventClaim(
            id = snap.getString("id") ?: snap.id,
            campaignId = campaignId,
            studentId = studentId,
            studentName = snap.getString("studentName").orEmpty(),
            selectedBoxIndex = snap.getLong("selectedBoxIndex")?.toInt() ?: -1,
            shuffledBoxValues = shuffled,
            wonStars = snap.getLong("wonStars")?.toInt() ?: 0,
            openedAt = snap.getLong("openedAt") ?: 0L,
            sharedAllocations = allocs,
            sharedWishTags = wishes,
            sendBatchCount = snap.getLong("sendBatchCount")?.toInt() ?: 0,
            lastSharedAt = snap.getLong("lastSharedAt") ?: 0L,
            eventLabel = snap.getString("eventLabel").orEmpty()
        )
    }
}
