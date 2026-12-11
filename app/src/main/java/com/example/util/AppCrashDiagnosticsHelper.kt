package com.example.util

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Hafif, gizlilik dostu ve sıfır okuma kotası kullanan otomatik çökme / hata izleme yardımcısı.
 *
 * - Beklenmedik uygulama çökmelerinde (UncaughtException) kişisel veri (ad, e-posta, token)
 *   temizlenmiş yığın izini, aktif ekran geçmişini (breadcrumbs) ve sürüm bilgisini cihaza kaydeder.
 * - Uygulamanın bir sonraki açılışında bekleyen raporları arka planda tek belge olarak buluta
 *   (app_diagnostics_crashes) iletir; günlük üst sınırla (en fazla 3 gönderim/gün) kotayı korur.
 * - Normal akışta 0 okuma ve 0 yazma yapar; yalnızca gerçek bir çökme yaşandığında çalışır.
 */
object AppCrashDiagnosticsHelper {

    private const val TAG = "BirizCrashDiag"
    private const val PREFS_NAME = "biriz_crash_diagnostics_prefs"
    private const val KEY_DAILY_UPLOAD_DATE = "daily_upload_date"
    private const val KEY_DAILY_UPLOAD_COUNT = "daily_upload_count"
    private const val PENDING_FILE_NAME = "biriz_pending_crashes_v1.json"
    private const val HISTORY_FILE_NAME = "biriz_crash_history_v1.json"

    const val MAX_DAILY_CLOUD_UPLOADS = 3
    const val MAX_HISTORY_ENTRIES = 8
    const val MAX_STACKTRACE_CHARS = 2_200
    const val MAX_BREADCRUMBS = 8

    private val installed = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val breadcrumbs = CopyOnWriteArrayList<String>()

    @Volatile
    private var activeRoleTag: String = "unknown"

    @Volatile
    private var activeScreenTag: String = "LAUNCH"

    private val EMAIL_REGEX = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val BEARER_OR_KEY_REGEX = Regex("""(?i)(bearer\s+[A-Za-z0-9._-]+|AIza[0-9A-Za-z_-]{16,})""")

    data class CrashReportEntry(
        val id: String,
        val timestampMs: Long,
        val versionName: String,
        val versionCode: Int,
        val androidSdk: Int,
        val deviceModel: String,
        val role: String,
        val lastScreen: String,
        val breadcrumbs: List<String>,
        val exceptionType: String,
        val message: String,
        val stackTrace: String,
        val isFatal: Boolean = true,
        val uploadedToCloud: Boolean = false
    )

