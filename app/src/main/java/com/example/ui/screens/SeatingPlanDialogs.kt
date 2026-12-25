package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AirlineSeatReclineNormal
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DeskPosition
import com.example.data.model.DoorPosition
import com.example.data.model.SeatingConfig
import com.example.data.model.SeatingPlacementMode
import com.example.data.model.SeatingPlanState
import com.example.data.model.Student
import com.example.data.model.WindowPosition
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkCardGlass
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTurquoise
import com.example.util.SeatingPlanHelper
import com.example.util.TurkishTextHelper

private data class SeatingModeOption(
    val id: String,
    val icon: String,
    val title: String,
    val subtitle: String,
    val accentColor: Color
)

/**
 * Koltuk Tıklandığında Açılan Detay ve Hızlı İşlem Penceresi
 */
@Composable
internal fun SeatDetailDialog(
    seatId: String,
    student: Student,
    isPinned: Boolean,
    isPriority: Boolean,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onStartSwap: () -> Unit,
    onChangeStudentForSeat: () -> Unit = {},
    onTogglePin: () -> Unit,
    onTogglePriority: () -> Unit,
    onEmptySeat: () -> Unit
) {
    val isGirl = student.gender.equals("Kız", ignoreCase = true)
    val seatInfo = SeatingPlanHelper.parseSeatId(seatId)
    val coordLabel = seatInfo?.let {
        "${it.groupIndex + 1}. Grup • ${it.rowIndex + 1}. Sıra • ${it.seatIndex + 1}. Koltuk"
    } ?: "No ${student.studentNumber}"
    val headerGradient = if (isGirl) {
        Brush.linearGradient(
            if (isDarkTheme) listOf(Color(0xFF831843), Color(0xFF9D174D), Color(0xFFBE185D))
            else listOf(Color(0xFFBE185D), Color(0xFFDB2777), Color(0xFFEC4899))
        )
    } else {
        CommDesignTokens.royalGradient(isDarkTheme)
    }

    val surfaceBg = if (isDarkTheme) Color(0xFF0F1E36) else Color.White
    val cardBg = if (isDarkTheme) Color(0xFF162744) else Color(0xFFF8FAFC)
    val cardBorder = if (isDarkTheme) BirizDarkCardBorder else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, cardBorder),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .widthIn(max = 460.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = TurkishTextHelper.toTurkishUpperCase(student.fullName),
                    subtitle = "No ${student.studentNumber} • $coordLabel",
                    icon = Icons.Default.AirlineSeatReclineNormal,
                    gradient = headerGradient,
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Başka Öğrenci Seç (Vurgulu Şerit Buton)
                    Surface(
                        onClick = onChangeStudentForSeat,
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDarkTheme) Color(0x2828B8C2) else Color(0xFFE6FAF8),
                        border = BorderStroke(1.dp, BirizTurquoise.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("dialog_change_student_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(BirizTurquoise.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Person,
                                    contentDescription = null,
                                    tint = if (isDarkTheme) BirizTurquoise else Color(0xFF0F766E),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Başka Öğrenci Seç",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    color = if (isDarkTheme) Color.White else Color(0xFF0F766E)
                                )
                                Text(
                                    text = "Ayaktaki veya sınıftaki öğrenciyi ata",
                                    fontSize = 11.sp,
                                    color = if (isDarkTheme) Color(0xFF99F6E4) else Color(0xFF0D9488)
                                )
                            }
                        }
                    }

                    // 2x2 Eylem Kutuları
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SeatActionTile(
                            icon = Icons.Default.SwapHoriz,
                            title = "Yer Değiştir",
                            subtitle = "Koltuk takası",
                            accentColor = Color(0xFF3B82F6),
                            isActive = false,
                            isDarkTheme = isDarkTheme,
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dialog_swap_seat_button"),
                            onClick = onStartSwap
                        )

                        SeatActionTile(
                            icon = if (isPinned) Icons.Default.LockOpen else Icons.Default.Lock,
                            title = if (isPinned) "Kilidi Aç" else "Koltuğa Kilitle",
                            subtitle = if (isPinned) "Sabit kilit aktif" else "Dağıtımda sabit",
                            accentColor = BirizAmber,
                            isActive = isPinned,
                            isDarkTheme = isDarkTheme,
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dialog_toggle_pin_button"),
                            onClick = onTogglePin
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SeatActionTile(
                            icon = Icons.Default.Visibility,
                            title = if (isPriority) "Önceliği Kaldır" else "Ön Sıra Önceliği",
                            subtitle = if (isPriority) "Ön sıra aktif" else "Gözlük / boy",
                            accentColor = Color(0xFF8B5CF6),
                            isActive = isPriority,
                            isDarkTheme = isDarkTheme,
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dialog_toggle_priority_button"),
                            onClick = onTogglePriority
                        )

                        SeatActionTile(
                            icon = Icons.Default.Delete,
                            title = "Koltuğu Boşalt",
                            subtitle = "Sıradan kaldır",
                            accentColor = Color(0xFFEF4444),
                            isActive = true,
                            isDestructive = true,
                            isDarkTheme = isDarkTheme,
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            textPrimary = textPrimary,
                            textSecondary = textSecondary,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dialog_empty_seat_button"),
                            onClick = onEmptySeat
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeatActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accentColor: Color,
    isActive: Boolean,
    isDestructive: Boolean = false,
    isDarkTheme: Boolean,
    cardBg: Color,
    cardBorder: Color,
    textPrimary: Color,
    textSecondary: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bg = when {
        isDestructive -> if (isDarkTheme) Color(0x28EF4444) else Color(0xFFFEF2F2)
        isActive -> accentColor.copy(alpha = if (isDarkTheme) 0.22f else 0.12f)
        else -> cardBg
    }
    val border = when {
        isDestructive -> if (isDarkTheme) Color(0x60EF4444) else Color(0xFFFECACA)
        isActive -> accentColor
        else -> cardBorder
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = BorderStroke(if (isActive && !isDestructive) 1.5.dp else 1.dp, border),
        modifier = modifier.height(74.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accentColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = if (isDestructive) Color(0xFFDC2626) else if (isActive) accentColor else textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 10.sp,
                    color = if (isDestructive) Color(0xFFB91C1C).copy(alpha = 0.85f) else textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Akıllı Dağıtım Modları Penceresi (2 Sütun x 4 Satır)
 */
@Composable
internal fun AutoAssignModalDialog(
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSelectMode: (SeatingPlacementMode) -> Unit,
    onOpenPlannedWizard: () -> Unit
) {
    val modes = remember {
        listOf(
            SeatingModeOption("planned", "🪄", "Planlı Sihirbaz", "Özel kurallı dağıtım", Color(0xFF8B5CF6)),
            SeatingModeOption("random", "🎲", "Rastgele Dağıt", "Karma yerleşim", Color(0xFF3B82F6)),
            SeatingModeOption("gender_balanced", "👫", "Kız - Erkek", "Dengeli eşleşme", Color(0xFFEC4899)),
            SeatingModeOption("alphabetical", "🔤", "Alfabetik (A-Z)", "İsim sırasıyla", Color(0xFF10B981)),
            SeatingModeOption("number_order", "🔢", "Okul No Sıralı", "Numara sırasıyla", Color(0xFFF59E0B)),
            SeatingModeOption("front_to_back", "⬇️", "Arkaya Kaydır", "1 kademe rotasyon", Color(0xFF0284C7)),
            SeatingModeOption("groups_shift", "↔️", "Grupları Kaydır", "Yana grup geçişi", Color(0xFF0D9488)),
            SeatingModeOption("manual", "👆", "Elle Yerleştir", "Dokunarak seç", Color(0xFF06B6D4))
        )
    }

    val surfaceBg = if (isDarkTheme) Color(0xFF0F1E36) else Color.White
    val cardBg = if (isDarkTheme) Color(0xFF162744) else Color(0xFFF8FAFC)
    val cardBorder = if (isDarkTheme) BirizDarkCardBorder else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, cardBorder),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .widthIn(max = 500.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Akıllı Dağıtım",
                    subtitle = "Yerleştirme veya kaydırma modu",
                    icon = Icons.Default.AutoAwesome,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (row in 0 until 4) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (col in 0 until 2) {
                                val item = modes[row * 2 + col]
                                val isFeatured = item.id == "planned"
                                Surface(
                                    onClick = {
                                        onDismiss()
                                        when (item.id) {
                                            "planned" -> onOpenPlannedWizard()
                                            "random" -> onSelectMode(SeatingPlacementMode.RANDOM)
                                            "gender_balanced" -> onSelectMode(SeatingPlacementMode.GENDER_BALANCED)
                                            "alphabetical" -> onSelectMode(SeatingPlacementMode.ALPHABETICAL)
                                            "number_order" -> onSelectMode(SeatingPlacementMode.NUMBER_ORDER)
                                            "front_to_back" -> onSelectMode(SeatingPlacementMode.ROTATE_FRONT_TO_BACK)
                                            "groups_shift" -> onSelectMode(SeatingPlacementMode.ROTATE_GROUPS_SHIFT)
                                            "manual" -> onSelectMode(SeatingPlacementMode.MANUAL)
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isFeatured) {
                                        item.accentColor.copy(alpha = if (isDarkTheme) 0.22f else 0.10f)
                                    } else cardBg,
                                    border = BorderStroke(
                                        if (isFeatured) 1.5.dp else 1.dp,
                                        if (isFeatured) item.accentColor.copy(alpha = 0.7f) else cardBorder
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(70.dp)
                                        .testTag("mode_${item.id}")
                                ) {
                                    Row(modifier = Modifier.fillMaxSize()) {
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .fillMaxHeight()
                                                .background(item.accentColor)
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(item.accentColor.copy(alpha = 0.16f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(item.icon, fontSize = 16.sp)
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = item.title,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp,
                                                    color = textPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = item.subtitle,
                                                    fontSize = 9.5.sp,
                                                    color = textSecondary,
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
                }
            }
        }
    }
}

/**
 * Elle Yerleştirme Başlangıç Seçenekleri Penceresi
 */
@Composable
internal fun ManualModeOptionsDialog(
    seatedCount: Int,
    unassignedCount: Int,
    hasPinnedStudents: Boolean,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onClearAll: () -> Unit,
    onKeepPinned: () -> Unit,
    onEditCurrent: () -> Unit
) {
    val surfaceBg = if (isDarkTheme) Color(0xFF0F1E36) else Color.White
    val cardBorder = if (isDarkTheme) BirizDarkCardBorder else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, cardBorder),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 440.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Elle Yerleştirme",
                    subtitle = "$seatedCount oturan • $unassignedCount ayakta",
                    icon = Icons.Default.TouchApp,
                    gradient = CommDesignTokens.royalGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CommGradientActionButton(
                        text = "Tüm Sınıfı Ayağa Kaldır",
                        icon = Icons.Default.Person,
                        gradient = CommDesignTokens.heroGradient(isDarkTheme),
                        onClick = onClearAll,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manual_mode_clear_all_button")
                    )

                    if (hasPinnedStudents) {
                        OutlinedButton(
                            onClick = onKeepPinned,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, BirizAmber.copy(alpha = 0.7f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = textPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("manual_mode_keep_pinned_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = BirizAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Kilitliler Kalsın, Diğerlerini Kaldır",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onEditCurrent,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, cardBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = textPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("manual_mode_keep_current_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = BirizTurquoise,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Mevcut Planda Düzenle",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

/**
 * Planı Sıfırla Güvenlik Onay Penceresi
 */
@Composable
internal fun ClearSeatingPlanConfirmDialog(
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onClearKeepPinned: () -> Unit,
    onClearAll: () -> Unit
) {
    val surfaceBg = if (isDarkTheme) Color(0xFF0F1E36) else Color.White
    val cardBorder = if (isDarkTheme) BirizDarkCardBorder else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF475569)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, cardBorder),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 440.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Planı Sıfırla",
                    subtitle = "Koltuk yerleşimleri temizlenir",
                    icon = Icons.Default.DeleteSweep,
                    gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Kilitli öğrencileri koruyabilir veya tüm koltukları boşaltabilirsiniz.",
                        fontSize = 13.sp,
                        color = textSecondary,
                        lineHeight = 18.sp
                    )

                    OutlinedButton(
                        onClick = onClearKeepPinned,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BirizAmber.copy(alpha = 0.7f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = textPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = BirizAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Kilitliler Kalsın", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }

                    CommGradientActionButton(
                        text = "Tüm Koltukları Boşalt",
                        icon = Icons.Default.Delete,
                        gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                        onClick = onClearAll,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * Boş (veya Seçilen) Koltuğa Öğrenci Seçme Penceresi
 */
@Composable
internal fun AssignStudentDialog(
    seatId: String,
    unassignedStudents: List<Student>,
    allStudents: List<Student>,
    seatingPlanState: SeatingPlanState,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSelectStudent: (studentId: String, shouldPin: Boolean) -> Unit
) {
    val seatInfo = SeatingPlanHelper.parseSeatId(seatId)
    val coordLabel = seatInfo?.let {
        "${it.groupIndex + 1}. Grup • ${it.rowIndex + 1}. Sıra • ${it.seatIndex + 1}. Koltuk"
    } ?: "Koltuk Seçimi"

    var searchQuery by remember { mutableStateOf("") }
    var activeTab by remember(unassignedStudents.size) {
        mutableIntStateOf(if (unassignedStudents.isNotEmpty()) 0 else 1)
    }
    var genderFilter by remember { mutableStateOf("ALL") }
    var pinOnAssign by remember { mutableStateOf(false) }

    val seatedStudents = remember(allStudents, unassignedStudents) {
        val unassignedIds = unassignedStudents.map { it.id }.toSet()
        allStudents
            .filter { !unassignedIds.contains(it.id) }
            .sortedBy { it.studentNumber.toIntOrNull() ?: 9999 }
    }

    val deskNeighbors = remember(seatId, seatingPlanState, allStudents) {
        if (seatInfo == null) emptyList()
        else {
            (0 until seatingPlanState.config.peoplePerRow)
                .filter { it != seatInfo.seatIndex }
                .mapNotNull { sIdx ->
                    val neighborSeatId = "g${seatInfo.groupIndex}-r${seatInfo.rowIndex}-s$sIdx"
                    val neighborStudentId = seatingPlanState.assignments[neighborSeatId]
                    allStudents.firstOrNull { it.id == neighborStudentId }
                }
        }
    }

    val seatByStudentId = remember(seatingPlanState.assignments) {
        seatingPlanState.assignments.entries.associate { (sId, stId) -> stId to sId }
    }

    val baseList = if (activeTab == 0) unassignedStudents else seatedStudents
    val filteredList = remember(baseList, searchQuery, genderFilter) {
        val q = TurkishTextHelper.toTurkishUpperCase(searchQuery.trim())
        baseList.filter { st ->
            val matchesGender = when (genderFilter) {
                "GIRL" -> st.gender.equals("Kız", ignoreCase = true)
                "BOY" -> !st.gender.equals("Kız", ignoreCase = true)
                else -> true
            }
            val matchesQuery = q.isBlank() ||
                st.studentNumber.contains(q, ignoreCase = true) ||
                TurkishTextHelper.toTurkishUpperCase(st.fullName).contains(q)
            matchesGender && matchesQuery
        }
    }

    val surfaceBg = if (isDarkTheme) Color(0xFF0F1E36) else Color.White
    val cardBorder = if (isDarkTheme) BirizDarkCardBorder else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, cardBorder),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
                .padding(horizontal = 14.dp)
                .widthIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                CommGradientDialogHeader(
                    title = "Öğrenci Seç",
                    subtitle = coordLabel,
                    icon = Icons.Default.AirlineSeatReclineNormal,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Sıra arkadaşı bilgisi
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDarkTheme) Color(0x30334E68) else Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val neighborText = if (deskNeighbors.isEmpty()) {
                            "Yan koltuk boş"
                        } else {
                            "Sıra Arkadaşı: " + deskNeighbors.joinToString(", ") {
                                "${it.studentNumber} ${TurkishTextHelper.toTurkishUpperCase(it.fullName)}"
                            }
                        }
                        Text(
                            text = neighborText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }

                    // Sekme Seçici (48.dp)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = { activeTab = 0 },
                            shape = RoundedCornerShape(12.dp),
                            color = if (activeTab == 0) BirizNavyPrimary else if (isDarkTheme) Color(0x28334E68) else Color(0xFFF1F5F9),
                            border = BorderStroke(1.dp, if (activeTab == 0) BirizNavyPrimary else cardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("assign_tab_standing")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Text(
                                    text = "Ayaktakiler (${unassignedStudents.size})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (activeTab == 0) Color.White else textPrimary
                                )
                            }
                        }

                        Surface(
                            onClick = { activeTab = 1 },
                            shape = RoundedCornerShape(12.dp),
                            color = if (activeTab == 1) BirizNavyPrimary else if (isDarkTheme) Color(0x28334E68) else Color(0xFFF1F5F9),
                            border = BorderStroke(1.dp, if (activeTab == 1) BirizNavyPrimary else cardBorder),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("assign_tab_seated")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Text(
                                    text = "Oturanlar (${seatedStudents.size})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (activeTab == 1) Color.White else textPrimary
                                )
                            }
                        }
                    }

                    // Arama Çubuğu
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Ad veya okul no ara...", fontSize = 12.5.sp) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null,
                                tint = BirizTurquoise,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Temizle",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BirizTurquoise,
                            unfocusedBorderColor = cardBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("assign_student_search_input")
                    )

                    // Cinsiyet Filtresi + Kilitle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("ALL" to "Tümü", "GIRL" to "Kız", "BOY" to "Erkek").forEach { (code, label) ->
                                val selected = genderFilter == code
                                Surface(
                                    onClick = { genderFilter = code },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) BirizTurquoise.copy(alpha = 0.18f) else Color.Transparent,
                                    border = BorderStroke(1.dp, if (selected) BirizTurquoise else cardBorder),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        Text(
                                            text = label,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) (if (isDarkTheme) BirizTurquoise else Color(0xFF0F766E)) else textSecondary
                                        )
                                    }
                                }
                            }
                        }

                        Surface(
                            onClick = { pinOnAssign = !pinOnAssign },
                            shape = RoundedCornerShape(10.dp),
                            color = if (pinOnAssign) BirizAmber.copy(alpha = 0.16f) else Color.Transparent,
                            border = BorderStroke(1.dp, if (pinOnAssign) BirizAmber else cardBorder),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp)
                            ) {
                                Icon(
                                    imageVector = if (pinOnAssign) Icons.Default.Lock else Icons.Default.LockOpen,
                                    contentDescription = "Kilitle",
                                    tint = if (pinOnAssign) BirizAmber else textSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Kilitle",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (pinOnAssign) BirizAmber else textSecondary
                                )
                            }
                        }
                    }

                    // Liste
                    if (filteredList.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = if (activeTab == 0 && unassignedStudents.isEmpty()) {
                                        "Tüm öğrenciler yerleşti"
                                    } else {
                                        "Uygun öğrenci bulunamadı"
                                    },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textSecondary,
                                    textAlign = TextAlign.Center
                                )
                                if (activeTab == 0 && unassignedStudents.isEmpty() && seatedStudents.isNotEmpty()) {
                                    OutlinedButton(
                                        onClick = { activeTab = 1 },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text("Oturanlardan Seç (${seatedStudents.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredList, key = { it.id }) { student ->
                                val isGirl = student.gender.equals("Kız", ignoreCase = true)
                                val accent = if (isGirl) Color(0xFFEC4899) else Color(0xFF0EA5E9)
                                val currentSeatId = seatByStudentId[student.id]
                                val currentCoord = currentSeatId?.let { SeatingPlanHelper.parseSeatId(it) }
                                val isPriority = seatingPlanState.priorityStudents.contains(student.id) || student.isPriority

                                Surface(
                                    onClick = { onSelectStudent(student.id, pinOnAssign) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isDarkTheme) Color(0xFF162744) else Color.White,
                                    border = BorderStroke(1.dp, cardBorder),
                                    shadowElevation = 1.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .testTag("assign_dialog_student_${student.studentNumber}")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .height(56.dp)
                                                .background(accent)
                                        )
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = accent.copy(alpha = 0.14f)
                                                ) {
                                                    Text(
                                                        text = student.studentNumber,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = accent,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Text(
                                                            text = TurkishTextHelper.toTurkishUpperCase(student.fullName),
                                                            fontWeight = FontWeight.Bold,
                                                            fontSize = 12.5.sp,
                                                            color = textPrimary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (isPriority) {
                                                            Text("👓", fontSize = 11.sp)
                                                        }
                                                    }
                                                    if (currentCoord != null) {
                                                        Text(
                                                            text = "${currentCoord.groupIndex + 1}. Grup • ${currentCoord.rowIndex + 1}. Sıra",
                                                            fontSize = 10.5.sp,
                                                            color = BirizAmber,
                                                            fontWeight = FontWeight.SemiBold
                                                        )
                                                    }
                                                }
                                            }

                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = if (currentCoord != null) {
                                                    BirizAmber.copy(alpha = 0.16f)
                                                } else {
                                                    BirizTurquoise.copy(alpha = 0.16f)
                                                }
                                            ) {
                                                Text(
                                                    text = if (currentCoord != null) "Taşı" else "Oturt",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (currentCoord != null) Color(0xFFB45309) else Color(0xFF0F766E),
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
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
        }
    }
}

/**
 * Sınıf Mimarisi & Sıra Düzeni Ayarları Penceresi
 */
@Composable
internal fun SeatingConfigDialog(
    currentConfig: SeatingConfig,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSave: (SeatingConfig) -> Unit
) {
    var groupCount by remember(currentConfig) { mutableIntStateOf(currentConfig.groupCount) }
    var peoplePerRow by remember(currentConfig) { mutableIntStateOf(currentConfig.peoplePerRow) }
    var rowsPerGroup by remember(currentConfig) {
        mutableStateOf(currentConfig.rowsPerGroup.toMutableList().also { list ->
            while (list.size < 6) list.add(5)
        })
    }
    var windowPosition by remember(currentConfig) { mutableStateOf(currentConfig.windowPosition) }
    var doorPosition by remember(currentConfig) { mutableStateOf(currentConfig.doorPosition) }
    var selectedDoorFacade by remember(currentConfig) { mutableStateOf(currentConfig.doorPosition.facade) }
    var deskPosition by remember(currentConfig) { mutableStateOf(currentConfig.deskPosition) }

    val surfaceBg = if (isDarkTheme) Color(0xFF0F1E36) else Color.White
    val cardBg = if (isDarkTheme) Color(0xFF162744) else Color(0xFFF8FAFC)
    val cardBorder = if (isDarkTheme) BirizDarkCardBorder else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
    val totalSeatsPreview = (0 until groupCount).sumOf { rowsPerGroup.getOrElse(it) { 5 } } * peoplePerRow

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, cardBorder),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 14.dp)
                .widthIn(max = 520.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                CommGradientDialogHeader(
                    title = "Sıra Düzeni",
                    subtitle = "$groupCount Grup • $totalSeatsPreview Toplam Koltuk",
                    icon = Icons.Default.Settings,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Kart 1: Grup ve Sıra Kapasitesi
                    ConfigSectionCard(
                        accentColor = BirizTurquoise,
                        cardBg = cardBg,
                        cardBorder = cardBorder
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ConfigStepperRow(
                                label = "Grup Sayısı",
                                valueText = "$groupCount Grup",
                                canDecrement = groupCount > 1,
                                canIncrement = groupCount < 6,
                                isDarkTheme = isDarkTheme,
                                textPrimary = textPrimary,
                                cardBorder = cardBorder,
                                onDecrement = { if (groupCount > 1) groupCount-- },
                                onIncrement = {
                                    if (groupCount < 6) {
                                        groupCount++
                                        while (rowsPerGroup.size < groupCount) rowsPerGroup.add(5)
                                    }
                                }
                            )

                            HorizontalDivider(color = cardBorder.copy(alpha = 0.6f))

                            val peopleLabels = mapOf(1 to "Tekli (1)", 2 to "İkili (2)", 3 to "Üçlü (3)", 4 to "Dörtlü (4)")
                            ConfigStepperRow(
                                label = "Sıra Başına",
                                valueText = peopleLabels[peoplePerRow] ?: "$peoplePerRow",
                                canDecrement = peoplePerRow > 1,
                                canIncrement = peoplePerRow < 4,
                                isDarkTheme = isDarkTheme,
                                textPrimary = textPrimary,
                                cardBorder = cardBorder,
                                onDecrement = { if (peoplePerRow > 1) peoplePerRow-- },
                                onIncrement = { if (peoplePerRow < 4) peoplePerRow++ }
                            )

                            HorizontalDivider(color = cardBorder.copy(alpha = 0.6f))

                            Text(
                                text = "Grup Sıra Sayıları",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp,
                                color = textSecondary
                            )

                            for (g in 0 until groupCount) {
                                val currentRows = rowsPerGroup.getOrElse(g) { 5 }
                                ConfigStepperRow(
                                    label = "${g + 1}. Grup",
                                    valueText = "$currentRows Sıra",
                                    canDecrement = currentRows > 1,
                                    canIncrement = currentRows < 8,
                                    isDarkTheme = isDarkTheme,
                                    textPrimary = textPrimary,
                                    cardBorder = cardBorder,
                                    onDecrement = {
                                        if (currentRows > 1) {
                                            val newList = rowsPerGroup.toMutableList()
                                            newList[g] = currentRows - 1
                                            rowsPerGroup = newList
                                        }
                                    },
                                    onIncrement = {
                                        if (currentRows < 8) {
                                            val newList = rowsPerGroup.toMutableList()
                                            newList[g] = currentRows + 1
                                            rowsPerGroup = newList
                                        }
                                    }
                                )
                            }
                        }
                    }

                    // Kart 2: Sınıf Mimarisi (Pencere, Kapı, Öğretmen Masası)
                    ConfigSectionCard(
                        accentColor = Color(0xFF3B82F6),
                        cardBg = cardBg,
                        cardBorder = cardBorder
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            // Pencere Konumu
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("🪟 Pencere", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = textPrimary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        WindowPosition.LEFT to "Sol",
                                        WindowPosition.RIGHT to "Sağ",
                                        WindowPosition.BACK to "Arka",
                                        WindowPosition.NONE to "Yok"
                                    ).forEach { (pos, label) ->
                                        ConfigSelectPill(
                                            label = label,
                                            selected = windowPosition == pos,
                                            accent = Color(0xFF0284C7),
                                            isDarkTheme = isDarkTheme,
                                            cardBorder = cardBorder,
                                            onClick = { windowPosition = pos }
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = cardBorder.copy(alpha = 0.6f))

                            // Kapı Konumu
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("🚪 Kapı", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = textPrimary)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("Sağ" to "Sağ", "Sol" to "Sol", "Ön" to "Ön", "Arka" to "Arka", "Yok" to "Yok").forEach { (facadeCode, label) ->
                                        ConfigSelectPill(
                                            label = label,
                                            selected = selectedDoorFacade == facadeCode,
                                            accent = BirizAmber,
                                            isDarkTheme = isDarkTheme,
                                            cardBorder = cardBorder,
                                            onClick = {
                                                selectedDoorFacade = facadeCode
                                                doorPosition = when (facadeCode) {
                                                    "Sağ" -> DoorPosition.SAG_ON
                                                    "Sol" -> DoorPosition.SOL_ON
                                                    "Ön" -> DoorPosition.ON_SAG
                                                    "Arka" -> DoorPosition.ARKA_SAG
                                                    else -> DoorPosition.NONE
                                                }
                                            }
                                        )
                                    }
                                }

                                if (selectedDoorFacade != "Yok") {
                                    val subOptions = when (selectedDoorFacade) {
                                        "Sağ" -> listOf(DoorPosition.SAG_ON to "Sağ Ön", DoorPosition.SAG_ARKA to "Sağ Arka")
                                        "Sol" -> listOf(DoorPosition.SOL_ON to "Sol Ön", DoorPosition.SOL_ARKA to "Sol Arka")
                                        "Ön" -> listOf(DoorPosition.ON_SOL to "Ön Sol", DoorPosition.ON_SAG to "Ön Sağ")
                                        "Arka" -> listOf(DoorPosition.ARKA_SOL to "Arka Sol", DoorPosition.ARKA_SAG to "Arka Sağ")
                                        else -> emptyList()
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        subOptions.forEach { (pos, label) ->
                                            ConfigSelectPill(
                                                label = label,
                                                selected = doorPosition == pos,
                                                accent = BirizAmber,
                                                isDarkTheme = isDarkTheme,
                                                cardBorder = cardBorder,
                                                onClick = { doorPosition = pos }
                                            )
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = cardBorder.copy(alpha = 0.6f))

                            // Öğretmen Masası
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("👩‍🏫 Öğretmen Masası", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = textPrimary)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        DeskPosition.LEFT to "Sol Ön",
                                        DeskPosition.CENTER to "Orta Ön",
                                        DeskPosition.RIGHT to "Sağ Ön"
                                    ).forEach { (pos, label) ->
                                        ConfigSelectPill(
                                            label = label,
                                            selected = deskPosition == pos,
                                            accent = Color(0xFF10B981),
                                            isDarkTheme = isDarkTheme,
                                            cardBorder = cardBorder,
                                            modifier = Modifier.weight(1f),
                                            onClick = { deskPosition = pos }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = cardBorder)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Vazgeç", fontWeight = FontWeight.SemiBold, color = textSecondary)
                    }

                    CommGradientActionButton(
                        text = "Düzeni Güncelle",
                        icon = Icons.Default.Check,
                        gradient = CommDesignTokens.heroGradient(isDarkTheme),
                        onClick = {
                            val finalRows = rowsPerGroup.take(groupCount)
                            onSave(
                                currentConfig.copy(
                                    groupCount = groupCount,
                                    peoplePerRow = peoplePerRow,
                                    rowsPerGroup = finalRows,
                                    windowPosition = windowPosition,
                                    doorPosition = doorPosition,
                                    deskPosition = deskPosition
                                )
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ConfigSectionCard(
    accentColor: Color,
    cardBg: Color,
    cardBorder: Color,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .padding(vertical = 12.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accentColor)
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun ConfigStepperRow(
    label: String,
    valueText: String,
    canDecrement: Boolean,
    canIncrement: Boolean,
    isDarkTheme: Boolean,
    textPrimary: Color,
    cardBorder: Color,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = textPrimary
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = onDecrement,
                enabled = canDecrement
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (canDecrement) (if (isDarkTheme) Color(0x35334E68) else Color(0xFFE2E8F0))
                            else Color.Transparent
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = "Azalt",
                        tint = if (canDecrement) textPrimary else Color.Gray.copy(alpha = 0.4f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = valueText,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.5.sp,
                color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 66.dp)
            )

            IconButton(
                onClick = onIncrement,
                enabled = canIncrement
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (canIncrement) (if (isDarkTheme) Color(0x35334E68) else Color(0xFFE2E8F0))
                            else Color.Transparent
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Arttır",
                        tint = if (canIncrement) textPrimary else Color.Gray.copy(alpha = 0.4f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ConfigSelectPill(
    label: String,
    selected: Boolean,
    accent: Color,
    isDarkTheme: Boolean,
    cardBorder: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = if (isDarkTheme) 0.25f else 0.14f) else Color.Transparent,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) accent else cardBorder),
        modifier = modifier.height(48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) (if (isDarkTheme) Color.White else accent) else (if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF475569)),
                maxLines = 1
            )
        }
    }
}
