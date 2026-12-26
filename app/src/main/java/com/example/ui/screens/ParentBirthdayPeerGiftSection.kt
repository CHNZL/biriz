package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.BirthdayGiftEntry
import com.example.data.model.BirthdayGiftScheduleConfig
import com.example.data.model.BirthdayPeerGiftRecord
import com.example.data.model.GiftEventEngine
import com.example.data.model.Student
import com.example.data.repository.BirthdayGiftPersistenceHelper
import kotlinx.coroutines.launch

/**
 * Veli Ana Sayfası'nda yalnızca doğum günü olan sınıf arkadaşlarının 1 haftalık (7 günlük)
 * hediyeleşme penceresi boyunca görünen "🎂 Bu Hafta Doğum Günü Olan Arkadaşların" kartı.
 * Öğrenci kendi kazanılmış yıldızlarından (en fazla 50 ⭐, her doğum günü için 1 kez) gönderebilir.
 */
@Composable
fun ParentBirthdayPeersHomeCard(
    senderStudent: Student,
    senderAvailableStars: Int,
    birthdayConfig: BirthdayGiftScheduleConfig?,
    allStudents: List<Student>,
    sentBirthdayPeerGifts: List<BirthdayPeerGiftRecord>,
    isDarkTheme: Boolean,
    onSendGiftClick: (BirthdayGiftEntry, Student) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeEntries = remember(birthdayConfig, senderStudent.id) {
        GiftEventEngine.activePeerBirthdayEntriesForSender(birthdayConfig, senderStudent.id)
    }
    if (activeEntries.isEmpty() || birthdayConfig == null) return

    val studentsById = remember(allStudents) { allStudents.associateBy { it.id } }
    val activeTargets = remember(activeEntries, studentsById) {
        activeEntries.mapNotNull { entry ->
            val recipient = studentsById[entry.studentId] ?: return@mapNotNull null
            entry to recipient
        }
    }
    if (activeTargets.isEmpty()) return

    val sentByKey = remember(sentBirthdayPeerGifts, senderStudent.id) {
        sentBirthdayPeerGifts
            .filter { it.senderId == senderStudent.id || it.senderId.isBlank() }
            .associateBy { "${it.recipientId}_${it.scheduledDateYmd}" }
    }

    val cardBg = CommDesignTokens.cardSurface(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val accentColor = Color(0xFFDB2777)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
        border = BorderStroke(1.dp, accentColor.copy(alpha = if (isDarkTheme) 0.35f else 0.25f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("parent_birthday_peers_home_card")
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
                    .background(accentColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accentColor.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Cake,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Arkadaş Doğum Günleri",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = primaryText
                            )
                            Text(
                                text = "En fazla ${birthdayConfig.maxPeerGiftStars} ⭐ hediye et",
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp,
                                color = secondaryText
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDarkTheme) Color(0x33F59E0B) else Color(0xFFFEF3C7),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "$senderAvailableStars ⭐",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isDarkTheme) Color(0xFFFDE047) else Color(0xFF92400E),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                activeTargets.forEach { (entry, recipient) ->
                    val sent = sentByKey["${recipient.id}_${entry.scheduledDateYmd}"]
                    val remaining = remember(entry.scheduledDateYmd, birthdayConfig.peerWindowDays) {
                        GiftEventEngine.formatBirthdayPeerRemainingCountdown(
                            scheduledDateYmd = entry.scheduledDateYmd,
                            windowDays = birthdayConfig.peerWindowDays
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isDarkTheme) Color.White.copy(alpha = 0.04f) else Color(0xFFF8FAFC),
                        border = BorderStroke(
                            1.dp,
                            if (sent != null) Color(0xFF10B981).copy(alpha = 0.4f)
                            else cardBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = recipient.fullName,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${GiftEventEngine.formatYmdTr(entry.scheduledDateYmd)} • $remaining",
                                    fontSize = 11.5.sp,
                                    color = secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            if (sent != null) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isDarkTheme) Color(0x3310B981) else Color(0xFFD1FAE5),
                                    border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = "Gönderildi (-${sent.stars} ⭐)",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF065F46),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    )
                                }
                            } else {
                                Button(
                                    onClick = { onSendGiftClick(entry, recipient) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = accentColor,
                                        contentColor = Color.White
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("bday_peer_send_btn_${recipient.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CardGiftcard,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Hediye Et",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold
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

/**
 * Arkadaş Doğum Günü Hediyesi Gönderme Penceresi.
 * Öğrenci kendi kazanılmış yıldızlarından 1..min(50, bakiye) arası tutar ve iyi dilek seçip
 * tek seferlik doğum günü hediyesi gönderir.
 */
@Composable
fun ParentBirthdayPeerGiftDialog(
    classId: String,
    scheduleConfig: BirthdayGiftScheduleConfig,
    entry: BirthdayGiftEntry,
    sender: Student,
    recipient: Student,
    availableStars: Int,
    alreadySentRecord: BirthdayPeerGiftRecord? = null,
    isPreviewSandbox: Boolean = false,
    onGiftSent: (BirthdayPeerGiftRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val safeMaxCap = scheduleConfig.maxPeerGiftStars.coerceIn(1, GiftEventEngine.DEFAULT_PEER_BIRTHDAY_MAX_STARS)
    val maxAllowed = minOf(safeMaxCap, availableStars.coerceAtLeast(0))
    val remainingText = remember(entry.scheduledDateYmd, scheduleConfig.peerWindowDays) {
        GiftEventEngine.formatBirthdayPeerRemainingCountdown(
            scheduledDateYmd = entry.scheduledDateYmd,
            windowDays = scheduleConfig.peerWindowDays
        )
    }

    var selectedStars by remember(maxAllowed) {
        mutableIntStateOf(if (maxAllowed <= 0) 0 else minOf(10, maxAllowed))
    }
    var selectedWish by remember { mutableStateOf(GiftEventEngine.DEFAULT_BIRTHDAY_WISH_TAGS.first()) }
    var customWish by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var liveAlreadySent by remember(alreadySentRecord, entry.scheduledDateYmd, recipient.id, sender.id) {
        mutableStateOf(alreadySentRecord)
    }

    LaunchedEffect(classId, entry.scheduledDateYmd, recipient.id, sender.id, isPreviewSandbox) {
        if (!isPreviewSandbox && liveAlreadySent == null && classId.isNotBlank()) {
            val serverRecord = BirthdayGiftPersistenceHelper.fetchSingleBirthdayPeerGiftFromServer(
                context = context,
                classId = classId,
                scheduledDateYmd = entry.scheduledDateYmd,
                recipientId = recipient.id,
                senderId = sender.id
            )
            if (serverRecord != null) {
                liveAlreadySent = serverRecord
                onGiftSent(serverRecord)
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!isSending) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 14.dp,
            border = BorderStroke(1.5.dp, Color(0xFFF59E0B).copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
                .testTag("birthday_peer_gift_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Üst Kutlama Başlığı
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF7E22CE), Color(0xFFDB2777), Color(0xFFF59E0B))
                            )
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 24.dp, y = (-20).dp)
                            .size(110.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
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
                                .background(Color.White.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Cake,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Doğum Günü Hediyesi",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                            Text(
                                text = "${recipient.fullName} • $remainingText",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFFEF08A),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        CommIconActionButton(
                            icon = Icons.Default.Close,
                            contentDescription = "Kapat",
                            onClick = { if (!isSending) onDismiss() },
                            containerColor = Color.White.copy(alpha = 0.18f),
                            tint = Color.White,
                            modifier = Modifier.testTag("birthday_peer_dialog_close")
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isPreviewSandbox) {
                        Surface(
                            color = Color(0xFFFEF3C7),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFF92400E), modifier = Modifier.size(16.dp))
                                Text(
                                    text = "ÖNİZLEME MODU — Gerçek yıldız kesilmez veya gönderilmez.",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF92400E)
                                )
                            }
                        }
                    }

                    // Bakiye & Kural Bilgilendirme Bandı
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Kendi Yıldız Bakiyenden Hediye",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "En fazla $safeMaxCap ⭐ • Her doğum günü için 1 kez",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFFEF3C7),
                                border = BorderStroke(1.dp, Color(0xFFF59E0B))
                            ) {
                                Text(
                                    text = "Mevcut: $availableStars ⭐",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF92400E),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    val activeAlreadySent = liveAlreadySent
                    if (activeAlreadySent != null) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFD1FAE5),
                            border = BorderStroke(1.dp, Color(0xFF10B981)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "✅ ${recipient.fullName} için bu doğum gününde zaten ${activeAlreadySent.stars} ⭐ hediye gönderdin!",
                                color = Color(0xFF065F46),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Kapat", fontWeight = FontWeight.Bold)
                        }
                    } else if (maxAllowed <= 0) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFFEE2E2),
                            border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Hediye göndermek için kazanılmış yıldızın bulunmuyor (mevcut bakiye: 0 ⭐).",
                                color = Color(0xFF991B1B),
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Tamam", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        // Hızlı Seçim Çipleri (5, 10, 25, 50 ⭐)
                        Text(
                            text = "Kaç Yıldız Hediye Etmek İstersin?",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        val presets = listOf(5, 10, 25, safeMaxCap).distinct()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            presets.forEach { preset ->
                                val enabled = preset <= maxAllowed
                                val isSelected = selectedStars == preset
                                Surface(
                                    onClick = { if (enabled) selectedStars = preset },
                                    enabled = enabled,
                                    shape = RoundedCornerShape(12.dp),
                                    color = when {
                                        !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                                        isSelected -> Color(0xFFDB2777)
                                        else -> Color(0xFFFDF2F8)
                                    },
                                    border = BorderStroke(
                                        1.2.dp,
                                        when {
                                            !enabled -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                            isSelected -> Color(0xFFBE185D)
                                            else -> Color(0xFFF472B6)
                                        }
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("bday_peer_preset_$preset")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "$preset ⭐",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Black,
                                            color = when {
                                                !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                                isSelected -> Color.White
                                                else -> Color(0xFF9D174D)
                                            }
                                        )
                                    }
                                }
                            }
                        }

                        // Hassas -1 / +1 Stepper
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(
                                    onClick = { if (selectedStars > 1) selectedStars-- },
                                    enabled = selectedStars > 1 && !isSending,
                                    modifier = Modifier.testTag("bday_peer_minus_btn")
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "1 Azalt")
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "$selectedStars ⭐",
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFFB45309)
                                    )
                                    Text(
                                        text = "Kalan bakiyen: ${availableStars - selectedStars} ⭐",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { if (selectedStars < maxAllowed) selectedStars++ },
                                    enabled = selectedStars < maxAllowed && !isSending,
                                    modifier = Modifier.testTag("bday_peer_plus_btn")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "1 Artır")
                                }
                            }
                        }

                        // Doğum Günü İyi Dilek Etiketi
                        Text(
                            text = "💬 Doğum Günü Dileğin",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GiftEventEngine.DEFAULT_BIRTHDAY_WISH_TAGS.forEach { tag ->
                                val isSel = selectedWish == tag && customWish.isBlank()
                                Surface(
                                    onClick = {
                                        selectedWish = tag
                                        customWish = ""
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSel) Color(0xFFF59E0B) else MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(
                                        1.dp,
                                        if (isSel) Color(0xFFD97706) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = tag,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = if (isSel) Color(0xFF1E1B18) else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = customWish,
                            onValueChange = { if (it.length <= 80) customWish = it },
                            label = { Text("İstersen kendi notunu yaz (isteğe bağlı)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        val finalWish = customWish.trim().ifBlank { selectedWish }
                        Button(
                            onClick = {
                                if (isSending) return@Button
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                if (isPreviewSandbox) {
                                    Toast.makeText(
                                        context,
                                        "Önizleme: ${recipient.fullName}'a kendi bakiyenden $selectedStars ⭐ doğum günü hediyesi gönderildi!",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    onDismiss()
                                    return@Button
                                }
                                isSending = true
                                scope.launch {
                                    val result = BirthdayGiftPersistenceHelper.sendBirthdayPeerGiftAtomic(
                                        context = context,
                                        classId = classId,
                                        scheduleConfig = scheduleConfig,
                                        entry = entry,
                                        sender = sender,
                                        recipient = recipient,
                                        currentAvailableStars = availableStars,
                                        amount = selectedStars,
                                        wishNote = finalWish
                                    )
                                    isSending = false
                                    Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                                    if (result.success && result.record != null) {
                                        onGiftSent(result.record)
                                        onDismiss()
                                    } else if (result.alreadySent && result.record != null) {
                                        liveAlreadySent = result.record
                                        onGiftSent(result.record)
                                    }
                                }
                            },
                            enabled = !isSending && selectedStars in 1..maxAllowed,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFDB2777),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(vertical = 14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("confirm_send_bday_peer_gift_btn")
                        ) {
                            if (isSending) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Gönderiliyor...", fontWeight = FontWeight.ExtraBold)
                            } else {
                                Icon(Icons.Default.CardGiftcard, contentDescription = null, modifier = Modifier.size(19.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "$selectedStars ⭐ Hediyeyi Gönder",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
