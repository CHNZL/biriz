package com.example.util

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.DayScheduleOverride
import com.example.data.model.ScheduleConfig
import com.example.data.model.ScheduleLesson
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Esnek Ders Programı Ayarları ve Haftalık Ders Listesi için
 * Hibrit Depolama: Yerel (SharedPreferences) + Bulut Canlı Senkronizasyon (Firebase Firestore).
 *
 * Öğretmen herhangi bir dersi, saati veya teneffüsü değiştirdiğinde;
 * hem cihaza yerel kaydedilir hem de Firestore üzerinden veli portalına ve diğer cihazlara
 * ANINDA gerçek zamanlı yansıtılır.
 */
object SchedulePersistenceHelper {

    private const val TAG = "SchedulePersistence"
    private const val PREFS_NAME = "biriz_schedule_storage"
    private const val KEY_CONFIG_PREFIX = "config_"
    private const val KEY_LESSONS_PREFIX = "lessons_"
    private const val KEY_ACTIVE_DAY_PREFIX = "active_day_"
    const val STATIC_SYNC_TTL_MS = 30L * 60_000L
    private val syncScope = CoroutineScope(Dispatchers.IO)
    private val lastOneShotSyncAtMs = ConcurrentHashMap<String, Long>()

    fun shouldRunTtlSync(
        lastSyncAtMs: Long,
        nowMs: Long = System.currentTimeMillis(),
        ttlMs: Long = STATIC_SYNC_TTL_MS
    ): Boolean {
        if (lastSyncAtMs <= 0L) return true
        if (nowMs < lastSyncAtMs) return true
        return (nowMs - lastSyncAtMs) >= ttlMs.coerceAtLeast(0L)
    }

    private fun getFirestore(context: Context): FirebaseFirestore? {
        return try {
            FirestoreProvider.get(context)
        } catch (_: Exception) {
            null
        }
    }

    fun encodeScheduleConfigToJson(config: ScheduleConfig): JSONObject {
        return JSONObject().apply {
            put("dailyLessonCount", config.dailyLessonCount)
            put("firstLessonStartTime", config.firstLessonStartTime)
            put("lessonDurationMinutes", config.lessonDurationMinutes)
            val recessArray = JSONArray()
            config.recessDurations.forEach { recessArray.put(it) }
            put("recessDurations", recessArray)
            put("isLunchBreakActive", config.isLunchBreakActive)
            put("lunchAfterLessonIndex", config.lunchAfterLessonIndex)
            put("lunchDurationMinutes", config.lunchDurationMinutes)
            put("isConfigured", true)

            val activeOverrides = config.dayOverrides.filterValues { it.hasAnyCustomSetting() }
            if (activeOverrides.isNotEmpty()) {
                val overridesObj = JSONObject()
                activeOverrides.forEach { (dayKey, ov) ->
                    val ovObj = JSONObject()
                    ov.dailyLessonCount?.let { ovObj.put("dailyLessonCount", it) }
                    ov.firstLessonStartTime?.let { ovObj.put("firstLessonStartTime", it) }
                    ov.lessonDurationMinutes?.let { ovObj.put("lessonDurationMinutes", it) }
                    ov.recessDurations?.let { list ->
                        val arr = JSONArray()
                        list.forEach { arr.put(it) }
                        ovObj.put("recessDurations", arr)
                    }
                    ov.isLunchBreakActive?.let { ovObj.put("isLunchBreakActive", it) }
                    ov.lunchAfterLessonIndex?.let { ovObj.put("lunchAfterLessonIndex", it) }
                    ov.lunchDurationMinutes?.let { ovObj.put("lunchDurationMinutes", it) }
                    overridesObj.put(dayKey, ovObj)
                }
                put("dayOverrides", overridesObj)
            }
        }
    }

