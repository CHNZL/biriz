package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DayScheduleOverride
import com.example.data.model.ScheduleConfig
import com.example.data.model.ScheduleTimelineItem
import com.example.ui.components.BentoCard
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.util.ScheduleHelper

/**
 * Ders Programı Ayarları içindeki "Özel Gün Ayarı (İsteğe Bağlı)" kartı.
 * Öğretmen ister sadece tek bir detayı (örn. Cuma öğle arası +15 dk),
 * isterse o günün tüm ders/teneffüs saatlerini bağımsız olarak özelleştirebilir.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScheduleSpecialDaySettingsCard(
    baseConfig: ScheduleConfig,
    dayOverrides: Map<String, DayScheduleOverride>,
    isDarkTheme: Boolean,
    onUpdateDayOverrides: (Map<String, DayScheduleOverride>) -> Unit
) {
    var selectedDay by remember { mutableStateOf<String?>(null) }
    var showCustomRecesses by remember(selectedDay) { mutableStateOf(false) }

    val activeOverrideDays = remember(dayOverrides) {
        ScheduleHelper.DAYS_OF_WEEK.filter { dayKey ->
            dayOverrides[dayKey]?.hasAnyCustomSetting() == true
        }
    }

    val previewFullConfig = remember(baseConfig, dayOverrides) {
        baseConfig.copy(dayOverrides = dayOverrides)
    }

    val dayLabels = remember {
        listOf(
            "PZT" to "Pzt",
            "SAL" to "Sal",
            "ÇAR" to "Çar",
            "PER" to "Per",
            "CUM" to "Cum"
        )
    }

    // Bir gün için özel ayarı güncelle (tüm alanlar standartla aynıysa haritadan temizle)
    fun setOverrideField(dayKey: String, transform: (DayScheduleOverride) -> DayScheduleOverride) {
        val existing = dayOverrides[dayKey] ?: DayScheduleOverride()
        val updated = transform(existing)
        // Standart değerle birebir aynı olan alanları null'a sadeleştir
        val cleaned = DayScheduleOverride(
            dailyLessonCount = updated.dailyLessonCount?.takeIf { it != baseConfig.dailyLessonCount },
            firstLessonStartTime = updated.firstLessonStartTime?.takeIf { it != baseConfig.firstLessonStartTime },
            lessonDurationMinutes = updated.lessonDurationMinutes?.takeIf { it != baseConfig.lessonDurationMinutes },
            recessDurations = updated.recessDurations?.takeIf { list ->
                val needed = maxOf(0, (updated.dailyLessonCount ?: baseConfig.dailyLessonCount) - 1)
                val baseList = baseConfig.recessDurations.toMutableList().apply {
                    while (size < needed) add(15)
                }.take(needed)
                list.take(needed) != baseList
            },
            isLunchBreakActive = updated.isLunchBreakActive?.takeIf { it != baseConfig.isLunchBreakActive },
            lunchAfterLessonIndex = updated.lunchAfterLessonIndex?.takeIf { it != baseConfig.lunchAfterLessonIndex },
            lunchDurationMinutes = updated.lunchDurationMinutes?.takeIf { it != baseConfig.lunchDurationMinutes }
        )
        val mutable = dayOverrides.toMutableMap()
        if (cleaned.hasAnyCustomSetting()) {
            mutable[dayKey] = cleaned
        } else {
            // Kullanıcı switch'i açtıysa ve henüz değer değiştirmediyse seçili günü açık tutabilmek için mevcut öğle süresini veya aktif işareti koru
            mutable[dayKey] = updated
        }
        onUpdateDayOverrides(mutable)
    }

    fun removeDayOverride(dayKey: String) {
        val mutable = dayOverrides.toMutableMap()
        mutable.remove(dayKey)
        onUpdateDayOverrides(mutable)
    }

    BentoCard(
        isDark = isDarkTheme,
        glowColor = Color(0xFF7C3AED).copy(alpha = 0.30f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("schedule_special_day_settings_card")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // --- BAŞLIK & AKTİF GÜN ROZETİ ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "✨ Özel Gün Ayarı (İsteğe Bağlı)",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                    )
                    Text(
                        text = "Farklı saat uygulanan günler için (Örn: Cuma öğle arası +15 dk)",
                        fontSize = 11.sp,
                        color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                    )
                }
                if (activeOverrideDays.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF7C3AED).copy(alpha = if (isDarkTheme) 0.32f else 0.14f),
                        border = BorderStroke(1.dp, Color(0xFF7C3AED).copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "${activeOverrideDays.size} Özel Gün",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color(0xFFD8B4FE) else Color(0xFF6D28D9),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            // --- AKTİF ÖZEL GÜNLERİN HIZLI ÖZET ROZETLERİ ---
            if (activeOverrideDays.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activeOverrideDays.forEach { dayKey ->
                        val dayName = ScheduleHelper.DAY_NAMES[dayKey] ?: dayKey
                        val desc = ScheduleHelper.describeDayOverride(previewFullConfig, dayKey) ?: "Özel saat"
                        Surface(
                            onClick = { selectedDay = dayKey },
                            shape = RoundedCornerShape(9.dp),
                            color = if (isDarkTheme) Color(0x30F59E0B) else Color(0xFFFEF3C7),
                            border = BorderStroke(1.dp, BirizAmber.copy(alpha = 0.65f))
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = "$dayName: $desc",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    onClick = {
                                        removeDayOverride(dayKey)
                                        if (selectedDay == dayKey) selectedDay = null
                                    },
                                    shape = CircleShape,
                                    color = Color(0xFF92400E).copy(alpha = 0.16f),
                                    modifier = Modifier
                                        .size(18.dp)
                                        .testTag("btn_remove_special_day_$dayKey")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "$dayName özel ayarını kaldır",
                                            tint = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // --- 5 GÜN SEÇİCİ ŞERİDİ (Pzt | Sal | Çar | Per | Cum) ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isDarkTheme) Color(0x350A162B) else Color(0xFFF1F5F9))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                dayLabels.forEach { (code, shortLabel) ->
                    val isSelected = selectedDay == code
                    val hasCustom = dayOverrides[code]?.hasAnyCustomSetting() == true
                    Surface(
                        onClick = { selectedDay = if (isSelected) null else code },
                        shape = RoundedCornerShape(9.dp),
                        color = when {
                            isSelected -> if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                            hasCustom -> if (isDarkTheme) Color(0x30F59E0B) else Color(0xFFFEF3C7)
                            else -> Color.Transparent
                        },
                        border = if (!isSelected && hasCustom) {
                            BorderStroke(1.dp, BirizAmber.copy(alpha = 0.65f))
                        } else null,
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                            .testTag("btn_special_day_tab_$code")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = shortLabel,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected || hasCustom) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = when {
                                    isSelected -> if (isDarkTheme) BirizNavyDark else Color.White
                                    hasCustom -> if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                                    isDarkTheme -> BirizDarkTextSecondary
                                    else -> BirizTextSecondary
                                }
                            )
                            if (hasCustom) {
                                Spacer(modifier = Modifier.width(3.dp))
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) Color(0xFFFACC15) else BirizAmber)
                                )
                            }
                        }
                    }
                }
            }

            if (selectedDay == null) {
                Text(
                    text = "👆 Özel zamanlama yapmak istediğiniz güne dokunun.",
                    fontSize = 11.sp,
                    color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
                )
            }

            // --- SEÇİLİ GÜNÜN ÖZEL AYAR DÜZENLEYİCİSİ ---
            AnimatedVisibility(visible = selectedDay != null) {
                val activeDayKey = selectedDay ?: return@AnimatedVisibility
                val activeDayFullName = ScheduleHelper.DAY_NAMES[activeDayKey] ?: activeDayKey
                val currentOverride = dayOverrides[activeDayKey]
                val isDayCustomEnabled = currentOverride != null
                val eff = previewFullConfig.effectiveForDay(activeDayKey)

                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = if (isDarkTheme) Color(0x281E293B) else Color(0xFFF8FAFC),
                    border = BorderStroke(
                        1.dp,
                        if (isDayCustomEnabled) Color(0xFF7C3AED).copy(alpha = 0.45f)
                        else if (isDarkTheme) BirizDarkCardBorder else BirizBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Gün Başlığı + Özel Saat Switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$activeDayFullName Özel Saatleri",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) Color.White else BirizNavyPrimary
                                )
                                Text(
                                    text = if (isDayCustomEnabled) {
                                        "Sadece değiştirdiğiniz alanlar $activeDayFullName gününe uygulanır"
                                    } else {
                                        "Şu an genel haftalık ayarları kullanıyor"
                                    },
                                    fontSize = 10.5.sp,
                                    color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                                )
                            }
                            Switch(
                                checked = isDayCustomEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled) {
                                        // Varsayılan olarak özel öğle arası veya düzenlenebilir boş override aç
                                        val mutable = dayOverrides.toMutableMap()
                                        mutable[activeDayKey] = DayScheduleOverride(
                                            lunchDurationMinutes = baseConfig.lunchDurationMinutes
                                        )
                                        onUpdateDayOverrides(mutable)
                                    } else {
                                        removeDayOverride(activeDayKey)
                                    }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = Color(0xFF7C3AED)
                                ),
                                modifier = Modifier.testTag("switch_special_day_$activeDayKey")
                            )
                        }

                        AnimatedVisibility(visible = isDayCustomEnabled) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                HorizontalDivider(color = if (isDarkTheme) BirizDarkCardBorder else BirizBorder)

                                // --- A. ÖĞLE ARASI ÖZEL AYARI (EN SIK KULLANILAN) ---
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Restaurant,
                                            contentDescription = null,
                                            tint = BirizAmber,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "$activeDayFullName Öğle Arası",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDarkTheme) Color.White else BirizNavyPrimary
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = if (eff.isLunchBreakActive) "Var" else "Yok",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (eff.isLunchBreakActive) BirizTurquoise else BirizTextMuted,
                                            modifier = Modifier.padding(end = 6.dp)
                                        )
                                        Switch(
                                            checked = eff.isLunchBreakActive,
                                            onCheckedChange = { active ->
                                                setOverrideField(activeDayKey) {
                                                    it.copy(isLunchBreakActive = active)
                                                }
                                            },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color.White,
                                                checkedTrackColor = BirizTurquoise
                                            ),
                                            modifier = Modifier.testTag("switch_special_lunch_$activeDayKey")
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = eff.isLunchBreakActive) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        // Tek dokunuşla hızlı fark butonları (Örn: +15 dk)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val quickDeltas = listOf(-15, -10, 0, 10, 15, 20, 30)
                                            quickDeltas.forEach { delta ->
                                                val targetDur = (baseConfig.lunchDurationMinutes + delta).coerceIn(15, 120)
                                                val isChosen = eff.lunchDurationMinutes == targetDur
                                                val chipLabel = when {
                                                    delta == 0 -> "Standart (${baseConfig.lunchDurationMinutes} dk)"
                                                    delta > 0 -> "+$delta dk ($targetDur)"
                                                    else -> "$delta dk ($targetDur)"
                                                }
                                                Surface(
                                                    onClick = {
                                                        setOverrideField(activeDayKey) {
                                                            it.copy(lunchDurationMinutes = targetDur)
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = if (isChosen) {
                                                        BirizAmber
                                                    } else if (isDarkTheme) {
                                                        Color(0x350A162B)
                                                    } else {
                                                        Color.White
                                                    },
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (isChosen) BirizAmber else if (isDarkTheme) BirizDarkCardBorder else BirizBorder
                                                    ),
                                                    modifier = Modifier.testTag("chip_special_lunch_delta_${activeDayKey}_$delta")
                                                ) {
                                                    Text(
                                                        text = chipLabel,
                                                        fontSize = 10.5.sp,
                                                        fontWeight = if (isChosen) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                        color = if (isChosen) Color.White else if (isDarkTheme) Color.White else BirizNavyPrimary,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                                    )
                                                }
                                            }
                                        }

                                        // Kaçıncı dersten sonra + Öğle Süresi Dropdownları
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            var showAfterMenu by remember { mutableStateOf(false) }
                                            val maxLunchAfter = maxOf(1, eff.dailyLessonCount - 1)
                                            Column(modifier = Modifier.weight(1.15f)) {
                                                Text(
                                                    text = "Öğle Arası Yeri",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                                                )
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Box {
                                                    Surface(
                                                        onClick = { showAfterMenu = true },
                                                        shape = RoundedCornerShape(9.dp),
                                                        color = if (isDarkTheme) Color(0x350A162B) else Color.White,
                                                        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(40.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxSize()
                                                                .padding(horizontal = 9.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text(
                                                                text = "${eff.lunchAfterLessonIndex}. Ders Sonrası",
                                                                fontSize = 11.5.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (isDarkTheme) Color.White else BirizNavyPrimary
                                                            )
                                                            Icon(Icons.Default.ArrowDropDown, null, tint = BirizTurquoise)
                                                        }
                                                    }
                                                    DropdownMenu(
                                                        expanded = showAfterMenu,
                                                        onDismissRequest = { showAfterMenu = false }
                                                    ) {
                                                        (1..maxLunchAfter).forEach { idx ->
                                                            DropdownMenuItem(
                                                                text = { Text("$idx. Dersten Sonra") },
                                                                onClick = {
                                                                    setOverrideField(activeDayKey) {
                                                                        it.copy(lunchAfterLessonIndex = idx)
                                                                    }
                                                                    showAfterMenu = false
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            var showLunchDurMenu by remember { mutableStateOf(false) }
                                            val lunchDurOptions = (15..120 step 5).toList()
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Öğle Süresi",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                                                )
                                                Spacer(modifier = Modifier.height(3.dp))
                                                Box {
                                                    Surface(
                                                        onClick = { showLunchDurMenu = true },
                                                        shape = RoundedCornerShape(9.dp),
                                                        color = if (isDarkTheme) Color(0x350A162B) else Color.White,
                                                        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(40.dp)
                                                            .testTag("btn_special_lunch_duration_$activeDayKey")
                                                    ) {
                                                        Row(
                                                            modifier = Modifier
                                                                .fillMaxSize()
                                                                .padding(horizontal = 9.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.SpaceBetween
                                                        ) {
                                                            Text(
                                                                text = "${eff.lunchDurationMinutes} dk",
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (isDarkTheme) Color.White else BirizNavyPrimary
                                                            )
                                                            Icon(Icons.Default.ArrowDropDown, null, tint = BirizTurquoise)
                                                        }
                                                    }
                                                    DropdownMenu(
                                                        expanded = showLunchDurMenu,
                                                        onDismissRequest = { showLunchDurMenu = false }
                                                    ) {
                                                        lunchDurOptions.forEach { d ->
                                                            DropdownMenuItem(
                                                                text = { Text("$d dakika") },
                                                                onClick = {
                                                                    setOverrideField(activeDayKey) {
                                                                        it.copy(lunchDurationMinutes = d)
                                                                    }
                                                                    showLunchDurMenu = false
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(color = if (isDarkTheme) BirizDarkCardBorder else BirizBorder)

                                // --- B. DERS SAYISI, BAŞLANGIÇ SAATİ VE DERS SÜRESİ ---
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$activeDayFullName Ders Sayısı",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkTheme) Color.White else BirizNavyPrimary
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isDarkTheme) BirizNavyDark else BirizNavyPrimary
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        ) {
                                            IconButton(
                                                onClick = {
                                                    val next = (eff.dailyLessonCount - 1).coerceAtLeast(1)
                                                    setOverrideField(activeDayKey) {
                                                        it.copy(dailyLessonCount = next)
                                                    }
                                                },
                                                enabled = eff.dailyLessonCount > 1,
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(Icons.Default.Remove, "Azalt", tint = Color.White, modifier = Modifier.size(14.dp))
                                            }
                                            Text(
                                                text = "${eff.dailyLessonCount}",
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp)
                                            )
                                            IconButton(
                                                onClick = {
                                                    val next = (eff.dailyLessonCount + 1).coerceAtMost(10)
                                                    setOverrideField(activeDayKey) {
                                                        it.copy(dailyLessonCount = next)
                                                    }
                                                },
                                                enabled = eff.dailyLessonCount < 10,
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(Icons.Default.Add, "Artır", tint = Color.White, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    var showStartMenu by remember { mutableStateOf(false) }
                                    val startTimes = listOf(
                                        "07:30", "07:45", "08:00", "08:15", "08:20", "08:30",
                                        "08:40", "08:45", "09:00", "09:15", "09:30", "12:30", "13:00", "13:30"
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "İlk Ders Saati",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Box {
                                            Surface(
                                                onClick = { showStartMenu = true },
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (isDarkTheme) Color(0x350A162B) else Color.White,
                                                border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(40.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(horizontal = 9.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = eff.firstLessonStartTime,
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isDarkTheme) Color.White else BirizNavyPrimary
                                                    )
                                                    Icon(Icons.Default.Schedule, null, tint = BirizTurquoise, modifier = Modifier.size(15.dp))
                                                }
                                            }
                                            DropdownMenu(
                                                expanded = showStartMenu,
                                                onDismissRequest = { showStartMenu = false }
                                            ) {
                                                startTimes.forEach { t ->
                                                    DropdownMenuItem(
                                                        text = { Text(t, fontWeight = FontWeight.Bold) },
                                                        onClick = {
                                                            setOverrideField(activeDayKey) {
                                                                it.copy(firstLessonStartTime = t)
                                                            }
                                                            showStartMenu = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    var showLessonDurMenu by remember { mutableStateOf(false) }
                                    val lessonDurs = listOf(25, 30, 35, 40, 45, 50)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Ders Süresi",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Box {
                                            Surface(
                                                onClick = { showLessonDurMenu = true },
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (isDarkTheme) Color(0x350A162B) else Color.White,
                                                border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(40.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(horizontal = 9.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = "${eff.lessonDurationMinutes} dk",
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isDarkTheme) Color.White else BirizNavyPrimary
                                                    )
                                                    Icon(Icons.Default.ArrowDropDown, null, tint = BirizTurquoise)
                                                }
                                            }
                                            DropdownMenu(
                                                expanded = showLessonDurMenu,
                                                onDismissRequest = { showLessonDurMenu = false }
                                            ) {
                                                lessonDurs.forEach { d ->
                                                    DropdownMenuItem(
                                                        text = { Text("$d dakika") },
                                                        onClick = {
                                                            setOverrideField(activeDayKey) {
                                                                it.copy(lessonDurationMinutes = d)
                                                            }
                                                            showLessonDurMenu = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // --- C. BU GÜNE ÖZEL TENEFFÜS SÜRELERİ (AÇILIR KISIM) ---
                                Surface(
                                    onClick = { showCustomRecesses = !showCustomRecesses },
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (isDarkTheme) Color(0x280A162B) else Color.White,
                                    border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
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
                                                text = "Teneffüsleri Bu Güne Özel Düzenle",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isDarkTheme) Color.White else BirizNavyPrimary
                                            )
                                        }
                                        Icon(
                                            imageVector = if (showCustomRecesses) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = BirizTurquoise,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = showCustomRecesses) {
                                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        val recessOpts = listOf(5, 10, 15, 20, 25, 30)
                                        eff.recessDurations.forEachIndexed { idx, dur ->
                                            var exp by remember { mutableStateOf(false) }
                                            Surface(
                                                onClick = { exp = true },
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (isDarkTheme) Color(0x300A162B) else Color.White,
                                                border = BorderStroke(0.9.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Box {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = "${idx + 1}. Teneffüs: $dur dk",
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (isDarkTheme) Color.White else BirizNavyPrimary
                                                        )
                                                        Icon(Icons.Default.ArrowDropDown, null, tint = BirizTurquoise, modifier = Modifier.size(17.dp))
                                                    }
                                                    DropdownMenu(
                                                        expanded = exp,
                                                        onDismissRequest = { exp = false }
                                                    ) {
                                                        recessOpts.forEach { opt ->
                                                            DropdownMenuItem(
                                                                text = { Text("$opt dakika") },
                                                                onClick = {
                                                                    val updatedList = eff.recessDurations.toMutableList()
                                                                    updatedList[idx] = opt
                                                                    setOverrideField(activeDayKey) {
                                                                        it.copy(recessDurations = updatedList)
                                                                    }
                                                                    exp = false
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // --- D. CANLI GÜNLÜK ZAMAN ÖNİZLEME BANDI ---
                                val dayTimeline = remember(previewFullConfig, activeDayKey) {
                                    ScheduleHelper.calculateTimeline(previewFullConfig, emptyList(), activeDayKey)
                                }
                                val firstLesson = dayTimeline.filterIsInstance<ScheduleTimelineItem.LessonSlot>().firstOrNull()
                                val lastLesson = dayTimeline.filterIsInstance<ScheduleTimelineItem.LessonSlot>().lastOrNull()
                                val lunchSlot = dayTimeline.filterIsInstance<ScheduleTimelineItem.LunchBreakSlot>().firstOrNull()

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isDarkTheme) Color(0x307C3AED) else Color(0xFFF3E8FF),
                                    border = BorderStroke(1.dp, Color(0xFF7C3AED).copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "📅 $activeDayFullName Canlı Önizleme: ${firstLesson?.startTime ?: eff.firstLessonStartTime} – ${lastLesson?.endTime ?: "--:--"} (${eff.dailyLessonCount} Ders)",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDarkTheme) Color(0xFFE9D5FF) else Color(0xFF5B21B6)
                                        )
                                        if (lunchSlot != null) {
                                            Text(
                                                text = "🍽️ Öğle Arası: ${lunchSlot.startTime} – ${lunchSlot.endTime} (${lunchSlot.durationMinutes} dk)",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isDarkTheme) Color(0xFFD8B4FE) else Color(0xFF6D28D9)
                                            )
                                        } else {
                                            Text(
                                                text = "🍽️ Bu gün öğle arası bulunmuyor",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = if (isDarkTheme) Color(0xFFD8B4FE) else Color(0xFF6D28D9)
                                            )
                                        }
                                    }
                                }

                                // Standarta Sıfırla Bağlantısı
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    Text(
                                        text = "↺ $activeDayFullName Gününü Standarta Sıfırla",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFEF4444),
                                        modifier = Modifier
                                            .clickable { removeDayOverride(activeDayKey) }
                                            .padding(4.dp)
                                            .testTag("btn_reset_special_day_$activeDayKey")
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
