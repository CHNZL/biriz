package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ClassRoom
import com.example.data.model.ScheduleConfig
import com.example.data.model.ScheduleLesson
import com.example.data.model.ScheduleTimelineItem
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkSurfaceGlass
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.util.ExcelPdfHelper
import com.example.util.ScheduleHelper
import com.example.util.SchedulePersistenceHelper
import com.example.util.TurkishTextHelper

@Composable
fun ScheduleSubScreen(
    classRoom: ClassRoom,
    scheduleConfig: ScheduleConfig,
    scheduleLessons: List<ScheduleLesson>,
    isSettingsActive: Boolean,
    activeDay: String,
    isDarkTheme: Boolean,
    onSaveConfig: (ScheduleConfig) -> Unit,
    onSaveLesson: (ScheduleLesson) -> Unit,
    onToggleSettingsView: (Boolean) -> Unit,
    onSelectDay: (String) -> Unit
) {
    val context = LocalContext.current

    if (isSettingsActive) {
        ScheduleSettingsScreen(
            classRoom = classRoom,
            currentConfig = scheduleConfig,
            isDarkTheme = isDarkTheme,
            onBackToTable = { onToggleSettingsView(false) },
            onApplyConfig = { newConfig ->
                SchedulePersistenceHelper.saveScheduleConfig(context, classRoom.id, newConfig)
                onSaveConfig(newConfig)
                onToggleSettingsView(false)
            }
        )
    } else {
        ScheduleTableScreen(
            classRoom = classRoom,
            config = scheduleConfig,
            lessons = scheduleLessons,
            activeDay = activeDay,
            isDarkTheme = isDarkTheme,
            onOpenSettings = { onToggleSettingsView(true) },
            onSelectDay = { day ->
                SchedulePersistenceHelper.saveActiveDay(context, classRoom.id, day)
                onSelectDay(day)
            },
            onSaveLesson = { lesson ->
                val upperSubjectName = TurkishTextHelper.toTurkishUpperCase(lesson.subjectName.trim()).ifEmpty { "DERS" }
                val normalizedLesson = lesson.copy(subjectName = upperSubjectName, colorTheme = lesson.colorTheme)
                val updatedLessons = scheduleLessons.toMutableList()
                val idx = updatedLessons.indexOfFirst { it.dayOfWeek == normalizedLesson.dayOfWeek && it.lessonIndex == normalizedLesson.lessonIndex }
                if (idx >= 0) {
                    updatedLessons[idx] = normalizedLesson
                } else {
                    updatedLessons.add(normalizedLesson)
                }
                for (i in 0 until updatedLessons.size) {
                    val item = updatedLessons[i]
                    if (TurkishTextHelper.toTurkishUpperCase(item.subjectName.trim()) == upperSubjectName) {
                        updatedLessons[i] = item.copy(subjectName = upperSubjectName, colorTheme = normalizedLesson.colorTheme)
                    }
                }
                SchedulePersistenceHelper.saveScheduleLessons(context, classRoom.id, updatedLessons)
                onSaveLesson(normalizedLesson)
            }
        )
    }
}

// ==============================================================================
// DERS PROGRAMI TABLOSU
// ==============================================================================

