package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ClassRoom
import com.example.data.model.DayScheduleOverride
import com.example.data.model.ScheduleConfig
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkCardGlass
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.util.ScheduleHelper
import com.example.util.SchedulePersistenceHelper

@Composable
fun ScheduleSettingsScreen(
    classRoom: ClassRoom,
    currentConfig: ScheduleConfig,
    isDarkTheme: Boolean,
    onBackToTable: () -> Unit,
    onApplyConfig: (ScheduleConfig) -> Unit
) {
    val context = LocalContext.current

    var lessonCount by remember(currentConfig) { mutableIntStateOf(currentConfig.dailyLessonCount) }
    var startTime by remember(currentConfig) { mutableStateOf(currentConfig.firstLessonStartTime) }
    var lessonDuration by remember(currentConfig) { mutableIntStateOf(currentConfig.lessonDurationMinutes) }

    var recessList by remember(currentConfig) {
        val initial = currentConfig.recessDurations.toMutableList()
        val neededRecesses = maxOf(0, currentConfig.dailyLessonCount - 1)
        while (initial.size < neededRecesses) {
            initial.add(15)
        }
        mutableStateOf(initial.take(neededRecesses))
    }

    fun updateLessonCount(newCount: Int) {
        if (newCount in 1..10) {
            lessonCount = newCount
            val needed = maxOf(0, newCount - 1)
            val updated = recessList.toMutableList()
            while (updated.size < needed) {
                updated.add(15)
            }
            recessList = updated.take(needed)
        }
    }

    var isLunchActive by remember(currentConfig) { mutableStateOf(currentConfig.isLunchBreakActive) }
    var lunchAfterLesson by remember(currentConfig) { mutableIntStateOf(currentConfig.lunchAfterLessonIndex) }
    var lunchDuration by remember(currentConfig) { mutableIntStateOf(currentConfig.lunchDurationMinutes) }
    var dayOverrides by remember(currentConfig) { mutableStateOf(currentConfig.dayOverrides) }

    fun buildBaseConfig(): ScheduleConfig {
        return ScheduleConfig(
            dailyLessonCount = lessonCount,
            firstLessonStartTime = startTime,
            lessonDurationMinutes = lessonDuration,
            recessDurations = recessList,
            isLunchBreakActive = isLunchActive,
            lunchAfterLessonIndex = minOf(lunchAfterLesson, maxOf(1, lessonCount - 1)),
            lunchDurationMinutes = lunchDuration,
            isConfigured = true
        )
    }

    fun buildCurrentConfig(): ScheduleConfig {
        val base = buildBaseConfig()
        val sanitizedOverrides = dayOverrides.mapNotNull { (dayKey, ov) ->
            val cleaned = DayScheduleOverride(
                dailyLessonCount = ov.dailyLessonCount?.takeIf { it != base.dailyLessonCount },
                firstLessonStartTime = ov.firstLessonStartTime?.takeIf { it != base.firstLessonStartTime },
                lessonDurationMinutes = ov.lessonDurationMinutes?.takeIf { it != base.lessonDurationMinutes },
                recessDurations = ov.recessDurations?.takeIf { list ->
                    val needed = maxOf(0, (ov.dailyLessonCount ?: base.dailyLessonCount) - 1)
                    val baseNeeded = base.recessDurations.toMutableList().apply {
                        while (size < needed) add(15)
                    }.take(needed)
                    list.take(needed) != baseNeeded
                },
                isLunchBreakActive = ov.isLunchBreakActive?.takeIf { it != base.isLunchBreakActive },
                lunchAfterLessonIndex = ov.lunchAfterLessonIndex?.takeIf { it != base.lunchAfterLessonIndex },
                lunchDurationMinutes = ov.lunchDurationMinutes?.takeIf { it != base.lunchDurationMinutes }
            )
            if (cleaned.hasAnyCustomSetting()) dayKey to cleaned else null
        }.toMap()
        return base.copy(dayOverrides = sanitizedOverrides)
    }

    val lunchPreviewTimes = remember(startTime, lessonCount, lessonDuration, recessList, isLunchActive, lunchAfterLesson, lunchDuration) {
        ScheduleHelper.calculateLunchTimesPreview(buildBaseConfig())
    }

    val cardBg = if (isDarkTheme) BirizDarkCardGlass else Color.White
    val borderCol = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val innerBg = if (isDarkTheme) Color(0x350A162B) else Color(0xFFF8FAFC)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // --- LUMINOUS HEADER BAR ---
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.Transparent,
            shadowElevation = if (isDarkTheme) 0.dp else 6.dp,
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
                        .size(100.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CommIconActionButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Geri ve Kaydet",
                        onClick = {
                            val saved = buildCurrentConfig()
                            SchedulePersistenceHelper.saveScheduleConfig(context, classRoom.id, saved)
                            onApplyConfig(saved)
                            onBackToTable()
                        },
                        containerColor = Color.White.copy(alpha = 0.16f),
                        tint = Color.White,
                        modifier = Modifier.testTag("btn_back_to_schedule_table")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Program Ayarları",
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "${classRoom.gradeLevel}/${classRoom.section} • $lessonCount Ders • $startTime",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color.White.copy(alpha = 0.80f)
                        )
                    }
                    Surface(
                        onClick = {
                            val newConfig = buildCurrentConfig()
                            SchedulePersistenceHelper.saveScheduleConfig(context, classRoom.id, newConfig)
                            onApplyConfig(newConfig)
                            Toast.makeText(context, "Ders programı ayarları kaydedildi.", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(13.dp),
                        color = BirizTurquoise,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_top_save_schedule_config")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = BirizNavyDark,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Kaydet",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = BirizNavyDark
                            )
                        }
                    }
                }
            }
        }

        // --- 1. KART: ZAMAN VE DERS AYARLARI ---
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = cardBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(BirizTurquoise)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Zaman ve Dersler",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryText
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Günlük Ders Sayısı",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText
                        )

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDarkTheme) BirizNavyDark else BirizNavyPrimary,
                            modifier = Modifier.testTag("stepper_lesson_count")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { updateLessonCount(lessonCount - 1) },
                                    enabled = lessonCount > 1
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Remove,
                                        contentDescription = "Azalt",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }

                                Text(
                                    text = "$lessonCount",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )

                                IconButton(
                                    onClick = { updateLessonCount(lessonCount + 1) },
                                    enabled = lessonCount < 10
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Artır",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        var showTimeMenu by remember { mutableStateOf(false) }
                        val commonTimes = listOf("08:00", "08:15", "08:30", "08:45", "09:00", "09:15")

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "İlk Ders",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = secondaryText
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Box {
                                Surface(
                                    onClick = { showTimeMenu = true },
                                    shape = RoundedCornerShape(13.dp),
                                    color = innerBg,
                                    border = BorderStroke(1.dp, borderCol),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_select_start_time")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = startTime,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDarkTheme) Color.White else BirizNavyPrimary
                                        )
                                        Icon(
                                            imageVector = Icons.Default.Schedule,
                                            contentDescription = null,
                                            tint = BirizTurquoise,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = showTimeMenu,
                                    onDismissRequest = { showTimeMenu = false }
                                ) {
                                    commonTimes.forEach { t ->
                                        DropdownMenuItem(
                                            text = { Text(t, fontWeight = FontWeight.Bold) },
                                            onClick = {
                                                startTime = t
                                                showTimeMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        var showDurationMenu by remember { mutableStateOf(false) }
                        val durationOptions = listOf(30, 35, 40, 45, 50)

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ders Süresi",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = secondaryText
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Box {
                                Surface(
                                    onClick = { showDurationMenu = true },
                                    shape = RoundedCornerShape(13.dp),
                                    color = innerBg,
                                    border = BorderStroke(1.dp, borderCol),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_select_lesson_duration")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "$lessonDuration dk",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDarkTheme) Color.White else BirizNavyPrimary
                                        )
                                        Icon(
                                            imageVector = Icons.Default.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = BirizTurquoise,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }

                                DropdownMenu(
                                    expanded = showDurationMenu,
                                    onDismissRequest = { showDurationMenu = false }
                                ) {
                                    durationOptions.forEach { d ->
                                        DropdownMenuItem(
                                            text = { Text("$d dakika", fontWeight = FontWeight.Bold) },
                                            onClick = {
                                                lessonDuration = d
                                                showDurationMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- 2. KART: TENEFFÜS & ÖĞLE ARASI ---
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = cardBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(BirizAmber)
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Teneffüsler",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText
                        )

                        Surface(
                            onClick = {
                                val firstDuration = recessList.firstOrNull() ?: 15
                                recessList = List(recessList.size) { firstDuration }
                                Toast.makeText(context, "Tüm teneffüsler $firstDuration dk olarak eşitlendi.", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = BirizTurquoise.copy(alpha = if (isDarkTheme) 0.20f else 0.12f),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_equalize_recesses")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = "Tümünü Eşitle",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) BirizTurquoise else Color(0xFF0E7490)
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val recessOptions = listOf(10, 15, 20, 25)
                        recessList.forEachIndexed { index, duration ->
                            var isExpanded by remember { mutableStateOf(false) }
                            Surface(
                                onClick = { isExpanded = true },
                                shape = RoundedCornerShape(12.dp),
                                color = innerBg,
                                border = BorderStroke(1.dp, borderCol),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Box {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Coffee,
                                                contentDescription = null,
                                                tint = BirizAmber,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "${index + 1}. Teneffüs",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = primaryText
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "$duration dk",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = BirizAmber
                                            )
                                            Icon(
                                                imageVector = Icons.Default.ArrowDropDown,
                                                contentDescription = "Değiştir",
                                                tint = secondaryText,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = isExpanded,
                                        onDismissRequest = { isExpanded = false }
                                    ) {
                                        recessOptions.forEach { opt ->
                                            DropdownMenuItem(
                                                text = { Text("$opt dakika", fontWeight = FontWeight.SemiBold) },
                                                onClick = {
                                                    val copy = recessList.toMutableList()
                                                    copy[index] = opt
                                                    recessList = copy
                                                    isExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = borderCol)

                    // ÖĞLE ARASI
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Restaurant,
                                contentDescription = null,
                                tint = BirizTurquoise,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Öğle Arası",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = primaryText
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (isLunchActive) "Aktif" else "Yok",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isLunchActive) BirizTurquoise else if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted,
                                modifier = Modifier.padding(end = 6.dp)
                            )
                            Switch(
                                checked = isLunchActive,
                                onCheckedChange = { isLunchActive = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = BirizTurquoise
                                ),
                                modifier = Modifier.testTag("switch_lunch_break")
                            )
                        }
                    }

                    AnimatedVisibility(visible = isLunchActive) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                var showTimingMenu by remember { mutableStateOf(false) }
                                val maxLunchLesson = maxOf(1, lessonCount - 1)
                                val timingOptions = (1..maxLunchLesson).toList()

                                Column(modifier = Modifier.weight(1.2f)) {
                                    Text(
                                        text = "Zamanlama",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = secondaryText
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box {
                                        Surface(
                                            onClick = { showTimingMenu = true },
                                            shape = RoundedCornerShape(12.dp),
                                            color = innerBg,
                                            border = BorderStroke(1.dp, borderCol),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "$lunchAfterLesson. Ders Sonrası",
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = primaryText
                                                )
                                                Icon(Icons.Default.ArrowDropDown, null, tint = BirizTurquoise)
                                            }
                                        }

                                        DropdownMenu(
                                            expanded = showTimingMenu,
                                            onDismissRequest = { showTimingMenu = false }
                                        ) {
                                            timingOptions.forEach { opt ->
                                                DropdownMenuItem(
                                                    text = { Text("$opt. Dersten Sonra") },
                                                    onClick = {
                                                        lunchAfterLesson = opt
                                                        showTimingMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                var showDurationMenu by remember { mutableStateOf(false) }
                                val lunchDurOptions = (20..90 step 5).toList()

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Süre",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = secondaryText
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box {
                                        Surface(
                                            onClick = { showDurationMenu = true },
                                            shape = RoundedCornerShape(12.dp),
                                            color = innerBg,
                                            border = BorderStroke(1.dp, borderCol),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "$lunchDuration dk",
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = primaryText
                                                )
                                                Icon(Icons.Default.ArrowDropDown, null, tint = BirizTurquoise)
                                            }
                                        }

                                        DropdownMenu(
                                            expanded = showDurationMenu,
                                            onDismissRequest = { showDurationMenu = false }
                                        ) {
                                            lunchDurOptions.forEach { dur ->
                                                DropdownMenuItem(
                                                    text = { Text("$dur dakika") },
                                                    onClick = {
                                                        lunchDuration = dur
                                                        showDurationMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDarkTheme) Color(0x3028B8C2) else Color(0xFFE0F2FE),
                                border = BorderStroke(1.dp, BirizTurquoise.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Restaurant,
                                        contentDescription = null,
                                        tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${lunchPreviewTimes.first} – ${lunchPreviewTimes.second} ($lunchDuration dk)",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkTheme) Color.White else BirizNavyPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- 2B. KART: ÖZEL GÜN AYARI ---
        ScheduleSpecialDaySettingsCard(
            baseConfig = buildBaseConfig(),
            dayOverrides = dayOverrides,
            isDarkTheme = isDarkTheme,
            onUpdateDayOverrides = { dayOverrides = it }
        )

        // --- 3. GRADIENT KAYDET CTA ---
        CommGradientActionButton(
            text = "Programı Oluştur ve Düzenle",
            icon = Icons.Default.AutoAwesome,
            gradient = CommDesignTokens.heroGradient(isDarkTheme),
            onClick = {
                val newConfig = buildCurrentConfig()
                SchedulePersistenceHelper.saveScheduleConfig(context, classRoom.id, newConfig)
                onApplyConfig(newConfig)
                Toast.makeText(context, "Ders programı zaman akışı hesaplandı ve kaydedildi.", Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("btn_save_and_generate_schedule")
        )

        Spacer(modifier = Modifier.height(76.dp))
    }
}
