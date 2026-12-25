package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.GiftEventEngine
import com.example.data.model.StudentGiftTrackDetail
import com.example.data.model.StudentGiftTransferItem

@Composable
fun StudentGiftTrackDetailDialog(
    detail: StudentGiftTrackDetail,
    isSyncingStars: Boolean = false,
    onSyncMissingStars: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val cardBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val emerald = Color(0xFF059669)
    val amber = Color(0xFFD97706)
    val indigo = Color(0xFF4F46E5)
    val slate = Color(0xFF64748B)

    val teacherAccent = when {
        detail.teacherGiftOpened -> emerald
        detail.teacherGiftStars > 0 -> amber
        else -> slate
    }
    val teacherValue = when {
        detail.teacherGiftOpened -> "+${detail.teacherGiftStars} ⭐"
        detail.teacherGiftStars > 0 -> "Bekliyor"
        else -> "Yok"
    }

    val isDark = isSystemInDarkTheme()
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .testTag("student_gift_detail_dialog"),
            shape = RoundedCornerShape(28.dp),
            color = surfaceColor,
            shadowElevation = 16.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Full-bleed Royal Gradient Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CommDesignTokens.royalGradient(isDark))
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 24.dp, y = (-20).dp)
                            .size(110.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CardGiftcard,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = detail.studentName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = detail.contextTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        CommIconActionButton(
                            icon = Icons.Default.Close,
                            contentDescription = "Kapat",
                            onClick = onDismiss,
                            containerColor = Color.White.copy(alpha = 0.18f),
                            tint = Color.White,
                            modifier = Modifier.testTag("student_gift_detail_close_button")
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                // 3'lü Özet Hapları
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailSummaryPill(
                        label = detail.teacherGiftLabel,
                        value = teacherValue,
                        accent = teacherAccent,
                        modifier = Modifier.weight(1f)
                    )
                    DetailSummaryPill(
                        label = "Gönderdiği",
                        value = "${detail.totalSentStars} ⭐ (${detail.sentItems.size})",
                        accent = indigo,
                        modifier = Modifier.weight(1f)
                    )
                    DetailSummaryPill(
                        label = "Aldığı",
                        value = "+${detail.totalReceivedAllStars} ⭐ (${detail.receivedItems.size})",
                        accent = emerald,
                        modifier = Modifier.weight(1f)
                    )
                }

                HorizontalDivider(color = cardBorderColor)

                // Kaydırılabilir Gönderilen & Alınan Listesi
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Gönderdikleri
                    DetailSectionHeader(
                        title = "📤 Gönderdikleri (${detail.sentItems.size})",
                        accent = indigo
                    )
                    if (detail.sentItems.isEmpty()) {
                        DetailEmptyBox("Bu kapsamda henüz arkadaşlarına hediye göndermedi.")
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            detail.sentItems.forEach { item ->
                                TransferItemCard(
                                    item = item,
                                    starPrefix = "",
                                    badgeAccent = indigo
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Aldıkları
                    DetailSectionHeader(
                        title = "📥 Aldıkları (${detail.receivedItems.size})",
                        accent = emerald
                    )
                    if (detail.receivedItems.isEmpty()) {
                        DetailEmptyBox("Bu kapsamda henüz hediye almadı.")
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            detail.receivedItems.forEach { item ->
                                TransferItemCard(
                                    item = item,
                                    starPrefix = "+",
                                    badgeAccent = if (item.isFromTeacher) amber else emerald
                                )
                            }
                        }
                    }
                }

                if (onSyncMissingStars != null && (detail.receivedItems.isNotEmpty() || detail.sentItems.isNotEmpty())) {
                    OutlinedButton(
                        onClick = onSyncMissingStars,
                        enabled = !isSyncingStars,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("student_gift_detail_sync_stars_button")
                    ) {
                        if (isSyncingStars) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Yıldız Geçmişi Kontrol Ediliyor...", fontWeight = FontWeight.Bold)
                        } else {
                            Icon(
                                imageVector = Icons.Default.Sync,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Yıldız Geçmişine Aktar / Kontrol Et", fontWeight = FontWeight.Bold)
                        }
                    }
                }

                CommGradientActionButton(
                    text = "Kapat",
                    icon = Icons.Default.Check,
                    gradient = CommDesignTokens.royalGradient(isDark),
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_gift_detail_done_button")
                )
                }
            }
        }
    }
}

@Composable
private fun DetailSummaryPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = accent.copy(alpha = 0.11f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                color = accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 13.sp,
                color = accent,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DetailSectionHeader(
    title: String,
    accent: Color
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.ExtraBold,
        color = accent
    )
}

@Composable
private fun DetailEmptyBox(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun TransferItemCard(
    item: StudentGiftTransferItem,
    starPrefix: String,
    badgeAccent: Color
) {
    val shortDate = GiftEventEngine.formatShortDayMonthTr(item.timestamp)
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, badgeAccent.copy(alpha = 0.22f))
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
                    .background(badgeAccent)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(badgeAccent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = item.emoji.ifBlank { "🎁" }, fontSize = 15.sp)
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = item.counterpartName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.wishNote.isNotBlank()) {
                        Text(
                            text = "“${item.wishNote}”",
                            style = MaterialTheme.typography.bodySmall,
                            fontStyle = FontStyle.Italic,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    val metaText = listOf(item.occasionLabel, shortDate)
                        .filter { it.isNotBlank() }
                        .joinToString(" • ")
                    if (metaText.isNotBlank()) {
                        Text(
                            text = metaText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    color = badgeAccent.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "$starPrefix${item.stars} ⭐",
                        color = badgeAccent,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}
