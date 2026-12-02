package com.example.ui.components

import android.app.DatePickerDialog
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.QuizMediaAsset
import com.example.data.model.QuizMediaKind
import com.example.util.DailyQuizAnalyticsHelper
import com.example.util.DailyQuizPersistenceHelper
import com.example.util.QuizMediaHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Soruya veya şıkka eklenen fotoğrafı önbellekten / Firestore'dan yükleyip gösterir.
 * Dokunulduğunda tam ekran büyütme penceresi açar.
 */
@Composable
fun QuizPhotoAttachmentView(
    classId: String,
    mediaId: String?,
    localAssets: Map<String, QuizMediaAsset> = emptyMap(),
    isDarkTheme: Boolean = false,
    compact: Boolean = false,
    removable: Boolean = false,
    onRemove: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (mediaId.isNullOrBlank()) return
    val context = LocalContext.current
    var bitmap by remember(mediaId) { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember(mediaId) { mutableStateOf(true) }
    var showFullScreen by remember { mutableStateOf(false) }

    val localAsset = localAssets[mediaId]

    LaunchedEffect(classId, mediaId, localAsset) {
        isLoading = true
        if (localAsset != null) {
            bitmap = withContext(Dispatchers.IO) {
                QuizMediaHelper.decodeBitmapFromAsset(context, localAsset)
            }
            isLoading = false
        } else {
            DailyQuizPersistenceHelper.loadMediaAsset(
                context = context,
                classId = classId,
                mediaId = mediaId,
                expectedKind = QuizMediaKind.IMAGE
            ) { fetched ->
                if (fetched != null) {
                    bitmap = QuizMediaHelper.decodeBitmapFromAsset(context, fetched)
                }
                isLoading = false
            }
        }
    }

    val boxHeight = if (compact) 110.dp else 184.dp
    val surfaceBg = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFF1F5F9)
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFCBD5E1)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(boxHeight)
            .clip(RoundedCornerShape(14.dp))
            .background(surfaceBg)
            .border(1.dp, borderCol, RoundedCornerShape(14.dp))
            .clickable(enabled = bitmap != null) { showFullScreen = true },
        contentAlignment = Alignment.Center
    ) {
        when {
            bitmap != null -> {
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = "Soru görseli",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Büyütme rozeti
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.ZoomIn,
                            contentDescription = "Görseli büyüt",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            isLoading -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        text = "Görsel yükleniyor...",
                        fontSize = 12.sp,
                        color = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
                    )
                }
            }
            else -> {
                Text(
                    text = "Görsel yüklenemedi",
                    fontSize = 12.sp,
                    color = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
                )
            }
        }

        if (removable && onRemove != null) {
            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFDC2626).copy(alpha = 0.9f))
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Görseli kaldır",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }

    if (showFullScreen && bitmap != null) {
        Dialog(
            onDismissRequest = { showFullScreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.92f))
                    .clickable { showFullScreen = false }
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = "Büyütülmüş soru görseli",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.85f)
                        .clip(RoundedCornerShape(14.dp))
                )
                IconButton(
                    onClick = { showFullScreen = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 24.dp, end = 8.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.18f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Kapat",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

/**
 * Soruya veya şıkka eklenen ses kaydını tek dokunuşla dinletir (1. sınıf okuma desteği).
 */
@Composable
fun QuizAudioPlayerChip(
    classId: String,
    mediaId: String?,
    localAssets: Map<String, QuizMediaAsset> = emptyMap(),
    label: String = "Sesli Dinle",
    isDarkTheme: Boolean = false,
    removable: Boolean = false,
    onRemove: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (mediaId.isNullOrBlank()) return
    val context = LocalContext.current
    var loadedAsset by remember(mediaId) { mutableStateOf(localAssets[mediaId]) }
    var isLoading by remember(mediaId) { mutableStateOf(loadedAsset == null) }
    var isPlaying by remember(mediaId) { mutableStateOf(false) }

    val localAsset = localAssets[mediaId]
    LaunchedEffect(classId, mediaId, localAsset) {
        if (localAsset != null) {
            loadedAsset = localAsset
            isLoading = false
        } else {
            isLoading = true
            DailyQuizPersistenceHelper.loadMediaAsset(
                context = context,
                classId = classId,
                mediaId = mediaId,
                expectedKind = QuizMediaKind.AUDIO
            ) { fetched ->
                loadedAsset = fetched
                isLoading = false
            }
        }
    }

    DisposableEffect(mediaId) {
        onDispose {
            if (QuizMediaHelper.getCurrentlyPlayingMediaId() == mediaId) {
                QuizMediaHelper.stopAudioPlayback()
            }
        }
    }

    val accent = if (isPlaying) Color(0xFF0EA5E9) else Color(0xFF6366F1)
    val bg = if (isPlaying) {
        accent.copy(alpha = if (isDarkTheme) 0.28f else 0.14f)
    } else {
        if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFEEF2FF)
    }
    val textColor = if (isDarkTheme) Color(0xFFE0E7FF) else Color(0xFF312E81)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, accent.copy(alpha = if (isPlaying) 0.7f else 0.35f)),
        modifier = modifier
            .heightIn(min = 42.dp)
            .clickable(enabled = loadedAsset != null && !isLoading) {
                val asset = loadedAsset ?: return@clickable
                if (isPlaying) {
                    QuizMediaHelper.stopAudioPlayback()
                    isPlaying = false
                } else {
                    val started = QuizMediaHelper.playAudioAsset(context, asset) {
                        isPlaying = false
                    }
                    isPlaying = started
                }
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accent),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(14.dp)
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Stop else Icons.Default.VolumeUp,
                        contentDescription = if (isPlaying) "Sesi durdur" else "Sesi dinle",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            val durationSuffix = loadedAsset?.durationMs?.takeIf { it > 0L }?.let {
                " • ${QuizMediaHelper.formatDurationSeconds(it)}"
            } ?: ""
            Text(
                text = when {
                    isLoading -> "Ses yükleniyor..."
                    isPlaying -> "Dinleniyor... (Durdur)"
                    else -> "$label$durationSuffix"
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isPlaying) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (removable && onRemove != null) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Ses kaydını kaldır",
                    tint = Color(0xFFDC2626),
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (isPlaying) QuizMediaHelper.stopAudioPlayback()
                            onRemove()
                        }
                        .padding(2.dp)
                )
            }
        }
    }
}

