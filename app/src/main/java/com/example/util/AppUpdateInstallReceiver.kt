package com.example.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build

/**
 * Alternatif PackageInstaller oturumundan dönen kurulum sonucunu yakalar.
 * Kullanıcı onayı gerektiğinde ön plandaki Activity üzerinden pencere açarak Android 14-16 BAL
 * ve MIUI arka plan açılır pencere engellerini aşar; başarısız/iptal durumlarını sessizce
 * yutmak yerine kullanıcıya açık kurtarma seçenekleri sunar.
 */
class AppUpdateInstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        val apkPath = intent.getStringExtra(EXTRA_APK_PATH)
        val versionCode = intent.getIntExtra(EXTRA_VERSION_CODE, -1)

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirmIntent != null) {
                    // Öncelikle açık olan MainActivity üzerinden (BAL/MIUI engeli olmadan) açmayı dene
                    if (AppUpdateManager.relayPendingUserActionIntent(confirmIntent)) {
                        return
                    }
                    // Arka plandaysak bildirim bırak ve yine de pencereyi açmayı dene
                    (AppUpdateDownloadController.state.value as? BackgroundUpdateState.Installing)?.let { st ->
                        if (!apkPath.isNullOrBlank()) {
                            AppUpdateDownloadController.markReady(st.info, st.apkFile)
                            AppUpdateNotificationHelper.showDownloadCompleteNotification(
                                context = context,
                                updateInfo = st.info,
                                apkPath = st.apkFile.absolutePath
                            )
                        }
                    }
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    try {
                        context.startActivity(confirmIntent)
                    } catch (e: Exception) {
                        AppUpdateDownloadController.markInstallAttention(
                            apkPath = apkPath,
                            versionCode = versionCode,
                            reason = "Kurulum onay ekranı açılamadı (${e.localizedMessage ?: "Arka plan engeli"}). Tekrar Kur'a dokunun."
                        )
                    }
                } else {
                    AppUpdateDownloadController.markInstallAttention(
                        apkPath = apkPath,
                        versionCode = versionCode,
                        reason = "Cihaz kurulum onay penceresini döndürmedi."
                    )
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                AppUpdateNotificationHelper.cancelUpdateNotification(context)
                AppUpdateManager.cleanOldApkFiles(context)
                AppUpdateDownloadController.markIdle()
            }

            else -> {
                val friendlyReason = AppUpdateManager.mapPackageInstallerFailureMessage(status, statusMessage)
                val isSignatureConflict = status == PackageInstaller.STATUS_FAILURE_CONFLICT
                AppUpdateDownloadController.markInstallAttention(
                    apkPath = apkPath,
                    versionCode = versionCode,
                    reason = friendlyReason,
                    isSignatureMismatch = isSignatureConflict
                )
            }
        }
    }

    companion object {
        const val ACTION_INSTALL_RESULT = "com.example.action.APP_UPDATE_INSTALL_RESULT"
        const val EXTRA_APK_PATH = "extra_install_apk_path"
        const val EXTRA_VERSION_CODE = "extra_install_version_code"
    }
}
