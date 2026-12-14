package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ClassRoom
import com.example.data.model.Student
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkSurfaceGlass
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.util.SilenceBarometerEngine
import com.example.util.SilenceBarometerService
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Sınıf Sessizlik Barometresi — Tek Ekrana Sığan Profesyonel Akustik Konsol.
 * Kaydırma gerektirmeden 10 kademeli eşik, 5/10/15/20 yıldız ödülü, 3 sn ses kalibrasyonu,
 * ince dB ayarı, Akıllı Tahta yayını ve kilitli ekran arka plan ölçümünü tek bakışta sunar.
 */
@Composable
fun SilenceBarometerDialog(
    classRoom: ClassRoom,
    students: List<Student>,
    isDarkTheme: Boolean,
    connectedBoardSessionCode: String?,
    onAwardWholeClassResponsibilityStar: (calmMinutes: Int, rewardStars: Int, selectedStudents: List<Student>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    remember(context) {
        SilenceBarometerService.ensurePreferencesLoaded(context)
        true
    }
    val serviceState by SilenceBarometerService.state.collectAsStateWithLifecycle()

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDeniedOnce by remember { mutableStateOf(false) }

    // 0 = Kademe & Ödül (ana konsol), 1 = İnce dB Ayarı
    var activeConsoleTab by remember { mutableIntStateOf(0) }
    var showStudentSelectionDialog by remember { mutableStateOf(false) }

    val isSmartBoardConnected = !connectedBoardSessionCode.isNullOrBlank()

    LaunchedEffect(classRoom.id, connectedBoardSessionCode) {
        SilenceBarometerService.syncBoardContext(
            classId = classRoom.id,
            sessionCode = connectedBoardSessionCode,
            defaultCastToBoard = isSmartBoardConnected
        )
    }

    val isListening = serviceState.isListening
    val noiseLevel = serviceState.noiseLevel
    val decibels = serviceState.decibels
    val meterError = serviceState.meterError
    val calmThresholdPercent = serviceState.calmThresholdPercent
    val calmThresholdDb = serviceState.calmThresholdDb
    val calibrationOffsetDb = serviceState.calibrationOffsetDb
    val activeLevel = serviceState.activeLevel
    val nearestStep = serviceState.nearestStep
    val isCalibratingVoice = serviceState.isCalibratingVoice
    val calibrationProgress = serviceState.calibrationProgress
    val lastCalibrationNote = serviceState.lastCalibrationNote
    val targetMinutes = serviceState.targetMinutes
    val rewardStarCount = serviceState.rewardStarCount
    val calmSeconds = serviceState.calmSeconds
    val starAwardedThisSession = serviceState.starAwardedThisSession
    val awardedStudentCount = serviceState.awardedStudentCount
    val awardedStarCount = serviceState.awardedStarCount
    val isGoalConfigLocked = serviceState.isGoalConfigLocked
    val goalReached = serviceState.goalReached
    val earnedProgress = serviceState.earnedProgress
    val canAwardStars = serviceState.canAwardStars
    val castToBoard = serviceState.castToBoard && isSmartBoardConnected

    val currentZone = remember(noiseLevel, calmThresholdPercent) {
        SilenceBarometerEngine.classifyZone(noiseLevel, calmThresholdPercent)
    }
    val whisperCeilingPercent = remember(calmThresholdPercent) {
        SilenceBarometerEngine.whisperCeilingPercent(calmThresholdPercent)
    }
    val targetSeconds = serviceState.targetSeconds
    val calmProgress = (calmSeconds.toFloat() / targetSeconds.toFloat()).coerceIn(0f, 1f)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            permissionDeniedOnce = false
            SilenceBarometerService.startListening(
                context = context,
                classId = classRoom.id,
                sessionCode = connectedBoardSessionCode,
                castToBoard = castToBoard || isSmartBoardConnected
            )
        } else {
            permissionDeniedOnce = true
        }
    }

    val surfaceBg = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White
    val borderCol = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val innerBg = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val pillTrackBg = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFEFF4F9)

    val targetZoneColor = when {
        isCalibratingVoice -> BirizTurquoise
        !isListening && goalReached -> BirizSuccess
        !isListening -> secondaryText
        currentZone == SilenceBarometerEngine.SilenceZone.CALM -> BirizSuccess
        currentZone == SilenceBarometerEngine.SilenceZone.WHISPER -> BirizAmber
        else -> BirizError
    }
    val zoneColor by animateColorAsState(
        targetValue = targetZoneColor,
        animationSpec = tween(220),
        label = "barometer_zone_color"
    )
    val animatedLevel by animateFloatAsState(
        targetValue = if (isListening) (noiseLevel / 100f).coerceIn(0f, 1f) else 0.08f,
        animationSpec = tween(200),
        label = "barometer_level"
    )

    val calmMinPart = calmSeconds / 60
    val calmSecPart = calmSeconds % 60
    val calmTimeLabel = String.format("%02d:%02d", calmMinPart, calmSecPart)

    fun stopAndClose() {
        SilenceBarometerService.stopSession(context, stopBoardCast = true)
        onDismiss()
    }

    Dialog(
        onDismissRequest = {
            if (isListening) onDismiss() else stopAndClose()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("silence_barometer_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                // 1) ÜST BAR: Başlık + Kilitli Ekran Rozeti + Akıllı Tahta Anahtarı + Küçült/Kapat
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = zoneColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, zoneColor.copy(alpha = 0.35f)),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = when {
                                    isCalibratingVoice -> "🎙️"
                                    isListening -> currentZone.emoji
                                    else -> "🌿"
                                },
                                fontSize = 17.sp
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sessizlik Barometresi",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isListening) {
                                Icon(
                                    imageVector = Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = BirizSuccess,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = "Ekran kilitlense de canlı",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BirizSuccess,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("barometer_lockscreen_active_pill")
                                )
                            } else {
                                Text(
                                    text = "Cihaz içi ölçer • Ses kaydedilmez",
                                    fontSize = 10.5.sp,
                                    color = secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Tek Dokunuşla Akıllı Tahta Yansıtma Rozeti
                    val boardActive = castToBoard && isSmartBoardConnected
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = when {
                            boardActive -> BirizTurquoise.copy(alpha = if (isDarkTheme) 0.28f else 0.16f)
                            isSmartBoardConnected -> innerBg
                            else -> innerBg.copy(alpha = 0.6f)
                        },
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (boardActive) BirizTurquoise else borderCol
                        ),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .clickable {
                                if (!isSmartBoardConnected) {
                                    Toast.makeText(
                                        context,
                                        "Önce Akıllı Tahta'yı bağlayın (telefondan tek başına da çalışır).",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    SilenceBarometerService.updateCastToBoard(context, !castToBoard)
                                }
                            }
                            .testTag("barometer_smartboard_switch")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tv,
                                contentDescription = "Akıllı Tahtaya Canlı Yansıt",
                                tint = if (boardActive) BirizTurquoise else secondaryText,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (boardActive) "Tahta" else "Tahta",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (boardActive) BirizTurquoise else secondaryText
                            )
                            if (boardActive) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(BirizSuccess)
                                )
                            }
                        }
                    }

                    if (isListening) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(38.dp)
                                .testTag("barometer_minimize_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Minimize,
                                contentDescription = "Arka planda sürdür ve küçült",
                                tint = BirizTurquoise,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { stopAndClose() },
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("barometer_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Ölçümü bitir ve kapat",
                            tint = secondaryText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                // İzin Gerekli Ekranı
                if (!hasAudioPermission) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = innerBg,
                        border = BorderStroke(1.dp, BirizTurquoise.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = null,
                                tint = BirizTurquoise,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "Mikrofon İzni Gerekli",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = primaryText
                            )
                            Text(
                                text = if (permissionDeniedOnce) {
                                    "Mikrofon izni reddedildi. Barometreyi kullanmak için izni onaylayabilir veya cihaz ayarlarından açabilirsiniz."
                                } else {
                                    "Ortam ses düzeyini ölçmek için yalnızca anlık mikrofon erişimi gerekir. Hiçbir ses kaydı tutulmaz veya internete gönderilmez."
                                },
                                fontSize = 12.sp,
                                color = secondaryText,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BirizTurquoise),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("barometer_request_mic_permission")
                            ) {
                                Text("Mikrofon İznini Onayla ve Başlat", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                } else {
                    // 2) HERO AKUSTİK KOKPİT: Sol Yarım Daire Gösterge + Sağ Canlı Sayaç & Durum
                    val cockpitBrush = Brush.horizontalGradient(
                        colors = listOf(
                            zoneColor.copy(alpha = if (isDarkTheme) 0.16f else 0.09f),
                            innerBg
                        )
                    )
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = innerBg,
                        border = BorderStroke(1.2.dp, zoneColor.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(cockpitBrush)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Sol: Kompakt Profesyonel Yarım Daire Desibel Göstergesi
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .width(136.dp)
                                        .height(86.dp)
                                ) {
                                    Canvas(modifier = Modifier.size(132.dp, 82.dp)) {
                                        val strokeWidth = 12.dp.toPx()
                                        val arcDiameter = size.width - strokeWidth
                                        val arcSize = Size(arcDiameter, arcDiameter)
                                        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                                        val center = Offset(size.width / 2f, size.width / 2f)
                                        val radius = arcDiameter / 2f

                                        // Arka plan yolu
                                        drawArc(
                                            color = borderCol.copy(alpha = 0.48f),
                                            startAngle = 180f,
                                            sweepAngle = 180f,
                                            useCenter = false,
                                            topLeft = topLeft,
                                            size = arcSize,
                                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                        )
                                        // Canlı seviye yayı
                                        drawArc(
                                            color = zoneColor,
                                            startAngle = 180f,
                                            sweepAngle = 180f * animatedLevel,
                                            useCenter = false,
                                            topLeft = topLeft,
                                            size = arcSize,
                                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                        )
                                        // Sakinlik & Fısıltı referans çentikleri
                                        listOf(
                                            calmThresholdPercent to BirizSuccess,
                                            whisperCeilingPercent to BirizAmber
                                        ).forEach { (pct, tickColor) ->
                                            val angleRad = Math.toRadians(180.0 + (pct.coerceIn(5, 95) / 100.0) * 180.0)
                                            val cosA = cos(angleRad).toFloat()
                                            val sinA = sin(angleRad).toFloat()
                                            val rInner = radius - strokeWidth * 0.65f
                                            val rOuter = radius + strokeWidth * 0.65f
                                            drawLine(
                                                color = tickColor,
                                                start = Offset(center.x + rInner * cosA, center.y + rInner * sinA),
                                                end = Offset(center.x + rOuter * cosA, center.y + rOuter * sinA),
                                                strokeWidth = 2.6.dp.toPx(),
                                                cap = StrokeCap.Round
                                            )
                                        }
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.padding(top = 26.dp)
                                    ) {
                                        Text(
                                            text = if (isListening) "$decibels dB" else "-- dB",
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isListening) primaryText else secondaryText,
                                            lineHeight = 20.sp
                                        )
                                        Text(
                                            text = if (isListening) "%$noiseLevel ses" else "Hazır",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = secondaryText
                                        )
                                    }
                                }

                                // Sağ: Bölge Durumu + Odaklanma Sayacı / Kalibrasyon Çubuğu
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    // Durum Rozeti
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = zoneColor.copy(alpha = if (isDarkTheme) 0.24f else 0.14f)
                                    ) {
                                        Text(
                                            text = when {
                                                isCalibratingVoice -> "🎙️ Sesiniz Ölçülüyor…"
                                                !isListening && goalReached -> "🎉 Hedef Tamamlandı!"
                                                isListening -> "${currentZone.emoji} ${currentZone.label}"
                                                else -> "⏸️ Ölçüm Duraklatıldı"
                                            },
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = zoneColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }

                                    if (isCalibratingVoice) {
                                        // 3 sn Kalibrasyon Satır İçi Göstergesi (ekstra yükseklik eklemez)
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.testTag("barometer_calibrating_banner")
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Normal sesle konuşun…",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = BirizTurquoise
                                                )
                                                Text(
                                                    text = "İptal",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = BirizError,
                                                    modifier = Modifier
                                                        .clickable { SilenceBarometerService.cancelVoiceCalibration(context) }
                                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                                )
                                            }
                                            LinearProgressIndicator(
                                                progress = { calibrationProgress.coerceIn(0f, 1f) },
                                                color = BirizTurquoise,
                                                trackColor = borderCol.copy(alpha = 0.35f),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(7.dp)
                                                    .clip(RoundedCornerShape(99.dp))
                                            )
                                        }
                                    } else {
                                        // Sakin Odaklanma Sayacı + İlerleme
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Bottom,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.Bottom) {
                                                Text(
                                                    text = calmTimeLabel,
                                                    fontSize = 19.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (goalReached) BirizSuccess else primaryText,
                                                    lineHeight = 20.sp
                                                )
                                                Text(
                                                    text = " / ${String.format("%02d:00", targetMinutes)}",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = secondaryText,
                                                    modifier = Modifier.padding(bottom = 1.dp)
                                                )
                                            }
                                            Text(
                                                text = "+${earnedProgress.earnedStars}/$rewardStarCount ⭐",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = when {
                                                    goalReached -> BirizSuccess
                                                    earnedProgress.earnedStars > 0 -> BirizAmber
                                                    else -> secondaryText
                                                },
                                                modifier = Modifier.testTag("barometer_earned_stars_badge")
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { calmProgress },
                                            color = if (goalReached) BirizSuccess else BirizTurquoise,
                                            trackColor = borderCol.copy(alpha = 0.38f),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(7.dp)
                                                .clip(RoundedCornerShape(99.dp))
                                        )
                                    }

                                    // 5 Dilimli Yıldız Şeridi + Aktif Sınır Özeti (tek satır)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(1.dp),
                                            modifier = Modifier.testTag("barometer_five_star_strip")
                                        ) {
                                            for (seg in 1..5) {
                                                Text(
                                                    text = "⭐",
                                                    fontSize = 10.sp,
                                                    modifier = Modifier.alpha(if (seg <= earnedProgress.litSegments) 1f else 0.22f)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Text(
                                                text = "${earnedProgress.litSegments}/5",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (earnedProgress.litSegments > 0) BirizAmber else secondaryText
                                            )
                                        }
                                        Text(
                                            text = buildString {
                                                append("≤$calmThresholdDb dB")
                                                if (calibrationOffsetDb != 0) {
                                                    append(" (${SilenceBarometerService.formatSignedDb(calibrationOffsetDb)})")
                                                }
                                            },
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            if (meterError != null) {
                                Text(
                                    text = meterError,
                                    fontSize = 11.sp,
                                    color = BirizError,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // 3) ANA KONTROL ŞERİDİ: Başlat/Duraklat + 3sn Kalibre + Sıfırla
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                if (isListening) {
                                    SilenceBarometerService.pauseListening(context)
                                } else {
                                    SilenceBarometerService.startListening(
                                        context = context,
                                        classId = classRoom.id,
                                        sessionCode = connectedBoardSessionCode,
                                        castToBoard = castToBoard
                                    )
                                }
                            },
                            shape = RoundedCornerShape(13.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isListening) BirizError else BirizTurquoise
                            ),
                            modifier = Modifier
                                .weight(1.22f)
                                .height(46.dp)
                                .testTag("barometer_toggle_listening_button")
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = when {
                                    isListening -> "Duraklat"
                                    goalReached || starAwardedThisSession -> "Yeni Tur"
                                    calmSeconds > 0 -> "Devam Et"
                                    else -> "Başlat"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                SilenceBarometerService.startVoiceCalibration(
                                    context = context,
                                    classId = classRoom.id,
                                    sessionCode = connectedBoardSessionCode,
                                    castToBoard = castToBoard
                                )
                            },
                            enabled = !isCalibratingVoice,
                            shape = RoundedCornerShape(13.dp),
                            border = BorderStroke(1.dp, BirizTurquoise.copy(alpha = 0.65f)),
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1.05f)
                                .height(46.dp)
                                .testTag("barometer_voice_calibration_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = BirizTurquoise,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isCalibratingVoice) "Ölçülüyor…" else "3sn Kalibre",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = BirizTurquoise,
                                maxLines = 1
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = innerBg,
                            border = BorderStroke(1.dp, borderCol),
                            modifier = Modifier
                                .size(46.dp)
                                .clickable { SilenceBarometerService.resetCounter() }
                                .testTag("barometer_reset_counter_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Sakin süreyi sıfırla",
                                    tint = primaryText,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }

                    // 4) KOMPAKT ÇİFT SEKMELİ KONSOL KARTI (Kademe & Ödül  |  İnce dB Ayarı)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = innerBg,
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Sekme Geçiş Çubuğu
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = pillTrackBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    ConsoleSegmentTab(
                                        title = "Kademe & Ödül",
                                        selected = activeConsoleTab == 0,
                                        showDot = false,
                                        isDarkTheme = isDarkTheme,
                                        accent = BirizTurquoise,
                                        primaryText = primaryText,
                                        secondaryText = secondaryText,
                                        onClick = { activeConsoleTab = 0 },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("barometer_tab_levels")
                                    )
                                    ConsoleSegmentTab(
                                        title = "İnce dB Ayarı",
                                        selected = activeConsoleTab == 1,
                                        showDot = calibrationOffsetDb != 0 || activeLevel == null,
                                        isDarkTheme = isDarkTheme,
                                        accent = BirizAmber,
                                        primaryText = primaryText,
                                        secondaryText = secondaryText,
                                        onClick = { activeConsoleTab = 1 },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("barometer_finetune_toggle")
                                    )
                                }
                            }

                            if (activeConsoleTab == 0) {
                                // SEKME 1: 10 Kademeli Geniş Seçici + Hedef Süre + Yıldız Ödülü (5-10-15-20)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Sessizlik Kademesi (1–10)",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = secondaryText
                                    )
                                    Text(
                                        text = activeLevel?.let { "Kademe ${it.step} • ${it.label}" }
                                            ?: "Özel (≈$nearestStep) • ≤$calmThresholdDb dB",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = BirizTurquoise,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                val firstRow = SilenceBarometerEngine.SENSITIVITY_LEVELS.take(5)
                                val secondRow = SilenceBarometerEngine.SENSITIVITY_LEVELS.drop(5)
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    listOf(firstRow, secondRow).forEach { rowLevels ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            rowLevels.forEach { lvl ->
                                                val isSelected = activeLevel?.step == lvl.step
                                                val stepColor = when {
                                                    lvl.step <= 3 -> BirizSuccess
                                                    lvl.step <= 6 -> BirizTurquoise
                                                    else -> BirizAmber
                                                }
                                                val stepDb = SilenceBarometerEngine.thresholdPercentToDb(lvl.calmThreshold)
                                                Surface(
                                                    shape = RoundedCornerShape(9.dp),
                                                    color = if (isSelected) {
                                                        stepColor.copy(alpha = if (isDarkTheme) 0.28f else 0.16f)
                                                    } else {
                                                        surfaceBg
                                                    },
                                                    border = BorderStroke(
                                                        width = if (isSelected) 1.6.dp else 1.dp,
                                                        color = if (isSelected) stepColor else borderCol
                                                    ),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(41.dp)
                                                        .clickable {
                                                            SilenceBarometerService.selectStep(context, lvl.step)
                                                        }
                                                        .testTag("barometer_step_${lvl.step}")
                                                ) {
                                                    Column(
                                                        horizontalAlignment = Alignment.CenterHorizontally,
                                                        verticalArrangement = Arrangement.Center
                                                    ) {
                                                        Text(
                                                            text = "${lvl.step}",
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = if (isSelected) stepColor else primaryText,
                                                            lineHeight = 14.sp
                                                        )
                                                        Text(
                                                            text = "${stepDb}dB",
                                                            fontSize = 9.sp,
                                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (isSelected) stepColor else secondaryText,
                                                            lineHeight = 10.sp
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Hedef Süre Satırı (5-10-15-20 dk) — Başlamadan önce belirlenir, sayaç başladıktan sonra kilitlenir
                                CompactOptionRow(
                                    label = "Hedef Süre",
                                    options = listOf(5, 10, 15, 20),
                                    selectedValue = targetMinutes,
                                    formatOption = { "$it dk" },
                                    accentColor = BirizTurquoise,
                                    isDarkTheme = isDarkTheme,
                                    surfaceBg = surfaceBg,
                                    borderCol = borderCol,
                                    primaryText = primaryText,
                                    secondaryText = secondaryText,
                                    tagPrefix = "barometer_target",
                                    locked = isGoalConfigLocked,
                                    onLockedTap = {
                                        Toast.makeText(
                                            context,
                                            "Hedef süre ve ödülü değiştirmek için önce sayacı sıfırlayın.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    onSelect = { mins ->
                                        SilenceBarometerService.updateTargetMinutes(mins, context)
                                    }
                                )

                                // Ödül Yıldız Miktarı Satırı (5-10-15-20 ⭐) — Başlamadan önce belirlenir, sayaç başladıktan sonra kilitlenir
                                CompactOptionRow(
                                    label = "Ödül Yıldızı",
                                    options = SilenceBarometerService.REWARD_STAR_OPTIONS,
                                    selectedValue = rewardStarCount,
                                    formatOption = { "+$it ⭐" },
                                    accentColor = BirizAmber,
                                    isDarkTheme = isDarkTheme,
                                    surfaceBg = surfaceBg,
                                    borderCol = borderCol,
                                    primaryText = primaryText,
                                    secondaryText = secondaryText,
                                    tagPrefix = "barometer_reward",
                                    locked = isGoalConfigLocked,
                                    onLockedTap = {
                                        Toast.makeText(
                                            context,
                                            "Hedef süre ve ödülü değiştirmek için önce sayacı sıfırlayın.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    onSelect = { stars ->
                                        SilenceBarometerService.updateRewardStarCount(stars, context)
                                    }
                                )
                            } else {
                                // SEKME 2: İnce Desibel & Eşik Ayarı (Canlı gösterge üstte sabit kalır)
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    // 1) Sakinlik Sınırı Kaydırıcısı
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Tune,
                                                    contentDescription = null,
                                                    tint = BirizSuccess,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Text(
                                                    text = "Sakinlik Sınırı (Yeşil)",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = primaryText
                                                )
                                            }
                                            Text(
                                                text = "≤ $calmThresholdDb dB (%$calmThresholdPercent)",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = BirizSuccess
                                            )
                                        }
                                        Slider(
                                            value = calmThresholdPercent.toFloat(),
                                            onValueChange = { value ->
                                                SilenceBarometerService.updateCalmThreshold(
                                                    context = context,
                                                    thresholdPercent = value.roundToInt()
                                                )
                                            },
                                            valueRange = SilenceBarometerEngine.MIN_CALM_THRESHOLD.toFloat()..SilenceBarometerEngine.MAX_CALM_THRESHOLD.toFloat(),
                                            colors = SliderDefaults.colors(
                                                thumbColor = BirizSuccess,
                                                activeTrackColor = BirizSuccess
                                            ),
                                            modifier = Modifier
                                                .height(32.dp)
                                                .testTag("barometer_threshold_slider")
                                        )
                                    }

                                    // 2) Mikrofon dB Ofset Kaydırıcısı (-45 .. +20 dB)
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Mikrofon Ofseti (-45 / +20 dB)",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = primaryText
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = SilenceBarometerService.formatSignedDb(calibrationOffsetDb),
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = BirizTurquoise
                                                )
                                                if (calibrationOffsetDb != 0) {
                                                    Text(
                                                        text = "Sıfırla",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = BirizError,
                                                        modifier = Modifier
                                                            .clickable {
                                                                SilenceBarometerService.resetCalibration(context)
                                                            }
                                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Slider(
                                            value = calibrationOffsetDb.toFloat(),
                                            onValueChange = { value ->
                                                SilenceBarometerService.updateCalibrationOffset(
                                                    context = context,
                                                    offsetDb = value.roundToInt()
                                                )
                                            },
                                            valueRange = SilenceBarometerEngine.MIN_OFFSET_DB.toFloat()..SilenceBarometerEngine.MAX_OFFSET_DB.toFloat(),
                                            colors = SliderDefaults.colors(
                                                thumbColor = BirizTurquoise,
                                                activeTrackColor = BirizTurquoise
                                            ),
                                            modifier = Modifier
                                                .height(32.dp)
                                                .testTag("barometer_offset_slider")
                                        )
                                    }

                                    // Bilgi veya Kalibrasyon Onay Şeridi
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = if (!lastCalibrationNote.isNullOrBlank()) {
                                            BirizSuccess.copy(alpha = if (isDarkTheme) 0.16f else 0.10f)
                                        } else {
                                            surfaceBg
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (!lastCalibrationNote.isNullOrBlank()) BirizSuccess.copy(alpha = 0.35f) else borderCol
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (!lastCalibrationNote.isNullOrBlank()) {
                                                "✅ $lastCalibrationNote"
                                            } else {
                                                "Telefon size yakınsa ofseti eksi (-) yönde düşürün. Tüm ayarlar otomatik kaydedilir."
                                            },
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = if (!lastCalibrationNote.isNullOrBlank()) {
                                                if (isDarkTheme) Color(0xFFA7F3D0) else Color(0xFF065F46)
                                            } else {
                                                secondaryText
                                            },
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 5) ALT TEK TUŞLA ÖDÜL BUTONU:
                    // Sayaç çalışırken pasif; süre tamamlanınca veya duraklatıldığında hak edilen 1/5..5/5 dilime göre aktif.
                    val awardEnabled = students.isNotEmpty() && canAwardStars
                    val shownCount = awardedStudentCount ?: students.size
                    val awardButtonLabel = when {
                        starAwardedThisSession -> {
                            val given = awardedStarCount ?: earnedProgress.earnedStars
                            "✅ +$given Yıldız Verildi ($shownCount Öğrenci)"
                        }
                        isListening && !goalReached -> {
                            "⏳ Ölçüm Sürüyor (${earnedProgress.litSegments}/5 ⭐ • Durdurunca açılır)"
                        }
                        canAwardStars -> {
                            "+${earnedProgress.earnedStars} Sorumluluk Yıldızı Ver (${earnedProgress.litSegments}/5 ⭐)"
                        }
                        calmSeconds > 0 && earnedProgress.earnedStars == 0 -> {
                            "İlk 1/5 ⭐ dilimi dolmadı (0/5 • +0 ⭐)"
                        }
                        else -> {
                            "Önce ölçümü başlatın (Hedef: +$rewardStarCount ⭐)"
                        }
                    }
                    Button(
                        onClick = {
                            if (students.isEmpty()) {
                                Toast.makeText(context, "Sınıfta kayıtlı öğrenci bulunmuyor.", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            if (!canAwardStars) return@Button
                            showStudentSelectionDialog = true
                        },
                        enabled = awardEnabled,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (goalReached) BirizSuccess else BirizAmber,
                            contentColor = Color.White,
                            disabledContainerColor = when {
                                starAwardedThisSession -> BirizSuccess.copy(alpha = if (isDarkTheme) 0.28f else 0.18f)
                                else -> if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFE2E8F0)
                            },
                            disabledContentColor = when {
                                starAwardedThisSession -> if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857)
                                else -> secondaryText
                            }
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("barometer_award_responsibility_star_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = awardButtonLabel,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (showStudentSelectionDialog && canAwardStars) {
        val currentEarnedStars = earnedProgress.earnedStars
        SilenceBarometerAwardStudentsDialog(
            students = students,
            earnedStars = currentEarnedStars,
            litSegments = earnedProgress.litSegments,
            maxRewardStars = rewardStarCount,
            isDarkTheme = isDarkTheme,
            onConfirm = { chosenStudents ->
                showStudentSelectionDialog = false
                if (chosenStudents.isNotEmpty() && currentEarnedStars > 0) {
                    val mins = (calmSeconds / 60).coerceAtLeast(1)
                    onAwardWholeClassResponsibilityStar(mins, currentEarnedStars, chosenStudents)
                    SilenceBarometerService.markStarAwarded(
                        context = context,
                        awardedCount = chosenStudents.size,
                        awardedStars = currentEarnedStars
                    )
                }
            },
            onDismiss = { showStudentSelectionDialog = false }
        )
    }
}

@Composable
private fun SilenceBarometerAwardStudentsDialog(
    students: List<Student>,
    earnedStars: Int,
    litSegments: Int,
    maxRewardStars: Int,
    isDarkTheme: Boolean,
    onConfirm: (List<Student>) -> Unit,
    onDismiss: () -> Unit
) {
    val sortedStudents = remember(students) {
        students.sortedWith(
            compareBy<Student>(
                { it.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE },
                { it.studentNumber.trim() },
                { it.fullName.lowercase() }
            )
        )
    }
    var selectedIds by remember(sortedStudents) {
        mutableStateOf(sortedStudents.map { it.id }.toSet())
    }

    val surfaceBg = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White
    val borderCol = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val innerBg = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC)

    val allSelected = selectedIds.size == sortedStudents.size && sortedStudents.isNotEmpty()
    val excludedCount = (sortedStudents.size - selectedIds.size).coerceAtLeast(0)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 500.dp)
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .testTag("barometer_student_picker_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Başlık
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = BirizAmber.copy(alpha = 0.18f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = null,
                                tint = BirizAmber,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(9.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Ödül Verilecek Öğrenciler",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                        )
                        Text(
                            text = "Hak edilen: $litSegments/5 ⭐ (+$earnedStars / +$maxRewardStars) • İstemeyenlerin tikini kaldırın",
                            fontSize = 11.sp,
                            color = secondaryText
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Kapat",
                            tint = secondaryText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                // Özet ve Hızlı Tümünü Seç / Temizle Şeridi
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val badgeColor = when {
                            selectedIds.isEmpty() -> BirizError
                            allSelected -> BirizSuccess
                            else -> BirizTurquoise
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = badgeColor.copy(alpha = if (isDarkTheme) 0.22f else 0.13f)
                        ) {
                            Text(
                                text = "${selectedIds.size} / ${sortedStudents.size} seçili",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (excludedCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = BirizAmber.copy(alpha = if (isDarkTheme) 0.22f else 0.14f)
                            ) {
                                Text(
                                    text = "$excludedCount hariç",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BirizAmber,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = innerBg,
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .clickable {
                                selectedIds = if (allSelected) {
                                    emptySet()
                                } else {
                                    sortedStudents.map { it.id }.toSet()
                                }
                            }
                            .testTag("barometer_student_picker_toggle_all")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = if (allSelected) "Tümünü Kaldır" else "Tümünü Seç",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = BirizTurquoise
                            )
                        }
                    }
                }

                // Tıklanabilir Öğrenci Listesi
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = innerBg,
                    border = BorderStroke(1.dp, borderCol),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    LazyColumn(
                        contentPadding = PaddingValues(6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(sortedStudents, key = { it.id }) { student ->
                            val isChecked = selectedIds.contains(student.id)
                            fun toggleStudent() {
                                selectedIds = if (isChecked) {
                                    selectedIds - student.id
                                } else {
                                    selectedIds + student.id
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(11.dp),
                                color = if (isChecked) {
                                    if (isDarkTheme) BirizSuccess.copy(alpha = 0.14f) else Color.White
                                } else {
                                    if (isDarkTheme) Color(0xFF0B1120) else Color(0xFFF1F5F9)
                                },
                                border = BorderStroke(
                                    width = if (isChecked) 1.1.dp else 1.dp,
                                    color = if (isChecked) BirizSuccess.copy(alpha = 0.45f) else borderCol.copy(alpha = 0.65f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable { toggleStudent() }
                                    .testTag("barometer_student_row_${student.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { toggleStudent() },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = BirizSuccess,
                                            uncheckedColor = secondaryText,
                                            checkmarkColor = Color.White
                                        )
                                    )
                                    if (student.studentNumber.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(7.dp),
                                            color = if (isChecked) {
                                                BirizTurquoise.copy(alpha = if (isDarkTheme) 0.22f else 0.12f)
                                            } else {
                                                borderCol.copy(alpha = 0.35f)
                                            },
                                            modifier = Modifier.widthIn(min = 38.dp)
                                        ) {
                                            Text(
                                                text = student.studentNumber,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isChecked) BirizTurquoise else secondaryText,
                                                textAlign = TextAlign.Center,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    Text(
                                        text = student.fullName,
                                        fontSize = 13.sp,
                                        fontWeight = if (isChecked) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isChecked) primaryText else secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isChecked) {
                                        Text(
                                            text = "+$earnedStars ⭐",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = BirizAmber
                                        )
                                    } else {
                                        Text(
                                            text = "Hariç",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = BirizError.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Alt Onay / İptal Butonları
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier
                            .weight(0.75f)
                            .height(48.dp)
                            .testTag("barometer_student_picker_cancel")
                    ) {
                        Text(
                            text = "İptal",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText
                        )
                    }
                    Button(
                        onClick = {
                            val chosen = sortedStudents.filter { selectedIds.contains(it.id) }
                            onConfirm(chosen)
                        },
                        enabled = selectedIds.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BirizSuccess),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1.45f)
                            .height(48.dp)
                            .testTag("barometer_student_picker_confirm")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "+$earnedStars ⭐ Ver (${selectedIds.size} Kişi)",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleSegmentTab(
    title: String,
    selected: Boolean,
    showDot: Boolean,
    isDarkTheme: Boolean,
    accent: Color,
    primaryText: Color,
    secondaryText: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) {
            if (isDarkTheme) Color(0xFF0F172A) else Color.White
        } else {
            Color.Transparent
        },
        shadowElevation = if (selected) 1.dp else 0.dp,
        modifier = modifier
            .height(30.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (selected) primaryText else secondaryText,
                maxLines = 1
            )
            if (showDot) {
                Spacer(modifier = Modifier.width(5.dp))
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
            }
        }
    }
}

@Composable
private fun CompactOptionRow(
    label: String,
    options: List<Int>,
    selectedValue: Int,
    formatOption: (Int) -> String,
    accentColor: Color,
    isDarkTheme: Boolean,
    surfaceBg: Color,
    borderCol: Color,
    primaryText: Color,
    secondaryText: Color,
    tagPrefix: String,
    locked: Boolean = false,
    onLockedTap: () -> Unit = {},
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.width(74.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (locked) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Süre başladıktan sonra kilitli",
                    tint = secondaryText,
                    modifier = Modifier.size(11.dp)
                )
            }
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        options.forEach { opt ->
            val isSelected = selectedValue == opt
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = if (isSelected) {
                    accentColor.copy(alpha = if (isDarkTheme) 0.28f else 0.16f)
                } else {
                    surfaceBg
                },
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) accentColor else borderCol
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .alpha(if (locked && !isSelected) 0.42f else 1f)
                    .clickable {
                        if (locked) {
                            onLockedTap()
                        } else {
                            onSelect(opt)
                        }
                    }
                    .testTag("${tagPrefix}_$opt")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = formatOption(opt),
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (isSelected) accentColor else primaryText,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
