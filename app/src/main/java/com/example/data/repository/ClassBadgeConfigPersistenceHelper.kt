package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.util.ActivityPulseDomain
import com.example.util.ClassActivityPulseHelper
import com.example.util.FirestoreProvider
import com.example.util.FirestoreQuotaGuard
import com.example.util.StudentMilestoneBadgesHelper
import com.example.util.StudentMilestoneBadgesHelper.ClassBadgeConfig
import com.example.util.StudentMilestoneBadgesHelper.TeacherSpecialBadgeAward
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Sınıf düzeyinde Okuma & Başarı Rozetleri ayarları ve öğretmenin verdiği özel rozetler için
 * tek belgelik (`classrooms/{classId}/meta/badge_config`) kota dostu kalıcılık yöneticisi.
 *
 * - Öğretmen ayarları ve tüm özel rozetler tek bir kompakt belgede saklanır (1 yazma / 1 okuma).
 * - Veli tarafı `meta/activity_pulse.badgeConfigAt` + 30 dk TTL kullanarak değişiklik yoksa
 *   0 ek okuma yapar.
 */
object ClassBadgeConfigPersistenceHelper {
    private const val TAG = "ClassBadgeConfig"
    private const val PREFS_NAME = "biriz_badge_config_prefs"
    private const val KEY_CONFIG_PREFIX = "badge_config_"
    private const val KEY_LAST_SYNC_PREFIX = "badge_last_sync_"
    private const val COLL_META = "meta"
    private const val DOC_BADGE_CONFIG = "badge_config"
    const val PARENT_FETCH_TTL_MS = 30L * 60_000L

    private val prefsLock = Any()
    private val lastMemFetchAtMs = ConcurrentHashMap<String, Long>()

    fun loadLocal(context: Context, classId: String): ClassBadgeConfig {
        if (classId.isBlank() || classId == "default") return ClassBadgeConfig.DEFAULT
        return synchronized(prefsLock) {
            try {
                val raw = context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getString("$KEY_CONFIG_PREFIX$classId", null)
                if (raw.isNullOrBlank()) ClassBadgeConfig.DEFAULT else parseJson(raw)
            } catch (_: Exception) {
                ClassBadgeConfig.DEFAULT
            }
        }
    }

    fun saveLocal(context: Context, classId: String, config: ClassBadgeConfig) {
        if (classId.isBlank() || classId == "default") return
        synchronized(prefsLock) {
            try {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString("$KEY_CONFIG_PREFIX$classId", toJsonString(config))
                    .putLong("$KEY_LAST_SYNC_PREFIX$classId", System.currentTimeMillis())
                    .apply()
            } catch (_: Exception) {
            }
        }
    }

    private fun loadLastSyncMs(context: Context, classId: String): Long {
        if (classId.isBlank()) return 0L
        return synchronized(prefsLock) {
            try {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .getLong("$KEY_LAST_SYNC_PREFIX$classId", 0L)
            } catch (_: Exception) {
                0L
            }
        }
    }