    fun decodeScheduleConfigFromJson(json: JSONObject): ScheduleConfig {
        val recessList = mutableListOf<Int>()
        val recessArray = json.optJSONArray("recessDurations")
        if (recessArray != null) {
            for (i in 0 until recessArray.length()) {
                recessList.add(recessArray.optInt(i, 15))
            }
        } else {
            recessList.addAll(listOf(15, 15, 10, 15, 15))
        }

        val overridesMap = mutableMapOf<String, DayScheduleOverride>()
        val overridesObj = json.optJSONObject("dayOverrides")
        if (overridesObj != null) {
            val keys = overridesObj.keys()
            while (keys.hasNext()) {
                val dayKey = keys.next()
                val ovObj = overridesObj.optJSONObject(dayKey) ?: continue
                val ovRecess = ovObj.optJSONArray("recessDurations")?.let { arr ->
                    List(arr.length()) { idx -> arr.optInt(idx, 15) }
                }
                val parsedOv = DayScheduleOverride(
                    dailyLessonCount = if (ovObj.has("dailyLessonCount") && !ovObj.isNull("dailyLessonCount")) ovObj.optInt("dailyLessonCount") else null,
                    firstLessonStartTime = if (ovObj.has("firstLessonStartTime") && !ovObj.isNull("firstLessonStartTime")) ovObj.optString("firstLessonStartTime").takeIf { it.isNotBlank() } else null,
                    lessonDurationMinutes = if (ovObj.has("lessonDurationMinutes") && !ovObj.isNull("lessonDurationMinutes")) ovObj.optInt("lessonDurationMinutes") else null,
                    recessDurations = ovRecess,
                    isLunchBreakActive = if (ovObj.has("isLunchBreakActive") && !ovObj.isNull("isLunchBreakActive")) ovObj.optBoolean("isLunchBreakActive") else null,
                    lunchAfterLessonIndex = if (ovObj.has("lunchAfterLessonIndex") && !ovObj.isNull("lunchAfterLessonIndex")) ovObj.optInt("lunchAfterLessonIndex") else null,
                    lunchDurationMinutes = if (ovObj.has("lunchDurationMinutes") && !ovObj.isNull("lunchDurationMinutes")) ovObj.optInt("lunchDurationMinutes") else null
                )
                if (parsedOv.hasAnyCustomSetting()) {
                    overridesMap[dayKey] = parsedOv
                }
            }
        }

        return ScheduleConfig(
            dailyLessonCount = json.optInt("dailyLessonCount", 6),
            firstLessonStartTime = json.optString("firstLessonStartTime", "08:30"),
            lessonDurationMinutes = json.optInt("lessonDurationMinutes", 40),
            recessDurations = recessList,
            isLunchBreakActive = json.optBoolean("isLunchBreakActive", true),
            lunchAfterLessonIndex = json.optInt("lunchAfterLessonIndex", 4),
            lunchDurationMinutes = json.optInt("lunchDurationMinutes", 50),
            isConfigured = true,
            dayOverrides = overridesMap
        )
    }

    fun saveScheduleConfig(context: Context, classId: String, config: ScheduleConfig) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val jsonStr = encodeScheduleConfigToJson(config).toString()
            val editor = prefs.edit()
            if (classId.isNotBlank()) {
                editor.putString(KEY_CONFIG_PREFIX + classId, jsonStr)
            }
            editor.putString(KEY_CONFIG_PREFIX + "default", jsonStr)
            editor.apply()

            // Buluta canlı yükle
            uploadScheduleToFirestore(context, classId, config, null)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun loadScheduleConfig(context: Context, classId: String): ScheduleConfig? {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val jsonStr = (if (classId.isNotBlank()) prefs.getString(KEY_CONFIG_PREFIX + classId, null) else null)
                ?: prefs.getString(KEY_CONFIG_PREFIX + "default", null)
                ?: return null

            return decodeScheduleConfigFromJson(JSONObject(jsonStr))
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }

    fun saveScheduleLessons(context: Context, classId: String, lessons: List<ScheduleLesson>) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val array = JSONArray()
            lessons.forEach { lesson ->
                val obj = JSONObject().apply {
                    put("dayOfWeek", lesson.dayOfWeek)
                    put("lessonIndex", lesson.lessonIndex)
                    put("subjectName", lesson.subjectName)
                    put("topicOrNotes", lesson.topicOrNotes)
                    put("teacherName", lesson.teacherName)
                    put("colorTheme", lesson.colorTheme)
                }
                array.put(obj)
            }
            val arrayStr = array.toString()
            val editor = prefs.edit()
            if (classId.isNotBlank()) {
                editor.putString(KEY_LESSONS_PREFIX + classId, arrayStr)
            }
            editor.putString(KEY_LESSONS_PREFIX + "default", arrayStr)
            editor.apply()

