package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.CastConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.HowToVote
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.screens.CommDesignTokens
import com.example.ui.screens.CommIconActionButton
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkCardGlass
import com.example.ui.theme.BirizDarkSurface
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyLight
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizSurface
import com.example.ui.theme.BirizSurfaceVariant
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextSecondary
import com.example.data.model.Student
import com.example.ui.theme.BirizTurquoise
import com.example.util.SmartBoardHelper

@Composable
fun SmartBoardDialog(
    connectedBoardSessionCode: String?,
    isLiveBoardMirrorActive: Boolean,
    isConnecting: Boolean,
    statusMessage: String?,
    activeBoardCastTitle: String?,
    activeBoardCastType: String?,
    isBroadcastingToBoard: Boolean,
    boardCastProgress: Float,
    isScreenMirrorPaused: Boolean = false,
    screenMirrorPauseReason: String? = null,
    screenMirrorPackageName: String? = null,
    dailyNote: String = "",
    dailyNoteLabel: String = SmartBoardHelper.DEFAULT_DAILY_NOTE_LABEL,
    students: List<Student> = emptyList(),
    activeBoardPoll: SmartBoardHelper.SmartBoardPollState? = null,
    boardPollVotedCount: Int = 0,
    boardPollTotalCount: Int = 0,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConnect: (String) -> Unit,
    onToggleMirror: (Boolean) -> Unit,
    onDisconnect: () -> Unit,
    onSaveDailyNote: (String, String) -> Unit = { _, _ -> },
    onClearDailyNote: () -> Unit = {},
    onStartBoardPoll: (String, String, List<SmartBoardHelper.SmartBoardPollOption>, Boolean) -> Unit = { _, _, _, _ -> },
    onSetBoardPollPhase: (String) -> Unit = {},
    onSetBoardPollShowVoterNames: (Boolean) -> Unit = {},
    onResetBoardPollVotes: () -> Unit = {},
    onCloseBoardPoll: () -> Unit = {},
    onCastFile: (Uri) -> Unit,
    onCastUrlOrProgram: (String, String, Boolean) -> Unit,
    onStartAppMirror: (String, String, Int, Intent) -> Unit = { _, _, _, _ -> },
    onStopCast: () -> Unit
) {
    val context = LocalContext.current
    var codeInput by remember { mutableStateOf("") }
    var isScannerOpen by remember { mutableStateOf(false) }
    val isConnected = !connectedBoardSessionCode.isNullOrBlank()
    // 0: Paylaşım (veya Bağlantı), 1: Oylama, 2: Günün Notu
    var workspaceTab by remember(isConnected) {
        mutableIntStateOf(if (isConnected && activeBoardPoll != null) 1 else 0)
    }

    val dialogContainerBg = if (isDarkTheme) BirizDarkSurface else BirizSurface
    val dialogBorder = if (isDarkTheme) BirizDarkCardBorder else BirizBorder.copy(alpha = 0.7f)
    val sectionBg = if (isDarkTheme) BirizDarkCardGlass else BirizSurfaceVariant.copy(alpha = 0.75f)
    val sectionBorder = if (isDarkTheme) BirizDarkCardBorder else BirizBorder.copy(alpha = 0.65f)
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val mutedText = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted

    Dialog(
        onDismissRequest = { if (!isConnecting) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isConnecting,
            dismissOnClickOutside = !isConnecting
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 560.dp)
                .testTag("smart_board_dialog_container"),
            shape = RoundedCornerShape(24.dp),
            color = dialogContainerBg,
            border = BorderStroke(1.dp, dialogBorder),
            tonalElevation = 8.dp,
            shadowElevation = 18.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // ─────────────────────────────────────────────────────────────
                // BÖLÜM 1: ÜST KUMANDA BAŞLIĞI (Executive Cockpit Header)
                // ─────────────────────────────────────────────────────────────
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = if (isConnected) {
                                CommDesignTokens.emeraldGradient(isDarkTheme)
                            } else {
                                CommDesignTokens.heroGradient(isDarkTheme)
                            }
                        )
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.09f),
                                radius = size.height * 0.95f,
                                center = Offset(size.width * 0.92f, size.height * 0.14f)
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.05f),
                                radius = size.height * 0.65f,
                                center = Offset(size.width * 0.12f, size.height * 1.1f)
                            )
                        }
                        .padding(start = 16.dp, end = 6.dp, top = 11.dp, bottom = 11.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isConnected) BirizSuccess.copy(alpha = 0.22f)
                                        else BirizTurquoise.copy(alpha = 0.2f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isConnected) Icons.Default.CastConnected else Icons.Default.Tv,
                                    contentDescription = "Akıllı Tahta Kumandası",
                                    tint = if (isConnected) Color(0xFF6EE7B7) else BirizTurquoise,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Akıllı Tahta Kumandası",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.5.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(if (isConnected) Color(0xFF34D399) else Color(0xFF94A3B8))
                                    )
                                    Text(
                                        text = if (isConnected) "Bağlı" else "Eşleştirme Bekleniyor",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isConnected) Color(0xFFA7F3D0) else Color(0xFFCBD5E1)
                                    )
                                    if (isConnected && !connectedBoardSessionCode.isNullOrBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color.White.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                                        ) {
                                            Text(
                                                text = connectedBoardSessionCode,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontFamily = FontFamily.Monospace,
                                                color = Color.White,
                                                letterSpacing = 0.8.sp,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        CommIconActionButton(
                            icon = Icons.Default.Close,
                            contentDescription = "Kumandayı Kapat",
                            onClick = { if (!isConnecting) onDismiss() },
                            tint = Color.White,
                            containerColor = Color.White.copy(alpha = 0.16f),
                            visualSize = 36.dp,
                            iconSize = 18.dp,
                            enabled = !isConnecting,
                            modifier = Modifier.testTag("smart_board_close_button")
                        )
                    }
                }

                // ─────────────────────────────────────────────────────────────
                // BÖLÜM 2: YAYIN & BAĞLANTI KONTROL ŞERİDİ (Sadece Bağlıyken Sabit)
                // ─────────────────────────────────────────────────────────────
                if (isConnected) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 14.dp, top = 12.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = if (isLiveBoardMirrorActive) {
                            if (isDarkTheme) Color(0x1E10B981) else Color(0xFFECFDF5)
                        } else {
                            if (isDarkTheme) Color(0x22F59E0B) else Color(0xFFFFFBEB)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isLiveBoardMirrorActive) BirizSuccess.copy(alpha = 0.45f)
                            else BirizAmber.copy(alpha = 0.45f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isLiveBoardMirrorActive) BirizSuccess.copy(alpha = 0.18f)
                                        else BirizAmber.copy(alpha = 0.18f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isLiveBoardMirrorActive) Icons.Default.Visibility else Icons.Default.Lock,
                                    contentDescription = if (isLiveBoardMirrorActive) "Canlı Yansıtma Açık" else "Gizlilik Modu",
                                    tint = if (isLiveBoardMirrorActive) {
                                        if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857)
                                    } else {
                                        if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309)
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isLiveBoardMirrorActive) "Canlı Yansıtma Açık" else "Gizlilik Perdesi Aktif",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.5.sp,
                                    color = primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isLiveBoardMirrorActive) {
                                        "Açtığınız sayfalar anında tahtada"
                                    } else {
                                        "Tahta ekranı geçici olarak gizli"
                                    },
                                    fontSize = 10.5.sp,
                                    color = secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Switch(
                                checked = isLiveBoardMirrorActive,
                                onCheckedChange = { onToggleMirror(it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = BirizSuccess,
                                    uncheckedThumbColor = Color.White,
                                    uncheckedTrackColor = BirizAmber
                                ),
                                modifier = Modifier.testTag("smart_board_mirror_switch")
                            )

                            Surface(
                                onClick = onDisconnect,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("smart_board_disconnect_button"),
                                shape = RoundedCornerShape(12.dp),
                                color = BirizError.copy(alpha = if (isDarkTheme) 0.22f else 0.10f),
                                border = BorderStroke(1.dp, BirizError.copy(alpha = 0.48f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.LinkOff,
                                        contentDescription = "Tahta Bağlantısını Kes",
                                        tint = BirizError,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Kes",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BirizError
                                    )
                                }
                            }
                        }
                    }
                }

                // ─────────────────────────────────────────────────────────────
                // BÖLÜM 3: ANA BÖLÜM GEÇİŞ ÇUBUĞU (Kaydırmasız Sekmeli Yapı)
                // ─────────────────────────────────────────────────────────────
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isDarkTheme) Color(0x28FFFFFF) else Color(0xFFE2E8F0).copy(alpha = 0.72f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    WorkspaceSegmentButton(
                        icon = if (isConnected) Icons.Default.Cast else Icons.Default.QrCodeScanner,
                        label = if (isConnected) "Paylaş" else "Bağlan",
                        selected = workspaceTab == 0,
                        hasIndicatorDot = isConnected && !activeBoardCastTitle.isNullOrBlank(),
                        indicatorColor = BirizSuccess,
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("smart_board_workspace_tab_primary"),
                        onClick = { workspaceTab = 0 }
                    )
                    WorkspaceSegmentButton(
                        icon = Icons.Default.HowToVote,
                        label = "Oylama",
                        selected = workspaceTab == 1,
                        hasIndicatorDot = activeBoardPoll != null,
                        indicatorColor = BirizTurquoise,
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("smart_board_workspace_tab_poll"),
                        onClick = { workspaceTab = 1 }
                    )
                    WorkspaceSegmentButton(
                        icon = Icons.Default.PushPin,
                        label = "Not",
                        selected = workspaceTab == 2,
                        hasIndicatorDot = dailyNote.isNotBlank(),
                        indicatorColor = BirizAmber,
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("smart_board_workspace_tab_note"),
                        onClick = { workspaceTab = 2 }
                    )
                }

                // ─────────────────────────────────────────────────────────────
                // BÖLÜM 4: AKTİF ÇALIŞMA ALANI (Kaydırmasız, Küçük Ekranda Güvenli)
                // ─────────────────────────────────────────────────────────────
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    AnimatedContent(
                        targetState = workspaceTab,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(160)) togetherWith fadeOut(animationSpec = tween(120))
                        },
                        label = "smart_board_workspace_content"
                    ) { activeTab ->
                        when {
                            activeTab == 1 -> {
                                SmartBoardPollSection(
                                    isConnected = isConnected,
                                    students = students,
                                    activePoll = activeBoardPoll,
                                    votedCount = boardPollVotedCount,
                                    totalCount = boardPollTotalCount,
                                    isDarkTheme = isDarkTheme,
                                    onStartPoll = onStartBoardPoll,
                                    onSetPhase = onSetBoardPollPhase,
                                    onSetShowVoterNames = onSetBoardPollShowVoterNames,
                                    onResetVotes = onResetBoardPollVotes,
                                    onClosePoll = onCloseBoardPoll
                                )
                            }

                            activeTab == 2 -> {
                                SmartBoardDailyNoteCard(
                                    savedNote = dailyNote,
                                    savedLabel = dailyNoteLabel,
                                    isConnected = isConnected,
                                    isDarkTheme = isDarkTheme,
                                    onSave = onSaveDailyNote,
                                    onClear = onClearDailyNote
                                )
                            }

                            isConnected -> {
                                SmartBoardCastSection(
                                    isDarkTheme = isDarkTheme,
                                    activeCastTitle = activeBoardCastTitle,
                                    activeCastType = activeBoardCastType,
                                    isBroadcasting = isBroadcastingToBoard,
                                    uploadProgress = boardCastProgress,
                                    statusMessage = statusMessage,
                                    isScreenMirrorPaused = isScreenMirrorPaused,
                                    screenMirrorPauseReason = screenMirrorPauseReason,
                                    screenMirrorPackageName = screenMirrorPackageName,
                                    onCastFile = onCastFile,
                                    onCastUrlOrProgram = onCastUrlOrProgram,
                                    onStartAppMirror = onStartAppMirror,
                                    onStopCast = onStopCast
                                )
                            }

                            else -> {
                                DisconnectedPairingWorkspace(
                                    codeInput = codeInput,
                                    onCodeChange = { newValue ->
                                        if (!isConnecting && newValue.length <= 14) {
                                            codeInput = newValue.uppercase()
                                        }
                                    },
                                    isConnecting = isConnecting,
                                    statusMessage = statusMessage,
                                    isDarkTheme = isDarkTheme,
                                    sectionBg = sectionBg,
                                    sectionBorder = sectionBorder,
                                    primaryText = primaryText,
                                    secondaryText = secondaryText,
                                    mutedText = mutedText,
                                    onOpenQrScanner = { if (!isConnecting) isScannerOpen = true },
                                    onConnect = onConnect
                                )
                            }
                        }
                    }
                }

                // ─────────────────────────────────────────────────────────────
                // BÖLÜM 5: SABİT ALT WEB ADRESİ ŞERİDİ (Tek Satır, Sıfır Kaydırma)
                // ─────────────────────────────────────────────────────────────
                HorizontalDivider(
                    thickness = 1.dp,
                    color = if (isDarkTheme) BirizDarkCardBorder else BirizBorder.copy(alpha = 0.55f)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDarkTheme) Color(0x1600B4D8) else Color(0xFFF8FAFC))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = "Tahta Web Adresi",
                            tint = BirizTurquoise,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "cihanogretmen.com/tahta",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = BirizTurquoise,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Surface(
                        onClick = { SmartBoardHelper.copySmartBoardUrl(context) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("smart_board_copy_url_button"),
                        shape = RoundedCornerShape(11.dp),
                        color = BirizTurquoise.copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
                        border = BorderStroke(1.dp, BirizTurquoise.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Adresi Kopyala",
                                tint = BirizTurquoise,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Kopyala",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = BirizTurquoise
                            )
                        }
                    }
                }
            }
        }
    }

    if (isScannerOpen && !isConnecting) {
        QrScannerDialog(
            onDismiss = { isScannerOpen = false },
            onQrCodeScanned = { scannedCode ->
                isScannerOpen = false
                codeInput = scannedCode
                onConnect(scannedCode)
            }
        )
    }
}

