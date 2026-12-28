package com.example.util

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Güncelleme penceresi kapatıldığında, uygulama arka plana alındığında veya ekran kilitlendiğinde
 * APK indirmesinin kesintiye uğramadan devam etmesini sağlayan Foreground Service (dataSync).
 */
class AppUpdateDownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null
    private var activeVersionCode: Int = -1

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL_DOWNLOAD -> {
                downloadJob?.cancel()
                downloadJob = null
                activeVersionCode = -1
                AppUpdateDownloadController.markIdle()
                AppUpdateNotificationHelper.cancelDownloadProgressNotification(this)
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START_DOWNLOAD -> {
                val info = extractUpdateInfo(intent) ?: run {
                    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                val forceFresh = intent.getBooleanExtra(EXTRA_FORCE_FRESH_DOWNLOAD, false)

                // Aynı sürüm zaten indiriliyorsa tekrar başlatma
                if (!forceFresh && downloadJob?.isActive == true && activeVersionCode == info.latestVersionCode) {
                    return START_NOT_STICKY
                }

                activeVersionCode = info.latestVersionCode
                startForegroundWithNotification(info, 0, 0L, -1L)

                downloadJob?.cancel()
                downloadJob = serviceScope.launch {
                    val wakeLock = acquirePartialWakeLock()
                    val wifiLock = acquireWifiLock()
                    var lastNotifTime = 0L
                    var lastNotifPct = -1

                    try {
                        val apkFile = AppUpdateManager.downloadApk(
                            context = applicationContext,
                            downloadUrl = info.downloadUrl,
                            targetVersionCode = info.latestVersionCode,
                            forceFreshDownload = forceFresh,
                            onProgress = { progress, downloadedBytes, totalBytes ->
                                AppUpdateDownloadController.updateProgress(
                                    info = info,
                                    progress = progress,
                                    downloadedBytes = downloadedBytes,
                                    totalBytes = totalBytes
                                )
                                val pct = (progress * 100).toInt().coerceIn(0, 100)
                                val now = System.currentTimeMillis()
                                if (pct != lastNotifPct && (now - lastNotifTime >= 450L || pct == 100)) {
                                    lastNotifTime = now
                                    lastNotifPct = pct
                                    AppUpdateNotificationHelper.updateDownloadProgressNotification(
                                        context = applicationContext,
                                        info = info,
                                        progressPercent = pct,
                                        downloadedBytes = downloadedBytes,
                                        totalBytes = totalBytes
                                    )
                                }
                            }
                        )

                        if (apkFile != null && apkFile.exists() && apkFile.length() > 50_000L) {
                            ServiceCompat.stopForeground(
                                this@AppUpdateDownloadService,
                                ServiceCompat.STOP_FOREGROUND_REMOVE
                            )
                            AppUpdateNotificationHelper.cancelUpdateNotification(applicationContext)

                            val validation = AppUpdateManager.validateApkFile(
                                applicationContext,
                                apkFile,
                                info.latestVersionCode
                            )
                            if (validation.status == ApkValidationStatus.SIGNATURE_MISMATCH) {
                                AppUpdateDownloadController.markInstallAttention(
                                    apkPath = apkFile.absolutePath,
                                    versionCode = info.latestVersionCode,
                                    reason = validation.reason,
                                    isSignatureMismatch = true
                                )
                                if (!AppUpdateDownloadController.isAppInForeground) {
                                    AppUpdateNotificationHelper.showDownloadCompleteNotification(
                                        context = applicationContext,
                                        updateInfo = info,
                                        apkPath = apkFile.absolutePath
                                    )
                                }
                            } else if (!validation.isValid) {
                                if (AppUpdateManager.shouldDeleteApkOnValidationFailure(validation.status)) {
                                    try { apkFile.delete() } catch (_: Exception) {}
                                }
                                AppUpdateDownloadController.markFailed(info, validation.reason)
                                AppUpdateNotificationHelper.showDownloadFailedNotification(applicationContext, info)
                            } else if (AppUpdateDownloadController.isAppInForeground) {
                                Handler(Looper.getMainLooper()).post {
                                    AppUpdateDownloadController.launchValidatedInstallFromForeground(
                                        context = applicationContext,
                                        info = info,
                                        apkFile = apkFile
                                    )
                                }
                            } else {
                                AppUpdateDownloadController.markReady(info, apkFile)
                                AppUpdateNotificationHelper.showDownloadCompleteNotification(
                                    context = applicationContext,
                                    updateInfo = info,
                                    apkPath = apkFile.absolutePath
                                )
                            }
                        } else {
                            val errMsg = "APK dosyası indirilemedi veya doğrulanamadı. İnternet bağlantınızı kontrol edip tekrar deneyin."
                            AppUpdateDownloadController.markFailed(info, errMsg)
                            ServiceCompat.stopForeground(
                                this@AppUpdateDownloadService,
                                ServiceCompat.STOP_FOREGROUND_REMOVE
                            )
                            AppUpdateNotificationHelper.showDownloadFailedNotification(applicationContext, info)
                        }
                    } catch (_: CancellationException) {
                        AppUpdateDownloadController.markIdle()
                        ServiceCompat.stopForeground(
                            this@AppUpdateDownloadService,
                            ServiceCompat.STOP_FOREGROUND_REMOVE
                        )
                        AppUpdateNotificationHelper.cancelDownloadProgressNotification(applicationContext)
                    } catch (e: Exception) {
                        val errMsg = e.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "Güncelleme indirilirken beklenmeyen bir ağ hatası oluştu."
                        AppUpdateDownloadController.markFailed(info, errMsg)
                        ServiceCompat.stopForeground(
                            this@AppUpdateDownloadService,
                            ServiceCompat.STOP_FOREGROUND_REMOVE
                        )
                        AppUpdateNotificationHelper.showDownloadFailedNotification(applicationContext, info)
                    } finally {
                        activeVersionCode = -1
                        if (wakeLock?.isHeld == true) {
                            try {
                                wakeLock.release()
                            } catch (_: Exception) {}
                        }
                        if (wifiLock?.isHeld == true) {
                            try {
                                wifiLock.release()
                            } catch (_: Exception) {}
                        }
                        stopSelf(startId)
                    }
                }
                return START_REDELIVER_INTENT
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundWithNotification(
        info: UpdateInfo,
        pct: Int,
        downloadedBytes: Long,
        totalBytes: Long
    ) {
        val notification = AppUpdateNotificationHelper.buildDownloadProgressNotification(
            context = this,
            info = info,
            progressPercent = pct,
            downloadedBytes = downloadedBytes,
            totalBytes = totalBytes
        )
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            AppUpdateNotificationHelper.DOWNLOAD_NOTIFICATION_ID,
            notification,
            serviceType
        )
    }

    private fun acquirePartialWakeLock(): PowerManager.WakeLock? {
        return try {
            val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
            pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Biriz:AppUpdateDownloadLock")?.apply {
                setReferenceCounted(false)
                acquire(10 * 60 * 1000L) // Güvenli 10 dakika üst sınırı
            }
        } catch (_: Exception) {
            null
        }
    }

    @Suppress("DEPRECATION")
    private fun acquireWifiLock(): WifiManager.WifiLock? {
        return try {
            val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return null
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wm.createWifiLock(mode, "Biriz:AppUpdateWifiLock").apply {
                setReferenceCounted(false)
                acquire()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractUpdateInfo(intent: Intent): UpdateInfo? {
        val url = intent.getStringExtra(EXTRA_DOWNLOAD_URL)?.trim().orEmpty()
        val versionName = intent.getStringExtra(EXTRA_VERSION_NAME)?.trim().orEmpty()
        val versionCode = intent.getIntExtra(EXTRA_VERSION_CODE, -1)
        if (url.isBlank() || versionName.isBlank() || versionCode <= 0) return null
        return UpdateInfo(
            isUpdateAvailable = true,
            currentVersionName = intent.getStringExtra(EXTRA_CURRENT_VERSION_NAME) ?: BuildConfig.VERSION_NAME,
            currentVersionCode = intent.getIntExtra(EXTRA_CURRENT_VERSION_CODE, BuildConfig.VERSION_CODE),
            latestVersionName = versionName,
            latestVersionCode = versionCode,
            downloadUrl = url,
            releaseTitle = intent.getStringExtra(EXTRA_RELEASE_TITLE).orEmpty(),
            releaseNotes = intent.getStringExtra(EXTRA_RELEASE_NOTES).orEmpty(),
            releaseTag = intent.getStringExtra(EXTRA_RELEASE_TAG).orEmpty(),
            isMandatory = intent.getBooleanExtra(EXTRA_IS_MANDATORY, false),
            minSupportedVersionCode = intent.getIntExtra(EXTRA_MIN_SUPPORTED_VERSION_CODE, 0).coerceAtLeast(0),
            minSupportedVersionName = intent.getStringExtra(EXTRA_MIN_SUPPORTED_VERSION_NAME).orEmpty(),
            mandatoryReason = intent.getStringExtra(EXTRA_MANDATORY_REASON).orEmpty()
        )
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START_DOWNLOAD = "com.example.action.START_APP_UPDATE_DOWNLOAD"
        const val ACTION_CANCEL_DOWNLOAD = "com.example.action.CANCEL_APP_UPDATE_DOWNLOAD"

        const val EXTRA_VERSION_NAME = "extra_update_version_name"
        const val EXTRA_VERSION_CODE = "extra_update_version_code"
        const val EXTRA_CURRENT_VERSION_NAME = "extra_current_version_name"
        const val EXTRA_CURRENT_VERSION_CODE = "extra_current_version_code"
        const val EXTRA_DOWNLOAD_URL = "extra_update_download_url"
        const val EXTRA_RELEASE_TITLE = "extra_update_release_title"
        const val EXTRA_RELEASE_NOTES = "extra_update_release_notes"
        const val EXTRA_RELEASE_TAG = "extra_update_release_tag"
        const val EXTRA_IS_MANDATORY = "extra_update_is_mandatory"
        const val EXTRA_MIN_SUPPORTED_VERSION_CODE = "extra_update_min_supported_version_code"
        const val EXTRA_MIN_SUPPORTED_VERSION_NAME = "extra_update_min_supported_version_name"
        const val EXTRA_MANDATORY_REASON = "extra_update_mandatory_reason"
        const val EXTRA_FORCE_FRESH_DOWNLOAD = "extra_force_fresh_download"
    }
}
