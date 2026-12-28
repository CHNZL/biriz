package com.example.util

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.lang.ref.WeakReference
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile
import kotlin.coroutines.coroutineContext

enum class ApkValidationStatus {
    VALID,
    MISSING_OR_TOO_SMALL,
    CORRUPT_ARCHIVE,
    PACKAGE_MISMATCH,
    VERSION_NOT_NEWER,
    SIGNATURE_MISMATCH
}

data class ApkValidationResult(
    val status: ApkValidationStatus,
    val archiveVersionCode: Long = -1L,
    val installedVersionCode: Long = -1L,
    val reason: String = ""
) {
    val isValid: Boolean get() = status == ApkValidationStatus.VALID
}

data class UpdateReleaseItem(
    val title: String,
    val summary: String
)

data class UpdateInfo(
    val isUpdateAvailable: Boolean,
    val currentVersionName: String,
    val currentVersionCode: Int,
    val latestVersionName: String,
    val latestVersionCode: Int,
    val downloadUrl: String,
    val releaseNotes: String,
    val releaseTag: String = "",
    val releaseTitle: String = "",
    val releaseItems: List<UpdateReleaseItem> = emptyList(),
    val isMandatory: Boolean = false,
    val minSupportedVersionCode: Int = 0,
    val mandatoryReason: String = "",
    val minSupportedVersionName: String = ""
) {
    fun parsedReleaseItems(): List<UpdateReleaseItem> =
        releaseItems.ifEmpty { AppUpdateManager.parseReleaseNotes(releaseNotes) }

    fun effectiveMinSupportedLabel(): String {
        val cleanName = minSupportedVersionName.trim().removePrefix("v").removePrefix("V")
        return when {
            cleanName.isNotEmpty() -> "v$cleanName"
            minSupportedVersionCode > 0 -> {
                val derived = AppUpdateManager.formatVersionNameFromCode(minSupportedVersionCode)
                if (derived.isNotBlank()) "v$derived" else "#$minSupportedVersionCode"
            }
            else -> ""
        }
    }

    fun isMandatoryUpdate(): Boolean =
        isUpdateAvailable && (
            isMandatory ||
                AppUpdateManager.isBelowMinimumVersion(
                    currentVersionName = currentVersionName,
                    currentVersionCode = currentVersionCode,
                    minSupportedVersionName = minSupportedVersionName,
                    minSupportedVersionCode = minSupportedVersionCode
                ) ||
                AppUpdateManager.detectMandatoryUpdate(releaseTitle, releaseNotes)
            )
}

object AppUpdateManager {

    private const val PREFS_NAME = "biriz_update_prefs"
    private const val KEY_SAVED_REPO = "github_repo_owner_name"
    private const val KEY_AUTO_PROMPT_VERSION = "auto_prompt_version_code"
    private const val KEY_AUTO_PROMPT_TIME = "auto_prompt_timestamp_ms"
    private const val KEY_BANNER_DISMISSED_VERSION = "banner_dismissed_version_code"
    private const val KEY_BANNER_DISMISSED_TIME = "banner_dismissed_timestamp_ms"
    private const val KEY_MANDATORY_POLICY_CACHE_JSON = "mandatory_update_policy_cache_json"
    const val UPDATE_AUTO_PROMPT_INTERVAL_MS: Long = 24L * 60L * 60L * 1000L
    const val DEFAULT_REPO = "CHNZL/biriz"

    fun formatVersionNameFromCode(versionCode: Int): String {
        if (versionCode < 1000) return ""
        val runNum = versionCode - 1000
        return if (runNum < 100) {
            "1.0.$runNum"
        } else {
            val minor = runNum / 100
            val patch = runNum % 100
            "1.${minor.toString().padStart(2, '0')}.${patch.toString().padStart(2, '0')}"
        }
    }

    fun isBelowMinimumVersion(
        currentVersionName: String,
        currentVersionCode: Int,
        minSupportedVersionName: String = "",
        minSupportedVersionCode: Int = 0
    ): Boolean {
        val cleanMinName = minSupportedVersionName.trim().removePrefix("v").removePrefix("V")
        val resolvedMinCode = when {
            minSupportedVersionCode > 0 -> minSupportedVersionCode
            cleanMinName.isNotEmpty() -> extractVersionCode(cleanMinName)
            else -> 0
        }
        if (resolvedMinCode > 0 && currentVersionCode in 1 until resolvedMinCode) {
            return true
        }
        if (minSupportedVersionCode <= 0 && cleanMinName.isNotEmpty()) {
            return isRemoteNewer(cleanMinName, resolvedMinCode, currentVersionName, currentVersionCode)
        }
        return false
    }

    internal data class ParsedPolicyMetadata(
        val mandatory: Boolean = false,
        val minSupportedVersionCode: Int = 0,
        val minSupportedVersionName: String = "",
        val mandatoryReason: String = ""
    )

    internal fun parsePolicyMetadataFromNotes(rawNotes: String): ParsedPolicyMetadata {
        if (rawNotes.isBlank()) return ParsedPolicyMetadata()
        val commentMatch = Regex("""<!--\s*biriz-update-policy:(\{.*?\})\s*-->""", RegexOption.DOT_MATCHES_ALL)
            .find(rawNotes)
        if (commentMatch != null) {
            val jsonStr = commentMatch.groupValues.getOrNull(1).orEmpty()
            try {
                val obj = JSONObject(jsonStr)
                val minCode = obj.optInt("minSupportedVersionCode", 0).coerceAtLeast(0)
                val minName = obj.optString("minSupportedVersionName", "").trim().removePrefix("v").removePrefix("V")
                val resolvedMinCode = if (minCode > 0) minCode else if (minName.isNotEmpty()) extractVersionCode(minName) else 0
                return ParsedPolicyMetadata(
                    mandatory = obj.optBoolean("mandatory", false) || obj.optBoolean("isMandatory", false),
                    minSupportedVersionCode = resolvedMinCode,
                    minSupportedVersionName = minName,
                    mandatoryReason = obj.optString("mandatoryReason", "").trim()
                )
            } catch (_: Exception) {
            }
        }
        val minBannerMatch = Regex("""`v?([0-9]+\.[0-9]+\.[0-9]+)`\s+altındaki\s+sürümler""", RegexOption.IGNORE_CASE)
            .find(rawNotes)
        if (minBannerMatch != null) {
            val verName = minBannerMatch.groupValues.getOrNull(1).orEmpty().trim()
            if (verName.isNotEmpty()) {
                return ParsedPolicyMetadata(
                    mandatory = false,
                    minSupportedVersionCode = extractVersionCode(verName),
                    minSupportedVersionName = verName,
                    mandatoryReason = ""
                )
            }
        }
        return ParsedPolicyMetadata()
    }

    /**
     * GitHub sürüm başlığı veya notlarında `[ZORUNLU]`, `[KRİTİK]`, `ZORUNLU GÜNCELLEME`
     * gibi işaretler varsa ilgili güncellemeyi zorunlu olarak tanımlar.
     */
    fun detectMandatoryUpdate(releaseTitle: String, releaseNotes: String): Boolean {
        val combined = "$releaseTitle\n$releaseNotes"
        if (combined.isBlank()) return false
        val upper = TurkishTextHelper.toTurkishUpperCase(combined)
        val asciiUpper = combined.uppercase(java.util.Locale.ROOT)
        return upper.contains("[ZORUNLU]") ||
            upper.contains("[KRİTİK]") ||
            asciiUpper.contains("[KRITIK]") ||
            asciiUpper.contains("[MANDATORY]") ||
            asciiUpper.contains("[FORCE]") ||
            upper.contains("ZORUNLU GÜNCELLEME") ||
            asciiUpper.contains("ZORUNLU GUNCELLEME")
    }

    fun shouldAutoOpenUpdateDialog(
        latestVersionCode: Int,
        isMandatory: Boolean,
        lastPromptedVersionCode: Int,
        lastPromptedAtMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (latestVersionCode <= 0) return false
        if (isMandatory) return true
        if (lastPromptedVersionCode != latestVersionCode) return true
        if (lastPromptedAtMs <= 0L || nowMs < lastPromptedAtMs) return true
        return (nowMs - lastPromptedAtMs) >= UPDATE_AUTO_PROMPT_INTERVAL_MS
    }