            // Buluta canlı yükle
            uploadScheduleToFirestore(context, classId, null, lessons)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun loadScheduleLessons(context: Context, classId: String): List<ScheduleLesson>? {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val jsonStr = (if (classId.isNotBlank()) prefs.getString(KEY_LESSONS_PREFIX + classId, null) else null)
                ?: prefs.getString(KEY_LESSONS_PREFIX + "default", null)
                ?: return null

            val array = JSONArray(jsonStr)
            val list = mutableListOf<ScheduleLesson>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                list.add(
                    ScheduleLesson(
                        dayOfWeek = obj.getString("dayOfWeek"),
                        lessonIndex = obj.getInt("lessonIndex"),
                        subjectName = obj.getString("subjectName"),
                        topicOrNotes = obj.optString("topicOrNotes", ""),
                        teacherName = obj.optString("teacherName", ""),
                        colorTheme = obj.optString("colorTheme", "NAVY")
                    )
                )
            }
            return if (list.isNotEmpty()) list else null
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }
    }

    fun saveActiveDay(context: Context, classId: String, day: String) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val editor = prefs.edit()
            if (classId.isNotBlank()) {
                editor.putString(KEY_ACTIVE_DAY_PREFIX + classId, day)
            }
            editor.putString(KEY_ACTIVE_DAY_PREFIX + "default", day)
            editor.apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun loadActiveDay(context: Context, classId: String): String? {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return (if (classId.isNotBlank()) prefs.getString(KEY_ACTIVE_DAY_PREFIX + classId, null) else null)
                ?: prefs.getString(KEY_ACTIVE_DAY_PREFIX + "default", null)
        } catch (e: Exception) {
            return null
        }
    }

    /**
     * Ders programı ayarlarını ve haftalık dersleri Firestore'a kaydeder.
     */
    fun uploadScheduleToFirestore(
        context: Context,
        classId: String,
        config: ScheduleConfig?,
        lessons: List<ScheduleLesson>?
    ) {
        if (classId.isBlank() || classId == "default") return
        val db = getFirestore(context) ?: return
        val effectiveConfig = config ?: loadScheduleConfig(context, classId)
        val effectiveLessons = lessons ?: loadScheduleLessons(context, classId)
        syncScope.launch {
            try {
                val docRef = db.collection("classrooms").document(classId).collection("schedule").document("current")
                val payload = mutableMapOf<String, Any>(
                    "classId" to classId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (effectiveConfig != null) {
                    payload["configJson"] = encodeScheduleConfigToJson(effectiveConfig).toString()
                }
                if (effectiveLessons != null) {
                    val array = JSONArray()
                    effectiveLessons.forEach { lesson ->
                        array.put(JSONObject().apply {
                            put("dayOfWeek", lesson.dayOfWeek)
                            put("lessonIndex", lesson.lessonIndex)
                            put("subjectName", lesson.subjectName)
                            put("topicOrNotes", lesson.topicOrNotes)
                            put("teacherName", lesson.teacherName)
                            put("colorTheme", lesson.colorTheme)
                        })
                    }
                    payload["lessonsJson"] = array.toString()
                }
                docRef.set(payload, SetOptions.merge())
                ClassActivityPulseHelper.markActivity(context, classId, ActivityPulseDomain.SCHEDULE)
                val nowMs = System.currentTimeMillis()
                lastOneShotSyncAtMs[classId] = nowMs
                ClassActivityPulseHelper.recordDomainSynced(context, classId, ActivityPulseDomain.SCHEDULE, 0L, nowMs)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to upload schedule to Firestore", e)
            }
        }
    }

    /**
     * Firestore üzerinden ders programındaki anlık değişiklikleri dinler.
     * Öğretmen ders veya zaman çizelgesi değiştirdiği anda veli ekranı ve diğer tüm cihazlar canlı güncellenir.
     * Eğer Firestore'da henüz kayıt yoksa ve bu cihazda yerel kayıt varsa otomatik olarak buluta taşır.
     */
    fun observeFirestoreSchedule(
        context: Context,
        classId: String,
        onUpdatedAtMillis: (Long) -> Unit = {},
        onUpdate: (ScheduleConfig?, List<ScheduleLesson>?) -> Unit
    ): ListenerRegistration? {
        if (classId.isBlank() || classId == "default") return null
        val appCtx = context.applicationContext ?: context
        val db = getFirestore(appCtx) ?: return null
        return FirestoreListenerHub.subscribe<Triple<ScheduleConfig?, List<ScheduleLesson>?, Long>>(
            key = "schedule:$classId",
            keepAliveMs = FirestoreListenerHub.DEFAULT_SCREEN_KEEP_ALIVE_MS,
            createUpstream = { emit ->
                try {
                    db.collection("classrooms").document(classId).collection("schedule").document("current")
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) {
                                if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                                    FirestoreQuotaGuard.recordQuotaExceeded("Schedule.observe")
                                }
                                return@addSnapshotListener
                            }
                            if (snapshot == null) return@addSnapshotListener
                            val isLocalParentRole = appCtx
                                .getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
                                .getString("key_saved_role", "")
                                ?.equals(com.example.data.model.UserRole.PARENT.code, ignoreCase = true) == true
                            if (!snapshot.exists()) {
                                // Yalnızca öğretmen cihazında ve sunucu belgenin gerçekten olmadığını doğruladığında yükle
                                if (!snapshot.metadata.isFromCache && !isLocalParentRole) {
                                    val localConfig = loadScheduleConfig(appCtx, classId)
                                    val localLessons = loadScheduleLessons(appCtx, classId)
                                    if (localConfig != null || !localLessons.isNullOrEmpty()) {
                                        uploadScheduleToFirestore(appCtx, classId, localConfig, localLessons)
                                    }
                                }
                                return@addSnapshotListener
                            }
                            try {
                                val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                                var parsedConfig: ScheduleConfig? = null
                                val configJsonStr = snapshot.getString("configJson")
                                if (!configJsonStr.isNullOrBlank()) {
                                    parsedConfig = decodeScheduleConfigFromJson(JSONObject(configJsonStr))
                                    prefs.edit()
                                        .putString(KEY_CONFIG_PREFIX + classId, configJsonStr)
                                        .putString(KEY_CONFIG_PREFIX + "default", configJsonStr)
                                        .apply()
                                } else if (!snapshot.metadata.isFromCache && !isLocalParentRole) {
                                    val localConfig = loadScheduleConfig(appCtx, classId)
                                    if (localConfig != null) {
                                        uploadScheduleToFirestore(appCtx, classId, localConfig, null)
                                    }
                                }

                                var parsedLessons: List<ScheduleLesson>? = null
                                val lessonsJsonStr = snapshot.getString("lessonsJson")
                                if (!lessonsJsonStr.isNullOrBlank()) {
                                    val array = JSONArray(lessonsJsonStr)
                                    val list = mutableListOf<ScheduleLesson>()
                                    for (i in 0 until array.length()) {
                                        val obj = array.getJSONObject(i)
                                        list.add(
                                            ScheduleLesson(
                                                dayOfWeek = obj.getString("dayOfWeek"),
                                                lessonIndex = obj.getInt("lessonIndex"),
                                                subjectName = obj.getString("subjectName"),
                                                topicOrNotes = obj.optString("topicOrNotes", ""),
                                                teacherName = obj.optString("teacherName", ""),
                                                colorTheme = obj.optString("colorTheme", "NAVY")
                                            )
                                        )
                                    }
                                    if (list.isNotEmpty()) {
                                        parsedLessons = list
                                        prefs.edit()
                                            .putString(KEY_LESSONS_PREFIX + classId, lessonsJsonStr)
                                            .putString(KEY_LESSONS_PREFIX + "default", lessonsJsonStr)
                                            .apply()
                                    }
                                } else if (!snapshot.metadata.isFromCache && !isLocalParentRole) {
                                    val localLessons = loadScheduleLessons(appCtx, classId)
                                    if (!localLessons.isNullOrEmpty()) {
                                        uploadScheduleToFirestore(appCtx, classId, null, localLessons)
                                    }
                                }

                                val updatedAtMs = snapshot.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
                                emit(Triple(parsedConfig, parsedLessons, updatedAtMs))
                            } catch (e: Exception) {
                                Log.e(TAG, "Failed to parse schedule snapshot", e)
                            }
                        }
                } catch (_: Exception) {
                    null
                }
            },
            onUpdate = { (cfg, lessons, updatedAtMs) ->
                lastOneShotSyncAtMs[classId] = System.currentTimeMillis()
                onUpdatedAtMillis(updatedAtMs)
                onUpdate(cfg, lessons)
            }
        )
    }

    /**
     * Ders programı nadiren değiştiğinden (haftada/dönemde birkaç kez) kalıcı snapshot listener
     * açmak yerine paylaşımlı `meta/activity_pulse` (`scheduleAt`) + kalıcı TTL denetimiyle
     * yalnızca gerçekten değişiklik olduğunda tek seferlik `.get()` ile eşitler.
     */
    fun syncScheduleFromFirestoreIfStale(
        context: Context,
        classId: String,
        ttlMs: Long = STATIC_SYNC_TTL_MS,
        force: Boolean = false,
        onUpdatedAtMillis: (Long) -> Unit = {},
        onLoaded: (ScheduleConfig?, List<ScheduleLesson>?) -> Unit
    ) {
        if (classId.isBlank() || classId == "default") return
        if (FirestoreQuotaGuard.isForegroundCoolingDown()) return
        val appCtx = context.applicationContext ?: context
        val db = getFirestore(appCtx) ?: return

        syncScope.launch {
            val now = System.currentTimeMillis()
            val (lastDomainTs, persistedSyncAt) = ClassActivityPulseHelper.getDomainSyncState(
                appCtx, classId, ActivityPulseDomain.SCHEDULE
            )
            val effectiveLastSyncAt = maxOf(lastOneShotSyncAtMs[classId] ?: 0L, persistedSyncAt)
            val hasLocalData = loadScheduleConfig(appCtx, classId) != null ||
                !loadScheduleLessons(appCtx, classId).isNullOrEmpty()
            val pulse = if (force) null else ClassActivityPulseHelper.fetchActivityPulseCached(appCtx, classId)
            val shouldFetch = ClassActivityPulseHelper.shouldFetchWithPulseAndTtl(
                pulse = pulse,
                domain = ActivityPulseDomain.SCHEDULE,
                lastSyncedDomainTs = lastDomainTs,
                lastLocalSyncAtMs = effectiveLastSyncAt,
                hasLocalData = hasLocalData,
                nowMs = now,
                fallbackTtlMs = ttlMs,
                force = force
            )
            if (!shouldFetch) return@launch

            val pulseDomainTs = pulse?.timestampFor(ActivityPulseDomain.SCHEDULE) ?: 0L
            db.collection("classrooms").document(classId).collection("schedule").document("current")
                .get()
                .addOnSuccessListener { snapshot ->
                    val syncedAt = System.currentTimeMillis()
                    lastOneShotSyncAtMs[classId] = syncedAt
                    ClassActivityPulseHelper.recordDomainSynced(
                        appCtx, classId, ActivityPulseDomain.SCHEDULE, pulseDomainTs, syncedAt
                    )
                    if (snapshot == null || !snapshot.exists()) return@addOnSuccessListener
                    try {
                        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        var parsedConfig: ScheduleConfig? = null
                        val configJsonStr = snapshot.getString("configJson")
                        if (!configJsonStr.isNullOrBlank()) {
                            parsedConfig = decodeScheduleConfigFromJson(JSONObject(configJsonStr))
                            prefs.edit()
                                .putString(KEY_CONFIG_PREFIX + classId, configJsonStr)
                                .putString(KEY_CONFIG_PREFIX + "default", configJsonStr)
                                .apply()
                        }
                        var parsedLessons: List<ScheduleLesson>? = null
                        val lessonsJsonStr = snapshot.getString("lessonsJson")
                        if (!lessonsJsonStr.isNullOrBlank()) {
                            val array = JSONArray(lessonsJsonStr)
                            val list = mutableListOf<ScheduleLesson>()
                            for (i in 0 until array.length()) {
                                val obj = array.getJSONObject(i)
                                list.add(
                                    ScheduleLesson(
                                        dayOfWeek = obj.getString("dayOfWeek"),
                                        lessonIndex = obj.getInt("lessonIndex"),
                                        subjectName = obj.getString("subjectName"),
                                        topicOrNotes = obj.optString("topicOrNotes", ""),
                                        teacherName = obj.optString("teacherName", ""),
                                        colorTheme = obj.optString("colorTheme", "NAVY")
                                    )
                                )
                            }
                            if (list.isNotEmpty()) {
                                parsedLessons = list
                                prefs.edit()
                                    .putString(KEY_LESSONS_PREFIX + classId, lessonsJsonStr)
                                    .putString(KEY_LESSONS_PREFIX + "default", lessonsJsonStr)
                                    .apply()
                            }
                        }
                        val updatedAtMs = snapshot.getTimestamp("updatedAt")?.toDate()?.time ?: 0L
                        if (updatedAtMs > 0L) onUpdatedAtMillis(updatedAtMs)
                        if (parsedConfig != null || parsedLessons != null) {
                            onLoaded(parsedConfig, parsedLessons)
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to parse one-shot schedule snapshot", e)
                    }
                }
                .addOnFailureListener { error ->
                    if (FirestoreQuotaGuard.isQuotaExceededError(error)) {
                        FirestoreQuotaGuard.recordQuotaExceeded("Schedule.oneShotSync")
                    }
                }
        }
    }
}
