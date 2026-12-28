package com.example.util

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale

sealed interface BackgroundUpdateState {
    object Idle : BackgroundUpdateState

    data class Downloading(
        val info: UpdateInfo,
        val progress: Float,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = -1L
    ) : BackgroundUpdateState

    data class ReadyToInstall(
        val info: UpdateInfo,
        val apkFile: File
    ) : BackgroundUpdateState

    data class Installing(
        val info: UpdateInfo,
        val apkFile: File
    ) : BackgroundUpdateState

    data class InstallAttention(
        val info: UpdateInfo,
        val apkFile: File,
        val reason: String,
        val isSignatureMismatch: Boolean = false,
        val isCorruptArchive: Boolean = false
    ) : BackgroundUpdateState

    data class Failed(
        val info: UpdateInfo,
        val message: String
    ) : BackgroundUpdateState
}

/**
 * Pencere kapatılsa veya ekran kilitlense bile arka planda devam eden APK indirme ve
 * cihaz-bağımsız kurulum doğrulama durumunu tüm uygulama ekranları ve bildirimlerle senkronize eder.
 */
object AppUpdateDownloadController {

    private val _state = MutableStateFlow<BackgroundUpdateState>(BackgroundUpdateState.Idle)
    val state: StateFlow<BackgroundUpdateState> = _state.asStateFlow()

    @Volatile
    var isAppInForeground: Boolean = false

    @Volatile
    var lastAutoPromptedVersionCode: Int = -1

    @Volatile
    var pendingPermissionVersionCode: Int = -1

    @Volatile
    var installingStartedAtMs: Long = 0L

    fun startDownload(context: Context, info: UpdateInfo, forceFreshDownload: Boolean = false) {
        if (!info.isUpdateAvailable) return

        // Aynı sürüm zaten indiriliyorsa veya kuruluyorsa yeniden başlatma
        val current = _state.value
        if (!forceFreshDownload &&
            ((current is BackgroundUpdateState.Downloading &&
                current.info.latestVersionCode == info.latestVersionCode) ||
                (current is BackgroundUpdateState.Installing &&
                    current.info.latestVersionCode == info.latestVersionCode))
        ) {
            return
        }

        if (forceFreshDownload) {
            AppUpdateManager.deleteApkArtifactsForVersion(context, info.latestVersionCode)
        } else {
            // Aynı sürümün APK'sı cihazda doğrulamadan geçmiş şekilde zaten hazırsa tekrar indirmeden kuruluma geç
            val cachedApk = AppUpdateManager.getDownloadedApkForVersion(context, info.latestVersionCode)
            if (cachedApk != null) {
                AppUpdateNotificationHelper.cancelUpdateNotification(context)
                if (isAppInForeground) {
                    launchValidatedInstallFromForeground(context, info, cachedApk)
                } else {
                    markReady(info, cachedApk)
                    AppUpdateNotificationHelper.showDownloadCompleteNotification(context, info, cachedApk.absolutePath)
                }
                return
            }
        }

        AppUpdateNotificationHelper.cancelUpdateNotification(context)
        _state.value = BackgroundUpdateState.Downloading(
            info = info,
            progress = 0f,
            downloadedBytes = 0L,
            totalBytes = -1L
        )

        val intent = Intent(context, AppUpdateDownloadService::class.java).apply {
            action = AppUpdateDownloadService.ACTION_START_DOWNLOAD
            putExtra(AppUpdateDownloadService.EXTRA_VERSION_NAME, info.latestVersionName)
            putExtra(AppUpdateDownloadService.EXTRA_VERSION_CODE, info.latestVersionCode)
            putExtra(AppUpdateDownloadService.EXTRA_CURRENT_VERSION_NAME, info.currentVersionName)
            putExtra(AppUpdateDownloadService.EXTRA_CURRENT_VERSION_CODE, info.currentVersionCode)
            putExtra(AppUpdateDownloadService.EXTRA_DOWNLOAD_URL, info.downloadUrl)
            putExtra(AppUpdateDownloadService.EXTRA_RELEASE_TITLE, info.releaseTitle)
            putExtra(AppUpdateDownloadService.EXTRA_RELEASE_NOTES, info.releaseNotes)
            putExtra(AppUpdateDownloadService.EXTRA_RELEASE_TAG, info.releaseTag)
            putExtra(AppUpdateDownloadService.EXTRA_IS_MANDATORY, info.isMandatory)
            putExtra(AppUpdateDownloadService.EXTRA_MIN_SUPPORTED_VERSION_CODE, info.minSupportedVersionCode)
            putExtra(AppUpdateDownloadService.EXTRA_MIN_SUPPORTED_VERSION_NAME, info.minSupportedVersionName)
            putExtra(AppUpdateDownloadService.EXTRA_MANDATORY_REASON, info.mandatoryReason)
            putExtra(AppUpdateDownloadService.EXTRA_FORCE_FRESH_DOWNLOAD, forceFreshDownload)
        }
        ContextCompat.startForegroundService(context.applicationContext, intent)
    }