    fun shouldAutoOpenUpdateDialogNow(
        context: Context,
        info: UpdateInfo,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!info.isUpdateAvailable) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastCode = prefs.getInt(KEY_AUTO_PROMPT_VERSION, -1)
        val lastAt = prefs.getLong(KEY_AUTO_PROMPT_TIME, 0L)
        return shouldAutoOpenUpdateDialog(
            latestVersionCode = info.latestVersionCode,
            isMandatory = info.isMandatoryUpdate(),
            lastPromptedVersionCode = lastCode,
            lastPromptedAtMs = lastAt,
            nowMs = nowMs
        )
    }

    fun markUpdateDialogAutoPrompted(
        context: Context,
        versionCode: Int,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (versionCode <= 0) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_AUTO_PROMPT_VERSION, versionCode)
            .putLong(KEY_AUTO_PROMPT_TIME, nowMs)
            .apply()
    }

    fun isUpdateBannerDismissedWithinWindow(
        latestVersionCode: Int,
        isMandatory: Boolean,
        dismissedVersionCode: Int,
        dismissedAtMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (isMandatory || latestVersionCode <= 0) return false
        if (dismissedVersionCode != latestVersionCode) return false
        if (dismissedAtMs <= 0L || nowMs < dismissedAtMs) return false
        return (nowMs - dismissedAtMs) < UPDATE_AUTO_PROMPT_INTERVAL_MS
    }

    fun isUpdateBannerCurrentlyDismissed(
        context: Context,
        info: UpdateInfo,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dismissedCode = prefs.getInt(KEY_BANNER_DISMISSED_VERSION, -1)
        val dismissedAt = prefs.getLong(KEY_BANNER_DISMISSED_TIME, 0L)
        return isUpdateBannerDismissedWithinWindow(
            latestVersionCode = info.latestVersionCode,
            isMandatory = info.isMandatoryUpdate(),
            dismissedVersionCode = dismissedCode,
            dismissedAtMs = dismissedAt,
            nowMs = nowMs
        )
    }

    fun markUpdateBannerDismissed(
        context: Context,
        versionCode: Int,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (versionCode <= 0) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_BANNER_DISMISSED_VERSION, versionCode)
            .putLong(KEY_BANNER_DISMISSED_TIME, nowMs)
            .apply()
    }

    /**
     * Kullanıcının kayıtlı veya varsayılan GitHub deposunu döner (örn: "kullanici/repo").
     */
    fun getGitHubRepo(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_SAVED_REPO, null)?.trim()
        if (!saved.isNullOrEmpty()) return saved

        val buildRepo = BuildConfig.GITHUB_REPOSITORY.trim()
        if (buildRepo.isNotEmpty()) return buildRepo

        return DEFAULT_REPO
    }

    /**
     * GitHub depo adını günceller.
     */
    fun setGitHubRepo(context: Context, repo: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_SAVED_REPO, repo.trim()).apply()
    }

    /**
     * AI Studio önizleme/yerel geliştirme derlemesi mi?
     * Bu derlemelerde GitHub sayaç numarası (GITHUB_RUN_NUMBER) olmadığı için sürüm kodu 1001'de kalır;
     * bu nedenle GitHub'daki daha eski gerçek sürümlere karşı yanıltıcı "Güncelleme Var!" uyarısı engellenir.
     */
    fun isPreviewBuild(
        buildChannel: String = BuildConfig.BUILD_CHANNEL,
        versionCode: Int = BuildConfig.VERSION_CODE,
        buildRepo: String = BuildConfig.GITHUB_REPOSITORY
    ): Boolean {
        val ch = buildChannel.trim().lowercase()
        return ch == "preview" || (ch.isBlank() && versionCode <= 1001 && buildRepo.isBlank())
    }

    fun isTestChannelBuild(buildChannel: String = BuildConfig.BUILD_CHANNEL): Boolean {
        return buildChannel.trim().lowercase() == "test"
    }

    fun formatLoginVersionBadge(
        versionName: String = BuildConfig.VERSION_NAME,
        buildChannel: String = BuildConfig.BUILD_CHANNEL,
        hasUpdateAvailable: Boolean = false,
        versionCode: Int = BuildConfig.VERSION_CODE,
        buildRepo: String = BuildConfig.GITHUB_REPOSITORY
    ): String {
        if (isPreviewBuild(buildChannel, versionCode, buildRepo)) {
            return "Önizleme Sürümü"
        }
        if (isTestChannelBuild(buildChannel)) {
            return "v$versionName • Test"
        }
        return "v$versionName${if (hasUpdateAvailable) " • Güncelleme Var!" else " • Güncelle"}"
    }

    /**
     * GitHub Releases (doğrudan sürüm varlığı, etiket yönlendirmesi ve API) üzerinden en son sürümü denetler.
     * GitHub REST API saatlik 60 istek sınırına (HTTP 403 Rate Limit) takılmamak için
     * önce doğrudan Release Asset (releases/latest/download/version.json) ve Release Redirect
     * (releases/latest -> /releases/tag/v1.0.X) kanallarını kontrol eder ve en yüksek sürüm kodunu seçer.
     */
    suspend fun checkForUpdates(context: Context, customRepo: String? = null): UpdateInfo? = withContext(Dispatchers.IO) {
        val currentVersionName = BuildConfig.VERSION_NAME
        val currentVersionCode = BuildConfig.VERSION_CODE

        // AI Studio önizleme simülatöründe sahte "v1.0.1 -> Güncelleme Var" uyarısını ve eski sürüme düşmeyi engelle
        if (isPreviewBuild() && customRepo.isNullOrBlank()) {
            return@withContext UpdateInfo(
                isUpdateAvailable = false,
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode,
                latestVersionName = currentVersionName,
                latestVersionCode = currentVersionCode,
                downloadUrl = "",
                releaseNotes = "Geliştirme ve önizleme sürümü aktif."
            )
        }

        val repo = (customRepo ?: getGitHubRepo(context)).trim().trim('/')
        if (repo.isEmpty() || !repo.contains("/")) {
            return@withContext null
        }

        val candidates = mutableListOf<UpdateInfo>()

        // 1. Yol (Rate-Limit Yok): GitHub Latest Release içindeki version.json asset dosyası
        fetchFromLatestReleaseVersionJson(repo, currentVersionName, currentVersionCode)?.let {
            candidates.add(it)
        }

        // 2. Yol (Rate-Limit Yok): GitHub releases/latest 302 Location yönlendirmesinden etiket (tag) okuma
        fetchFromLatestReleaseRedirect(repo, currentVersionName, currentVersionCode)?.let {
            candidates.add(it)
        }

        // 3. Yol: Eğer yukarıdaki iki kanaldan sonuç alınamazsa GitHub Releases REST API dene
        if (candidates.isEmpty()) {
            fetchFromReleasesApi(repo, currentVersionName, currentVersionCode)?.let {
                candidates.add(it)
            }
        }

        // 4. Yol: Son çare olarak raw version.json kontrol et
        if (candidates.isEmpty()) {
            fetchFromRawVersionJson(repo, currentVersionName, currentVersionCode)?.let {
                candidates.add(it)
            }
        }

        // Bulunan adaylar arasından en güncel (aynı sürümdeyse zengin sürüm notu olan) adayı seç
        var best = candidates.maxWithOrNull(
            compareBy<UpdateInfo> { it.latestVersionCode }
                .thenBy { if (it.isMandatory || it.minSupportedVersionCode > 0 || it.minSupportedVersionName.isNotBlank()) 1 else 0 }
                .thenBy { it.releaseItems.size }
                .thenBy { it.releaseTitle.length }
        )

        // Yönlendirme (redirect) adayı seçildiyse ve sürüm notu boşsa Releases API ile zenginleştir
        if (best != null && best.releaseItems.isEmpty()) {
            fetchFromReleasesApi(repo, currentVersionName, currentVersionCode)?.let { apiInfo ->
                if (apiInfo.latestVersionCode >= best!!.latestVersionCode) {
                    val curBest = best!!
                    best = curBest.copy(
                        releaseNotes = apiInfo.releaseNotes.ifBlank { curBest.releaseNotes },
                        releaseTitle = curBest.releaseTitle.ifBlank { apiInfo.releaseTitle },
                        releaseItems = if (apiInfo.releaseItems.isNotEmpty()) apiInfo.releaseItems else curBest.releaseItems,
                        isMandatory = curBest.isMandatory || apiInfo.isMandatory,
                        minSupportedVersionCode = if (curBest.minSupportedVersionCode > 0) curBest.minSupportedVersionCode else apiInfo.minSupportedVersionCode,
                        minSupportedVersionName = curBest.minSupportedVersionName.ifBlank { apiInfo.minSupportedVersionName },
                        mandatoryReason = curBest.mandatoryReason.ifBlank { apiInfo.mandatoryReason }
                    )
                }
            }
        }

        if (best != null) {
            persistMandatoryPolicyIfNeeded(context, best!!)
        }

        return@withContext best
    }

    fun persistMandatoryPolicyIfNeeded(context: Context, info: UpdateInfo) {
        if (isPreviewBuild()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (info.isUpdateAvailable && info.isMandatoryUpdate()) {
            try {
                val payload = JSONObject().apply {
                    put("latestVersionName", info.latestVersionName)
                    put("latestVersionCode", info.latestVersionCode)
                    put("downloadUrl", info.downloadUrl)
                    put("releaseTag", info.releaseTag)
                    put("releaseTitle", info.releaseTitle)
                    put("releaseNotes", info.releaseNotes)
                    put("mandatory", info.isMandatory)
                    put("minSupportedVersionCode", info.minSupportedVersionCode)
                    put("minSupportedVersionName", info.minSupportedVersionName)
                    put("mandatoryReason", info.mandatoryReason)
                }
                prefs.edit().putString(KEY_MANDATORY_POLICY_CACHE_JSON, payload.toString()).apply()
            } catch (_: Exception) {
            }
        } else {
            prefs.edit().remove(KEY_MANDATORY_POLICY_CACHE_JSON).apply()
        }
    }

    fun clearMandatoryPolicyCache(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_MANDATORY_POLICY_CACHE_JSON)
            .apply()
    }

    fun loadCachedMandatoryFallback(context: Context): UpdateInfo? {
        if (isPreviewBuild()) return null
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_MANDATORY_POLICY_CACHE_JSON, null)?.trim().orEmpty()
        if (raw.isEmpty()) return null
        return try {
            val json = JSONObject(raw)
            val currentName = BuildConfig.VERSION_NAME
            val currentCode = BuildConfig.VERSION_CODE
            val latestName = json.optString("latestVersionName", "").trim()
            val latestCode = json.optInt("latestVersionCode", 0)
            if (latestName.isEmpty() || latestCode <= 0) {
                clearMandatoryPolicyCache(context)
                return null
            }
            val stillHasUpdate = isRemoteNewer(latestName, latestCode, currentName, currentCode)
            val minCode = json.optInt("minSupportedVersionCode", 0).coerceAtLeast(0)
            val minName = json.optString("minSupportedVersionName", "").trim()
            val candidate = UpdateInfo(
                isUpdateAvailable = stillHasUpdate,
                currentVersionName = currentName,
                currentVersionCode = currentCode,
                latestVersionName = latestName,
                latestVersionCode = latestCode,
                downloadUrl = json.optString("downloadUrl", ""),
                releaseNotes = json.optString("releaseNotes", ""),
                releaseTag = json.optString("releaseTag", ""),
                releaseTitle = json.optString("releaseTitle", ""),
                isMandatory = json.optBoolean("mandatory", false),
                minSupportedVersionCode = minCode,
                minSupportedVersionName = minName,
                mandatoryReason = json.optString("mandatoryReason", "")
            )
            if (!candidate.isMandatoryUpdate()) {
                clearMandatoryPolicyCache(context)
                null
            } else {
                candidate
            }
        } catch (_: Exception) {
            clearMandatoryPolicyCache(context)
            null
        }
    }

    /**
     * GitHub'ın her sürümde (Release) yayınladığı `releases/latest/download/version.json` dosyasını
     * 302 yönlendirmelerini takip ederek doğrudan okur (API Rate Limit'e takılmaz).
     */
    private fun fetchFromLatestReleaseVersionJson(
        repo: String,
        currentVersionName: String,
        currentVersionCode: Int
    ): UpdateInfo? {
        return try {
            val assetUrl = "https://github.com/$repo/releases/latest/download/version.json?t=${System.currentTimeMillis()}"
            val jsonStr = fetchUrlTextFollowingRedirects(assetUrl) ?: return null
            val json = JSONObject(jsonStr)

            val rawName = json.optString("versionName", "").trim().removePrefix("v").removePrefix("V")
            if (rawName.isEmpty()) return null
            val latestVersionCode = json.optInt("versionCode", extractVersionCode(rawName))
            val tag = json.optString("tag", "v$rawName").ifBlank { "v$rawName" }
            var apkUrl = json.optString("apkUrl", "").trim()
            val releaseTitle = json.optString("releaseTitle", "").trim()
            val releaseNotes = json.optString("releaseNotes", "BİRİZ v$rawName yeni sürümü kullanıma hazır.")
            val releaseItems = parseReleaseNotes(releaseNotes, json.optJSONArray("releaseItems"))

            if (apkUrl.isEmpty()) {
                apkUrl = "https://github.com/$repo/releases/download/$tag/Biriz.apk"
            }

            val minSupportedVersionName = json.optString("minSupportedVersionName", "")
                .trim()
                .removePrefix("v")
                .removePrefix("V")
            val rawMinCode = json.optInt("minSupportedVersionCode", 0).coerceAtLeast(0)
            val minSupportedVersionCode = if (rawMinCode > 0) {
                rawMinCode
            } else if (minSupportedVersionName.isNotEmpty()) {
                extractVersionCode(minSupportedVersionName)
            } else {
                0
            }
            val mandatoryReason = json.optString("mandatoryReason", "").trim()
            val isMandatory = json.optBoolean("mandatory", false) ||
                json.optBoolean("isMandatory", false) ||
                isBelowMinimumVersion(currentVersionName, currentVersionCode, minSupportedVersionName, minSupportedVersionCode) ||
                detectMandatoryUpdate(releaseTitle, releaseNotes)
            val isUpdate = isRemoteNewer(rawName, latestVersionCode, currentVersionName, currentVersionCode)
            UpdateInfo(
                isUpdateAvailable = isUpdate,
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode,
                latestVersionName = rawName,
                latestVersionCode = latestVersionCode,
                downloadUrl = apkUrl,
                releaseNotes = releaseNotes,
                releaseTag = tag,
                releaseTitle = releaseTitle,
                releaseItems = releaseItems,
                isMandatory = isMandatory,
                minSupportedVersionCode = minSupportedVersionCode,
                mandatoryReason = mandatoryReason,
                minSupportedVersionName = minSupportedVersionName
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * `https://github.com/{repo}/releases/latest` adresinin döndürdüğü 302 Location başlığından
     * (`/releases/tag/v1.0.84` gibi) en son sürüm etiketini anında tespit eder (API Rate Limit'e takılmaz).
     */
    private fun fetchFromLatestReleaseRedirect(
        repo: String,
        currentVersionName: String,
        currentVersionCode: Int
    ): UpdateInfo? {
        return try {
            val latestUrl = "https://github.com/$repo/releases/latest?t=${System.currentTimeMillis()}"
            val connection = (URL(latestUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("User-Agent", "Biriz-Android-App")
                setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                setRequestProperty("Pragma", "no-cache")
            }

            val code = connection.responseCode
            val location = if (code in 300..399) {
                connection.getHeaderField("Location") ?: ""
            } else {
                connection.url?.toString() ?: ""
            }

            if (!location.contains("/releases/tag/")) {
                return null
            }

            val tagName = location
                .substringAfterLast("/releases/tag/")
                .substringBefore("?")
                .substringBefore("#")
                .trim()
            if (tagName.isEmpty()) return null

            val rawVersionName = if (tagName.startsWith("v", ignoreCase = true)) tagName.substring(1) else tagName
            val latestVersionCode = extractVersionCode(rawVersionName)
            val apkUrl = "https://github.com/$repo/releases/download/$tagName/Biriz.apk"
            val isUpdate = isRemoteNewer(rawVersionName, latestVersionCode, currentVersionName, currentVersionCode)

            UpdateInfo(
                isUpdateAvailable = isUpdate,
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode,
                latestVersionName = rawVersionName,
                latestVersionCode = latestVersionCode,
                downloadUrl = apkUrl,
                releaseNotes = "BİRİZ v$rawVersionName yeni sürümü kullanıma hazır.",
                releaseTag = tagName
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchUrlTextFollowingRedirects(initialUrl: String): String? {
        var currentUrl = initialUrl
        var redirects = 0
        while (redirects <= 8) {
            val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("User-Agent", "Biriz-Android-App")
                setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                setRequestProperty("Pragma", "no-cache")
            }
            val code = connection.responseCode
            if (code in 300..399) {
                val location = connection.getHeaderField("Location")
                if (!location.isNullOrBlank()) {
                    currentUrl = if (location.startsWith("http://") || location.startsWith("https://")) {
                        location
                    } else {
                        URL(URL(currentUrl), location).toString()
                    }
                    redirects++
                    continue
                }
            }
            if (code !in 200..299) return null
            return connection.inputStream.bufferedReader().use { it.readText() }
        }
        return null
    }

    private fun fetchFromReleasesApi(repo: String, currentVersionName: String, currentVersionCode: Int): UpdateInfo? {
        return try {
            val apiUrl = "https://api.github.com/repos/$repo/releases/latest?t=${System.currentTimeMillis()}"
            val connection = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("Accept", "application/vnd.github.v3+json")
                setRequestProperty("User-Agent", "Biriz-Android-App")
                setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                setRequestProperty("Pragma", "no-cache")
            }

            if (connection.responseCode !in 200..299) {
                return null
            }

            val jsonStr = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(jsonStr)

            val tagName = json.optString("tag_name", "").trim()
            val rawVersionName = if (tagName.startsWith("v", ignoreCase = true)) tagName.substring(1) else tagName
            val releaseNotes = json.optString("body", "Yeni BİRİZ sürümü yayınlandı.")
            val releaseItems = parseReleaseNotes(releaseNotes)

            // Sürüm kodunu tag'den çıkar (Örn: v1.0.5 -> 1005)
            val latestVersionCode = extractVersionCode(rawVersionName)

            // APK download URL bul
            var apkUrl = ""
            val assets = json.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val assetName = asset.optString("name", "")
                    if (assetName.endsWith(".apk", ignoreCase = true)) {
                        apkUrl = asset.optString("browser_download_url", "")
                        if (assetName.equals("Biriz.apk", ignoreCase = true)) {
                            break // Tam eşleşmeyi tercih et
                        }
                    }
                }
            }

            if (apkUrl.isEmpty()) {
                apkUrl = "https://github.com/$repo/releases/download/$tagName/Biriz.apk"
            }

            val policyMeta = parsePolicyMetadataFromNotes(releaseNotes)
            val isMandatory = policyMeta.mandatory ||
                isBelowMinimumVersion(
                    currentVersionName = currentVersionName,
                    currentVersionCode = currentVersionCode,
                    minSupportedVersionName = policyMeta.minSupportedVersionName,
                    minSupportedVersionCode = policyMeta.minSupportedVersionCode
                ) ||
                detectMandatoryUpdate("", releaseNotes)
            val isUpdate = isRemoteNewer(rawVersionName, latestVersionCode, currentVersionName, currentVersionCode)

            UpdateInfo(
                isUpdateAvailable = isUpdate,
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode,
                latestVersionName = rawVersionName,
                latestVersionCode = latestVersionCode,
                downloadUrl = apkUrl,
                releaseNotes = releaseNotes,
                releaseTag = tagName,
                releaseItems = releaseItems,
                isMandatory = isMandatory,
                minSupportedVersionCode = policyMeta.minSupportedVersionCode,
                mandatoryReason = policyMeta.mandatoryReason,
                minSupportedVersionName = policyMeta.minSupportedVersionName
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun fetchFromRawVersionJson(repo: String, currentVersionName: String, currentVersionCode: Int): UpdateInfo? {
        return try {
            val rawUrl = "https://raw.githubusercontent.com/$repo/main/version.json?t=${System.currentTimeMillis()}"
            val connection = (URL(rawUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("User-Agent", "Biriz-Android-App")
                setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                setRequestProperty("Pragma", "no-cache")
            }

            if (connection.responseCode !in 200..299) {
                return null
            }

            val jsonStr = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(jsonStr)

            val latestVersionName = json.optString("versionName", "1.0.0").trim().removePrefix("v").removePrefix("V")
            val latestVersionCode = json.optInt("versionCode", extractVersionCode(latestVersionName))
            var apkUrl = json.optString("apkUrl", "")
            val releaseTitle = json.optString("releaseTitle", "").trim()
            val releaseNotes = json.optString("releaseNotes", "Yeni sürüm güncellemeleri.")
            val releaseItems = parseReleaseNotes(releaseNotes, json.optJSONArray("releaseItems"))
            val tag = json.optString("tag", "v$latestVersionName")

            if (apkUrl.isEmpty()) {
                apkUrl = "https://github.com/$repo/releases/download/$tag/Biriz.apk"
            }

            val minSupportedVersionName = json.optString("minSupportedVersionName", "")
                .trim()
                .removePrefix("v")
                .removePrefix("V")
            val rawMinCode = json.optInt("minSupportedVersionCode", 0).coerceAtLeast(0)
            val minSupportedVersionCode = if (rawMinCode > 0) {
                rawMinCode
            } else if (minSupportedVersionName.isNotEmpty()) {
                extractVersionCode(minSupportedVersionName)
            } else {
                0
            }
            val mandatoryReason = json.optString("mandatoryReason", "").trim()
            val isMandatory = json.optBoolean("mandatory", false) ||
                json.optBoolean("isMandatory", false) ||
                isBelowMinimumVersion(currentVersionName, currentVersionCode, minSupportedVersionName, minSupportedVersionCode) ||
                detectMandatoryUpdate(releaseTitle, releaseNotes)
            val isUpdate = isRemoteNewer(latestVersionName, latestVersionCode, currentVersionName, currentVersionCode)

            UpdateInfo(
                isUpdateAvailable = isUpdate,
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode,
                latestVersionName = latestVersionName,
                latestVersionCode = latestVersionCode,
                downloadUrl = apkUrl,
                releaseNotes = releaseNotes,
                releaseTag = tag,
                releaseTitle = releaseTitle,
                releaseItems = releaseItems,
                isMandatory = isMandatory,
                minSupportedVersionCode = minSupportedVersionCode,
                mandatoryReason = mandatoryReason,
                minSupportedVersionName = minSupportedVersionName
            )
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Ham sürüm notlarını veya JSON listesini kısa Türkçe başlık + tek cümle açıklama maddelerine dönüştürür.
     * Tekrarlanan maddeleri ve araya karışabilecek İngilizce/şablon satırları eler.
     */
    fun parseReleaseNotes(rawNotes: String, itemsJson: JSONArray? = null): List<UpdateReleaseItem> {
        val seenKeys = mutableSetOf<String>()
        val parsedFromJson = mutableListOf<UpdateReleaseItem>()

        fun addUniqueItem(target: MutableList<UpdateReleaseItem>, title: String, summary: String) {
            val cleanTitle = title.trim()
            val cleanSummary = summary.trim()
            if (cleanTitle.isEmpty() || cleanSummary.isEmpty()) return
            if (looksLikeNonTurkishNoise("$cleanTitle $cleanSummary")) return
            val key = "${cleanTitle.lowercase()}::${cleanSummary.lowercase()}"
            if (seenKeys.add(key)) {
                target.add(UpdateReleaseItem(title = cleanTitle, summary = cleanSummary))
            }
        }

        if (itemsJson != null) {
            for (i in 0 until itemsJson.length()) {
                val obj = itemsJson.optJSONObject(i) ?: continue
                addUniqueItem(
                    parsedFromJson,
                    obj.optString("title", ""),
                    obj.optString("summary", "")
                )
            }
        }
        if (parsedFromJson.isNotEmpty()) return parsedFromJson.take(6)

        if (rawNotes.isBlank()) return emptyList()

        val result = mutableListOf<UpdateReleaseItem>()
        val ignoredFragments = listOf(
            "indirme seçenekleri",
            "doğrudan apk indir",
            "sürümlü apk",
            "uygulamayı açtığınızda",
            "bu sürüm github senkronizasyonu",
            "otomatik derlemesi oluşturuldu",
            "yeni sürümü kullanıma hazır",
            "bu sürümde neler değişti",
            "release notes",
            "full changelog",
            "merge pull request",
            "alt sürüm desteği:",
            "zorunlu güncelleme:",
            "biriz-update-policy"
        )

        for (rawLine in rawNotes.lines()) {
            val trimmed = rawLine.trim()
            if (trimmed.isBlank()) continue
            if (trimmed.startsWith("#") || trimmed.startsWith("<!--") || trimmed.startsWith(">")) continue
            val lower = trimmed.lowercase()
            if (ignoredFragments.any { lower.contains(it) }) continue
            if (lower.contains("releases/download/") || lower.contains("[biriz")) continue

            val clean = trimmed
                .trimStart('-', '*', '•', ' ')
                .replace("**", "")
                .replace("*", "")
                .trim()
            if (clean.isBlank()) continue
            if (looksLikeNonTurkishNoise(clean)) continue

            val colonIdx = clean.indexOf(':')
            if (colonIdx in 2..48) {
                val head = clean.substring(0, colonIdx).trim()
                val body = clean.substring(colonIdx + 1).trim()
                if (head.isNotBlank() && body.isNotBlank()) {
                    addUniqueItem(result, head, body)
                    continue
                }
            }
            addUniqueItem(result, "Yenilik", clean)
        }
        return result.take(6)
    }

    private fun looksLikeNonTurkishNoise(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return true
        val lower = trimmed.lowercase()
        val conventionalPrefix = Regex("""^(feat|fix|chore|refactor|style|docs|ci|build|perf|test|revert|merge|sync|update|add|remove|wip)(\([^)]+\))?:""")
        if (conventionalPrefix.containsMatchIn(lower)) return true

        val hasTurkishChar = trimmed.any { it in "çğıöşüÇĞİÖŞÜ" }
        if (!hasTurkishChar) {
            val englishCue = Regex("""\b(fix|fixed|add|added|update|updated|remove|removed|refactor|feature|bug|issue|crash|sync|merge|commit|branch|release|changelog|support|improve|improved|files)\b""")
            if (englishCue.containsMatchIn(lower)) return true
        }
        return false
    }

    internal fun extractVersionCode(versionName: String): Int {
        val clean = versionName.trim().removePrefix("v").removePrefix("V")
        val parts = clean.split(".").mapNotNull { part ->
            part.filter { it.isDigit() }.toIntOrNull()
        }
        return when {
            parts.size >= 3 -> parts[0] * 1000 + parts[1] * 100 + parts[2]
            parts.size == 2 -> parts[0] * 1000 + parts[1] * 100
            parts.size == 1 -> 1000 + parts[0]
            else -> 1001
        }
    }

    internal fun isRemoteNewer(
        remoteName: String,
        remoteCode: Int,
        currentName: String,
        currentCode: Int
    ): Boolean {
        if (remoteCode > currentCode) return true
        if (remoteCode < currentCode) return false

        // Sürüm string karşılaştırma (1.0.5 vs 1.0.2)
        val rParts = remoteName.split(".").mapNotNull { it.toIntOrNull() }
        val cParts = currentName.split(".").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r > c) return true
            if (r < c) return false
        }
        return false
    }

    private val apkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    internal fun parseVersionCodeFromApkFileName(fileName: String): Int? {
        val match = Regex("""^Biriz_v(\d+)\.apk(?:\.tmp)?$""", RegexOption.IGNORE_CASE).find(fileName)
        return match?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    internal fun shouldPreserveApkFile(
        file: File,
        currentVersionCode: Int,
        keepFile: File?,
        activeKeepPath: String?,
        isDownloading: Boolean
    ): Boolean {
        if (keepFile != null && file.absolutePath == keepFile.absolutePath) return true
        if (!activeKeepPath.isNullOrBlank() && file.absolutePath == activeKeepPath) return true
        if (isDownloading && file.name.endsWith(".apk.tmp", ignoreCase = true)) return true
        val parsedVersion = parseVersionCodeFromApkFileName(file.name)
        if (parsedVersion != null && parsedVersion > currentVersionCode && !file.name.endsWith(".tmp", ignoreCase = true)) {
            return true
        }
        return false
    }

    fun getApkStorageDir(context: Context): File {
        val dir = File(context.filesDir, "app_updates")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun getInstalledVersionCode(context: Context): Long {
        return try {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
            PackageInfoCompat.getLongVersionCode(info)
        } catch (_: Exception) {
            BuildConfig.VERSION_CODE.toLong()
        }
    }

    internal fun isApkArchiveStructureValid(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() <= 50_000L) return false
        return try {
            ZipFile(file).use { zip ->
                val manifest = zip.getEntry("AndroidManifest.xml")
                val dexOrRes = zip.getEntry("classes.dex") ?: zip.getEntry("resources.arsc")
                manifest != null && manifest.size > 0L && dexOrRes != null && dexOrRes.size > 0L
            }
        } catch (_: Exception) {
            false
        }
    }

    internal fun isArchiveVersionUpgrade(
        archiveVersionCode: Long,
        installedVersionCode: Long,
        expectedMinVersionCode: Int
    ): Boolean {
        if (archiveVersionCode <= 0L) return false
        if (archiveVersionCode <= installedVersionCode) return false
        if (expectedMinVersionCode > 0 && archiveVersionCode < expectedMinVersionCode.toLong()) return false
        return true
    }

    internal fun hasMatchingSigningDigest(
        installedDigests: Set<String>,
        apkDigests: Set<String>
    ): Boolean {
        if (installedDigests.isEmpty() || apkDigests.isEmpty()) return true
        return installedDigests.any { it in apkDigests }
    }

    internal fun shouldDeleteApkOnValidationFailure(status: ApkValidationStatus): Boolean {
        return status == ApkValidationStatus.CORRUPT_ARCHIVE ||
            status == ApkValidationStatus.PACKAGE_MISMATCH ||
            status == ApkValidationStatus.VERSION_NOT_NEWER
    }

    private fun extractSignatureSha256Digests(packageInfo: PackageInfo?): Set<String> {
        if (packageInfo == null) return emptySet()
        val rawSignatures: List<Signature> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = packageInfo.signingInfo
            val arr = signingInfo?.apkContentsSigners ?: signingInfo?.signingCertificateHistory
            arr?.toList().orEmpty()
        } else {
            @Suppress("DEPRECATION")
            packageInfo.signatures?.toList().orEmpty()
        }
        if (rawSignatures.isEmpty()) return emptySet()
        return rawSignatures.mapNotNull { sig ->
            try {
                val digest = MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())
                digest.joinToString("") { byte -> "%02X".format(byte) }
            } catch (_: Exception) {
                null
            }
        }.toSet()
    }

    private fun getPackageInfoCompat(pm: PackageManager, packageName: String, flags: Int): PackageInfo? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, flags)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun getPackageArchiveInfoCompat(pm: PackageManager, apkPath: String, flags: Int): PackageInfo? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkPath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkPath, flags)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun validateApkFile(
        context: Context,
        apkFile: File,
        expectedMinVersionCode: Int = -1
    ): ApkValidationResult {
        val installedVersionCode = getInstalledVersionCode(context)
        if (!apkFile.exists() || !apkFile.isFile || apkFile.length() <= 50_000L) {
            return ApkValidationResult(
                status = ApkValidationStatus.MISSING_OR_TOO_SMALL,
                installedVersionCode = installedVersionCode,
                reason = "Güncelleme dosyası bulunamadı veya eksik indi."
            )
        }
        if (!isApkArchiveStructureValid(apkFile)) {
            return ApkValidationResult(
                status = ApkValidationStatus.CORRUPT_ARCHIVE,
                installedVersionCode = installedVersionCode,
                reason = "İndirilen kurulum paketi bozuk veya yarım kalmış görünüyor."
            )
        }

        val pm = context.packageManager
        val archiveBasic = getPackageArchiveInfoCompat(pm, apkFile.absolutePath, 0)
            ?: return ApkValidationResult(
                status = ApkValidationStatus.CORRUPT_ARCHIVE,
                installedVersionCode = installedVersionCode,
                reason = "Kurulum paketi cihaz tarafından okunamadı."
            )

        if (archiveBasic.packageName != context.packageName) {
            return ApkValidationResult(
                status = ApkValidationStatus.PACKAGE_MISMATCH,
                installedVersionCode = installedVersionCode,
                reason = "İndirilen paket bu uygulamayla eşleşmiyor."
            )
        }

        val archiveVersionCode = PackageInfoCompat.getLongVersionCode(archiveBasic)
        if (!isArchiveVersionUpgrade(archiveVersionCode, installedVersionCode, expectedMinVersionCode)) {
            return ApkValidationResult(
                status = ApkValidationStatus.VERSION_NOT_NEWER,
                archiveVersionCode = archiveVersionCode,
                installedVersionCode = installedVersionCode,
                reason = "İndirilen dosya (#$archiveVersionCode) cihazdaki mevcut sürümden (#$installedVersionCode) yeni değil."
            )
        }

        val sigFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val installedDigests = extractSignatureSha256Digests(getPackageInfoCompat(pm, context.packageName, sigFlag))
        val archiveDigests = extractSignatureSha256Digests(getPackageArchiveInfoCompat(pm, apkFile.absolutePath, sigFlag))
        if (!hasMatchingSigningDigest(installedDigests, archiveDigests)) {
            return ApkValidationResult(
                status = ApkValidationStatus.SIGNATURE_MISMATCH,
                archiveVersionCode = archiveVersionCode,
                installedVersionCode = installedVersionCode,
                reason = "Bu cihazdaki mevcut BİRİZ uygulaması farklı bir imzayla kurulduğu için doğrudan üzerine yazılamıyor. Mevcut BİRİZ'i kaldırıp Tarayıcıdan İndir ile kurmanız gerekiyor."
            )
        }

        return ApkValidationResult(
            status = ApkValidationStatus.VALID,
            archiveVersionCode = archiveVersionCode,
            installedVersionCode = installedVersionCode
        )
    }

    fun deleteApkArtifactsForVersion(context: Context, versionCode: Int) {
        val names = buildList {
            if (versionCode > 0) {
                add("Biriz_v$versionCode.apk")
                add("Biriz_v$versionCode.apk.tmp")
                add("Biriz_v$versionCode.apk.etag")
            }
            add("Biriz_latest.apk")
            add("Biriz_latest.apk.tmp")
            add("Biriz_latest.apk.etag")
        }
        val dirs = listOfNotNull(
            getApkStorageDir(context),
            context.cacheDir,
            context.filesDir,
            context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS)
        )
        for (dir in dirs) {
            for (name in names) {
                val f = File(dir, name)
                if (f.exists()) {
                    try { f.delete() } catch (_: Exception) {}
                }
            }
        }
    }

    fun getDownloadedApkForVersion(context: Context, versionCode: Int): File? {
        val installedCode = getInstalledVersionCode(context).toInt()
        if (versionCode <= installedCode) return null
        val storageDir = getApkStorageDir(context)
        val primaryCandidate = File(storageDir, "Biriz_v$versionCode.apk")
        val legacyCacheCandidate = File(context.cacheDir, "Biriz_v$versionCode.apk")
        val candidate = when {
            primaryCandidate.exists() -> primaryCandidate
            legacyCacheCandidate.exists() -> {
                try {
                    if (legacyCacheCandidate.renameTo(primaryCandidate)) primaryCandidate else legacyCacheCandidate
                } catch (_: Exception) {
                    legacyCacheCandidate
                }
            }
            else -> return null
        }

        val validation = validateApkFile(context, candidate, versionCode)
        if (validation.isValid) {
            return candidate
        }
        if (shouldDeleteApkOnValidationFailure(validation.status)) {
            try { candidate.delete() } catch (_: Exception) {}
        }
        return null
    }

    /**
     * Cihaz hafızasında birikmemesi için eski indirilen APK artıklarını temizler.
     * Aktif indirme veya mevcut sürümden daha yeni indirilmiş hazır APK dosyalarını korur.
     */
    fun cleanOldApkFiles(context: Context, keepFile: File? = null) {
        try {
            val activeKeepPath = AppUpdateDownloadController.getActiveKeepFilePath()
            val isDownloading = AppUpdateDownloadController.isActivelyDownloading()
            val currentVersionCode = getInstalledVersionCode(context).toInt()
            val directories = listOfNotNull(
                getApkStorageDir(context),
                context.cacheDir,
                context.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS),
                context.filesDir
            ).distinctBy { it.absolutePath }

            for (dir in directories) {
                if (dir.exists() && dir.isDirectory) {
                    val files = dir.listFiles { file ->
                        file.isFile && (
                            file.name.endsWith(".apk", ignoreCase = true) ||
                                file.name.endsWith(".apk.tmp", ignoreCase = true) ||
                                file.name.endsWith(".apk.etag", ignoreCase = true)
                            )
                    }
                    files?.forEach { apk ->
                        if (apk.name.endsWith(".apk.etag", ignoreCase = true)) {
                            val pairedTmp = File(dir, apk.name.removeSuffix(".etag") + ".tmp")
                            if (!isDownloading || !pairedTmp.exists()) {
                                try { apk.delete() } catch (_: Exception) {}
                            }
                            return@forEach
                        }
                        val preserve = shouldPreserveApkFile(
                            file = apk,
                            currentVersionCode = currentVersionCode,
                            keepFile = keepFile,
                            activeKeepPath = activeKeepPath,
                            isDownloading = isDownloading
                        )
                        if (!preserve) {
                            try {
                                apk.delete()
                            } catch (_: Exception) {}
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * APK'yı arka planda da kesintisiz çalışacak şekilde OkHttp ile indirir ve bütünlüğünü doğrular.
     */
    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        onProgress: (Float) -> Unit
    ): File? = downloadApk(
        context = context,
        downloadUrl = downloadUrl,
        targetVersionCode = 0,
        forceFreshDownload = false,
        onProgress = { progress, _, _ -> onProgress(progress) }
    )

    internal fun parseTotalBytesFromContentRange(contentRangeHeader: String?): Long {
        if (contentRangeHeader.isNullOrBlank()) return -1L
        val slashPart = contentRangeHeader.substringAfterLast('/', "").trim()
        return slashPart.toLongOrNull()?.takeIf { it > 0L } ?: -1L
    }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        targetVersionCode: Int,
        forceFreshDownload: Boolean = false,
        onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        val storageDir = getApkStorageDir(context)
        val targetName = if (targetVersionCode > 0) "Biriz_v$targetVersionCode.apk" else "Biriz_latest.apk"
        val outputFile = File(storageDir, targetName)
        val tempFile = File(storageDir, "$targetName.tmp")
        val etagFile = File(storageDir, "$targetName.etag")

        try {
            if (forceFreshDownload) {
                deleteApkArtifactsForVersion(context, targetVersionCode)
            } else if (targetVersionCode > getInstalledVersionCode(context).toInt() && outputFile.exists()) {
                val existingCheck = validateApkFile(context, outputFile, targetVersionCode)
                if (existingCheck.isValid) {
                    onProgress(1f, outputFile.length(), outputFile.length())
                    return@withContext outputFile
                }
                if (shouldDeleteApkOnValidationFailure(existingCheck.status)) {
                    try { outputFile.delete() } catch (_: Exception) {}
                }
            }

            // Sadece eski/gereksiz APK dosyalarını temizle (yarım kalan temp dosyasını devam edebilmek için koru)
            cleanOldApkFiles(context, keepFile = tempFile)

            var lastException: Exception? = null
            var disableResumeNextAttempt = forceFreshDownload
            val maxAttempts = 4
            val backoffDelaysMs = longArrayOf(1200L, 2500L, 4000L)

            for (attempt in 1..maxAttempts) {
                coroutineContext.ensureActive()
                try {
                    if (disableResumeNextAttempt) {
                        if (tempFile.exists()) tempFile.delete()
                        if (etagFile.exists()) etagFile.delete()
                    }
                    val existingBytes = if (!disableResumeNextAttempt && tempFile.exists() && tempFile.isFile) {
                        tempFile.length()
                    } else {
                        0L
                    }
                    val savedEtag = if (existingBytes > 0L && etagFile.exists()) {
                        try { etagFile.readText().trim() } catch (_: Exception) { "" }
                    } else {
                        ""
                    }

                    val requestBuilder = Request.Builder()
                        .url(downloadUrl)
                        .header("User-Agent", "Biriz-Android-App")
                    if (existingBytes > 0L) {
                        requestBuilder.header("Range", "bytes=$existingBytes-")
                        if (savedEtag.isNotBlank()) {
                            requestBuilder.header("If-Range", savedEtag)
                        }
                    }

                    apkHttpClient.newCall(requestBuilder.build()).execute().use { response ->
                        // HTTP 416 (Range Not Satisfiable): Yarım dosya bozulmuş veya sunucu boyutunu aşmış -> sıfırla
                        if (response.code == 416) {
                            disableResumeNextAttempt = true
                            if (tempFile.exists()) tempFile.delete()
                            if (etagFile.exists()) etagFile.delete()
                            throw IllegalStateException("Kısmi dosya aralığı geçersiz, baştan deneniyor (HTTP 416)")
                        }
                        if (!response.isSuccessful) {
                            throw IllegalStateException("Sunucu yanıtı başarısız: HTTP ${response.code}")
                        }
                        val body = response.body ?: throw IllegalStateException("Boş indirme yanıtı")

                        val remoteEtag = response.header("ETag")?.trim().orEmpty()
                        if (remoteEtag.isNotBlank()) {
                            try { etagFile.writeText(remoteEtag) } catch (_: Exception) {}
                        }

                        val isPartialResume = response.code == 206 && existingBytes > 0L
                        val appendMode = isPartialResume
                        val startOffset = if (isPartialResume) existingBytes else 0L
                        val bodyLen = body.contentLength()
                        val totalBytes = if (isPartialResume) {
                            val fromRange = parseTotalBytesFromContentRange(response.header("Content-Range"))
                            when {
                                fromRange > 0L -> fromRange
                                bodyLen > 0L -> startOffset + bodyLen
                                else -> -1L
                            }
                        } else {
                            bodyLen
                        }

                        var totalRead = startOffset
                        var lastReportTime = 0L
                        var lastReportedPct = -1

                        if (isPartialResume && totalBytes > 0L) {
                            onProgress((totalRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f), totalRead, totalBytes)
                        }

                        body.byteStream().use { input ->
                            FileOutputStream(tempFile, appendMode).use { output ->
                                val buffer = ByteArray(16 * 1024)
                                var bytesRead: Int
                                while (input.read(buffer).also { bytesRead = it } != -1) {
                                    coroutineContext.ensureActive()
                                    output.write(buffer, 0, bytesRead)
                                    totalRead += bytesRead

                                    val rawProgress = if (totalBytes > 0L) {
                                        (totalRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                    } else {
                                        0f
                                    }
                                    val pct = (rawProgress * 100).toInt()
                                    val now = System.currentTimeMillis()
                                    if (pct != lastReportedPct || now - lastReportTime >= 200L) {
                                        lastReportedPct = pct
                                        lastReportTime = now
                                        onProgress(rawProgress, totalRead, totalBytes)
                                    }
                                }
                                output.flush()
                            }
                        }

                        if (totalBytes > 0L && tempFile.length() < totalBytes) {
                            throw IllegalStateException("İndirme eksik kaldı (${tempFile.length()} / $totalBytes)")
                        }
                    }

                    if (outputFile.exists()) {
                        outputFile.delete()
                    }
                    if (!tempFile.renameTo(outputFile)) {
                        tempFile.copyTo(outputFile, overwrite = true)
                        tempFile.delete()
                    }
                    if (etagFile.exists()) etagFile.delete()

                    val validation = validateApkFile(context, outputFile, targetVersionCode)
                    if (!validation.isValid && shouldDeleteApkOnValidationFailure(validation.status)) {
                        try { outputFile.delete() } catch (_: Exception) {}
                        disableResumeNextAttempt = true
                        throw IllegalStateException(validation.reason)
                    }

                    onProgress(1f, outputFile.length(), outputFile.length())
                    cleanOldApkFiles(context, keepFile = outputFile)
                    return@withContext outputFile
                } catch (ce: CancellationException) {
                    if (tempFile.exists()) tempFile.delete()
                    if (etagFile.exists()) etagFile.delete()
                    throw ce
                } catch (e: Exception) {
                    lastException = e
                    if (attempt < maxAttempts) {
                        delay(backoffDelaysMs.getOrElse(attempt - 1) { 3000L })
                    }
                }
            }
            if (tempFile.exists()) tempFile.delete()
            if (etagFile.exists()) etagFile.delete()
            lastException?.printStackTrace()
            return@withContext null
        } catch (ce: CancellationException) {
            if (tempFile.exists()) tempFile.delete()
            if (etagFile.exists()) etagFile.delete()
            throw ce
        } catch (e: Exception) {
            if (tempFile.exists()) tempFile.delete()
            if (etagFile.exists()) etagFile.delete()
            e.printStackTrace()
            return@withContext null
        }
    }

    /**
     * Cihazın bilinmeyen kaynaktan APK yükleme iznine sahip olup olmadığını kontrol eder.
     */
    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    /**
     * Kullanıcıyı doğrudan BİRİZ uygulamasının 'Bilinmeyen Uygulamaları Yükle' ayar ekranına yönlendirir.
     */
    fun requestInstallPermission(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val hostActivity = foregroundActivityRef?.get()?.takeIf { !it.isFinishing && !it.isDestroyed }
            val launchContext: Context = hostActivity ?: context
            val permissionIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                data = Uri.parse("package:${context.packageName}")
                if (hostActivity == null) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            try {
                launchContext.startActivity(permissionIntent)
            } catch (_: Exception) {
                val fallback = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try { context.startActivity(fallback) } catch (_: Exception) {}
            }
        }
    }

    @Volatile
    private var foregroundActivityRef: WeakReference<ComponentActivity>? = null

    @Volatile
    private var installerActivityLauncher: ActivityResultLauncher<Intent>? = null

    @Volatile
    var activeInstallTargetVersionCode: Int = -1
        private set

    fun registerInstallerHost(
        activity: ComponentActivity,
        launcher: ActivityResultLauncher<Intent>
    ) {
        foregroundActivityRef = WeakReference(activity)
        installerActivityLauncher = launcher
    }

    fun unregisterInstallerHost(activity: ComponentActivity) {
        if (foregroundActivityRef?.get() === activity) {
            foregroundActivityRef = null
            installerActivityLauncher = null
        }
    }

    /**
     * BroadcastReceiver üzerinden PackageInstaller onayı geldiğinde Android 14-16 BAL ve
     * Xiaomi MIUI arka plan pencere engellerini aşmak için açık MainActivity üzerinden açar.
     */
    fun relayPendingUserActionIntent(confirmIntent: Intent): Boolean {
        val activity = foregroundActivityRef?.get()?.takeIf { !it.isFinishing && !it.isDestroyed } ?: return false
        val launcher = installerActivityLauncher
        return try {
            activity.runOnUiThread {
                val cleanIntent = Intent(confirmIntent).apply {
                    flags = flags and Intent.FLAG_ACTIVITY_NEW_TASK.inv()
                }
                if (launcher != null) {
                    launcher.launch(cleanIntent)
                } else {
                    activity.startActivity(confirmIntent)
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    internal fun mapPackageInstallerFailureMessage(status: Int, rawStatusMessage: String?): String {
        val normalized = rawStatusMessage?.trim().orEmpty()
        return when (status) {
            PackageInstaller.STATUS_FAILURE_ABORTED ->
                "Kurulum iptal edildi veya cihazın güvenlik taraması tarafından durduruldu."
            PackageInstaller.STATUS_FAILURE_BLOCKED ->
                "Cihaz yöneticisi, Play Protect veya OEM güvenlik koruması bu kurulumu engelledi."
            PackageInstaller.STATUS_FAILURE_CONFLICT ->
                "Cihazdaki mevcut uygulama sürümü veya imzası ile çakışma oluştu."
            PackageInstaller.STATUS_FAILURE_INCOMPATIBLE ->
                "Güncelleme paketi bu cihazın donanım veya Android sürümüyle uyumsuz."
            PackageInstaller.STATUS_FAILURE_INVALID ->
                "İndirilen kurulum paketi geçersiz veya hasarlı görünüyor."
            PackageInstaller.STATUS_FAILURE_STORAGE ->
                "Cihazda güncellemeyi kurmak için yeterli boş depolama alanı yok."
            else -> normalized.takeIf { it.isNotBlank() }
                ?: "Sistem yükleyicisi güncellemeyi tamamlayamadı."
        }
    }

    fun openDownloadInBrowser(context: Context, downloadUrl: String): Boolean {
        if (downloadUrl.isBlank()) return false
        val hostActivity = foregroundActivityRef?.get()?.takeIf { !it.isFinishing && !it.isDestroyed }
        val launchContext: Context = hostActivity ?: context.applicationContext
        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(downloadUrl)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            if (hostActivity == null) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return try {
            launchContext.startActivity(browserIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private val installScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * İndirilen ve doğrulanan APK dosyasını tüm Android OEM'lerinde (Xiaomi/MIUI/HyperOS,
     * Oppo/Realme ColorOS, Vivo, Huawei, Samsung ve Stock Android 7-16) en yüksek uyumlulukla
     * çalıştırmak için öncelikle ön plandaki Activity üzerinden sistem yükleyicisini (ACTION_VIEW) açar.
     * Hata/imza uyuşmazlığı durumunda kullanıcıya açık kurtarma seçenekleri sunar.
     */
    fun installApk(context: Context, apkFile: File, targetVersionCode: Int = -1) {
        val appContext = context.applicationContext
        val validation = validateApkFile(appContext, apkFile, targetVersionCode)
        if (!validation.isValid) {
            val deleteCorrupt = shouldDeleteApkOnValidationFailure(validation.status)
            if (deleteCorrupt) {
                try { apkFile.delete() } catch (_: Exception) {}
            }
            AppUpdateDownloadController.markInstallAttention(
                apkPath = apkFile.absolutePath,
                versionCode = targetVersionCode,
                reason = validation.reason,
                isSignatureMismatch = validation.status == ApkValidationStatus.SIGNATURE_MISMATCH,
                isCorruptArchive = deleteCorrupt
            )
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !appContext.packageManager.canRequestPackageInstalls()) {
            AppUpdateDownloadController.markPendingPermission(apkFile.absolutePath, targetVersionCode)
            Toast.makeText(
                appContext,
                "İzin verdikten sonra geri döndüğünüzde kurulum otomatik başlayacaktır.",
                Toast.LENGTH_LONG
            ).show()
            requestInstallPermission(appContext)
            return
        }

        AppUpdateNotificationHelper.cancelUpdateNotification(appContext)
        activeInstallTargetVersionCode = targetVersionCode
        installApkViaSystemIntent(appContext, apkFile, targetVersionCode)
    }

    /**
     * Ön plan Activity bağlantısı üzerinden standart Android sistem APK yükleyicisini başlatır.
     * Xiaomi MIUI Optimizasyonu ve Android 14-16 BAL kısıtlamalarına takılmaz ve sonuç döndürür.
     */
    fun installApkViaSystemIntent(context: Context, apkFile: File, targetVersionCode: Int = -1) {
        val appContext = context.applicationContext
        activeInstallTargetVersionCode = targetVersionCode
        try {
            val apkUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                apkFile
            )

            val hostActivity = foregroundActivityRef?.get()?.takeIf { !it.isFinishing && !it.isDestroyed }
            val launcher = installerActivityLauncher

            val baseIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
                putExtra(Intent.EXTRA_RETURN_RESULT, true)
            }

            if (hostActivity != null && launcher != null) {
                // FLAG_ACTIVITY_NEW_TASK EKLEME: Aynı görev yığınında kalınca sonuç callback'i döner ve BAL/MIUI engeli oluşmaz
                hostActivity.runOnUiThread {
                    try {
                        launcher.launch(baseIntent)
                    } catch (e: Exception) {
                        AppUpdateDownloadController.markInstallAttention(
                            apkPath = apkFile.absolutePath,
                            versionCode = targetVersionCode,
                            reason = "Sistem yükleyicisi açılamadı: ${e.localizedMessage ?: "Bilinmeyen hata"}"
                        )
                    }
                }
            } else {
                baseIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                baseIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                appContext.startActivity(baseIntent)
            }
        } catch (e: Exception) {
            AppUpdateDownloadController.markInstallAttention(
                apkPath = apkFile.absolutePath,
                versionCode = targetVersionCode,
                reason = "Kurulum başlatılamadı: ${e.localizedMessage ?: "Dosya erişim hatası"}"
            )
        }
    }

    /**
     * Kullanıcı veya cihaz ikincil yükleyici isterse PackageInstaller oturumuyla kurulum başlatır.
     */
    fun installApkViaPackageInstaller(context: Context, apkFile: File, targetVersionCode: Int = -1) {
        val appContext = context.applicationContext
        val validation = validateApkFile(appContext, apkFile, targetVersionCode)
        if (!validation.isValid) {
            val deleteCorrupt = shouldDeleteApkOnValidationFailure(validation.status)
            if (deleteCorrupt) {
                try { apkFile.delete() } catch (_: Exception) {}
            }
            AppUpdateDownloadController.markInstallAttention(
                apkPath = apkFile.absolutePath,
                versionCode = targetVersionCode,
                reason = validation.reason,
                isSignatureMismatch = validation.status == ApkValidationStatus.SIGNATURE_MISMATCH,
                isCorruptArchive = deleteCorrupt
            )
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !appContext.packageManager.canRequestPackageInstalls()) {
            AppUpdateDownloadController.markPendingPermission(apkFile.absolutePath, targetVersionCode)
            requestInstallPermission(appContext)
            return
        }

        AppUpdateNotificationHelper.cancelUpdateNotification(appContext)
        activeInstallTargetVersionCode = targetVersionCode

        installScope.launch {
            var sessionId = -1
            try {
                val packageInstaller = appContext.packageManager.packageInstaller
                try {
                    packageInstaller.mySessions.forEach { existing ->
                        try {
                            packageInstaller.abandonSession(existing.sessionId)
                        } catch (_: Exception) {}
                    }
                } catch (_: Exception) {}

                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                    setAppPackageName(appContext.packageName)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        setInstallReason(PackageManager.INSTALL_REASON_USER)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
                    }
                }

                sessionId = packageInstaller.createSession(params)
                val session = packageInstaller.openSession(sessionId)
                session.use { activeSession ->
                    activeSession.openWrite("biriz_update.apk", 0L, apkFile.length()).use { out ->
                        apkFile.inputStream().use { input ->
                            input.copyTo(out, bufferSize = 64 * 1024)
                        }
                        activeSession.fsync(out)
                    }

                    val callbackIntent = Intent(appContext, AppUpdateInstallReceiver::class.java).apply {
                        action = AppUpdateInstallReceiver.ACTION_INSTALL_RESULT
                        putExtra(AppUpdateInstallReceiver.EXTRA_APK_PATH, apkFile.absolutePath)
                        putExtra(AppUpdateInstallReceiver.EXTRA_VERSION_CODE, targetVersionCode)
                    }
                    val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                    } else {
                        PendingIntent.FLAG_UPDATE_CURRENT
                    }
                    val pendingIntent = PendingIntent.getBroadcast(
                        appContext,
                        sessionId,
                        callbackIntent,
                        flags
                    )
                    activeSession.commit(pendingIntent.intentSender)
                }
            } catch (e: Exception) {
                if (sessionId != -1) {
                    try {
                        appContext.packageManager.packageInstaller.abandonSession(sessionId)
                    } catch (_: Exception) {}
                }
                withContext(Dispatchers.Main) {
                    installApkViaSystemIntent(appContext, apkFile, targetVersionCode)
                }
            }
        }
    }
}
