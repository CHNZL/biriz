package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyLight
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.util.CommunicationPersistenceHelper
import com.example.util.UnreadAnnouncementSpotlightHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

/**
 * Veli ana ekranının tam ortasında beliren animasyonlu okunmamış duyuru mektup zarfı penceresi.
 * Zarf açılır, içinden duyuru mektubu yükselir; dokunulduğunda doğrudan veli duyurular ekranına gider.
 */
@Composable
fun UnreadAnnouncementEnvelopeOverlay(
    visible: Boolean,
    spotlightState: UnreadAnnouncementSpotlightHelper.AnnouncementSpotlightState,
    teacherName: String,
    studentName: String,
    isDarkTheme: Boolean,
    onOpenAnnouncements: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(enabled = visible) {
        onDismiss()
    }

    AnimatedVisibility(
        visible = visible && spotlightState.unreadCount > 0,
        enter = fadeIn(animationSpec = tween(240)),
        exit = fadeOut(animationSpec = tween(180))
    ) {
        val scrimInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (isDarkTheme) 0.72f else 0.56f))
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = onDismiss
                )
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .testTag("overlay_unread_announcement_envelope"),
            contentAlignment = Alignment.Center
        ) {
            AnimatedVisibility(
                visible = visible && spotlightState.unreadCount > 0,
                enter = scaleIn(
                    initialScale = 0.80f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(animationSpec = tween(220)),
                exit = scaleOut(targetScale = 0.88f, animationSpec = tween(160)) + fadeOut(animationSpec = tween(160))
            ) {
                val cardInteraction = remember { MutableInteractionSource() }
                val cardSurfaceColor = if (isDarkTheme) Color(0xFF0E1B33) else Color.White
                val cardBorderBrush = Brush.linearGradient(
                    colors = listOf(
                        BirizTurquoise,
                        BirizAmber,
                        if (isDarkTheme) Color(0xFF38BDF8) else BirizNavyPrimary
                    )
                )

                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = cardSurfaceColor,
                    shadowElevation = 20.dp,
                    border = BorderStroke(1.8.dp, cardBorderBrush),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 390.dp)
                        .clickable(
                            interactionSource = cardInteraction,
                            indication = null,
                            onClick = {}
                        )
                        .testTag("card_unread_announcement_envelope")
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        // Üst atmosferik renk geçişi
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(185.dp)
                                .background(
                                    Brush.verticalGradient(
                                        colors = if (isDarkTheme) {
                                            listOf(
                                                Color(0x5514B8A6),
                                                Color(0x28F59E0B),
                                                Color.Transparent
                                            )
                                        } else {
                                            listOf(
                                                Color(0xFFE0F7FA),
                                                Color(0xFFFFF7ED),
                                                Color.Transparent
                                            )
                                        }
                                    )
                                )
                        )

                        // Sağ üst kapatma butonu (minimum 48dp erişilebilir dokunma hedefi)
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 6.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("btn_close_unread_announcements_envelope")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isDarkTheme) Color(0x551E293B) else Color(0xCCF1F5F9),
                                border = BorderStroke(
                                    1.dp,
                                    if (isDarkTheme) BirizDarkCardBorder else BirizBorder
                                ),
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Pencereyi Kapat",
                                        tint = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Spacer(modifier = Modifier.height(4.dp))

                            // Üst Dikkat Çekici Rozet Satırı: "YENİ 3 DUYURU" + Anket/Güncelleme rozetleri
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFFEF4444),
                                    shadowElevation = 4.dp
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Campaign,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = spotlightState.badgeLabel,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Black,
                                            letterSpacing = 0.6.sp,
                                            color = Color.White
                                        )
                                    }
                                }

                                if (spotlightState.hasPollInUnread) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isDarkTheme) Color(0x3510B981) else Color(0xFFDCFCE7),
                                        border = BorderStroke(1.dp, Color(0xFF10B981))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Poll,
                                                contentDescription = null,
                                                tint = if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857),
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "Anketli",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857)
                                            )
                                        }
                                    }
                                } else if (spotlightState.hasEditedInUnread) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isDarkTheme) Color(0x35F97316) else Color(0xFFFFEDD5),
                                        border = BorderStroke(1.dp, Color(0xFFF97316))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = null,
                                                tint = if (isDarkTheme) Color(0xFFFDBA74) else Color(0xFFC2410C),
                                                modifier = Modifier.size(11.dp)
                                            )
                                            Text(
                                                text = "Güncellendi",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isDarkTheme) Color(0xFFFDBA74) else Color(0xFFC2410C)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // CANLI ANİMASYONLU MEKTUP ZARFI (Tıklanabilir — doğrudan duyurulara götürür)
                            AnimatedAnnouncementEnvelopeArtwork(
                                unreadCount = spotlightState.unreadCount,
                                isDarkTheme = isDarkTheme,
                                onClick = onOpenAnnouncements,
                                modifier = Modifier
                                    .size(width = 188.dp, height = 148.dp)
                                    .testTag("envelope_unread_announcement_art")
                            )

                            Spacer(modifier = Modifier.height(8.dp))

                            // Ana Başlık
                            Text(
                                text = spotlightState.headlineText,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                                textAlign = TextAlign.Center,
                                lineHeight = 23.sp
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = if (studentName.isNotBlank()) {
                                    "$studentName için önemli sınıf duyurusunu incelemek üzere zarfa dokunun."
                                } else {
                                    "Önemli sınıf duyurusunu incelemek için zarfa dokunun."
                                },
                                fontSize = 12.sp,
                                color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                                textAlign = TextAlign.Center,
                                lineHeight = 16.5.sp
                            )

                            // En Güncel Okunmamış Duyuru Önizleme Kartı
                            val latest = spotlightState.latestUnread
                            if (latest != null) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Surface(
                                    onClick = onOpenAnnouncements,
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isDarkTheme) Color(0xFF132645) else Color(0xFFF8FAFC),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isDarkTheme) Color(0x552DD4BF) else Color(0xFFCBD5E1)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 11.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = teacherName.ifBlank { "Sınıf Öğretmeni" },
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isDarkTheme) BirizTurquoise else Color(0xFF0369A1),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = CommunicationPersistenceHelper.formatDateTime(
                                                    if (latest.isEdited && latest.updatedAt > 0L) latest.updatedAt else latest.createdAt
                                                ),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(4.dp))

                                        Text(
                                            text = latest.title,
                                            fontSize = 13.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )

                                        if (latest.content.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = latest.content,
                                                fontSize = 11.5.sp,
                                                color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                lineHeight = 15.5.sp
                                            )
                                        }

                                        if (spotlightState.unreadCount > 1) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (isDarkTheme) Color(0x30F59E0B) else Color(0xFFFEF3C7)
                                            ) {
                                                Text(
                                                    text = "+${spotlightState.unreadCount - 1} okunmamış duyuru daha bekliyor",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Ana Eylem Butonu (Veli Duyurular Ekranına Git)
                            Button(
                                onClick = onOpenAnnouncements,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                    contentColor = if (isDarkTheme) BirizNavyDark else Color.White
                                ),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("btn_open_unread_announcements_envelope")
                            ) {
                                Text(
                                    text = spotlightState.ctaLabel,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            // İkincil Eylem: Şimdilik Kapat (Bir sonraki açılışta okunmadıysa tekrar gelir)
                            TextButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("btn_dismiss_unread_announcements_envelope")
                            ) {
                                Text(
                                    text = "Şimdi Değil",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Özel vektör Canvas animasyonlu mektup zarfı:
 * - Açılan üst zarf kapağı ve içinden yükselen duyuru kağıdı
 * - Yumuşak süzülme (levitation) ve nefes alan halka dalgaları
 * - Parıldayan yıldız ışıltıları ve sağ üst köşede atan okunmamış sayı rozeti
 */
@Composable
private fun AnimatedAnnouncementEnvelopeArtwork(
    unreadCount: Int,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 1. Açılış koreografisi: kapak açılır -> mektup kağıdı yükselir
    val flapOpenAnim = remember { Animatable(0f) }
    val letterRiseAnim = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        delay(180L)
        launch {
            flapOpenAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        delay(120L)
        launch {
            letterRiseAnim.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessVeryLow
                )
            )
        }
    }

    // 2. Sürekli yaşayan animasyonlar: süzülme, hafif zarf sallanması, halka dalgaları ve rozet nabzı
    val infiniteTransition = rememberInfiniteTransition(label = "envelope_spotlight_motion")

    val floatOffsetDp by infiniteTransition.animateFloat(
        initialValue = -4.5f,
        targetValue = 4.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_y"
    )

    val gentleTiltDeg by infiniteTransition.animateFloat(
        initialValue = -2.4f,
        targetValue = 2.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tilt_deg"
    )

    val pulseRingProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse_ring"
    )

    val badgePulseScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.11f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "badge_scale"
    )

    val sparklePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sparkle_phase"
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                role = Role.Button,
                onClickLabel = "Duyuruları aç",
                onClick = onClick
            )
            .semantics {
                contentDescription = "$unreadCount okunmamış duyuru zarfı. Duyuruları görmek için dokunun."
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationY = floatOffsetDp.dp.toPx()
                    rotationZ = gentleTiltDeg
                }
        ) {
            val w = size.width
            val h = size.height
            val center = Offset(w * 0.5f, h * 0.56f)

            // A) Nefes alan arka plan halka dalgaları
            val maxRingRadius = w * 0.46f
            val ring1 = pulseRingProgress
            val ring2 = (pulseRingProgress + 0.5f) % 1f
            drawCircle(
                color = BirizTurquoise.copy(alpha = (1f - ring1) * 0.28f),
                radius = maxRingRadius * (0.45f + 0.55f * ring1),
                center = center,
                style = Stroke(width = 2.5.dp.toPx())
            )
            drawCircle(
                color = BirizAmber.copy(alpha = (1f - ring2) * 0.24f),
                radius = maxRingRadius * (0.45f + 0.55f * ring2),
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )

            // Yumuşak ışıltı küresi
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        if (isDarkTheme) Color(0x452DD4BF) else Color(0x4038BDF8),
                        Color.Transparent
                    ),
                    center = center,
                    radius = w * 0.44f
                ),
                radius = w * 0.44f,
                center = center
            )

            // Zarf ölçüleri (DrawScope boyutuna orantılı)
            val envWidth = w * 0.68f
            val envHeight = h * 0.50f
            val envLeft = (w - envWidth) * 0.5f
            val envTop = h * 0.42f
            val envRight = envLeft + envWidth
            val envBottom = envTop + envHeight
            val cornerPx = 11.dp.toPx()
            val flapOpen = flapOpenAnim.value.coerceIn(0f, 1.15f)
            val letterRise = letterRiseAnim.value.coerceIn(0f, 1.15f)

            // B) Zarf alt zemin gölgesi
            drawOval(
                color = Color.Black.copy(alpha = if (isDarkTheme) 0.36f else 0.14f),
                topLeft = Offset(envLeft + envWidth * 0.08f, envBottom + 4.dp.toPx()),
                size = Size(envWidth * 0.84f, 9.dp.toPx())
            )

            // C) Açık üst kapak (açıldıkça mektubun arkasına doğru yukarı kalkar)
            val flapPeakClosedY = envTop + envHeight * 0.52f
            val flapPeakOpenY = envTop - envHeight * 0.42f
            val currentFlapTipY = flapPeakClosedY + (flapPeakOpenY - flapPeakClosedY) * flapOpen

            if (flapOpen > 0.48f) {
                val openFlapPath = Path().apply {
                    moveTo(envLeft + 3.dp.toPx(), envTop + 2.dp.toPx())
                    lineTo(w * 0.5f, currentFlapTipY)
                    lineTo(envRight - 3.dp.toPx(), envTop + 2.dp.toPx())
                    close()
                }
                drawPath(
                    path = openFlapPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFDE68A), Color(0xFFF59E0B)),
                        startY = currentFlapTipY,
                        endY = envTop
                    )
                )
            }

            // D) Zarfın arka iç duvarı
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFD97706), Color(0xFFB45309)),
                    startY = envTop,
                    endY = envBottom
                ),
                topLeft = Offset(envLeft, envTop),
                size = Size(envWidth, envHeight),
                cornerRadius = CornerRadius(cornerPx, cornerPx)
            )

            // E) Zarfın içinden yukarı yükselen beyaz duyuru mektubu
            val letterWidth = envWidth * 0.82f
            val letterHeight = envHeight * 0.86f
            val letterLeft = (w - letterWidth) * 0.5f
            val letterHiddenTop = envTop + envHeight * 0.10f
            val letterShownTop = envTop - envHeight * 0.34f
            val letterTop = letterHiddenTop + (letterShownTop - letterHiddenTop) * letterRise

            drawRoundRect(
                color = Color.Black.copy(alpha = 0.08f),
                topLeft = Offset(letterLeft + 1.5.dp.toPx(), letterTop + 2.dp.toPx()),
                size = Size(letterWidth, letterHeight),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
            )
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White, Color(0xFFF8FAFC)),
                    startY = letterTop,
                    endY = letterTop + letterHeight
                ),
                topLeft = Offset(letterLeft, letterTop),
                size = Size(letterWidth, letterHeight),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
            )
            // Mektup üstündeki turkuaz/lacivert vurgu şeridi ve metin çizgileri
            val headerBarPad = 9.dp.toPx()
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(BirizNavyPrimary, BirizTurquoise)),
                topLeft = Offset(letterLeft + headerBarPad, letterTop + 8.dp.toPx()),
                size = Size(letterWidth * 0.44f, 5.dp.toPx()),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            drawCircle(
                color = BirizAmber,
                radius = 4.dp.toPx(),
                center = Offset(letterLeft + letterWidth - headerBarPad - 4.dp.toPx(), letterTop + 10.5.dp.toPx())
            )
            val lineStartX = letterLeft + headerBarPad
            val lineStroke = 2.6.dp.toPx()
            drawLine(
                color = Color(0xFF94A3B8),
                start = Offset(lineStartX, letterTop + 20.dp.toPx()),
                end = Offset(letterLeft + letterWidth - headerBarPad, letterTop + 20.dp.toPx()),
                strokeWidth = lineStroke,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color(0xFFCBD5E1),
                start = Offset(lineStartX, letterTop + 27.dp.toPx()),
                end = Offset(letterLeft + letterWidth * 0.72f, letterTop + 27.dp.toPx()),
                strokeWidth = lineStroke,
                cap = StrokeCap.Round
            )

            // F) Zarfın ön yan ve alt katlama yüzeyleri (mektubun alt yarısını zarf cebinde sarar)
            val leftFoldPath = Path().apply {
                moveTo(envLeft, envTop + cornerPx * 0.5f)
                lineTo(w * 0.5f, envTop + envHeight * 0.58f)
                lineTo(envLeft, envBottom - cornerPx * 0.4f)
                close()
            }
            drawPath(
                path = leftFoldPath,
                color = Color(0xFFFDE68A)
            )

            val rightFoldPath = Path().apply {
                moveTo(envRight, envTop + cornerPx * 0.5f)
                lineTo(w * 0.5f, envTop + envHeight * 0.58f)
                lineTo(envRight, envBottom - cornerPx * 0.4f)
                close()
            }
            drawPath(
                path = rightFoldPath,
                color = Color(0xFFFCD34D)
            )

            val bottomFoldPath = Path().apply {
                moveTo(envLeft + 2.dp.toPx(), envBottom)
                lineTo(w * 0.5f, envTop + envHeight * 0.44f)
                lineTo(envRight - 2.dp.toPx(), envBottom)
                close()
            }
            drawPath(
                path = bottomFoldPath,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFFFEF3C7), Color(0xFFF59E0B)),
                    startY = envTop + envHeight * 0.44f,
                    endY = envBottom
                )
            )

            // Zarf dış çerçeve çizgisi (temiz, keskin bitiş)
            drawRoundRect(
                color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFD97706),
                topLeft = Offset(envLeft, envTop),
                size = Size(envWidth, envHeight),
                cornerRadius = CornerRadius(cornerPx, cornerPx),
                style = Stroke(width = 1.6.dp.toPx())
            )

            // Kapak henüz açılmadıysa ön yüzde kapalı üçgen kapak çiz
            if (flapOpen <= 0.48f) {
                val closedFlapPath = Path().apply {
                    moveTo(envLeft + 2.dp.toPx(), envTop + 2.dp.toPx())
                    lineTo(w * 0.5f, currentFlapTipY)
                    lineTo(envRight - 2.dp.toPx(), envTop + 2.dp.toPx())
                    close()
                }
                drawPath(
                    path = closedFlapPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(Color(0xFFFEF3C7), Color(0xFFFBBF24)),
                        startY = envTop,
                        endY = currentFlapTipY
                    )
                )
            }

            // G) Zarfın ön ortasındaki zarif mühür (Lacivert + Turkuaz halka + altın nokta)
            val sealCenter = Offset(w * 0.5f, envTop + envHeight * 0.66f)
            drawCircle(
                color = Color.Black.copy(alpha = 0.14f),
                radius = 12.dp.toPx(),
                center = Offset(sealCenter.x, sealCenter.y + 1.5.dp.toPx())
            )
            drawCircle(
                brush = Brush.linearGradient(listOf(BirizNavyPrimary, BirizNavyLight)),
                radius = 11.5.dp.toPx(),
                center = sealCenter
            )
            drawCircle(
                color = BirizTurquoise,
                radius = 8.5.dp.toPx(),
                center = sealCenter,
                style = Stroke(width = 1.4.dp.toPx())
            )
            drawFourPointSparkle(
                center = sealCenter,
                outerRadius = 4.8.dp.toPx(),
                color = Color(0xFFFDE68A)
            )

            // H) Zarf çevresinde parıldayan 3 yıldız ışıltısı
            val s1Scale = 0.72f + 0.28f * sin(sparklePhase)
            val s2Scale = 0.72f + 0.28f * cos(sparklePhase + 1.1f)
            val s3Scale = 0.72f + 0.28f * sin(sparklePhase + 2.3f)

            drawFourPointSparkle(
                center = Offset(w * 0.16f, h * 0.26f),
                outerRadius = 7.5.dp.toPx() * s1Scale,
                color = BirizAmber
            )
            drawFourPointSparkle(
                center = Offset(w * 0.85f, h * 0.72f),
                outerRadius = 6.dp.toPx() * s2Scale,
                color = BirizTurquoise
            )
            drawFourPointSparkle(
                center = Offset(w * 0.14f, h * 0.76f),
                outerRadius = 5.dp.toPx() * s3Scale,
                color = Color(0xFFFB7185)
            )
        }

        // Sağ üst köşede canlı nabız atan sayı rozeti ("1", "3", "9+")
        Surface(
            shape = CircleShape,
            color = Color(0xFFEF4444),
            border = BorderStroke(2.5.dp, if (isDarkTheme) Color(0xFF0E1B33) else Color.White),
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = (-14).dp, y = 12.dp)
                .scale(badgePulseScale)
                .size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = if (unreadCount > 9) "9+" else unreadCount.toString(),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White
                )
            }
        }
    }
}

private fun DrawScope.drawFourPointSparkle(
    center: Offset,
    outerRadius: Float,
    color: Color
) {
    val inner = outerRadius * 0.34f
    val path = Path().apply {
        moveTo(center.x, center.y - outerRadius)
        lineTo(center.x + inner, center.y - inner)
        lineTo(center.x + outerRadius, center.y)
        lineTo(center.x + inner, center.y + inner)
        lineTo(center.x, center.y + outerRadius)
        lineTo(center.x - inner, center.y + inner)
        lineTo(center.x - outerRadius, center.y)
        lineTo(center.x - inner, center.y - inner)
        close()
    }
    drawPath(path = path, color = color)
}
