package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.ui.screens.CommDesignTokens
import com.example.ui.screens.CommIconActionButton
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTurquoise
import com.example.util.AppUpdateDownloadController
import com.example.util.AppUpdateManager
import com.example.util.AppUpdateNotificationHelper
import com.example.util.BackgroundUpdateState
import com.example.util.UpdateInfo
import com.example.util.UpdateReleaseItem
import kotlinx.coroutines.launch
import java.io.File

sealed interface UpdateDialogState {
    object Idle : UpdateDialogState
    object Checking : UpdateDialogState
    data class Available(val info: UpdateInfo) : UpdateDialogState
    data class Downloading(
        val info: UpdateInfo,
        val progress: Float,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = -1L
    ) : UpdateDialogState
    data class ReadyToInstall(val info: UpdateInfo, val apkFile: File) : UpdateDialogState
    data class Installing(val info: UpdateInfo, val apkFile: File) : UpdateDialogState
    data class InstallAttention(
        val info: UpdateInfo,
        val apkFile: File,
        val reason: String,
        val isSignatureMismatch: Boolean = false,
        val isCorruptArchive: Boolean = false
    ) : UpdateDialogState
    data class UpToDate(val info: UpdateInfo) : UpdateDialogState
    data class Error(val message: String, val retryInfo: UpdateInfo? = null) : UpdateDialogState
}