/**
 * Öğretmen soru/şık düzenleyicisi için kompakt Galeri, Kamera ve Ses Kaydı ekleme çubuğu.
 */
@Composable
fun QuizMediaPickerActionBar(
    isRecordingThisTarget: Boolean,
    recordingSeconds: Int,
    hasImage: Boolean,
    hasAudio: Boolean,
    isDarkTheme: Boolean,
    onPickFromGallery: () -> Unit,
    onTakePhoto: () -> Unit,
    onToggleRecordAudio: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val chipBg = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val chipBorder = if (isDarkTheme) Color(0xFF334155) else Color(0xFFCBD5E1)
    val chipText = if (isDarkTheme) Color(0xFFE2E8F0) else Color(0xFF334155)
    val hPad = if (compact) 8.dp else 10.dp
    val fontSize = if (compact) 11.sp else 12.sp

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Galeri (Photo Picker - sıfır depolama izni)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (hasImage) Color(0xFF0EA5E9).copy(alpha = 0.14f) else chipBg,
            border = BorderStroke(1.dp, if (hasImage) Color(0xFF0EA5E9) else chipBorder),
            modifier = Modifier
                .heightIn(min = 38.dp)
                .clickable(onClick = onPickFromGallery)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = hPad, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Image,
                    contentDescription = "Galeriden görsel seç",
                    tint = Color(0xFF0284C7),
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (hasImage) "Değiştir" else "Fotoğraf",
                    fontSize = fontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = chipText
                )
            }
        }

        // Kamera
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = chipBg,
            border = BorderStroke(1.dp, chipBorder),
            modifier = Modifier
                .heightIn(min = 38.dp)
                .clickable(onClick = onTakePhoto)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = hPad, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = "Kamera ile çek",
                    tint = Color(0xFF7C3AED),
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Kamera",
                    fontSize = fontSize,
                    fontWeight = FontWeight.SemiBold,
                    color = chipText
                )
            }
        }

        // Ses Kaydı (Mikrofon)
        val recBg = when {
            isRecordingThisTarget -> Color(0xFFDC2626)
            hasAudio -> Color(0xFF6366F1).copy(alpha = 0.14f)
            else -> chipBg
        }
        val recBorder = when {
            isRecordingThisTarget -> Color(0xFFDC2626)
            hasAudio -> Color(0xFF6366F1)
            else -> chipBorder
        }
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = recBg,
            border = BorderStroke(1.dp, recBorder),
            modifier = Modifier
                .heightIn(min = 38.dp)
                .clickable(onClick = onToggleRecordAudio)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = hPad, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (isRecordingThisTarget) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = if (isRecordingThisTarget) "Ses kaydını bitir" else "Ses kaydet",
                    tint = if (isRecordingThisTarget) Color.White else Color(0xFFDC2626),
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = when {
                        isRecordingThisTarget -> "Bitir (${recordingSeconds} sn)"
                        hasAudio -> "Yeniden Kaydet"
                        else -> "Ses Kaydet"
                    },
                    fontSize = fontSize,
                    fontWeight = FontWeight.Bold,
                    color = if (isRecordingThisTarget) Color.White else chipText
                )
            }
        }
    }
}

/**
 * Yayın tarihi seçici bileşeni — varsayılan bugündür, ileri tarih planlamaya izin verir.
 */
@Composable
fun DailyQuizDatePickerCard(
    publishDateKey: String,
    isDarkTheme: Boolean,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val todayKey = remember { DailyQuizAnalyticsHelper.todayDateKey() }
    val status = DailyQuizAnalyticsHelper.getQuizLifecycleStatus(publishDateKey, todayKey)
    val displayText = DailyQuizAnalyticsHelper.formatDateKeyWithDayName(publishDateKey)
    val shortDate = DailyQuizAnalyticsHelper.formatDateKeyForDisplay(publishDateKey)

    val badgeColor = when (status) {
        DailyQuizAnalyticsHelper.QuizLifecycleStatus.ACTIVE_TODAY -> Color(0xFF10B981)
        DailyQuizAnalyticsHelper.QuizLifecycleStatus.SCHEDULED -> Color(0xFF0EA5E9)
        DailyQuizAnalyticsHelper.QuizLifecycleStatus.PAST -> Color(0xFF64748B)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_quiz_date_picker_button")
            .clickable {
                val cal = Calendar.getInstance()
                try {
                    val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(publishDateKey)
                    if (parsed != null) cal.time = parsed
                } catch (_: Exception) {}
                DatePickerDialog(
                    context,
                    { _, year, month, dayOfMonth ->
                        val picked = String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                        onDateSelected(picked)
                    },
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH),
                    cal.get(Calendar.DAY_OF_MONTH)
                ).show()
            }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(badgeColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = "Yayın tarihini değiştir",
                    tint = badgeColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Yayın Tarihi",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
                )
                Text(
                    text = "$shortDate • $displayText",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isDarkTheme) Color.White else Color(0xFF0F172A)
                )
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = badgeColor.copy(alpha = 0.15f)
            ) {
                Text(
                    text = status.label,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}
