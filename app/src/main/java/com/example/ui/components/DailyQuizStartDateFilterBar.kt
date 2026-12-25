package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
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
import com.example.util.DailyQuizAnalyticsHelper

/**
 * Günün Soruları listesinde yalnızca soru bulunan başlangıç günlerini (publishDateKey)
 * en yeni tarihten en eskiye doğru listeleyen açılır tarih filtresi çubuğu.
 *
 * - [selectedDateKey] == null => "Tüm Başlangıç Günleri"
 * - [selectedDateKey] != null => Yalnızca seçili başlangıç gününe ait soru paketleri
 */
@Composable
fun DailyQuizStartDateFilterBar(
    options: List<DailyQuizAnalyticsHelper.QuizStartDateOption>,
    totalQuizCount: Int,
    selectedDateKey: String?,
    onSelectDateKey: (String?) -> Unit,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "daily_quiz_date_filter"
) {
    if (options.isEmpty()) return

    var menuExpanded by remember { mutableStateOf(false) }

    val accentBlue = Color(0xFF0EA5E9)
    val accentGreen = Color(0xFF10B981)
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val subtleSurfaceBg = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val borderCol = if (selectedDateKey != null) {
        accentBlue.copy(alpha = if (isDarkTheme) 0.55f else 0.45f)
    } else {
        if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    }
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
    val menuBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White

    val selectedIndex = remember(options, selectedDateKey) {
        if (selectedDateKey == null) -1 else options.indexOfFirst { it.dateKey == selectedDateKey }
    }
    val selectedOption = options.getOrNull(selectedIndex)

    val selectedTitle = if (selectedOption != null) {
        DailyQuizAnalyticsHelper.formatDateKeyWithDayName(selectedOption.dateKey)
    } else {
        "Tüm Başlangıç Günleri"
    }
    val selectedSubtitle = if (selectedOption != null) {
        "${DailyQuizAnalyticsHelper.formatDateKeyForDisplay(selectedOption.dateKey)} • ${selectedOption.quizCount} paket"
    } else {
        "${options.size} farklı gün • Toplam $totalQuizCount paket"
    }

    // En yeniden eskiye sıralı listede: index - 1 daha yeni gün, index + 1 daha eski gün
    val canGoNewer = selectedIndex > 0
    val canGoOlder = selectedIndex in 0 until (options.size - 1)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = cardBg,
        border = BorderStroke(1.2.dp, borderCol),
        shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 58.dp)
                        .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
                        .testTag("${testTagPrefix}_dropdown_trigger")
                        .clickable { menuExpanded = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selectedOption != null) accentBlue.copy(alpha = 0.16f)
                                else Color(0xFF0E7490).copy(alpha = 0.14f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (selectedOption != null) Icons.Default.CalendarMonth else Icons.Default.FilterList,
                            contentDescription = "Başlangıç günü filtresi",
                            tint = if (selectedOption != null) accentBlue else Color(0xFF0E7490),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Başlangıç Günü",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textSecondary,
                                maxLines = 1
                            )
                            selectedOption?.relativeBadge?.let { badge ->
                                val badgeColor = when (badge) {
                                    "Bugün" -> accentGreen
                                    "Yarın", "Planlı" -> accentBlue
                                    else -> textSecondary
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = badgeColor.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = badge,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = badgeColor,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = selectedTitle,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = selectedSubtitle,
                            fontSize = 11.5.sp,
                            color = textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accentBlue.copy(alpha = if (menuExpanded) 0.2f else 0.12f)
                    ) {
                        Icon(
                            imageVector = if (menuExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = "Tarih listesini aç",
                            tint = accentBlue,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(20.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier
                        .fillMaxWidth(0.88f)
                        .heightIn(max = 360.dp)
                        .background(menuBg)
                        .testTag("${testTagPrefix}_dropdown_menu")
                ) {
                    // 1) Sabit Üst Seçenek: Tüm Başlangıç Günleri
                    val allSelected = selectedDateKey == null
                    DropdownMenuItem(
                        modifier = Modifier
                            .background(if (allSelected) accentBlue.copy(alpha = 0.10f) else Color.Transparent)
                            .testTag("${testTagPrefix}_option_all"),
                        text = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Tüm Başlangıç Günleri",
                                        fontSize = 13.5.sp,
                                        fontWeight = if (allSelected) FontWeight.ExtraBold else FontWeight.Bold,
                                        color = if (allSelected) accentBlue else textPrimary
                                    )
                                    Text(
                                        text = "${options.size} farklı gün • En yeniden eskiye",
                                        fontSize = 11.sp,
                                        color = textSecondary
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = accentBlue.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = "$totalQuizCount paket",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = accentBlue,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    if (allSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Seçili",
                                            tint = accentBlue,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        },
                        onClick = {
                            onSelectDateKey(null)
                            menuExpanded = false
                        }
                    )

                    HorizontalDivider(
                        color = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
                    )

                    // 2) En Yeni Tarihten En Eskiye Yalnızca Soru Üretilen Başlangıç Günleri
                    options.forEach { option ->
                        val isSelected = selectedDateKey == option.dateKey
                        val badgeColor = when (option.relativeBadge) {
                            "Bugün" -> accentGreen
                            "Yarın", "Planlı" -> accentBlue
                            else -> textSecondary
                        }
                        DropdownMenuItem(
                            modifier = Modifier
                                .background(if (isSelected) accentBlue.copy(alpha = 0.10f) else Color.Transparent)
                                .testTag("${testTagPrefix}_option_${option.dateKey}"),
                            text = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = DailyQuizAnalyticsHelper.formatDateKeyWithDayName(option.dateKey),
                                                fontSize = 13.5.sp,
                                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                color = if (isSelected) accentBlue else textPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            option.relativeBadge?.let { badge ->
                                                Surface(
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = badgeColor.copy(alpha = 0.15f)
                                                ) {
                                                    Text(
                                                        text = badge,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = badgeColor,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Text(
                                            text = DailyQuizAnalyticsHelper.formatDateKeyForDisplay(option.dateKey),
                                            fontSize = 11.sp,
                                            color = textSecondary
                                        )
                                    }

                                    Spacer(Modifier.width(8.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = (if (isSelected) accentBlue else textSecondary).copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = "${option.quizCount} paket",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) accentBlue else textSecondary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = "Seçili",
                                                tint = accentBlue,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            },
                            onClick = {
                                onSelectDateKey(option.dateKey)
                                menuExpanded = false
                            }
                        )
                    }
                }
            }

            // Alt Hızlı Geçiş Şeridi (Birden fazla başlangıç günü varsa tek dokunuşla günler arası geçiş / tümünü göster)
            if (options.size > 1) {
                HorizontalDivider(
                    color = if (isDarkTheme) Color(0xFF334155) else Color(0xFFF1F5F9)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(subtleSurfaceBg)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (selectedOption != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QuickStepDateButton(
                                label = "Daha Yeni",
                                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                iconLeading = true,
                                enabled = canGoNewer,
                                isDarkTheme = isDarkTheme,
                                testTag = "${testTagPrefix}_newer_day_button",
                                onClick = {
                                    if (canGoNewer) onSelectDateKey(options[selectedIndex - 1].dateKey)
                                }
                            )
                            QuickStepDateButton(
                                label = "Daha Eski",
                                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                iconLeading = false,
                                enabled = canGoOlder,
                                isDarkTheme = isDarkTheme,
                                testTag = "${testTagPrefix}_older_day_button",
                                onClick = {
                                    if (canGoOlder) onSelectDateKey(options[selectedIndex + 1].dateKey)
                                }
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accentBlue.copy(alpha = 0.14f),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .testTag("${testTagPrefix}_show_all_button")
                                .clickable { onSelectDateKey(null) }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "Tümü ($totalQuizCount)",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accentBlue
                                )
                            }
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DateRange,
                                contentDescription = null,
                                tint = accentBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${options.size} gün kayıtlı",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = accentBlue.copy(alpha = 0.14f),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .testTag("${testTagPrefix}_jump_latest_button")
                                .clickable { onSelectDateKey(options.first().dateKey) }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = "En Yeni Gün",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accentBlue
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
private fun QuickStepDateButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconLeading: Boolean,
    enabled: Boolean,
    isDarkTheme: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val bg = when {
        !enabled -> if (isDarkTheme) Color(0xFF1E293B).copy(alpha = 0.45f) else Color(0xFFE2E8F0).copy(alpha = 0.55f)
        isDarkTheme -> Color(0xFF1E293B)
        else -> Color.White
    }
    val fg = when {
        !enabled -> if (isDarkTheme) Color(0xFF475569) else Color(0xFF94A3B8)
        isDarkTheme -> Color(0xFFE2E8F0)
        else -> Color(0xFF334155)
    }
    val border = if (isDarkTheme) Color(0xFF334155) else Color(0xFFCBD5E1)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, border.copy(alpha = if (enabled) 0.9f else 0.4f)),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .testTag(testTag)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (iconLeading) {
                Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(16.dp))
            }
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = fg
            )
            if (!iconLeading) {
                Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(16.dp))
            }
        }
    }
}