    suspend fun saveForTeacher(
        context: Context,
        classId: String,
        config: ClassBadgeConfig
    ): Result<ClassBadgeConfig> = withContext(Dispatchers.IO) {
        if (classId.isBlank() || classId == "default") return@withContext Result.success(config)
        val appCtx = context.applicationContext ?: context
        val stamped = config.copy(updatedAt = System.currentTimeMillis())
        saveLocal(appCtx, classId, stamped)
        lastMemFetchAtMs[classId] = stamped.updatedAt

        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return@withContext Result.success(stamped)
        }
        try {
            val db = FirestoreProvider.get(appCtx)
            val payload = mapOf(
                "configJson" to toJsonString(stamped),
                "showInParentPortal" to stamped.showInParentPortal,
                "updatedAt" to stamped.updatedAt
            )
            withContext(NonCancellable) {
                db.collection("classrooms").document(classId)
                    .collection(COLL_META).document(DOC_BADGE_CONFIG)
                    .set(payload, SetOptions.merge())
                    .await()
            }
            ClassActivityPulseHelper.markActivity(appCtx, classId, ActivityPulseDomain.BADGE_CONFIG)
            ClassActivityPulseHelper.recordDomainSynced(
                appCtx,
                classId,
                ActivityPulseDomain.BADGE_CONFIG,
                0L,
                stamped.updatedAt
            )
            Result.success(stamped)
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "BadgeConfig.save", classId)
            } else {
                Log.w(TAG, "Rozet ayarları buluta yazılamadı ($classId): ${e.message}")
            }
            Result.failure(e)
        }
    }

    suspend fun fetchIfStale(
        context: Context,
        classId: String,
        ttlMs: Long = PARENT_FETCH_TTL_MS,
        force: Boolean = false
    ): ClassBadgeConfig = withContext(Dispatchers.IO) {
        if (classId.isBlank() || classId == "default") return@withContext ClassBadgeConfig.DEFAULT
        val appCtx = context.applicationContext ?: context
        val local = loadLocal(appCtx, classId)
        val now = System.currentTimeMillis()
        val lastMem = lastMemFetchAtMs[classId] ?: 0L
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) {
            return@withContext local
        }

        // Saat kaymasına dayanıklı nabız + kalıcı TTL kontrolü:
        // Öğretmen rozet ayarı veya özel rozet değiştirmediyse 0 ek okuma!
        val pulse = if (!force) {
            ClassActivityPulseHelper.fetchActivityPulseCached(appCtx, classId)
        } else {
            null
        }
        val pulseBadgeTs = pulse?.timestampFor(ActivityPulseDomain.BADGE_CONFIG) ?: 0L
        if (!force) {
            if (pulse != null && pulse.initialized && pulseBadgeTs <= 0L) {
                // Öğretmen hiç özel rozet ayarı kaydetmedi -> varsayılan config geçerli, 0 okuma!
                lastMemFetchAtMs[classId] = now
                ClassActivityPulseHelper.recordDomainSynced(
                    appCtx,
                    classId,
                    ActivityPulseDomain.BADGE_CONFIG,
                    0L,
                    now
                )
                return@withContext local
            }
            val (lastDomainTs, persistedSyncAt) = ClassActivityPulseHelper.getDomainSyncState(
                appCtx,
                classId,
                ActivityPulseDomain.BADGE_CONFIG
            )
            val effectiveLastSyncAt = maxOf(lastMem, persistedSyncAt, loadLastSyncMs(appCtx, classId))
            val shouldFetch = ClassActivityPulseHelper.shouldFetchWithPulseAndTtl(
                pulse = pulse,
                domain = ActivityPulseDomain.BADGE_CONFIG,
                lastSyncedDomainTs = lastDomainTs,
                lastLocalSyncAtMs = effectiveLastSyncAt,
                hasLocalData = true,
                nowMs = now,
                fallbackTtlMs = ttlMs,
                force = false
            )
            if (!shouldFetch) {
                lastMemFetchAtMs[classId] = now
                return@withContext local
            }
        }

        try {
            val db = FirestoreProvider.get(appCtx)
            val snap = db.collection("classrooms").document(classId)
                .collection(COLL_META).document(DOC_BADGE_CONFIG)
                .get()
                .await()
            val syncedNow = System.currentTimeMillis()
            lastMemFetchAtMs[classId] = syncedNow
            ClassActivityPulseHelper.recordDomainSynced(
                appCtx,
                classId,
                ActivityPulseDomain.BADGE_CONFIG,
                pulseBadgeTs,
                syncedNow
            )
            if (!snap.exists()) {
                return@withContext local
            }
            val rawJson = snap.getString("configJson")
            if (!rawJson.isNullOrBlank()) {
                val remote = parseJson(rawJson)
                if (remote.updatedAt >= local.updatedAt || force) {
                    saveLocal(appCtx, classId, remote)
                    return@withContext remote
                }
            }
            local
        } catch (e: Exception) {
            if (FirestoreQuotaGuard.isQuotaExceededError(e)) {
                FirestoreQuotaGuard.recordQuotaExceeded(appCtx, "BadgeConfig.fetch", classId)
            } else {
                Log.w(TAG, "Rozet ayarları okunamadı ($classId): ${e.message}")
            }
            local
        }
    }

    internal fun toJsonString(config: ClassBadgeConfig): String {
        val root = JSONObject().apply {
            put("showInParentPortal", config.showInParentPortal)
            put("enableReadingBadges", config.enableReadingBadges)
            put("readingThresholds", JSONArray(config.normalizedReadingThresholds()))
            put("enableStreakBadges", config.enableStreakBadges)
            put("streakThresholds", JSONArray(config.normalizedStreakThresholds()))
            put("enableExcellenceBadges", config.enableExcellenceBadges)
            put("perfectQuizThreshold", config.perfectQuizThreshold.coerceIn(1, 50))
            put("starThresholds", JSONArray(config.normalizedStarThresholds()))
            put("updatedAt", config.updatedAt)

            val awardsObj = JSONObject()
            config.teacherAwardsByStudent.forEach { (sid, list) ->
                if (sid.isNotBlank() && list.isNotEmpty()) {
                    val arr = JSONArray()
                    list.forEach { aw ->
                        arr.put(
                            JSONObject().apply {
                                put("id", aw.id)
                                put("emoji", aw.emoji)
                                put("title", aw.title)
                                if (aw.note.isNotBlank()) put("note", aw.note)
                                put("accentHex", aw.accentHex)
                                put("awardedAt", aw.awardedAt)
                            }
                        )
                    }
                    awardsObj.put(sid, arr)
                }
            }
            put("teacherAwardsByStudent", awardsObj)
        }
        return root.toString()
    }

    internal fun parseJson(jsonStr: String): ClassBadgeConfig {
        return try {
            val obj = JSONObject(jsonStr)
            fun intList(key: String, fallback: List<Int>): List<Int> {
                val arr = obj.optJSONArray(key) ?: return fallback
                if (arr.length() != fallback.size) return fallback
                return List(arr.length()) { i -> arr.optInt(i, fallback[i]) }
            }
            val awardsMap = LinkedHashMap<String, List<TeacherSpecialBadgeAward>>()
            val awardsObj = obj.optJSONObject("teacherAwardsByStudent")
            if (awardsObj != null) {
                val keys = awardsObj.keys()
                while (keys.hasNext()) {
                    val sid = keys.next().trim()
                    val arr = awardsObj.optJSONArray(sid) ?: continue
                    val list = mutableListOf<TeacherSpecialBadgeAward>()
                    for (i in 0 until arr.length()) {
                        val aObj = arr.optJSONObject(i) ?: continue
                        val id = aObj.optString("id", "").trim()
                        val title = aObj.optString("title", "").trim()
                        if (id.isNotBlank() && title.isNotBlank()) {
                            list.add(
                                TeacherSpecialBadgeAward(
                                    id = id,
                                    emoji = aObj.optString("emoji", "🎖️").ifBlank { "🎖️" },
                                    title = title,
                                    note = aObj.optString("note", ""),
                                    accentHex = aObj.optLong("accentHex", 0xFF7C3AED),
                                    awardedAt = aObj.optLong("awardedAt", 0L)
                                )
                            )
                        }
                    }
                    if (sid.isNotBlank() && list.isNotEmpty()) {
                        awardsMap[sid] = list
                    }
                }
            }
            ClassBadgeConfig(
                showInParentPortal = obj.optBoolean("showInParentPortal", true),
                enableReadingBadges = obj.optBoolean("enableReadingBadges", true),
                readingThresholds = intList("readingThresholds", ClassBadgeConfig.DEFAULT_READING_THRESHOLDS),
                enableStreakBadges = obj.optBoolean("enableStreakBadges", true),
                streakThresholds = intList("streakThresholds", ClassBadgeConfig.DEFAULT_STREAK_THRESHOLDS),
                enableExcellenceBadges = obj.optBoolean("enableExcellenceBadges", true),
                perfectQuizThreshold = obj.optInt("perfectQuizThreshold", ClassBadgeConfig.DEFAULT_PERFECT_QUIZ_THRESHOLD),
                starThresholds = intList("starThresholds", ClassBadgeConfig.DEFAULT_STAR_THRESHOLDS),
                teacherAwardsByStudent = awardsMap,
                updatedAt = obj.optLong("updatedAt", 0L)
            )
        } catch (_: Exception) {
            ClassBadgeConfig.DEFAULT
        }
    }
}