    fun install(context: Context) {
        if (!installed.compareAndSet(false, true)) return
        val appContext = context.applicationContext ?: context
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val entry = buildCrashEntry(
                    throwable = throwable,
                    threadName = thread.name,
                    isFatal = true
                )
                appendEntryToFile(File(appContext.filesDir, PENDING_FILE_NAME), entry, MAX_HISTORY_ENTRIES)
                appendEntryToFile(File(appContext.filesDir, HISTORY_FILE_NAME), entry, MAX_HISTORY_ENTRIES)
            } catch (err: Throwable) {
                Log.w(TAG, "Crash persist failed: ${err.message}")
            } finally {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun recordScreenBreadcrumb(screenName: String, role: String? = null) {
        val cleanScreen = screenName.trim().take(48).ifBlank { return }
        activeScreenTag = cleanScreen
        if (!role.isNullOrBlank()) {
            activeRoleTag = role.trim().lowercase(Locale.ROOT).take(20)
        }
        val stamped = "${SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(Date())} $cleanScreen"
        breadcrumbs.add(stamped)
        while (breadcrumbs.size > MAX_BREADCRUMBS) {
            breadcrumbs.removeAt(0)
        }
    }

    fun recordNonFatal(context: Context, tag: String, throwable: Throwable) {
        val appContext = context.applicationContext ?: context
        scope.launch {
            try {
                val entry = buildCrashEntry(
                    throwable = throwable,
                    threadName = tag.take(32),
                    isFatal = false
                )
                appendEntryToFile(File(appContext.filesDir, HISTORY_FILE_NAME), entry, MAX_HISTORY_ENTRIES)
            } catch (_: Throwable) {
            }
        }
    }

    /**
     * Kişisel verileri (e-posta, Bearer token, API anahtarı) temizler ve boyutu sınırlar.
     */
    fun sanitizeDiagnosticText(raw: String?, maxChars: Int = MAX_STACKTRACE_CHARS): String {
        if (raw.isNullOrBlank()) return ""
        return raw
            .replace(EMAIL_REGEX, "[gizli-eposta]")
            .replace(BEARER_OR_KEY_REGEX, "[gizli-anahtar]")
            .trim()
            .take(maxChars.coerceAtLeast(32))
    }

    fun canUploadMoreToday(
        lastUploadDateKey: String,
        uploadedTodayCount: Int,
        todayDateKey: String
    ): Boolean {
        if (lastUploadDateKey != todayDateKey) return true
        return uploadedTodayCount < MAX_DAILY_CLOUD_UPLOADS
    }

    internal fun buildCrashEntry(
        throwable: Throwable,
        threadName: String = "main",
        isFatal: Boolean = true,
        nowMs: Long = System.currentTimeMillis()
    ): CrashReportEntry {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        val sanitizedTrace = sanitizeDiagnosticText(sw.toString(), MAX_STACKTRACE_CHARS)
        val sanitizedMsg = sanitizeDiagnosticText(
            "[${threadName.take(24)}] ${throwable.message.orEmpty()}",
            maxChars = 240
        )
        val safeModel = "${Build.MANUFACTURER.orEmpty()} ${Build.MODEL.orEmpty()}"
            .trim()
            .take(48)
            .ifBlank { "Android" }

        return CrashReportEntry(
            id = "cr_${nowMs}_${UUID.randomUUID().toString().take(6)}",
            timestampMs = nowMs,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            androidSdk = Build.VERSION.SDK_INT,
            deviceModel = safeModel,
            role = activeRoleTag,
            lastScreen = activeScreenTag,
            breadcrumbs = breadcrumbs.toList(),
            exceptionType = throwable.javaClass.simpleName.ifBlank { "Throwable" }.take(64),
            message = sanitizedMsg,
            stackTrace = sanitizedTrace,
            isFatal = isFatal,
            uploadedToCloud = false
        )
    }

    fun loadRecentCrashHistory(context: Context): List<CrashReportEntry> {
        val appContext = context.applicationContext ?: context
        return readEntriesFromFile(File(appContext.filesDir, HISTORY_FILE_NAME))
            .sortedByDescending { it.timestampMs }
    }

    fun clearCrashHistory(context: Context) {
        val appContext = context.applicationContext ?: context
        runCatching { File(appContext.filesDir, HISTORY_FILE_NAME).delete() }
        runCatching { File(appContext.filesDir, PENDING_FILE_NAME).delete() }
    }

    fun formatCrashSummaryForSharing(entries: List<CrashReportEntry>): String {
        if (entries.isEmpty()) return "BİRİZ Tanı Raporu: Kayıtlı çökme/hata bulunmuyor."
        val df = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.forLanguageTag("tr"))
        return buildString {
            appendLine("BİRİZ Otomatik Hata Tanı Özeti (v${BuildConfig.VERSION_NAME} #${BuildConfig.VERSION_CODE})")
            appendLine("Toplam Kayıt: ${entries.size}")
            appendLine("----------------------------------------")
            entries.take(5).forEachIndexed { idx, e ->
                appendLine("${idx + 1}) ${df.format(Date(e.timestampMs))} | ${if (e.isFatal) "ÇÖKME" else "HATA"} | ${e.exceptionType}")
                appendLine("   Ekran: ${e.lastScreen} | Rol: ${e.role} | Cihaz: ${e.deviceModel} (API ${e.androidSdk})")
                if (e.message.isNotBlank()) appendLine("   Mesaj: ${e.message}")
                if (e.breadcrumbs.isNotEmpty()) appendLine("   İz: ${e.breadcrumbs.takeLast(4).joinToString(" -> ")}")
                appendLine("   Detay: ${e.stackTrace.lines().take(5).joinToString(" | ")}")
                appendLine()
            }
        }
    }

