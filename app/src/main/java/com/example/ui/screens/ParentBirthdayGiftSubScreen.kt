package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BirthdayGiftClaim
import com.example.data.model.BirthdayGiftEntry
import com.example.data.model.BirthdayGiftScheduleConfig
import com.example.data.model.GiftEventEngine
import com.example.data.model.Student
import com.example.data.repository.BirthdayGiftPersistenceHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Veli Ana Sayfası'nda SADECE öğrencinin planlanan doğum günü tarihi geldiğinde (ve henüz açılmadıysa)
 * aniden beliren sürpriz Doğum Günü Hediyesi kartı!
 * Günü gelmeden önce kesinlikle görünmez — tam sürpriz!
 */
@Composable
fun ParentBirthdayGiftHomeBanner(
    student: Student,
    entry: BirthdayGiftEntry?,
    claim: BirthdayGiftClaim?,
    onOpenBirthdayGift: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (entry == null || !GiftEventEngine.isBirthdayGiftRevealedToday(entry)) return
    if (claim?.isOpened == true) return

    val firstName = student.fullName.trim().substringBefore(" ").ifBlank { student.fullName }
    val pulse = rememberInfiniteTransition(label = "bday_banner_pulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bday_icon_scale"
    )

    Surface(
        onClick = onOpenBirthdayGift,
        shape = RoundedCornerShape(22.dp),
        shadowElevation = 8.dp,
        border = BorderStroke(2.dp, Color(0xFFFDE047)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("parent_birthday_gift_home_banner")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF7E22CE), Color(0xFFDB2777), Color(0xFFF59E0B))
                    )
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.24f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("🎂", fontSize = 28.sp)
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "İyi ki Doğdun, $firstName!",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                    Text(
                        text = "Sürpriz doğum günü hediyen hazır",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.92f),
                        lineHeight = 17.sp
                    )
                }

                Surface(
                    color = Color(0xFFFDE047),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = "Aç! 🎁",
                        color = Color(0xFF1E1B18),
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

/**
 * Tam ekran Sürpriz Doğum Günü Kutlaması ve Yıldız Hediyesi Açma Ekranı.
 * Hem gerçek veli/öğrenci akışında hem öğretmenin "🎂 Önizle" (sandbox) modunda çalışır.
 */
@Composable
fun ParentBirthdayGiftSubScreen(
    classId: String,
    teacherName: String,
    student: Student,
    scheduleConfig: BirthdayGiftScheduleConfig,
    entry: BirthdayGiftEntry,
    initialClaim: BirthdayGiftClaim?,
    isPreviewSandbox: Boolean = false,
    onClaimOpened: (BirthdayGiftClaim) -> Unit,
    onStarsAwardedLocally: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var claim by remember(initialClaim, entry.scheduledDateYmd, student.id) { mutableStateOf(initialClaim) }
    var isOpening by remember { mutableStateOf(false) }
    var showConfetti by remember { mutableStateOf(initialClaim?.isOpened == true) }

    LaunchedEffect(classId, student.id, entry.scheduledDateYmd, isPreviewSandbox) {
        if (!isPreviewSandbox && classId.isNotBlank() && student.id.isNotBlank() && claim?.isOpened != true) {
            val fresh = BirthdayGiftPersistenceHelper.fetchBirthdayClaimIfStale(
                context = context,
                classId = classId,
                studentId = student.id,
                scheduledDateYmd = entry.scheduledDateYmd,
                force = true
            )
            if (fresh != null && fresh.isOpened) {
                claim = fresh
                showConfetti = true
                onClaimOpened(fresh)
            }
        }
    }

    val firstName = student.fullName.trim().substringBefore(" ").ifBlank { student.fullName }
    val greetingRaw = entry.customMessage.trim().ifBlank { scheduleConfig.defaultMessageTemplate }
    val greetingText = remember(greetingRaw, student.fullName) {
        GiftEventEngine.formatTeacherGreeting(greetingRaw, student.fullName)
    }

    val isOpened = claim?.isOpened == true
    val awardedStars = claim?.awardedStars ?: entry.starCount

    val scaleAnim by animateFloatAsState(
        targetValue = if (isOpened) 1.04f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "bday_reveal_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF4C1D95), Color(0xFF9D174D), Color(0xFF7C2D12))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        BirthdayFloatingConfetti(
            isBurst = showConfetti,
            modifier = Modifier.fillMaxSize()
        )

        Column(modifier = Modifier.fillMaxSize()) {
            // Üst Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CommIconActionButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Geri Dön",
                    onClick = onBack,
                    containerColor = Color.White.copy(alpha = 0.18f),
                    tint = Color.White,
                    modifier = Modifier.testTag("birthday_gift_back_button")
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "🎂 Doğum Günü Sürprizi",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                    Text(
                        text = student.fullName,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFFDE047),
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            if (isPreviewSandbox) {
                Surface(
                    color = Color(0xFFFACC15),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFF1E1B18),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "ÖNİZLEME MODU — Gerçek yıldız yazılmaz, velilere görünmez.",
                            color = Color(0xFF1E1B18),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                // Animasyonlu Doğum Günü Pastası + Parıltılı Hale
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(190.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        Color(0xFFFDE047).copy(alpha = 0.24f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    AnimatedBirthdayCakeArtwork(
                        candlesLit = !isOpened,
                        modifier = Modifier
                            .size(170.dp)
                            .graphicsLayer {
                                scaleX = scaleAnim
                                scaleY = scaleAnim
                            }
                    )
                }

                Text(
                    text = "İyi ki Doğdun, $firstName! 🎉",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                // Öğretmenin Doğum Günü Mesaj Kartı
                Surface(
                    color = Color.White.copy(alpha = 0.96f),
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 10.dp,
                    border = BorderStroke(2.dp, Color(0xFFFDE047)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = Color(0xFFFEF3C7),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "✉️ ÖĞRETMENİNDEN DOĞUM GÜNÜ MESAJI",
                                color = Color(0xFF92400E),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        Text(
                            text = greetingText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color(0xFF1E293B),
                            textAlign = TextAlign.Center,
                            lineHeight = 23.sp
                        )
                        Text(
                            text = "— ${teacherName.ifBlank { "Öğretmenin" }}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF7E22CE)
                        )
                    }
                }

                // Hediye Açma veya Açıldı Kutlama Alanı
                if (!isOpened) {
                    Button(
                        onClick = {
                            if (isOpening) return@Button
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            isOpening = true
                            if (isPreviewSandbox) {
                                scope.launch {
                                    delay(500L)
                                    val mockClaim = BirthdayGiftClaim(
                                        id = "preview_bday_${student.id}",
                                        studentId = student.id,
                                        studentName = student.fullName,
                                        scheduledDateYmd = entry.scheduledDateYmd,
                                        awardedStars = entry.starCount,
                                        openedAt = System.currentTimeMillis()
                                    )
                                    claim = mockClaim
                                    isOpening = false
                                    showConfetti = true
                                }
                            } else {
                                scope.launch {
                                    val res = BirthdayGiftPersistenceHelper.openBirthdayGiftAtomic(
                                        context = context,
                                        classId = classId,
                                        student = student,
                                        entry = entry
                                    )
                                    isOpening = false
                                    if (res.success && res.claim != null) {
                                        claim = res.claim
                                        onClaimOpened(res.claim)
                                        onStarsAwardedLocally()
                                        showConfetti = true
                                        Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                                    } else {
                                        Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        },
                        enabled = !isOpening,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFDE047),
                            contentColor = Color(0xFF1E1B18)
                        ),
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(vertical = 16.dp, horizontal = 24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("birthday_open_gift_button")
                    ) {
                        if (isOpening) {
                            CircularProgressIndicator(
                                color = Color(0xFF1E1B18),
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text("Hediyen Açılıyor...", fontWeight = FontWeight.Black, fontSize = 15.sp)
                        } else {
                            Icon(Icons.Default.CardGiftcard, contentDescription = null, modifier = Modifier.size(22.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "🎂 Mumları Üfle ve Hediyeni Aç!",
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp
                            )
                        }
                    }
                } else {
                    Surface(
                        color = Color.White.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(2.dp, Color(0xFFFDE047)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "🎉 DOĞUM GÜNÜ HEDİYEN AÇILDI!",
                                color = Color(0xFFFDE047),
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.labelLarge
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Star,
                                    contentDescription = null,
                                    tint = Color(0xFFFDE047),
                                    modifier = Modifier.size(38.dp)
                                )
                                Text(
                                    text = "+$awardedStars Yıldız",
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = "+$awardedStars ⭐ yıldız hanene eklendi.",
                                color = Color.White.copy(alpha = 0.92f),
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                lineHeight = 19.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = onBack,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color(0xFF7E22CE)
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("birthday_done_back_button")
                            ) {
                                Icon(Icons.Default.Cake, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ana Sayfaya Dön", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnimatedBirthdayCakeArtwork(
    candlesLit: Boolean,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "cake_flame")
    val flicker by inf.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(420, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flame_scale"
    )
    val floatY by inf.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cake_float"
    )

    Canvas(
        modifier = modifier.graphicsLayer { translationY = floatY }
    ) {
        val w = size.width
        val h = size.height

        // Pasta tabağı gölgesi ve tabak
        drawOval(Color.Black.copy(alpha = 0.25f), Offset(w * 0.10f, h * 0.85f), Size(w * 0.80f, h * 0.11f))
        drawOval(Color(0xFFFEF9C3), Offset(w * 0.10f, h * 0.80f), Size(w * 0.80f, h * 0.12f))

        // Alt pasta katı (çilekli pembe)
        drawRoundRect(
            color = Color(0xFFF472B6),
            topLeft = Offset(w * 0.16f, h * 0.56f),
            size = Size(w * 0.68f, h * 0.28f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
        )
        // Alt kat krema şeridi
        drawRect(Color(0xFFFFFBEB), Offset(w * 0.16f, h * 0.67f), Size(w * 0.68f, h * 0.055f))

        // Üst pasta katı (vanilya kreması)
        drawRoundRect(
            color = Color(0xFFFDE68A),
            topLeft = Offset(w * 0.26f, h * 0.36f),
            size = Size(w * 0.48f, h * 0.23f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
        )
        // Üst kat akışkan çikolata/çilek sosu
        val drip = Path().apply {
            moveTo(w * 0.26f, h * 0.38f)
            lineTo(w * 0.74f, h * 0.38f)
            lineTo(w * 0.74f, h * 0.46f)
            quadraticTo(w * 0.66f, h * 0.52f, w * 0.58f, h * 0.45f)
            quadraticTo(w * 0.50f, h * 0.53f, w * 0.42f, h * 0.45f)
            quadraticTo(w * 0.34f, h * 0.52f, w * 0.26f, h * 0.46f)
            close()
        }
        drawPath(drip, color = Color(0xFFEC4899))

        // Renkli pasta süslemeleri
        val dotColors = listOf(Color(0xFFFACC15), Color(0xFF38BDF8), Color(0xFF4ADE80), Color(0xFFFFFFFF))
        for (i in 0..3) {
            drawCircle(
                color = dotColors[i],
                radius = w * 0.025f,
                center = Offset(w * (0.28f + i * 0.145f), h * 0.76f)
            )
        }

        // 3 Renkli Mum
        val candleXs = listOf(w * 0.36f, w * 0.50f, w * 0.64f)
        val candleColors = listOf(Color(0xFF38BDF8), Color(0xFFA855F7), Color(0xFF34D399))
        candleXs.forEachIndexed { idx, cx ->
            drawRoundRect(
                color = candleColors[idx],
                topLeft = Offset(cx - w * 0.03f, h * 0.20f),
                size = Size(w * 0.06f, h * 0.17f),
                cornerRadius = CornerRadius(w * 0.02f, w * 0.02f)
            )
            // Mum fitili
            drawLine(
                color = Color(0xFF1E293B),
                start = Offset(cx, h * 0.20f),
                end = Offset(cx, h * 0.17f),
                strokeWidth = w * 0.015f,
                cap = StrokeCap.Round
            )
            if (candlesLit) {
                val fh = h * 0.095f * flicker
                val fw = w * 0.055f * flicker
                // Dış parıltı
                drawCircle(
                    color = Color(0xFFFDE047).copy(alpha = 0.32f),
                    radius = fw * 1.4f,
                    center = Offset(cx, h * 0.13f)
                )
                // Alev
                drawOval(
                    color = Color(0xFFF97316),
                    topLeft = Offset(cx - fw * 0.5f, h * 0.165f - fh),
                    size = Size(fw, fh)
                )
                drawOval(
                    color = Color(0xFFFEF08A),
                    topLeft = Offset(cx - fw * 0.28f, h * 0.165f - fh * 0.72f),
                    size = Size(fw * 0.56f, fh * 0.65f)
                )
            } else {
                // Üflenmiş mum dumanı kıvrımı
                drawArc(
                    color = Color.White.copy(alpha = 0.55f),
                    startAngle = 120f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(cx - w * 0.03f, h * 0.08f),
                    size = Size(w * 0.06f, h * 0.08f),
                    style = Stroke(width = w * 0.014f, cap = StrokeCap.Round)
                )
            }
        }
    }
}

@Composable
private fun BirthdayFloatingConfetti(
    isBurst: Boolean,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "bday_confetti")
    val progress by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isBurst) 4200 else 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bday_confetti_progress"
    )
    val palette = listOf(
        Color(0xFFFDE047), Color(0xFFF472B6), Color(0xFF38BDF8),
        Color(0xFF4ADE80), Color(0xFFFFFFFF), Color(0xFFFB923C)
    )
    Canvas(modifier = modifier) {
        val count = if (isBurst) 40 else 22
        for (i in 0 until count) {
            val seed = (i * 73 + 19) % 100
            val x = size.width * ((seed / 100f) + sin(progress * 2f * PI.toFloat() + i) * 0.03f)
            val y = size.height * (((seed / 100f) + progress) % 1f)
            val col = palette[i % palette.size].copy(alpha = if (isBurst) 0.85f else 0.35f)
            val r = (4f + (i % 5) * 2f)
            if (i % 2 == 0) {
                drawCircle(col, radius = r, center = Offset(x, y))
            } else {
                drawRoundRect(
                    color = col,
                    topLeft = Offset(x, y),
                    size = Size(r * 2.1f, r * 1.1f),
                    cornerRadius = CornerRadius(3f, 3f)
                )
            }
        }
    }
}
