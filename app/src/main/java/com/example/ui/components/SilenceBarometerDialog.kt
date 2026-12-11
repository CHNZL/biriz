package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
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
import com.example.util.SmartBoardHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Sınıf Sessizlik Barometresi (Tamamen cihaz içi mikrofon ölçümü + Akıllı Tahta canlı göstergesi).
 * Belirlenen süre boyunca sınıf sakin kaldığında tek dokunuşla tüm sınıfa "+1 Sorumluluk Yıldızı" verir.
 */
@Composable
fun SilenceBarometerDialog(
    classRoom: ClassRoom,
    students: List<Student>,
    isDarkTheme: Boolean,
    connectedBoardSessionCode: String?,
    onAwardWholeClassResponsibilityStar: (calmMinutes: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val liveSession = remember(scope) { SilenceBarometerEngine.LiveSession(scope) }

    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDeniedOnce by remember { mutableStateOf(false) }

    var isListening by remember { mutableStateOf(false) }
    var noiseLevel by remember { mutableIntStateOf(16) }
    var decibels by remember { mutableIntStateOf(38) }
    var meterError by remember { mutableStateOf<String?>(null) }

    var sensitivity by remember { mutableStateOf(SilenceBarometerEngine.SensitivityPreset.NORMAL) }
    var targetMinutes by remember { mutableIntStateOf(10) }
    var calmSeconds by remember { mutableIntStateOf(0) }
    var starAwardedThisSession by remember { mutableStateOf(false) }

    val isSmartBoardConnected = !connectedBoardSessionCode.isNullOrBlank()
    var castToBoard by remember { mutableStateOf(isSmartBoardConnected) }
    var lastCastSentAtMs by remember { mutableLongStateOf(0L) }
    var lastCastZoneId by remember { mutableStateOf("") }

    val currentZone = remember(noiseLevel, sensitivity) {
        SilenceBarometerEngine.classifyZone(noiseLevel, sensitivity.calmThreshold)
    }
    val targetSeconds = (targetMinutes * 60).coerceAtLeast(60)
    val calmProgress = (calmSeconds.toFloat() / targetSeconds.toFloat()).coerceIn(0f, 1f)
    val goalReached = calmSeconds >= targetSeconds

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasAudioPermission = granted
        if (granted) {
            permissionDeniedOnce = false
            meterError = null
            isListening = true
        } else {
            permissionDeniedOnce = true
        }
    }

    // Mikrofon başlat / durdur yaşam döngüsü
    LaunchedEffect(isListening, hasAudioPermission) {
        if (isListening && hasAudioPermission) {
            meterError = null
            liveSession.start(
                onReading = { lvl, db ->
                    noiseLevel = lvl
                    decibels = db
                },
                onError = { err ->
                    meterError = err
                    isListening = false
                }
            )
        } else {
            liveSession.stop()
        }
    }

    // Sakin kalma sayacı (her saniye)
    LaunchedEffect(isListening, hasAudioPermission) {
        while (isListening && hasAudioPermission) {
            delay(1000L)
            val zoneNow = SilenceBarometerEngine.classifyZone(noiseLevel, sensitivity.calmThreshold)
            if (zoneNow == SilenceBarometerEngine.SilenceZone.CALM) {
                calmSeconds += 1
            }
        }
    }

    // Akıllı Tahtaya hafif canlı durum yayını (kota dostu: ~1.8sn veya bölge değişiminde)
    LaunchedEffect(castToBoard, isListening, noiseLevel, calmSeconds, goalReached, starAwardedThisSession, isSmartBoardConnected) {
        if (!isSmartBoardConnected) return@LaunchedEffect
        if (!castToBoard) {
            if (lastCastSentAtMs > 0L) {
                SmartBoardHelper.stopBoardCast(context, classRoom.id, connectedBoardSessionCode)
                lastCastSentAtMs = 0L
            }
            return@LaunchedEffect
        }
        val now = System.currentTimeMillis()
        val zoneChanged = currentZone.id != lastCastZoneId
        if (zoneChanged || now - lastCastSentAtMs >= 1800L) {
            lastCastSentAtMs = now
            lastCastZoneId = currentZone.id
            SmartBoardHelper.castSilenceBarometerToBoard(
                context = context,
                classId = classRoom.id,
                sessionCode = connectedBoardSessionCode,
                levelPercent = noiseLevel,
                decibels = decibels,
                zone = currentZone,
                calmSeconds = calmSeconds,
                targetSeconds = targetSeconds,
                isListening = isListening,
                starAwarded = starAwardedThisSession
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            liveSession.stop()
            if (isSmartBoardConnected && lastCastSentAtMs > 0L) {
                SmartBoardHelper.stopBoardCast(context, classRoom.id, connectedBoardSessionCode)
            }
        }
    }

    val surfaceBg = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White
    val borderCol = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val innerBg = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC)

    val zoneColor = when (currentZone) {
        SilenceBarometerEngine.SilenceZone.CALM -> BirizSuccess
        SilenceBarometerEngine.SilenceZone.WHISPER -> BirizAmber
        SilenceBarometerEngine.SilenceZone.LOUD -> BirizError
    }
    val animatedLevel by animateFloatAsState(
        targetValue = (noiseLevel / 100f).coerceIn(0f, 1f),
        animationSpec = tween(220),
        label = "barometer_level"
    )

    val calmMinPart = calmSeconds / 60
    val calmSecPart = calmSeconds % 60
    val calmTimeLabel = String.format("%02d:%02d", calmMinPart, calmSecPart)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, borderCol),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 16.dp)
                .testTag("silence_barometer_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Başlık
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = zoneColor.copy(alpha = 0.16f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(currentZone.emoji, fontSize = 20.sp)
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sınıf Sessizlik Barometresi",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                        )
                        Text(
                            text = "Cihaz içi odaklanma ölçeri • Ses kaydedilmez",
                            fontSize = 11.5.sp,
                            color = secondaryText
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Kapat",
                            tint = secondaryText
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
                                    .height(46.dp)
                                    .testTag("barometer_request_mic_permission")
                            ) {
                                Text("Mikrofon İznini Onayla ve Başlat", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                } else {
                    // Ana Barometre Göstergesi
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = innerBg,
                        border = BorderStroke(1.2.dp, zoneColor.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(145.dp)
                            ) {
                                Canvas(modifier = Modifier.size(210.dp, 130.dp)) {
                                    val strokeWidth = 18.dp.toPx()
                                    val arcSize = Size(size.width - strokeWidth, (size.width - strokeWidth))
                                    val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                                    drawArc(
                                        color = borderCol.copy(alpha = 0.45f),
                                        startAngle = 180f,
                                        sweepAngle = 180f,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                    )
                                    drawArc(
                                        color = zoneColor,
                                        startAngle = 180f,
                                        sweepAngle = 180f * animatedLevel,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(top = 34.dp)
                                ) {
                                    Text(
                                        text = if (isListening) currentZone.emoji else "⏸️",
                                        fontSize = 30.sp
                                    )
                                    Text(
                                        text = if (isListening) currentZone.label else "Duraklatıldı",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isListening) zoneColor else secondaryText
                                    )
                                    Text(
                                        text = if (isListening) "Ses Düzeyi: %$noiseLevel • ~$decibels dB" else "Ölçümü başlatmak için aşağıya dokunun",
                                        fontSize = 11.5.sp,
                                        color = secondaryText
                                    )
                                }
                            }

                            // Hedef Sakinlik İlerleme Çubuğu
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (goalReached) "🎉 Hedef Sakinlik Tamamlandı!" else "⭐ Sakin Odaklanma Süresi",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (goalReached) BirizSuccess else primaryText
                                    )
                                    Text(
                                        text = "$calmTimeLabel / ${String.format("%02d:00", targetMinutes)}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = BirizTurquoise
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { calmProgress },
                                    color = if (goalReached) BirizSuccess else BirizTurquoise,
                                    trackColor = borderCol.copy(alpha = 0.35f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(9.dp)
                                )
                            }

                            if (meterError != null) {
                                Text(
                                    text = meterError.orEmpty(),
                                    fontSize = 11.5.sp,
                                    color = BirizError,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    // Başlat/Durdur + Sıfırla Satırı
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { isListening = !isListening },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isListening) BirizError else BirizTurquoise
                            ),
                            modifier = Modifier
                                .weight(1.35f)
                                .height(46.dp)
                                .testTag("barometer_toggle_listening_button")
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isListening) "Ölçümü Durdur" else "Ölçümü Başlat",
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                calmSeconds = 0
                                starAwardedThisSession = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, borderCol),
                            modifier = Modifier
                                .weight(0.65f)
                                .height(46.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Sıfırla",
                                tint = secondaryText,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Sıfırla", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = primaryText)
                        }
                    }

                    // Hedef Süre ve Hassasiyet Seçenekleri
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = innerBg,
                        border = BorderStroke(1.dp, borderCol),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Hedef:",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = secondaryText
                                )
                                listOf(5, 10, 15, 20).forEach { mins ->
                                    FilterChip(
                                        selected = targetMinutes == mins,
                                        onClick = { targetMinutes = mins },
                                        label = { Text("$mins dk", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BirizTurquoise.copy(alpha = 0.2f)
                                        )
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Duyarlılık:",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = secondaryText
                                )
                                SilenceBarometerEngine.SensitivityPreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = sensitivity == preset,
                                        onClick = { sensitivity = preset },
                                        label = { Text(preset.label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BirizAmber.copy(alpha = 0.22f)
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Akıllı Tahta Yansıtma Anahtarı
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = innerBg,
                        border = BorderStroke(
                            1.dp,
                            if (castToBoard && isSmartBoardConnected) BirizTurquoise.copy(alpha = 0.45f) else borderCol
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tv,
                                contentDescription = null,
                                tint = if (castToBoard && isSmartBoardConnected) BirizTurquoise else secondaryText,
                                modifier = Modifier.size(19.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Akıllı Tahtaya Canlı Yansıt",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryText
                                )
                                Text(
                                    text = if (isSmartBoardConnected) {
                                        "Öğrenciler barometreyi ve yıldız sayacını tahtada görür"
                                    } else {
                                        "Önce Akıllı Tahta'yı bağlayın (telefondan tek başına da çalışır)"
                                    },
                                    fontSize = 10.5.sp,
                                    color = secondaryText
                                )
                            }
                            Switch(
                                checked = castToBoard && isSmartBoardConnected,
                                enabled = isSmartBoardConnected,
                                onCheckedChange = { castToBoard = it },
                                colors = SwitchDefaults.colors(checkedTrackColor = BirizTurquoise),
                                modifier = Modifier.testTag("barometer_smartboard_switch")
                            )
                        }
                    }

                    // Tek Tuşla +1 Sorumluluk Yıldızı (Tüm Sınıfa)
                    Button(
                        onClick = {
                            if (students.isEmpty()) {
                                Toast.makeText(context, "Sınıfta kayıtlı öğrenci bulunmuyor.", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            val mins = (calmSeconds / 60).coerceAtLeast(1)
                            onAwardWholeClassResponsibilityStar(mins)
                            starAwardedThisSession = true
                            Toast.makeText(
                                context,
                                "⭐ Tüm sınıfa (${students.size} öğrenci) +1 Sorumluluk Yıldızı verildi!",
                                Toast.LENGTH_LONG
                            ).show()
                        },
                        enabled = students.isNotEmpty() && !starAwardedThisSession,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (goalReached) BirizSuccess else BirizAmber
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("barometer_award_responsibility_star_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (starAwardedThisSession) {
                                "✅ Sorumluluk Yıldızı Verildi (${students.size} Öğrenci)"
                            } else {
                                "+1 Sorumluluk Yıldızı Ver (Tüm Sınıfa • ${students.size} Öğrenci)"
                            },
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
