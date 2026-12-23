package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyLight
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizSuccess
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.util.ScheduleDayPhase
import com.example.util.ScheduleNowNextSnapshot
import com.example.util.ScheduleSlotPreview

data class TeacherShortcutItem(
    val title: String,
    val icon: ImageVector,
    val accentColor: Color,
    val testTag: String,
    val badgeCount: Int = 0,
    val onClick: () -> Unit
)

@Composable
fun TeacherHomeHeroCard(
    gradeLabel: String,
    locationHeader: String,
    schoolName: String,
    totalStudents: Int,
    girlsCount: Int,
    boysCount: Int,
    linkedStudentsCount: Int,
    activeOnlineParentsCount: Int,
    unreadParentMessagesCount: Int,
    announcementsCount: Int,
    isBarometerListening: Boolean,
    isDarkTheme: Boolean,
    onOpenClassList: () -> Unit,
    onOpenAddStudent: () -> Unit,
    onOpenCommunication: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenSilenceBarometer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "hero_live_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    val heroGradient = if (isDarkTheme) {
        listOf(Color(0xFF0A1730), Color(0xFF102447), Color(0xFF0C3B4E))
    } else {
        listOf(Color(0xFF0E2344), BirizNavyPrimary, Color(0xFF0F4C5C))
    }

    val linkedPercent = if (totalStudents > 0) {
        ((linkedStudentsCount * 100) / totalStudents).coerceIn(0, 100)
    } else 0

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (isDarkTheme) Color(0xFF0A1730) else BirizNavyPrimary,
        shadowElevation = if (isDarkTheme) 0.dp else 8.dp,
        border = BorderStroke(
            1.dp,
            if (isDarkTheme) BirizTurquoise.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.16f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("teacher_home_hero_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(heroGradient))
                .drawBehind {
                    // Subtle top-right turquoise ambient glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                BirizTurquoise.copy(alpha = 0.24f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.92f, size.height * 0.12f),
                            radius = size.width * 0.55f
                        ),
                        radius = size.width * 0.55f,
                        center = Offset(size.width * 0.92f, size.height * 0.12f)
                    )
                    // Warm bottom-left subtle accent glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                BirizAmber.copy(alpha = 0.12f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.08f, size.height * 0.95f),
                            radius = size.width * 0.45f
                        ),
                        radius = size.width * 0.45f,
                        center = Offset(size.width * 0.08f, size.height * 0.95f)
                    )
                }
                .padding(horizontal = 14.dp, vertical = 13.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Satır 1: Şube Rozeti + Konum & Canlı Veli Durumu
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = BirizTurquoise.copy(alpha = 0.20f),
                            border = BorderStroke(1.dp, BirizTurquoise.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.School,
                                    contentDescription = null,
                                    tint = Color(0xFF5EEAD4),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = gradeLabel,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF99F6E4)
                                )
                            }
                        }

                        if (locationHeader.isNotBlank()) {
                            Text(
                                text = locationHeader,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    val hasOnline = activeOnlineParentsCount > 0
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (hasOnline) Color(0x3310B981) else Color.White.copy(alpha = 0.11f),
                        border = BorderStroke(
                            1.dp,
                            if (hasOnline) Color(0xFF34D399).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.22f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (hasOnline) Color(0xFF34D399).copy(alpha = pulseAlpha)
                                        else Color.White.copy(alpha = 0.55f)
                                    )
                            )
                            Text(
                                text = if (hasOnline) {
                                    "$activeOnlineParentsCount Veli Aktif"
                                } else {
                                    "$linkedStudentsCount/$totalStudents Bağlı"
                                },
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (hasOnline) Color(0xFFA7F3D0) else Color.White.copy(alpha = 0.90f)
                            )
                        }
                    }
                }

                // Satır 2: Okul Başlığı
                Text(
                    text = schoolName.ifBlank { "Sınıf Yönetim Paneli" },
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.2).sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Satır 3: Bütünleşik Frosted Glass İstatistik Şeridi
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HeroGlassMetricCell(
                            label = "Öğrenci",
                            value = "$totalStudents",
                            subDetail = "${girlsCount}K · ${boysCount}E",
                            accent = Color(0xFF7DD3FC),
                            onClick = onOpenClassList,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .padding(vertical = 10.dp)
                                .background(Color.White.copy(alpha = 0.14f))
                        )
                        HeroGlassMetricCell(
                            label = "Veli",
                            value = "$linkedStudentsCount/$totalStudents",
                            subDetail = "%$linkedPercent",
                            accent = Color(0xFF6EE7B7),
                            onClick = onOpenClassList,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .padding(vertical = 10.dp)
                                .background(Color.White.copy(alpha = 0.14f))
                        )
                        HeroGlassMetricCell(
                            label = "İletişim",
                            value = if (unreadParentMessagesCount > 0) "$unreadParentMessagesCount Yeni" else "$announcementsCount",
                            subDetail = if (unreadParentMessagesCount > 0) "Mesaj" else "Duyuru",
                            accent = if (unreadParentMessagesCount > 0) Color(0xFFFBBF24) else Color(0xFFC4B5FD),
                            onClick = onOpenCommunication,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Satır 4: Hızlı Aksiyon Barı + Zamanlayıcı & Sessizlik Sayacı Simgeleri
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onOpenClassList,
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BirizTurquoise,
                            contentColor = BirizNavyDark
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("teacher_home_btn_class_list")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Sınıf Listesi",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenAddStudent,
                        shape = RoundedCornerShape(13.dp),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.34f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White.copy(alpha = 0.11f),
                            contentColor = Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("teacher_home_btn_add_student")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAddAlt1,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Öğrenci Ekle",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Akıllı Zamanlayıcı (Salt Simge)
                    Surface(
                        onClick = onOpenTimer,
                        shape = RoundedCornerShape(13.dp),
                        color = Color(0xFF2563EB).copy(alpha = 0.38f),
                        border = BorderStroke(1.dp, Color(0xFF93C5FD).copy(alpha = 0.65f)),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("teacher_bento_timer")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = "Akıllı Zamanlayıcı",
                                tint = Color(0xFFE0F2FE),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    // Sessizlik Barometresi (Salt Simge — Zamanlayıcının hemen yanında)
                    Surface(
                        onClick = onOpenSilenceBarometer,
                        shape = RoundedCornerShape(13.dp),
                        color = if (isBarometerListening) {
                            Color(0xFF10B981).copy(alpha = 0.42f)
                        } else {
                            Color(0xFF059669).copy(alpha = 0.32f)
                        },
                        border = BorderStroke(
                            width = if (isBarometerListening) 1.5.dp else 1.dp,
                            color = if (isBarometerListening) {
                                Color(0xFF6EE7B7)
                            } else {
                                Color(0xFF6EE7B7).copy(alpha = 0.55f)
                            }
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("teacher_home_silence_barometer_card")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "Sessizlik Barometresi",
                                tint = if (isBarometerListening) Color.White else Color(0xFFD1FAE5),
                                modifier = Modifier.size(22.dp)
                            )
                            if (isBarometerListening) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(6.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF34D399).copy(alpha = pulseAlpha))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroGlassMetricCell(
    label: String,
    value: String,
    subDetail: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.White.copy(alpha = 0.68f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(1.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subDetail.isNotBlank()) {
                Text(
                    text = subDetail,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun TeacherLiveScheduleCard(
    snapshot: ScheduleNowNextSnapshot,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "schedule_live_pulse")
    val liveDotAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_dot_alpha"
    )

    val isLiveNow = snapshot.phase == ScheduleDayPhase.IN_LESSON ||
        snapshot.phase == ScheduleDayPhase.IN_RECESS ||
        snapshot.phase == ScheduleDayPhase.IN_LUNCH

    val statusColor = when (snapshot.phase) {
        ScheduleDayPhase.IN_LESSON -> BirizSuccess
        ScheduleDayPhase.IN_RECESS -> BirizAmber
        ScheduleDayPhase.IN_LUNCH -> BirizTurquoise
        ScheduleDayPhase.BEFORE_SCHOOL -> Color(0xFF0284C7)
        else -> if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
    }

    val surfaceColor = if (isDarkTheme) Color(0xFF101C34) else Color.White
    val borderColor = if (isLiveNow) {
        statusColor.copy(alpha = if (isDarkTheme) 0.45f else 0.32f)
    } else {
        if (isDarkTheme) Color.White.copy(alpha = 0.10f) else Color(0xFFE2E8F0)
    }
    val dividerColor = if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color(0xFFE2E8F0)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = surfaceColor,
        shadowElevation = if (isDarkTheme) 0.dp else 3.dp,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag("teacher_home_schedule_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Üst Durum Şeridi
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 13.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = statusColor.copy(alpha = if (isDarkTheme) 0.22f else 0.12f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.5.dp)
                                    .clip(CircleShape)
                                    .background(statusColor.copy(alpha = if (isLiveNow) liveDotAlpha else 0.85f))
                            )
                            Text(
                                text = snapshot.statusBadge,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.4.sp,
                                color = if (isDarkTheme && !isLiveNow) BirizDarkTextSecondary else statusColor,
                                maxLines = 1
                            )
                        }
                    }

                    Text(
                        text = snapshot.dayLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Ders Programı",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) BirizTurquoise else BirizNavyLight
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = if (isDarkTheme) BirizTurquoise else BirizNavyLight,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            HorizontalDivider(thickness = 0.8.dp, color = dividerColor)

            val currentSlot = snapshot.currentSlot
            if (currentSlot != null) {
                // Kompakt 2 Sütunlu "Şimdiki Ders | Sonraki Ders" Düzeni
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .padding(horizontal = 13.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScheduleSlotColumn(
                        slot = currentSlot,
                        isPrimary = true,
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier.weight(1.12f)
                    )

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(dividerColor)
                    )

                    val nextSlot = snapshot.nextSlot
                    if (nextSlot != null) {
                        ScheduleSlotColumn(
                            slot = nextSlot,
                            isPrimary = false,
                            isDarkTheme = isDarkTheme,
                            modifier = Modifier.weight(0.95f)
                        )
                    } else {
                        Column(
                            modifier = Modifier.weight(0.95f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "SONRAKİ",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp,
                                color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
                            )
                            Text(
                                text = "Gün Sonu",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                            )
                        }
                    }
                }
            } else {
                // Ders Dışı / Hafta Sonu / Boş Durum Kompakt Özeti
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 13.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(11.dp),
                        color = (if (isDarkTheme) BirizTurquoise else BirizNavyPrimary).copy(alpha = 0.12f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = snapshot.summaryTitle ?: "Ders Programı",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!snapshot.summarySubtitle.isNullOrBlank()) {
                            Text(
                                text = snapshot.summarySubtitle,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleSlotColumn(
    slot: ScheduleSlotPreview,
    isPrimary: Boolean,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val parsedAccent = parseHexColorOrDefault(
        hex = slot.accentHex,
        fallback = if (isPrimary) BirizTurquoise else BirizNavyPrimary
    )
    val displayAccent = if (isDarkTheme && parsedAccent == BirizNavyPrimary) {
        BirizTurquoise
    } else {
        parsedAccent
    }

    Row(
        modifier = modifier.height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isPrimary) {
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .fillMaxHeight()
                    .padding(vertical = 2.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(displayAccent)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = slot.label,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp,
                color = if (isPrimary) displayAccent else if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = slot.title,
                fontSize = if (isPrimary) 13.5.sp else 13.sp,
                fontWeight = if (isPrimary) FontWeight.ExtraBold else FontWeight.Bold,
                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted,
                    modifier = Modifier.size(11.5.dp)
                )
                Text(
                    text = slot.timeRange,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (slot.remainingMinutes != null) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = displayAccent.copy(alpha = if (isDarkTheme) 0.24f else 0.13f)
                    ) {
                        Text(
                            text = "${slot.remainingMinutes} dk",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = displayAccent,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }

            if (slot.progress != null) {
                Spacer(modifier = Modifier.height(3.dp))
                LinearProgressIndicator(
                    progress = { slot.progress.coerceIn(0f, 1f) },
                    color = displayAccent,
                    trackColor = if (isDarkTheme) Color.White.copy(alpha = 0.10f) else displayAccent.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.5.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
        }
    }
}

@Composable
fun TeacherHomeSectionLabel(
    title: String,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.9.sp,
            color = if (isDarkTheme) BirizDarkTextMuted else Color(0xFF475569)
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 0.8.dp,
            color = if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color(0xFFD8E1EC)
        )
    }
}

@Composable
fun TeacherShortcutGridSection(
    sectionTitle: String,
    items: List<TeacherShortcutItem>,
    columns: Int,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val safeColumns = columns.coerceAtLeast(2)
    val rows = items.chunked(safeColumns)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        TeacherHomeSectionLabel(
            title = sectionTitle,
            isDarkTheme = isDarkTheme
        )

        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                rowItems.forEach { item ->
                    TeacherShortcutTile(
                        item = item,
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier.weight(1f)
                    )
                }
                val emptySlots = safeColumns - rowItems.size
                repeat(emptySlots) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun TeacherShortcutTile(
    item: TeacherShortcutItem,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val cardBg = if (isDarkTheme) Color(0xFF101C34) else Color.White
    val cardBorder = if (isDarkTheme) {
        Color.White.copy(alpha = 0.09f)
    } else {
        Color(0xFFE2E8F0)
    }
    val iconContainerBrush = Brush.linearGradient(
        if (isDarkTheme) {
            listOf(
                item.accentColor.copy(alpha = 0.28f),
                item.accentColor.copy(alpha = 0.14f)
            )
        } else {
            listOf(
                item.accentColor.copy(alpha = 0.16f),
                item.accentColor.copy(alpha = 0.08f)
            )
        }
    )
    val iconTint = if (isDarkTheme) {
        Color.White.copy(alpha = 0.94f)
    } else {
        item.accentColor
    }

    Surface(
        onClick = item.onClick,
        shape = RoundedCornerShape(17.dp),
        color = cardBg,
        shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
        border = BorderStroke(1.dp, cardBorder),
        modifier = modifier
            .heightIn(min = 96.dp)
            .testTag(item.testTag)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 12.dp)
        ) {
            if (item.badgeCount > 0) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFFEF4444),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-4).dp)
                ) {
                    Text(
                        text = if (item.badgeCount > 99) "99+" else "${item.badgeCount}",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.5.dp, vertical = 1.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(iconContainerBrush),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Text(
                    text = item.title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = 14.5.sp,
                    textAlign = TextAlign.Center,
                    color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun parseHexColorOrDefault(hex: String?, fallback: Color): Color {
    if (hex.isNullOrBlank()) return fallback
    return try {
        Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
        fallback
    }
}