@Composable
private fun DisconnectedPairingWorkspace(
    codeInput: String,
    onCodeChange: (String) -> Unit,
    isConnecting: Boolean,
    statusMessage: String?,
    isDarkTheme: Boolean,
    sectionBg: Color,
    sectionBorder: Color,
    primaryText: Color,
    secondaryText: Color,
    mutedText: Color,
    onOpenQrScanner: () -> Unit,
    onConnect: (String) -> Unit
) {
    val normalizedPreview = SmartBoardHelper.normalizeCode(codeInput)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // BÖLÜM A: HIZLI KAREKOD EŞLEŞTİRME
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable(enabled = !isConnecting, onClick = onOpenQrScanner)
                .testTag("smart_board_scan_qr_button"),
            shape = RoundedCornerShape(16.dp),
            color = BirizTurquoise.copy(alpha = if (isDarkTheme) 0.18f else 0.10f),
            border = BorderStroke(1.5.dp, BirizTurquoise.copy(alpha = 0.65f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(BirizTurquoise),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = "Karekod Tara",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "HIZLI BAĞLANTI",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.8.sp,
                            color = BirizTurquoise
                        )
                        Text(
                            text = "Karekod Tara (Kamera ile)",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText
                        )
                        Text(
                            text = "Tahtadaki QR kodu okutarak tek adımda bağlanın",
                            fontSize = 11.sp,
                            color = secondaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = BirizTurquoise,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // BÖLÜM B: ELLE KOD İLE EŞLEŞTİRME
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = sectionBg,
            border = BorderStroke(1.dp, sectionBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = primaryText,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "KOD İLE EŞLEŞTİRME",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.7.sp,
                        color = primaryText
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = onCodeChange,
                        enabled = !isConnecting,
                        label = { Text("Eşleştirme Kodu", fontSize = 12.sp) },
                        placeholder = { Text("Örn: K9X2P7M4", fontSize = 12.5.sp) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("smart_board_code_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BirizTurquoise,
                            focusedLabelColor = BirizTurquoise
                        )
                    )

                    Button(
                        onClick = {
                            if (normalizedPreview.isNotBlank()) {
                                onConnect(normalizedPreview)
                            }
                        },
                        enabled = normalizedPreview.length >= 4 && !isConnecting,
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("smart_board_connect_button"),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BirizNavyPrimary,
                            contentColor = Color.White
                        )
                    ) {
                        if (isConnecting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = "Bağlan",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }

                if (normalizedPreview.isNotEmpty() && normalizedPreview != codeInput.trim()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Algılanan Temiz Kod: $normalizedPreview",
                        color = BirizTurquoise,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (!statusMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (statusMessage.startsWith("✅")) {
                            BirizSuccess.copy(alpha = 0.14f)
                        } else {
                            BirizError.copy(alpha = 0.12f)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage,
                            fontSize = 11.5.sp,
                            color = if (statusMessage.startsWith("✅")) BirizSuccess else BirizError,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkspaceSegmentButton(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    hasIndicatorDot: Boolean,
    indicatorColor: Color,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(10.dp),
        color = when {
            selected -> BirizNavyPrimary
            else -> Color.Transparent
        },
        shadowElevation = if (selected) 2.dp else 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = when {
                    selected -> Color.White
                    isDarkTheme -> BirizDarkTextPrimary
                    else -> BirizNavyPrimary
                },
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = when {
                    selected -> Color.White
                    isDarkTheme -> BirizDarkTextPrimary
                    else -> BirizNavyPrimary
                }
            )
            if (hasIndicatorDot) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(indicatorColor)
                )
            }
        }
    }
}