    fun launchValidatedInstallFromForeground(context: Context, info: UpdateInfo, apkFile: File) {
        if (AppUpdateManager.canInstallPackages(context)) {
            pendingPermissionVersionCode = -1
            lastAutoPromptedVersionCode = info.latestVersionCode
            markInstalling(info, apkFile)
        } else {
            pendingPermissionVersionCode = info.latestVersionCode
            markReady(info, apkFile)
        }
        AppUpdateManager.installApk(context, apkFile, info.latestVersionCode)
    }

    fun cancelDownload(context: Context) {
        val intent = Intent(context, AppUpdateDownloadService::class.java).apply {
            action = AppUpdateDownloadService.ACTION_CANCEL_DOWNLOAD
        }
        try {
            context.applicationContext.startService(intent)
        } catch (_: Exception) {
            // Servis zaten durmuşsa sadece durumu sıfırla
        }
        pendingPermissionVersionCode = -1
        AppUpdateNotificationHelper.cancelDownloadProgressNotification(context)
        _state.value = BackgroundUpdateState.Idle
    }

    fun restoreCachedUpdateIfReady(context: Context, availableInfo: UpdateInfo?) {
        val installedCode = AppUpdateManager.getInstalledVersionCode(context).toInt()
        if (availableInfo == null || !availableInfo.isUpdateAvailable) {
            when (val current = _state.value) {
                is BackgroundUpdateState.ReadyToInstall -> {
                    if (current.info.latestVersionCode <= installedCode || !current.apkFile.exists()) {
                        _state.value = BackgroundUpdateState.Idle
                    }
                }
                is BackgroundUpdateState.Installing -> {
                    if (current.info.latestVersionCode <= installedCode || !current.apkFile.exists()) {
                        _state.value = BackgroundUpdateState.Idle
                    }
                }
                is BackgroundUpdateState.InstallAttention -> {
                    if (current.info.latestVersionCode <= installedCode) {
                        _state.value = BackgroundUpdateState.Idle
                    }
                }
                else -> {}
            }
            return
        }
        val current = _state.value
        if (current is BackgroundUpdateState.Downloading ||
            current is BackgroundUpdateState.Installing ||
            current is BackgroundUpdateState.InstallAttention
        ) {
            return
        }

        val cachedApk = AppUpdateManager.getDownloadedApkForVersion(context, availableInfo.latestVersionCode)
        if (cachedApk != null) {
            _state.value = BackgroundUpdateState.ReadyToInstall(availableInfo, cachedApk)
        } else if (current is BackgroundUpdateState.ReadyToInstall &&
            (current.info.latestVersionCode <= installedCode || !current.apkFile.exists())
        ) {
            _state.value = BackgroundUpdateState.Idle
        }
    }

    fun consumePendingPermissionAndGetReadyState(context: Context): BackgroundUpdateState.ReadyToInstall? {
        val pendingCode = pendingPermissionVersionCode
        if (pendingCode <= 0 || !AppUpdateManager.canInstallPackages(context)) return null
        val ready = _state.value as? BackgroundUpdateState.ReadyToInstall
            ?: (_state.value as? BackgroundUpdateState.InstallAttention)?.let {
                BackgroundUpdateState.ReadyToInstall(it.info, it.apkFile)
            }
            ?: return null
        if (ready.info.latestVersionCode != pendingCode || !ready.apkFile.exists()) return null
        pendingPermissionVersionCode = -1
        return ready
    }

    internal fun updateProgress(
        info: UpdateInfo,
        progress: Float,
        downloadedBytes: Long,
        totalBytes: Long
    ) {
        _state.value = BackgroundUpdateState.Downloading(
            info = info,
            progress = progress.coerceIn(0f, 1f),
            downloadedBytes = downloadedBytes,
            totalBytes = totalBytes
        )
    }