    /**
     * Bir önceki oturumda çökme yaşandıysa ve kullanıcı oturum açmışsa,
     * bekleyen raporları tek seferde (kotayı koruyarak) Firestore'a iletir.
     */
    fun flushPendingCrashesAsync(context: Context) {
        val appContext = context.applicationContext ?: context
        scope.launch {
            try {
                if (FirestoreQuotaGuard.isForegroundCoolingDown()) return@launch
                val currentUser = try {
                    Firebase.auth.currentUser
                } catch (_: Throwable) {
                    null
                } ?: return@launch

                val pendingFile = File(appContext.filesDir, PENDING_FILE_NAME)
                val pending = readEntriesFromFile(pendingFile)
                if (pending.isEmpty()) return@launch

                val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val todayKey = DailyQuizAnalyticsHelper.todayDateKey()
                val storedDate = prefs.getString(KEY_DAILY_UPLOAD_DATE, "").orEmpty()
                var uploadedToday = if (storedDate == todayKey) prefs.getInt(KEY_DAILY_UPLOAD_COUNT, 0) else 0

                val db = FirestoreProvider.get(appContext)
                val remaining = mutableListOf<CrashReportEntry>()
                val uploadedIds = mutableSetOf<String>()

                for (entry in pending) {
                    if (!canUploadMoreToday(todayKey, uploadedToday, todayKey)) {
                        remaining.add(entry)
                        continue
                    }
                    val payload = hashMapOf<String, Any>(
                        "id" to entry.id,
                        "reporterUid" to currentUser.uid,
                        "timestampMs" to entry.timestampMs,
                        "versionName" to entry.versionName,
                        "versionCode" to entry.versionCode,
                        "androidSdk" to entry.androidSdk,
                        "deviceModel" to entry.deviceModel,
                        "role" to entry.role,
                        "lastScreen" to entry.lastScreen,
                        "breadcrumbs" to entry.breadcrumbs.take(MAX_BREADCRUMBS),
                        "exceptionType" to entry.exceptionType,
                        "message" to entry.message,
                        "stackTrace" to entry.stackTrace,
                        "isFatal" to entry.isFatal
                    )
                    db.collection("app_diagnostics_crashes")
                        .document(entry.id)
                        .set(payload)
                    uploadedIds.add(entry.id)
                    uploadedToday += 1
                }

                prefs.edit()
                    .putString(KEY_DAILY_UPLOAD_DATE, todayKey)
                    .putInt(KEY_DAILY_UPLOAD_COUNT, uploadedToday)
                    .apply()

                if (remaining.isEmpty()) {
                    pendingFile.delete()
                } else {
                    writeEntriesToFile(pendingFile, remaining)
                }

                if (uploadedIds.isNotEmpty()) {
                    val historyFile = File(appContext.filesDir, HISTORY_FILE_NAME)
                    val updatedHistory = readEntriesFromFile(historyFile).map { h ->
                        if (h.id in uploadedIds) h.copy(uploadedToCloud = true) else h
                    }
                    writeEntriesToFile(historyFile, updatedHistory)
                }
            } catch (e: Throwable) {
                Log.d(TAG, "Pending crash flush skipped: ${e.message}")
            }
        }
    }

    private fun appendEntryToFile(file: File, entry: CrashReportEntry, maxItems: Int) {
        val current = readEntriesFromFile(file).toMutableList()
        current.add(0, entry)
        writeEntriesToFile(file, current.take(maxItems))
    }

    private fun readEntriesFromFile(file: File): List<CrashReportEntry> {
        if (!file.exists() || !file.isFile) return emptyList()
        return try {
            parseEntriesJson(file.readText(Charsets.UTF_8))
        } catch (_: Throwable) {
            emptyList()
        }
    }

    private fun writeEntriesToFile(file: File, entries: List<CrashReportEntry>) {
        try {
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(serializeEntriesJson(entries), Charsets.UTF_8)
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        } catch (_: Throwable) {
        }
    }

    internal fun serializeEntriesJson(entries: List<CrashReportEntry>): String {
        val arr = JSONArray()
        entries.forEach { e ->
            val crumbsArr = JSONArray()
            e.breadcrumbs.forEach { crumbsArr.put(it) }
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("timestampMs", e.timestampMs)
                    put("versionName", e.versionName)
                    put("versionCode", e.versionCode)
                    put("androidSdk", e.androidSdk)
                    put("deviceModel", e.deviceModel)
                    put("role", e.role)
                    put("lastScreen", e.lastScreen)
                    put("breadcrumbs", crumbsArr)
                    put("exceptionType", e.exceptionType)
                    put("message", e.message)
                    put("stackTrace", e.stackTrace)
                    put("isFatal", e.isFatal)
                    put("uploadedToCloud", e.uploadedToCloud)
                }
            )
        }
        return arr.toString()
    }

    internal fun parseEntriesJson(rawJson: String): List<CrashReportEntry> {
        if (rawJson.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(rawJson)
            val list = mutableListOf<CrashReportEntry>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val crumbsArr = obj.optJSONArray("breadcrumbs")
                val crumbs = mutableListOf<String>()
                if (crumbsArr != null) {
                    for (j in 0 until crumbsArr.length()) {
                        val s = crumbsArr.optString(j, "").trim()
                        if (s.isNotBlank()) crumbs.add(s)
                    }
                }
                list.add(
                    CrashReportEntry(
                        id = obj.optString("id", "cr_$i"),
                        timestampMs = obj.optLong("timestampMs", 0L),
                        versionName = obj.optString("versionName", ""),
                        versionCode = obj.optInt("versionCode", 0),
                        androidSdk = obj.optInt("androidSdk", 0),
                        deviceModel = obj.optString("deviceModel", ""),
                        role = obj.optString("role", "unknown"),
                        lastScreen = obj.optString("lastScreen", ""),
                        breadcrumbs = crumbs,
                        exceptionType = obj.optString("exceptionType", "Throwable"),
                        message = obj.optString("message", ""),
                        stackTrace = obj.optString("stackTrace", ""),
                        isFatal = obj.optBoolean("isFatal", true),
                        uploadedToCloud = obj.optBoolean("uploadedToCloud", false)
                    )
                )
            }
            list
        } catch (_: Throwable) {
            emptyList()
        }
    }
}