@Composable
fun ScheduleTableScreen(
    classRoom: ClassRoom,
    config: ScheduleConfig,
    lessons: List<ScheduleLesson>,
    activeDay: String,
    isDarkTheme: Boolean,
    onOpenSettings: () -> Unit,
    onSelectDay: (String) -> Unit,
    onSaveLesson: (ScheduleLesson) -> Unit
) {
    val context = LocalContext.current
    var editingLessonSlot by remember { mutableStateOf<ScheduleTimelineItem.LessonSlot?>(null) }
    var isShareMenuOpen by remember { mutableStateOf(false) }

    val currentDayLessons = remember(lessons, activeDay) {
        lessons.filter { ScheduleHelper.isSameScheduleDay(it.dayOfWeek, activeDay) }
    }

    val timelineItems = remember(config, currentDayLessons, activeDay) {
        ScheduleHelper.calculateTimeline(config, currentDayLessons, activeDay)
    }
    val activeDayOverrideDesc = remember(config, activeDay) {
        ScheduleHelper.describeDayOverride(config, activeDay)
    }

    var tickerTime by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(5000L)
            tickerTime++
        }
    }

    val liveStatus = remember(config, lessons, tickerTime) {
        ScheduleHelper.calculateLiveScheduleStatus(config, lessons)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // --- 1. LUMINOUS OCEAN-TEAL HERO STUDIO HEADER + GÜN SEÇİCİ ---
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.Transparent,
                shadowElevation = if (isDarkTheme) 0.dp else 8.dp,
                border = BorderStroke(
                    1.dp,
                    if (isDarkTheme) BirizTurquoise.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.16f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CommDesignTokens.heroGradient(isDarkTheme))
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(135.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .size(86.dp)
                            .clip(CircleShape)
                            .background(BirizTurquoise.copy(alpha = 0.14f))
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Üst Satır: Canlı Durum Kartı + Ayarlar & Paylaş 48dp İkonları
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val liveDotColor = when (liveStatus.iconType) {
                                "LESSON" -> Color(0xFF34D399)
                                "RECESS", "LUNCH" -> Color(0xFFFBBF24)
                                else -> Color(0xFF7DD3FC)
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.13f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("schedule_live_status_banner")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 11.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(liveDotColor)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = liveStatus.title,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = liveStatus.subtitle,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = Color.White.copy(alpha = 0.80f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            CommIconActionButton(
                                icon = Icons.Default.Settings,
                                contentDescription = "Program Ayarları",
                                onClick = onOpenSettings,
                                containerColor = Color.White.copy(alpha = 0.16f),
                                tint = Color.White,
                                modifier = Modifier.testTag("btn_schedule_settings_top")
                            )

                            Box {
                                CommIconActionButton(
                                    icon = Icons.Default.Share,
                                    contentDescription = "Paylaş",
                                    onClick = { isShareMenuOpen = true },
                                    containerColor = BirizTurquoise.copy(alpha = 0.32f),
                                    tint = Color.White,
                                    modifier = Modifier.testTag("schedule_share_button")
                                )

                                DropdownMenu(
                                    expanded = isShareMenuOpen,
                                    onDismissRequest = { isShareMenuOpen = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("📋 WhatsApp / SMS Metni Kopyala", fontSize = 12.5.sp) },
                                        onClick = {
                                            isShareMenuOpen = false
                                            val shareText = ExcelPdfHelper.generateWeeklyScheduleShareText(classRoom, config, lessons)
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(ClipData.newPlainText("Haftalık Ders Programı", shareText))
                                            Toast.makeText(context, "Ders programı panoya kopyalandı! 📋", Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("📊 Excel (.xlsx) İndir / Paylaş", fontSize = 12.5.sp) },
                                        onClick = {
                                            isShareMenuOpen = false
                                            try {
                                                val uri = ExcelPdfHelper.exportWeeklyScheduleExcel(context, classRoom, config, lessons)
                                                ExcelPdfHelper.shareFile(
                                                    context = context,
                                                    uri = uri,
                                                    mimeType = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                                    chooserTitle = "Haftalık Ders Programı Excel Dosyasını Paylaş"
                                                )
                                            } catch (e: Exception) {
                                                Toast.makeText(context, "Hata: ${e.message}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("🖨️ PDF (A4) İndir / Yazdır", fontSize = 12.5.sp) },
                                        onClick = {
                                            isShareMenuOpen = false
                                            try {
                                                val uri = ExcelPdfHelper.exportWeeklySchedulePdf(
                                                    context = context,
                                                    classRoom = classRoom,
                                                    config = config,
                                                    lessons = lessons
                                                )
                                                ExcelPdfHelper.shareFile(
                                                    context = context,
                                                    uri = uri,
                                                    mimeType = "application/pdf",
                                                    chooserTitle = "Haftalık Ders Programı PDF Dosyasını Paylaş"
                                                )
                                            } catch (e: Exception) {
                                                Toast.makeText(context, "Hata: ${e.message}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        // Frosted 5-Gün Seçici Şeridi (48dp Dokunma Hedefi)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.11f))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ScheduleHelper.DAYS_OF_WEEK.forEach { dayKey ->
                                val isSelected = activeDay == dayKey
                                val hasSpecialTiming = config.hasOverrideForDay(dayKey)
                                Surface(
                                    onClick = { onSelectDay(dayKey) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) BirizTurquoise else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 44.dp)
                                        .testTag("tab_day_$dayKey")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = dayKey,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold,
                                            color = if (isSelected) BirizNavyDark else Color.White.copy(alpha = 0.85f)
                                        )
                                        if (hasSpecialTiming) {
                                            Spacer(modifier = Modifier.width(3.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isSelected) BirizNavyPrimary else Color(0xFFFBBF24))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Seçili gün için özel zamanlama şeridi
        if (activeDayOverrideDesc != null) {
            item {
                val activeDayFullName = ScheduleHelper.DAY_NAMES[activeDay] ?: activeDay
                Surface(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDarkTheme) Color(0x28F59E0B) else Color(0xFFFEF3C7),
                    border = BorderStroke(1.dp, BirizAmber.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("schedule_special_day_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "✨ $activeDayFullName: $activeDayOverrideDesc",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Özel Günü Düzenle",
                            tint = if (isDarkTheme) BirizAmber else Color(0xFFB45309),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // --- 2. DİNAMİK ZAMAN AKIŞI ---
        items(timelineItems) { item ->
            when (item) {
                is ScheduleTimelineItem.LessonSlot -> {
                    val isLive = ScheduleHelper.isLessonLiveForSelectedDay(
                        liveStatus = liveStatus,
                        selectedDay = activeDay,
                        lessonIndex = item.lessonIndex
                    )
                    LessonSlotCard(
                        slot = item,
                        isDark = isDarkTheme,
                        isLiveActive = isLive,
                        remainingMinutes = if (isLive) (liveStatus.remainingMinutes ?: 0) else 0,
                        onEdit = { editingLessonSlot = item }
                    )
                }

                is ScheduleTimelineItem.RecessSlot -> {
                    val isLive = ScheduleHelper.isRecessLiveForSelectedDay(
                        liveStatus = liveStatus,
                        selectedDay = activeDay,
                        recessIndex = item.recessIndex
                    )
                    RecessSlotBanner(
                        slot = item,
                        isDark = isDarkTheme,
                        isLiveActive = isLive,
                        remainingMinutes = if (isLive) (liveStatus.remainingMinutes ?: 0) else 0
                    )
                }

                is ScheduleTimelineItem.LunchBreakSlot -> {
                    val isLive = ScheduleHelper.isLunchLiveForSelectedDay(
                        liveStatus = liveStatus,
                        selectedDay = activeDay
                    )
                    LunchBreakBanner(
                        slot = item,
                        isDark = isDarkTheme,
                        isLiveActive = isLive,
                        remainingMinutes = if (isLive) (liveStatus.remainingMinutes ?: 0) else 0
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(120.dp))
        }
    }

    editingLessonSlot?.let { slot ->
        LessonEditDialog(
            slot = slot,
            dayKey = activeDay,
            isDarkTheme = isDarkTheme,
            onDismiss = { editingLessonSlot = null },
            onSave = { updatedLesson ->
                onSaveLesson(updatedLesson)
                editingLessonSlot = null
            }
        )
    }
}

// ==============================================================================
// TIMELINE BİLEŞENLERİ
// ==============================================================================

@Composable
fun LessonSlotCard(
    slot: ScheduleTimelineItem.LessonSlot,
    isDark: Boolean,
    isLiveActive: Boolean = false,
    remainingMinutes: Int = 0,
    onEdit: () -> Unit
) {
    val lesson = slot.lesson
    val subjectName = TurkishTextHelper.toTurkishUpperCase(lesson?.subjectName ?: "DERS SEÇİLMEDİ")
    val theme = lesson?.colorTheme ?: ScheduleHelper.getColorThemeForSubject(subjectName)

    val themeColors = ScheduleHelper.getColorsForTheme(theme)
    val cardGradient = Brush.horizontalGradient(
        listOf(
            Color(android.graphics.Color.parseColor(themeColors.first)),
            Color(android.graphics.Color.parseColor(themeColors.second))
        )
    )

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isLiveActive) 6.dp else 2.dp),
        border = if (isLiveActive) BorderStroke(2.5.dp, Color(0xFF34D399)) else BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEdit() }
            .testTag("lesson_card_${slot.lessonIndex}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardGradient)
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.09f))
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.White.copy(alpha = 0.22f),
                    modifier = Modifier.padding(end = 10.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "${slot.lessonIndex}. DERS",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                        Text(
                            text = "${slot.startTime}–${slot.endTime}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = subjectName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isLiveActive) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF065F46)
                        ) {
                            Text(
                                text = "● CANLI • $remainingMinutes dk kaldı",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFA7F3D0),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.testTag("btn_edit_lesson_${slot.lessonIndex}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Dersi Düzenle",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RecessSlotBanner(
    slot: ScheduleTimelineItem.RecessSlot,
    isDark: Boolean,
    isLiveActive: Boolean = false,
    remainingMinutes: Int = 0
) {
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = if (isLiveActive) {
            if (isDark) Color(0x55F59E0B) else Color(0xFFFEF3C7)
        } else {
            if (isDark) Color(0x20E67E22) else Color(0xFFFFFBEB)
        },
        border = BorderStroke(
            if (isLiveActive) 1.8.dp else 1.dp,
            if (isLiveActive) Color(0xFFF59E0B) else BirizAmber.copy(alpha = 0.32f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = if (isLiveActive) 7.dp else 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Coffee,
                    contentDescription = null,
                    tint = BirizAmber,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isLiveActive) "Canlı Teneffüs • $remainingMinutes dk" else "Teneffüs (${slot.durationMinutes} dk)",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) Color(0xFFFBBF24) else Color(0xFF92400E)
                )
            }
            Text(
                text = "${slot.startTime} – ${slot.endTime}",
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isDark) BirizDarkTextMuted else BirizTextMuted
            )
        }
    }
}

@Composable
fun LunchBreakBanner(
    slot: ScheduleTimelineItem.LunchBreakSlot,
    isDark: Boolean,
    isLiveActive: Boolean = false,
    remainingMinutes: Int = 0
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isLiveActive) {
            if (isDark) Color(0x4828B8C2) else Color(0xFFBAE6FD)
        } else {
            if (isDark) Color(0x2828B8C2) else Color(0xFFE0F2FE)
        },
        border = BorderStroke(
            if (isLiveActive) 1.8.dp else 1.dp,
            if (isLiveActive) BirizTurquoise else BirizTurquoise.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = if (isLiveActive) 8.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Restaurant,
                    contentDescription = null,
                    tint = BirizTurquoise,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = if (isLiveActive) "Canlı Öğle Arası • $remainingMinutes dk" else "Öğle Arası (${slot.durationMinutes} dk)",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDark) Color.White else BirizNavyPrimary
                )
            }
            Text(
                text = "${slot.startTime} – ${slot.endTime}",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) BirizTurquoise else BirizNavyPrimary
            )
        }
    }
}

// ==============================================================================
// DERS DÜZENLEME MODAL DİYALOĞU
// ==============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LessonEditDialog(
    slot: ScheduleTimelineItem.LessonSlot,
    dayKey: String,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSave: (ScheduleLesson) -> Unit
) {
    val existing = slot.lesson
    var subjectNameInput by remember {
        mutableStateOf(
            existing?.subjectName?.let { TurkishTextHelper.toTurkishUpperCase(it) } ?: "TÜRKÇE"
        )
    }
    var selectedColor by remember { mutableStateOf(existing?.colorTheme ?: ScheduleHelper.getColorThemeForSubject(subjectNameInput)) }

    val dayFullName = ScheduleHelper.DAY_NAMES[dayKey] ?: dayKey
    val previewColors = ScheduleHelper.getColorsForTheme(selectedColor)
    val liveHeaderBrush = Brush.linearGradient(
        listOf(
            Color(android.graphics.Color.parseColor(previewColors.first)),
            Color(android.graphics.Color.parseColor(previewColors.second))
        )
    )
    val surfaceBg = if (isDarkTheme) BirizDarkSurfaceGlass else Color.White
    val borderCol = if (isDarkTheme) BirizDarkCardBorder else BirizBorder

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "${slot.lessonIndex}. Ders • ${subjectNameInput.ifBlank { "DERS" }}",
                    subtitle = "$dayFullName • ${slot.startTime} – ${slot.endTime}",
                    icon = Icons.Default.MenuBook,
                    gradient = liveHeaderBrush,
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Hızlı Ders Seçimi
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(ScheduleHelper.PRESET_SUBJECTS) { subject ->
                            val upperSub = TurkishTextHelper.toTurkishUpperCase(subject)
                            val isSel = subjectNameInput.equals(upperSub, ignoreCase = true)
                            Surface(
                                onClick = {
                                    subjectNameInput = upperSub
                                    selectedColor = ScheduleHelper.getColorThemeForSubject(upperSub)
                                },
                                shape = RoundedCornerShape(11.dp),
                                color = if (isSel) BirizTurquoise else if (isDarkTheme) Color(0x35334E68) else Color(0xFFF1F5F9),
                                border = BorderStroke(1.dp, if (isSel) BirizTurquoise else borderCol),
                                modifier = Modifier.heightIn(min = 44.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = upperSub,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (isSel) BirizNavyDark else if (isDarkTheme) Color.White else BirizTextPrimary
                                    )
                                }
                            }
                        }
                    }

                    // Ders Adı Girişi
                    OutlinedTextField(
                        value = subjectNameInput,
                        onValueChange = { subjectNameInput = TurkishTextHelper.toTurkishUpperCase(it) },
                        label = { Text("Ders Adı") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = if (isDarkTheme) Color.White else BirizTextPrimary,
                            unfocusedTextColor = if (isDarkTheme) Color.White else BirizTextPrimary,
                            focusedBorderColor = BirizTurquoise,
                            unfocusedBorderColor = borderCol
                        )
                    )

                    // 20 Renk Paleti
                    val activeTheme = ScheduleHelper.LESSON_COLOR_PALETTE.firstOrNull { it.key.equals(selectedColor, ignoreCase = true) }
                    val activeThemeName = activeTheme?.name ?: selectedColor
                    val activeColorHex = activeTheme?.primaryHex ?: "#13294B"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Kart Rengi",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                        )
                        Text(
                            text = activeThemeName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(android.graphics.Color.parseColor(activeColorHex))
                        )
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ScheduleHelper.LESSON_COLOR_PALETTE.forEach { item ->
                            val isSelected = selectedColor.equals(item.key, ignoreCase = true)
                            val clr = Color(android.graphics.Color.parseColor(item.primaryHex))
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(clr)
                                    .clickable { selectedColor = item.key }
                                    .testTag("color_picker_${item.key}"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.25f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Seçili",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // İptal & Kaydet (48dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("İptal", fontWeight = FontWeight.Bold, color = if (isDarkTheme) Color.White else BirizNavyPrimary)
                        }

                        CommGradientActionButton(
                            text = "Kaydet",
                            icon = Icons.Default.Check,
                            gradient = liveHeaderBrush,
                            onClick = {
                                val upperName = TurkishTextHelper.toTurkishUpperCase(subjectNameInput.trim()).ifEmpty { "DERS" }
                                val updated = ScheduleLesson(
                                    dayOfWeek = dayKey,
                                    lessonIndex = slot.lessonIndex,
                                    subjectName = upperName,
                                    topicOrNotes = "",
                                    colorTheme = selectedColor
                                )
                                onSave(updated)
                            },
                            modifier = Modifier
                                .weight(1.4f)
                                .testTag("btn_save_lesson_modal")
                        )
                    }
                }
            }
        }
    }
}