    internal fun markReady(info: UpdateInfo, apkFile: File) {
        _state.value = BackgroundUpdateState.ReadyToInstall(info, apkFile)
    }

    internal fun markInstalling(info: UpdateInfo, apkFile: File) {
        installingStartedAtMs = System.currentTimeMillis()
        _state.value = BackgroundUpdateState.Installing(info, apkFile)
    }

    internal fun markPendingPermission(apkPath: String?, versionCode: Int) {
        if (versionCode > 0) {
            pendingPermissionVersionCode = versionCode
        }
        revertInstallingToReady(apkPath, versionCode)
    }

    internal fun markInstallAttention(
        apkPath: String?,
        versionCode: Int,
        reason: String,
        isSignatureMismatch: Boolean = false,
        isCorruptArchive: Boolean = false
    ) {
        installingStartedAtMs = 0L
        val current = _state.value
        val activeInfo = when (current) {
            is BackgroundUpdateState.Installing -> current.info
            is BackgroundUpdateState.ReadyToInstall -> current.info
            is BackgroundUpdateState.InstallAttention -> current.info
            is BackgroundUpdateState.Failed -> current.info
            is BackgroundUpdateState.Downloading -> current.info
            is BackgroundUpdateState.Idle -> null
        }
        val activeFile = when (current) {
            is BackgroundUpdateState.Installing -> current.apkFile
            is BackgroundUpdateState.ReadyToInstall -> current.apkFile
            is BackgroundUpdateState.InstallAttention -> current.apkFile
            else -> apkPath?.takeIf { it.isNotBlank() }?.let { File(it) }
        }

        if (activeInfo != null && activeFile != null) {
            _state.value = BackgroundUpdateState.InstallAttention(
                info = activeInfo,
                apkFile = activeFile,
                reason = reason,
                isSignatureMismatch = isSignatureMismatch,
                isCorruptArchive = isCorruptArchive
            )
            return
        }

        if (activeInfo != null) {
            _state.value = BackgroundUpdateState.Failed(activeInfo, reason)
            return
        }

        if (!apkPath.isNullOrBlank() && versionCode > BuildConfig.VERSION_CODE) {
            val file = File(apkPath)
            if (!file.exists()) {
                _state.value = BackgroundUpdateState.Idle
            }
        }
    }

    internal fun revertInstallingToReady(apkPath: String?, versionCode: Int) {
        installingStartedAtMs = 0L
        val current = _state.value
        if (current is BackgroundUpdateState.Installing) {
            if (current.apkFile.exists()) {
                _state.value = BackgroundUpdateState.ReadyToInstall(current.info, current.apkFile)
            } else {
                _state.value = BackgroundUpdateState.Idle
            }
            return
        }
        if (current is BackgroundUpdateState.ReadyToInstall || current is BackgroundUpdateState.InstallAttention) return
        if (!apkPath.isNullOrBlank() && versionCode > BuildConfig.VERSION_CODE) {
            val file = File(apkPath)
            if (!file.exists()) {
                _state.value = BackgroundUpdateState.Idle
            }
        }
    }

    internal fun markFailed(info: UpdateInfo, message: String) {
        installingStartedAtMs = 0L
        _state.value = BackgroundUpdateState.Failed(info, message)
    }

    internal fun markIdle() {
        installingStartedAtMs = 0L
        pendingPermissionVersionCode = -1
        _state.value = BackgroundUpdateState.Idle
    }

    fun getActiveKeepFilePath(): String? {
        return when (val s = _state.value) {
            is BackgroundUpdateState.ReadyToInstall -> s.apkFile.absolutePath
            is BackgroundUpdateState.Installing -> s.apkFile.absolutePath
            is BackgroundUpdateState.InstallAttention -> s.apkFile.absolutePath
            else -> null
        }
    }

    fun isActivelyDownloading(): Boolean =
        _state.value is BackgroundUpdateState.Downloading || _state.value is BackgroundUpdateState.Installing

    fun formatBytesMb(bytes: Long): String {
        if (bytes <= 0L) return "0.0 MB"
        val mb = bytes.toDouble() / (1024.0 * 1024.0)
        return String.format(Locale("tr"), "%.1f MB", mb)
    }
}
