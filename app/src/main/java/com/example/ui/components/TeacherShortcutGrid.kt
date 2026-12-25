package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.ui.theme.birizTintedCardBrush
import com.example.ui.theme.birizVibrantIconBrush

data class TeacherShortcutItem(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val accentColor: Color,
    val testTag: String,
    val badgeCount: Int = 0,
    val statusTag: String? = null,
    val onClick: () -> Unit
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun CustomizableTeacherShortcutGrid(
    visibleItems: List<TeacherShortcutItem>,
    hiddenItems: List<TeacherShortcutItem>,
    columns: Int,
    compactColumnsPreference: Int,
    showDensityToggle: Boolean,
    isEditMode: Boolean,
    selectedEditId: String?,
    isDarkTheme: Boolean,
    onEnterEditMode: (initialSelectedId: String?) -> Unit,
    onExitEditMode: () -> Unit,
    onSelectEditTile: (String) -> Unit,
    onFocusTileForDrag: (String) -> Unit,
    onMoveItem: (fromId: String, toId: String) -> Unit,
    onShiftSelected: (delta: Int) -> Unit,
    onToggleHideItem: (String) -> Unit,
    onChangeCompactColumns: (Int) -> Unit,
    onResetLayout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val safeColumns = columns.coerceAtLeast(2)

    val tileBounds = remember { mutableStateMapOf<String, Rect>() }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    var lastSwapTimeMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isEditMode) {
        if (!isEditMode) {
            draggingId = null
            dragOffset = Offset.Zero
        }
    }

    LaunchedEffect(visibleItems.map { it.id }) {
        val activeIds = visibleItems.map { it.id }.toSet()
        tileBounds.keys.toList().forEach { key ->
            if (key !in activeIds) tileBounds.remove(key)
        }
    }

    val currentOnMoveItem by rememberUpdatedState(onMoveItem)
    val currentVisibleIds by rememberUpdatedState(visibleItems.map { it.id }.toSet())

    val wiggleTransition = rememberInfiniteTransition(label = "shortcut_edit_wiggle")
    val wigglePhase by wiggleTransition.animateFloat(
        initialValue = -0.85f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 360, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "wiggle_deg"
    )

    val selectedItem = remember(visibleItems, selectedEditId) {
        visibleItems.firstOrNull { it.id == selectedEditId }
    }
    val selectedIndex = remember(visibleItems, selectedEditId) {
        visibleItems.indexOfFirst { it.id == selectedEditId }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Bölüm Başlığı (Normal Modda: HIZLI KISAYOLLAR + Düzenle Butonu)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "HIZLI KISAYOLLAR",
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
            if (!isEditMode) {
                Surface(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onEnterEditMode(null)
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = if (isDarkTheme) Color.White.copy(alpha = 0.07f) else Color.White,
                    border = BorderStroke(
                        1.dp,
                        if (isDarkTheme) Color.White.copy(alpha = 0.12f) else Color(0xFFD8E1EC)
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("teacher_home_edit_shortcuts_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Kısayol düzenini özelleştir",
                            tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Düzenle",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                        )
                    }
                }
            }
        }

        // Düzenleme Modu Kontrol Paneli
        AnimatedVisibility(
            visible = isEditMode,
            enter = fadeIn(tween(180)) + expandVertically(tween(220)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(200))
        ) {
            ShortcutEditControlBanner(
                selectedItem = selectedItem,
                canMoveLeft = selectedIndex > 0,
                canMoveRight = selectedIndex in 0 until visibleItems.lastIndex,
                canHideSelected = visibleItems.size > 1,
                compactColumnsPreference = compactColumnsPreference,
                showDensityToggle = showDensityToggle,
                isDarkTheme = isDarkTheme,
                onDone = onExitEditMode,
                onReset = onResetLayout,
                onChangeCompactColumns = onChangeCompactColumns,
                onShiftSelected = onShiftSelected,
                onHideSelected = {
                    selectedItem?.let { onToggleHideItem(it.id) }
                }
            )
        }

        // Özelleştirilebilir Kısayol Izgarası (Sürükle-Bırak + Dokun-Değiştir)
        val rows = visibleItems.chunked(safeColumns)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            rows.forEachIndexed { rowIdx, rowItems ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zIndex(if (rowItems.any { it.id == draggingId }) 10f else 0f),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    rowItems.forEachIndexed { colIdx, item ->
                        val flatIndex = rowIdx * safeColumns + colIdx
                        val isDragging = draggingId == item.id
                        val isSelected = isEditMode && selectedEditId == item.id

                        val scale by animateFloatAsState(
                            targetValue = when {
                                isDragging -> 1.07f
                                isSelected -> 1.02f
                                else -> 1f
                            },
                            animationSpec = tween(durationMillis = 150),
                            label = "tile_scale"
                        )
                        val targetRotation = if (isEditMode && !isDragging) {
                            if (flatIndex % 2 == 0) wigglePhase else -wigglePhase
                        } else {
                            0f
                        }

                        val dragModifier = if (isEditMode) {
                            Modifier.pointerInput(true, item.id) {
                                detectDragGestures(
                                    onDragStart = {
                                        draggingId = item.id
                                        dragOffset = Offset.Zero
                                        onFocusTileForDrag(item.id)
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        if (draggingId != item.id) return@detectDragGestures
                                        dragOffset += dragAmount

                                        val currentRect = tileBounds[item.id] ?: return@detectDragGestures
                                        val draggedCenter = currentRect.center + dragOffset
                                        val now = System.currentTimeMillis()
                                        if (now - lastSwapTimeMs < 130L) return@detectDragGestures

                                        val targetEntry = tileBounds.entries.firstOrNull { (otherId, rect) ->
                                            if (otherId == item.id || otherId !in currentVisibleIds) return@firstOrNull false
                                            val insetX = rect.width * 0.10f
                                            val insetY = rect.height * 0.10f
                                            draggedCenter.x in (rect.left + insetX)..(rect.right - insetX) &&
                                                draggedCenter.y in (rect.top + insetY)..(rect.bottom - insetY)
                                        }

                                        if (targetEntry != null) {
                                            lastSwapTimeMs = now
                                            val deltaCenter = targetEntry.value.center - currentRect.center
                                            dragOffset -= deltaCenter
                                            currentOnMoveItem(item.id, targetEntry.key)
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                    },
                                    onDragEnd = {
                                        if (draggingId == item.id) {
                                            draggingId = null
                                            dragOffset = Offset.Zero
                                        }
                                    },
                                    onDragCancel = {
                                        if (draggingId == item.id) {
                                            draggingId = null
                                            dragOffset = Offset.Zero
                                        }
                                    }
                                )
                            }
                        } else {
                            Modifier
                        }

                        EditableTeacherShortcutTile(
                            item = item,
                            isDarkTheme = isDarkTheme,
                            isEditMode = isEditMode,
                            isSelected = isSelected,
                            isDragging = isDragging,
                            isCompactWide = safeColumns == 2,
                            onTap = {
                                if (isEditMode) {
                                    onSelectEditTile(item.id)
                                } else {
                                    item.onClick()
                                }
                            },
                            onLongPress = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onEnterEditMode(item.id)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .zIndex(if (isDragging) 20f else 0f)
                                .onGloballyPositioned { coords ->
                                    tileBounds[item.id] = coords.boundsInRoot()
                                }
                                .then(dragModifier)
                                .graphicsLayer {
                                    translationX = if (isDragging) dragOffset.x else 0f
                                    translationY = if (isDragging) dragOffset.y else 0f
                                    scaleX = scale
                                    scaleY = scale
                                    rotationZ = targetRotation
                                }
                        )
                    }

                    val emptySlots = safeColumns - rowItems.size
                    repeat(emptySlots) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Gizlenen Kısayollar Çekmecesi (Düzenleme Modunda tek dokunuşla geri ekleme)
        AnimatedVisibility(
            visible = isEditMode && hiddenItems.isNotEmpty(),
            enter = fadeIn(tween(180)) + expandVertically(tween(220)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(200))
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isDarkTheme) Color(0xFF0E182D) else Color(0xFFEAF0F7),
                border = BorderStroke(
                    1.dp,
                    if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color(0xFFD5DFEC)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("teacher_home_hidden_shortcuts_tray")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "GİZLENEN KISAYOLLAR (${hiddenItems.size}) • EKLEMEK İÇİN DOKUNUN",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.6.sp,
                        color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        hiddenItems.forEach { hidden ->
                            Surface(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleHideItem(hidden.id)
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isDarkTheme) Color(0xFF152544) else Color.White,
                                border = BorderStroke(
                                    1.dp,
                                    hidden.accentColor.copy(alpha = if (isDarkTheme) 0.45f else 0.30f)
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("teacher_home_restore_${hidden.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = hidden.icon,
                                        contentDescription = null,
                                        tint = if (isDarkTheme) Color.White.copy(alpha = 0.90f) else hidden.accentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = hidden.title,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "${hidden.title} kısayolunu geri ekle",
                                        tint = BirizTurquoise,
                                        modifier = Modifier.size(16.dp)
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

@Composable
private fun ShortcutEditControlBanner(
    selectedItem: TeacherShortcutItem?,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    canHideSelected: Boolean,
    compactColumnsPreference: Int,
    showDensityToggle: Boolean,
    isDarkTheme: Boolean,
    onDone: () -> Unit,
    onReset: () -> Unit,
    onChangeCompactColumns: (Int) -> Unit,
    onShiftSelected: (Int) -> Unit,
    onHideSelected: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isDarkTheme) Color(0xFF132444) else Color.White,
        shadowElevation = if (isDarkTheme) 0.dp else 4.dp,
        border = BorderStroke(1.2.dp, BirizTurquoise.copy(alpha = if (isDarkTheme) 0.55f else 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("teacher_home_edit_banner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kısayol Düzenleme Modu",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                    )
                    Text(
                        text = "Kutuları sürükleyip bırakın veya iki kutuya dokunup yer değiştirin",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = onDone,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BirizTurquoise,
                        contentColor = BirizNavyDark
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("teacher_home_edit_done_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Bitti",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            // Yoğunluk (2'li / 3'lü) + Varsayılana Sıfırla Satırı
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showDensityToggle) {
                    DensityToggleChip(
                        label = "3'lü",
                        icon = Icons.Rounded.ViewModule,
                        selected = compactColumnsPreference == 3,
                        isDarkTheme = isDarkTheme,
                        onClick = { onChangeCompactColumns(3) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("teacher_home_density_3")
                    )
                    DensityToggleChip(
                        label = "2'li",
                        icon = Icons.Rounded.GridView,
                        selected = compactColumnsPreference == 2,
                        isDarkTheme = isDarkTheme,
                        onClick = { onChangeCompactColumns(2) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("teacher_home_density_2")
                    )
                }

                OutlinedButton(
                    onClick = onReset,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isDarkTheme) Color.White.copy(alpha = 0.22f) else Color(0xFFCBD5E1)
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .then(if (!showDensityToggle) Modifier.weight(1f) else Modifier)
                        .testTag("teacher_home_edit_reset_btn")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Sıfırla",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                    )
                }
            }

            // Seçili Kutu İçin Hassas Taşıma & Gizleme Çubuğu
            AnimatedVisibility(
                visible = selectedItem != null,
                enter = fadeIn(tween(140)) + expandVertically(tween(180)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(160))
            ) {
                selectedItem?.let { current ->
                    Surface(
                        shape = RoundedCornerShape(13.dp),
                        color = if (isDarkTheme) Color(0xFF0B162B) else Color(0xFFF3F6FA),
                        border = BorderStroke(
                            1.dp,
                            if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color(0xFFE2E8F0)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = current.icon,
                                contentDescription = null,
                                tint = if (isDarkTheme) BirizTurquoise else current.accentColor,
                                modifier = Modifier.size(17.dp)
                            )
                            Text(
                                text = current.title,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            Surface(
                                onClick = { if (canMoveLeft) onShiftSelected(-1) },
                                enabled = canMoveLeft,
                                shape = RoundedCornerShape(10.dp),
                                color = if (isDarkTheme) Color(0xFF192B4E) else Color.White,
                                border = BorderStroke(
                                    1.dp,
                                    if (isDarkTheme) Color.White.copy(alpha = 0.12f) else Color(0xFFD8E1EC)
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("teacher_home_shift_left_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Sola taşı",
                                        tint = if (canMoveLeft) {
                                            if (isDarkTheme) Color.White else BirizNavyPrimary
                                        } else {
                                            Color.Gray.copy(alpha = 0.45f)
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = { if (canMoveRight) onShiftSelected(1) },
                                enabled = canMoveRight,
                                shape = RoundedCornerShape(10.dp),
                                color = if (isDarkTheme) Color(0xFF192B4E) else Color.White,
                                border = BorderStroke(
                                    1.dp,
                                    if (isDarkTheme) Color.White.copy(alpha = 0.12f) else Color(0xFFD8E1EC)
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("teacher_home_shift_right_btn")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = "Sağa taşı",
                                        tint = if (canMoveRight) {
                                            if (isDarkTheme) Color.White else BirizNavyPrimary
                                        } else {
                                            Color.Gray.copy(alpha = 0.45f)
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            Surface(
                                onClick = { if (canHideSelected) onHideSelected() },
                                enabled = canHideSelected,
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFEF4444).copy(alpha = if (canHideSelected) 0.14f else 0.05f),
                                border = BorderStroke(
                                    1.dp,
                                    Color(0xFFEF4444).copy(alpha = if (canHideSelected) 0.40f else 0.15f)
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("teacher_home_hide_selected_btn")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VisibilityOff,
                                        contentDescription = "Kısayolu gizle",
                                        tint = if (canHideSelected) Color(0xFFEF4444) else Color.Gray.copy(alpha = 0.45f),
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Gizle",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (canHideSelected) Color(0xFFEF4444) else Color.Gray.copy(alpha = 0.45f)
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

@Composable
private fun DensityToggleChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) {
            BirizTurquoise.copy(alpha = if (isDarkTheme) 0.24f else 0.16f)
        } else {
            if (isDarkTheme) Color(0xFF0C172E) else Color(0xFFF1F5F9)
        },
        border = BorderStroke(
            width = if (selected) 1.3.dp else 1.dp,
            color = if (selected) {
                BirizTurquoise
            } else {
                if (isDarkTheme) Color.White.copy(alpha = 0.10f) else Color(0xFFD8E1EC)
            }
        ),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    if (isDarkTheme) Color(0xFF5EEAD4) else BirizNavyPrimary
                } else {
                    if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
                },
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (selected) {
                    if (isDarkTheme) Color(0xFF5EEAD4) else BirizNavyPrimary
                } else {
                    if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EditableTeacherShortcutTile(
    item: TeacherShortcutItem,
    isDarkTheme: Boolean,
    isEditMode: Boolean,
    isSelected: Boolean,
    isDragging: Boolean,
    isCompactWide: Boolean,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && !isDragging) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "shortcut_tile_press"
    )

    val cardBg = if (isDarkTheme) {
        if (isDragging) Color(0xFF172B4F) else Color(0xFF101D38)
    } else {
        Color.White
    }
    val cardBrush = birizTintedCardBrush(
        accentColor = item.accentColor,
        isDarkTheme = isDarkTheme,
        lightMix = 0.095f,
        darkMix = 0.24f
    )
    val cardBorder = when {
        isDragging -> BirizTurquoise
        isSelected -> BirizTurquoise
        isEditMode -> item.accentColor.copy(alpha = if (isDarkTheme) 0.55f else 0.48f)
        isDarkTheme -> item.accentColor.copy(alpha = 0.36f)
        else -> item.accentColor.copy(alpha = 0.28f)
    }
    val borderWidth = when {
        isDragging || isSelected -> 2.dp
        isEditMode -> 1.3.dp
        else -> 1.dp
    }

    val iconContainerBrush = birizVibrantIconBrush(
        accentColor = item.accentColor,
        isDarkTheme = isDarkTheme
    )

    val interactionModifier = if (isEditMode) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onTap
        )
    } else {
        Modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onTap,
            onLongClick = onLongPress
        )
    }

    Surface(
        shape = shape,
        color = cardBg,
        shadowElevation = when {
            isDragging -> 12.dp
            isDarkTheme -> 0.dp
            else -> 3.dp
        },
        border = BorderStroke(borderWidth, cardBorder),
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .heightIn(min = if (isCompactWide) 106.dp else 98.dp)
            .clip(shape)
            .then(interactionModifier)
            .testTag(item.testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(cardBrush)
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                item.accentColor.copy(alpha = if (isDarkTheme) 0.16f else 0.12f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.88f, size.height * 0.18f),
                            radius = size.width * 0.65f
                        ),
                        radius = size.width * 0.65f,
                        center = Offset(size.width * 0.88f, size.height * 0.18f)
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(item.accentColor, lerp(item.accentColor, Color.White, 0.30f))
                        )
                    )
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                if (isEditMode) {
                    Icon(
                        imageVector = Icons.Rounded.DragIndicator,
                        contentDescription = "Taşımak için sürükleyin",
                        tint = if (isSelected || isDragging) {
                            BirizTurquoise
                        } else {
                            (if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted).copy(alpha = 0.72f)
                        },
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .offset(x = (-2).dp, y = (-3).dp)
                            .size(16.dp)
                    )
                }

                if (!isEditMode && item.badgeCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFFEF4444),
                        shadowElevation = 2.dp,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 2.dp, y = (-3).dp)
                    ) {
                        Text(
                            text = if (item.badgeCount > 99) "99+" else "${item.badgeCount}",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 5.5.dp, vertical = 1.dp)
                        )
                    }
                } else if (!isEditMode && !item.statusTag.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = item.accentColor.copy(alpha = if (isDarkTheme) 0.28f else 0.14f),
                        border = BorderStroke(
                            0.7.dp,
                            item.accentColor.copy(alpha = if (isDarkTheme) 0.50f else 0.28f)
                        ),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 1.dp, y = (-2).dp)
                    ) {
                        Text(
                            text = item.statusTag,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color.White else item.accentColor,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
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
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        shadowElevation = if (isDarkTheme) 0.dp else 3.dp,
                        border = BorderStroke(
                            1.dp,
                            Color.White.copy(alpha = if (isDarkTheme) 0.22f else 0.55f)
                        ),
                        modifier = Modifier.size(if (isCompactWide) 48.dp else 44.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(iconContainerBrush),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(if (isCompactWide) 24.dp else 22.dp)
                            )
                        }
                    }

                    Text(
                        text = item.title,
                        fontSize = if (isCompactWide) 13.sp else 12.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = if (isCompactWide) 16.sp else 14.5.sp,
                        textAlign = TextAlign.Center,
                        color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