@Composable
fun AppUpdateDialog(
    isDarkTheme: Boolean,
    initialInfo: UpdateInfo? = null,
    autoStartDownload: Boolean = false,
    onUpdateDiscovered: (UpdateInfo) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val bgState by AppUpdateDownloadController.state.collectAsStateWithLifecycle()

    var localState by remember {
        val currentBg = AppUpdateDownloadController.state.value
        mutableStateOf<UpdateDialogState>(
            when (currentBg) {
                is BackgroundUpdateState.Downloading -> UpdateDialogState.Downloading(
                    currentBg.info,
                    currentBg.progress,
                    currentBg.downloadedBytes,
                    currentBg.totalBytes
                )
                is BackgroundUpdateState.ReadyToInstall -> UpdateDialogState.ReadyToInstall(
                    currentBg.info,
                    currentBg.apkFile
                )
                is BackgroundUpdateState.Installing -> UpdateDialogState.Installing(
                    currentBg.info,
                    currentBg.apkFile
                )
                is BackgroundUpdateState.InstallAttention -> UpdateDialogState.InstallAttention(
                    info = currentBg.info,
                    apkFile = currentBg.apkFile,
                    reason = currentBg.reason,
                    isSignatureMismatch = currentBg.isSignatureMismatch,
                    isCorruptArchive = currentBg.isCorruptArchive
                )
                is BackgroundUpdateState.Failed -> UpdateDialogState.Error(
                    currentBg.message,
                    currentBg.info
                )
                is BackgroundUpdateState.Idle -> if (autoStartDownload && initialInfo != null && initialInfo.isUpdateAvailable) {
                    UpdateDialogState.Available(initialInfo)
                } else {
                    UpdateDialogState.Checking
                }
            }
        )
    }

    fun startBackgroundDownload(info: UpdateInfo, forceFresh: Boolean = false) {
        AppUpdateNotificationHelper.cancelUpdateNotification(context)
        AppUpdateDownloadController.startDownload(context, info, forceFreshDownload = forceFresh)
        if (!info.isMandatoryUpdate() && !forceFresh) {
            onDismiss()
        }
    }

    fun runCheck() {
        val currentBg = AppUpdateDownloadController.state.value
        if (currentBg is BackgroundUpdateState.Downloading ||
            currentBg is BackgroundUpdateState.ReadyToInstall ||
            currentBg is BackgroundUpdateState.Installing ||
            currentBg is BackgroundUpdateState.InstallAttention
        ) {
            return
        }
        AppUpdateDownloadController.markIdle()
        localState = UpdateDialogState.Checking
        coroutineScope.launch {
            val repoToUse = AppUpdateManager.getGitHubRepo(context)
            val result = AppUpdateManager.checkForUpdates(context, repoToUse)
            if (result == null) {
                localState = UpdateDialogState.Error(
                    "GitHub üzerinden güncellemeler denetlenirken bir sorun oluştu. İnternet bağlantınızı kontrol edip tekrar deneyin."
                )
            } else if (result.isUpdateAvailable) {
                onUpdateDiscovered(result)
                AppUpdateDownloadController.restoreCachedUpdateIfReady(context, result)
                val updatedBg = AppUpdateDownloadController.state.value
                if (updatedBg is BackgroundUpdateState.ReadyToInstall) {
                    localState = UpdateDialogState.ReadyToInstall(updatedBg.info, updatedBg.apkFile)
                    if (autoStartDownload) {
                        AppUpdateNotificationHelper.cancelUpdateNotification(context)
                        AppUpdateDownloadController.launchValidatedInstallFromForeground(
                            context = context,
                            info = updatedBg.info,
                            apkFile = updatedBg.apkFile
                        )
                        if (!updatedBg.info.isMandatoryUpdate()) {
                            onDismiss()
                        }
                    }
                } else {
                    localState = UpdateDialogState.Available(result)
                    if (autoStartDownload) {
                        startBackgroundDownload(result)
                    }
                }
            } else {
                localState = UpdateDialogState.UpToDate(result)
            }
        }
    }

    LaunchedEffect(Unit) {
        when (val currentBg = AppUpdateDownloadController.state.value) {
            is BackgroundUpdateState.Downloading -> {
                localState = UpdateDialogState.Downloading(
                    currentBg.info,
                    currentBg.progress,
                    currentBg.downloadedBytes,
                    currentBg.totalBytes
                )
            }
            is BackgroundUpdateState.ReadyToInstall -> {
                localState = UpdateDialogState.ReadyToInstall(currentBg.info, currentBg.apkFile)
            }
            is BackgroundUpdateState.InstallAttention -> {
                localState = UpdateDialogState.InstallAttention(
                    info = currentBg.info,
                    apkFile = currentBg.apkFile,
                    reason = currentBg.reason,
                    isSignatureMismatch = currentBg.isSignatureMismatch,
                    isCorruptArchive = currentBg.isCorruptArchive
                )
            }
            is BackgroundUpdateState.Installing -> {
                if (!(currentBg.info.isUpdateAvailable && currentBg.info.isMandatoryUpdate())) {
                    onDismiss()
                }
            }
            else -> {
                if (autoStartDownload && initialInfo != null && initialInfo.isUpdateAvailable) {
                    startBackgroundDownload(initialInfo)
                } else if (initialInfo != null && initialInfo.isUpdateAvailable && initialInfo.isMandatoryUpdate()) {
                    localState = UpdateDialogState.Available(initialInfo)
                } else {
                    runCheck()
                }
            }
        }
    }

    // Arka plan indirme servisinden gelen ilerleme/tamamlanma/hata akışını canlı yansıt
    val effectiveState: UpdateDialogState = when (val currentBg = bgState) {
        is BackgroundUpdateState.Downloading -> UpdateDialogState.Downloading(
            info = currentBg.info,
            progress = currentBg.progress,
            downloadedBytes = currentBg.downloadedBytes,
            totalBytes = currentBg.totalBytes
        )
        is BackgroundUpdateState.ReadyToInstall -> UpdateDialogState.ReadyToInstall(
            info = currentBg.info,
            apkFile = currentBg.apkFile
        )
        is BackgroundUpdateState.Installing -> UpdateDialogState.Installing(
            info = currentBg.info,
            apkFile = currentBg.apkFile
        )
        is BackgroundUpdateState.InstallAttention -> UpdateDialogState.InstallAttention(
            info = currentBg.info,
            apkFile = currentBg.apkFile,
            reason = currentBg.reason,
            isSignatureMismatch = currentBg.isSignatureMismatch,
            isCorruptArchive = currentBg.isCorruptArchive
        )
        is BackgroundUpdateState.Failed -> UpdateDialogState.Error(
            message = currentBg.message,
            retryInfo = currentBg.info
        )
        is BackgroundUpdateState.Idle -> localState
    }

    val activeUpdateInfo = when (val st = effectiveState) {
        is UpdateDialogState.Available -> st.info
        is UpdateDialogState.Downloading -> st.info
        is UpdateDialogState.ReadyToInstall -> st.info
        is UpdateDialogState.Installing -> st.info
        is UpdateDialogState.InstallAttention -> st.info
        is UpdateDialogState.Error -> st.retryInfo
        else -> initialInfo
    }
    val isMandatoryUpdate = activeUpdateInfo?.isUpdateAvailable == true && activeUpdateInfo.isMandatoryUpdate()

    val headerGradient = when {
        isMandatoryUpdate -> CommDesignTokens.amberGradient(isDarkTheme)
        effectiveState is UpdateDialogState.Available || effectiveState is UpdateDialogState.ReadyToInstall -> {
            CommDesignTokens.emeraldGradient(isDarkTheme)
        }
        effectiveState is UpdateDialogState.InstallAttention -> CommDesignTokens.amberGradient(isDarkTheme)
        effectiveState is UpdateDialogState.Error -> CommDesignTokens.crimsonGradient(isDarkTheme)
        else -> CommDesignTokens.heroGradient(isDarkTheme)
    }

    Dialog(
        onDismissRequest = { if (!isMandatoryUpdate) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isMandatoryUpdate,
            dismissOnClickOutside = !isMandatoryUpdate
        )
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(
                if (isMandatoryUpdate) 1.5.dp else 1.dp,
                when {
                    isMandatoryUpdate -> Color(0xFFF59E0B)
                    isDarkTheme -> BirizDarkCardBorder
                    else -> Color(0xFFCBD5E1)
                }
            ),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth(0.93f)
                .widthIn(max = 500.dp)
                .testTag("app_update_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Luminous Gradient Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerGradient)
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.09f),
                                radius = size.height * 0.95f,
                                center = Offset(size.width * 0.92f, size.height * 0.14f)
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.05f),
                                radius = size.height * 0.65f,
                                center = Offset(size.width * 0.12f, size.height * 1.15f)
                            )
                        }
                        .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(13.dp),
                                color = Color.White.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.SystemUpdate,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isMandatoryUpdate) "Zorunlu Güncelleme" else "BİRİZ Güncelleme",
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME} (#${BuildConfig.VERSION_CODE})",
                                    fontSize = 11.sp,
                                    color = Color.White.copy(alpha = 0.84f),
                                    maxLines = 1
                                )
                            }
                        }

                        if (!isMandatoryUpdate) {
                            CommIconActionButton(
                                icon = Icons.Default.Close,
                                contentDescription = "Kapat",
                                onClick = onDismiss,
                                tint = Color.White,
                                containerColor = Color.White.copy(alpha = 0.16f),
                                visualSize = 34.dp,
                                iconSize = 18.dp,
                                modifier = Modifier.testTag("close_app_update_dialog_button")
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {

                // Durum İçeriği
                when (val current = effectiveState) {
                    is UpdateDialogState.Checking -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(
                                color = BirizTurquoise,
                                modifier = Modifier.size(36.dp),
                                strokeWidth = 3.dp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "GitHub üzerinden yeni sürüm denetleniyor...",
                                fontSize = 12.5.sp,
                                color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
                            )
                        }
                    }

                    is UpdateDialogState.Available -> {
                        val info = current.info
                        val mandatoryHere = info.isMandatoryUpdate()
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = when {
                                    mandatoryHere -> if (isDarkTheme) Color(0x33F59E0B) else Color(0xFFFFFBEB)
                                    isDarkTheme -> Color(0x3010B981)
                                    else -> Color(0xFFECFDF5)
                                },
                                border = BorderStroke(
                                    1.2.dp,
                                    when {
                                        mandatoryHere -> Color(0xFFF59E0B)
                                        isDarkTheme -> Color(0xFF10B981)
                                        else -> Color(0xFFA7F3D0)
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(text = if (mandatoryHere) "🔒" else "🚀", fontSize = 26.sp)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (mandatoryHere) {
                                                    "Zorunlu Sürüm Hazır: v${info.latestVersionName}"
                                                } else {
                                                    "Yeni Sürüm Hazır: v${info.latestVersionName}"
                                                },
                                                fontSize = 14.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = when {
                                                    mandatoryHere -> if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309)
                                                    isDarkTheme -> Color(0xFF6EE7B7)
                                                    else -> Color(0xFF047857)
                                                }
                                            )
                                            Text(
                                                text = info.releaseTitle.ifBlank {
                                                    "Tek dokunuşla indirilir ve otomatik kurulur"
                                                },
                                                fontSize = 11.5.sp,
                                                color = when {
                                                    mandatoryHere -> if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E)
                                                    isDarkTheme -> Color(0xFF6EE7B7).copy(alpha = 0.88f)
                                                    else -> Color(0xFF059669)
                                                }
                                            )
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isDarkTheme) Color(0x30FFFFFF) else Color.White.copy(alpha = 0.85f)
                                    ) {
                                        Text(
                                            text = "v${info.currentVersionName}  →  v${info.latestVersionName}",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDarkTheme) Color.White else BirizNavyPrimary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    val minLabel = info.effectiveMinSupportedLabel()
                                    if (mandatoryHere && minLabel.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isDarkTheme) Color(0x33D97706) else Color(0xFFFEF3C7),
                                            border = BorderStroke(0.8.dp, Color(0xFFF59E0B).copy(alpha = 0.7f))
                                        ) {
                                            Text(
                                                text = "En Alt Geçerli Sürüm: $minLabel (Cihazınız: v${info.currentVersionName})",
                                                fontSize = 10.8.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFF92400E),
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    if (mandatoryHere) {
                                        Text(
                                            text = info.mandatoryReason.ifBlank {
                                                if (minLabel.isNotBlank()) {
                                                    "BİRİZ $minLabel altındaki sürümler artık desteklenmemektedir. Uygulamayı kullanmaya devam edebilmek için lütfen hemen güncelleyin."
                                                } else {
                                                    "Sorunsuz kullanım ve güncel iyileştirmeler için devam etmeden önce bu güncellemeyi kurmanız gerekiyor."
                                                }
                                            },
                                            fontSize = 11.5.sp,
                                            lineHeight = 15.sp,
                                            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E)
                                        )
                                    }
                                }
                            }

                            val releaseItems = remember(info) { info.parsedReleaseItems() }
                            if (releaseItems.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                UpdateReleaseNotesCard(
                                    items = releaseItems,
                                    isDarkTheme = isDarkTheme
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!mandatoryHere) {
                                    OutlinedButton(
                                        onClick = onDismiss,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("defer_app_update_button"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Daha Sonra", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                Button(
                                    onClick = { startBackgroundDownload(info) },
                                    modifier = Modifier
                                        .weight(1.35f)
                                        .heightIn(min = 48.dp)
                                        .testTag("start_app_update_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (mandatoryHere) Color(0xFFD97706) else BirizTurquoise
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Hemen Güncelle",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    is UpdateDialogState.Downloading -> {
                        val progress = current.progress
                        val pct = (progress * 100).toInt().coerceIn(0, 100)
                        val sizeInfo = when {
                            current.totalBytes > 0L -> "${AppUpdateDownloadController.formatBytesMb(current.downloadedBytes)} / ${AppUpdateDownloadController.formatBytesMb(current.totalBytes)} (%$pct)"
                            current.downloadedBytes > 0L -> "${AppUpdateDownloadController.formatBytesMb(current.downloadedBytes)} indirildi..."
                            else -> "Bağlantı kuruluyor..."
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "BİRİZ v${current.info.latestVersionName} İndiriliyor",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = sizeInfo,
                                fontSize = 12.sp,
                                color = BirizTurquoise,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            if (current.totalBytes > 0L) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp),
                                    color = BirizTurquoise,
                                    trackColor = if (isDarkTheme) Color(0x30FFFFFF) else Color(0xFFE2E8F0)
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp),
                                    color = BirizTurquoise,
                                    trackColor = if (isDarkTheme) Color(0x30FFFFFF) else Color(0xFFE2E8F0)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isDarkTheme) Color(0x250EA5E9) else Color(0xFFF0F9FF),
                                border = BorderStroke(
                                    0.8.dp,
                                    if (isDarkTheme) BirizTurquoise.copy(alpha = 0.5f) else Color(0xFFBAE6FD)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "İndirme her durumda arka planda otomatik devam eder. Arama gelse, ekran kilitlense, başka uygulamaya geçseniz veya pencereyi kapatsanız bile indirme kesilmez.",
                                    fontSize = 11.sp,
                                    color = if (isDarkTheme) BirizDarkTextMuted else Color(0xFF0369A1),
                                    textAlign = TextAlign.Center,
                                    lineHeight = 15.sp,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(
                                    onClick = {
                                        AppUpdateDownloadController.cancelDownload(context)
                                        localState = UpdateDialogState.Available(current.info)
                                    },
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("İptal Et", fontSize = 12.sp, color = BirizError, fontWeight = FontWeight.SemiBold)
                                }
                                if (!isMandatoryUpdate) {
                                    Button(
                                        onClick = onDismiss,
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .heightIn(min = 48.dp)
                                            .testTag("close_update_dialog_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = BirizNavyPrimary)
                                    ) {
                                        Text("Pencereyi Kapat", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    is UpdateDialogState.ReadyToInstall -> {
                        val hasInstallPermission = remember(bgState) { AppUpdateManager.canInstallPackages(context) }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = BirizSuccess,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "İndirme Başarıyla Tamamlandı!",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (hasInstallPermission) {
                                    "BİRİZ v${current.info.latestVersionName} doğrulandı ve kuruluma hazır."
                                } else {
                                    "Kurulum için tek seferlik 'Bilinmeyen uygulamaları yükle' iznini açmanız yeterlidir."
                                },
                                fontSize = 12.sp,
                                textAlign = TextAlign.Center,
                                color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
                            )
                            Spacer(modifier = Modifier.height(16.dp))

                            Button(
                                onClick = {
                                    AppUpdateNotificationHelper.cancelUpdateNotification(context)
                                    val permitted = AppUpdateManager.canInstallPackages(context)
                                    AppUpdateDownloadController.launchValidatedInstallFromForeground(
                                        context = context,
                                        info = current.info,
                                        apkFile = current.apkFile
                                    )
                                    if (permitted && !isMandatoryUpdate) {
                                        onDismiss()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("install_app_update_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BirizSuccess)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SystemUpdate,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (hasInstallPermission) "Yükle ve Kur" else "İzin Ver ve Kur",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            TextButton(
                                onClick = {
                                    if (!AppUpdateManager.openDownloadInBrowser(context, current.info.downloadUrl)) {
                                        Toast.makeText(context, "Tarayıcı açılamadı.", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("ready_open_browser_download_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.OpenInBrowser,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sorun yaşarsanız Tarayıcıdan İndirin", fontSize = 11.5.sp)
                            }
                        }
                    }

                    is UpdateDialogState.Installing -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator(
                                color = BirizSuccess,
                                modifier = Modifier.size(36.dp),
                                strokeWidth = 3.dp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "v${current.info.latestVersionName} yükleyici başlatılıyor...",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Açılan sistem penceresinde 'Güncelle / Yükle' butonuna dokunun.",
                                fontSize = 11.5.sp,
                                textAlign = TextAlign.Center,
                                color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
                            )
                        }
                    }

                    is UpdateDialogState.InstallAttention -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isDarkTheme) Color(0x2EF59E0B) else Color(0xFFFFFBEB),
                                border = BorderStroke(1.2.dp, Color(0xFFF59E0B)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Warning,
                                            contentDescription = "Kurulum Uyarısı",
                                            tint = Color(0xFFD97706),
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (current.isSignatureMismatch) {
                                                "Farklı İmza Nedeniyle Güncellenemedi"
                                            } else {
                                                "Kurulum Tamamlanamadı"
                                            },
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309)
                                        )
                                    }
                                    Text(
                                        text = current.reason,
                                        fontSize = 11.8.sp,
                                        lineHeight = 16.sp,
                                        color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E)
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDarkTheme) Color(0xFF13263B) else Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else Color(0xFFE2E8F0)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (current.isSignatureMismatch) {
                                        "Önce mevcut BİRİZ uygulamasını cihazdan kaldırın, ardından 'Tarayıcıdan İndir' butonuyla son sürümü indirip temiz kurulum yapın."
                                    } else {
                                        "Xiaomi/Redmi, Oppo veya Vivo cihazlarda güvenlik taraması/MIUI Optimizasyonu uygulama içi kurulumu durdurabilir. 'Alternatif Yükleyici' veya doğrudan Chrome üzerinden 'Tarayıcıdan İndir' seçeneği sorunu çözer."
                                    },
                                    fontSize = 11.2.sp,
                                    lineHeight = 15.5.sp,
                                    color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted,
                                    modifier = Modifier.padding(11.dp)
                                )
                            }

                            if (!current.isSignatureMismatch && !current.isCorruptArchive) {
                                Button(
                                    onClick = {
                                        AppUpdateDownloadController.launchValidatedInstallFromForeground(
                                            context = context,
                                            info = current.info,
                                            apkFile = current.apkFile
                                        )
                                        if (!isMandatoryUpdate) {
                                            onDismiss()
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("attention_retry_install_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BirizSuccess)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SystemUpdate,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Tekrar Kur (Sistem Yükleyicisi)", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            AppUpdateDownloadController.lastAutoPromptedVersionCode = current.info.latestVersionCode
                                            AppUpdateDownloadController.markInstalling(current.info, current.apkFile)
                                            AppUpdateManager.installApkViaPackageInstaller(
                                                context = context,
                                                apkFile = current.apkFile,
                                                targetVersionCode = current.info.latestVersionCode
                                            )
                                            if (!isMandatoryUpdate) {
                                                onDismiss()
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("attention_alt_installer_button"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = "Alternatif Yükleyici",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            textAlign = TextAlign.Center
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = {
                                            if (!AppUpdateManager.openDownloadInBrowser(context, current.info.downloadUrl)) {
                                                Toast.makeText(context, "Tarayıcı açılamadı.", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("attention_browser_download_button"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.OpenInBrowser,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Tarayıcıdan İndir", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                TextButton(
                                    onClick = { startBackgroundDownload(current.info, forceFresh = true) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("attention_redownload_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Dosyayı Sil ve Yeniden İndir", fontSize = 11.5.sp)
                                }
                            } else {
                                Button(
                                    onClick = {
                                        if (current.isCorruptArchive) {
                                            startBackgroundDownload(current.info, forceFresh = true)
                                        } else if (!AppUpdateManager.openDownloadInBrowser(context, current.info.downloadUrl)) {
                                            Toast.makeText(context, "Tarayıcı açılamadı.", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("attention_primary_recovery_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BirizTurquoise)
                                ) {
                                    Icon(
                                        imageVector = if (current.isCorruptArchive) Icons.Default.Refresh else Icons.Default.OpenInBrowser,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (current.isCorruptArchive) "Yeniden İndir" else "Tarayıcıdan İndir (Chrome)",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (current.isCorruptArchive) {
                                    OutlinedButton(
                                        onClick = {
                                            if (!AppUpdateManager.openDownloadInBrowser(context, current.info.downloadUrl)) {
                                                Toast.makeText(context, "Tarayıcı açılamadı.", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("attention_browser_download_button"),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.OpenInBrowser,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Tarayıcıdan İndir", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    is UpdateDialogState.UpToDate -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = BirizTurquoise,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Uygulamanız Güncel!",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Kurulu Sürüm: v${BuildConfig.VERSION_NAME} • GitHub Son Sürüm: v${current.info.latestVersionName}",
                                fontSize = 12.sp,
                                color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { runCheck() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Denetle", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = onDismiss,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BirizNavyPrimary)
                                ) {
                                    Text("Tamam", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    is UpdateDialogState.Error -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            Text(
                                text = "İndirme / Kontrol Başarısız",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = BirizError
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = current.message,
                                fontSize = 11.5.sp,
                                color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted,
                                lineHeight = 16.sp
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = {
                                    val infoToRetry = current.retryInfo
                                    if (infoToRetry != null) {
                                        startBackgroundDownload(infoToRetry, forceFresh = true)
                                    } else {
                                        runCheck()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("retry_update_error_button"),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BirizTurquoise)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Yeniden İndir / Dene", fontSize = 12.sp)
                            }
                            current.retryInfo?.downloadUrl?.takeIf { it.isNotBlank() }?.let { url ->
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedButton(
                                    onClick = { AppUpdateManager.openDownloadInBrowser(context, url) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("error_browser_download_button"),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.OpenInBrowser,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Tarayıcıdan İndir (Chrome)", fontSize = 11.5.sp)
                                }
                            }
                        }
                    }

                    else -> {}
                }
                }
            }
        }
    }
}

@Composable
fun UpdateReleaseNotesCard(
    items: List<UpdateReleaseItem>,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isDarkTheme) Color(0xFF13263B) else Color(0xFFF8FAFC),
        border = BorderStroke(
            1.dp,
            if (isDarkTheme) BirizDarkCardBorder else Color(0xFFE2E8F0)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 190.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "✨ Bu Sürümde Neler Var?",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
            )
            items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = "•",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = BirizTurquoise,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                        )
                        Text(
                            text = item.summary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
                        )
                    }
                }
            }
        }
    }
}
