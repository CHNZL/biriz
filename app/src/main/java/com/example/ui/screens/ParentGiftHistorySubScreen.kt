package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BirthdayPeerGiftRecord
import com.example.data.model.GiftEventClaim
import com.example.data.model.GiftEventEngine
import com.example.data.model.ParentGiftHistoryRow
import com.example.data.model.StarRewardRecord
import com.example.data.model.Student
import com.example.data.repository.BirthdayGiftPersistenceHelper
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkCardGlass
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import kotlinx.coroutines.launch

/**
 * Veli "Yıldızlar" ekranındaki 🎁 Hediye Paketi sekmesinin içeriği.
 * - İki alt sekme: 📥 Gelen Hediyeler | 📤 Gönderdiğim Hediyeler
 * - En yeniden en eskiye sıralı, öz ve net satırlar:
 *   Gelen: Gönderen — Açıklama — Yıldız Miktarı
 *   Gönderdiğim: Gönderdiğim Kişi — Açıklama — Yıldız Miktarı
 */
@Composable
fun ParentGiftHistoryTabContent(
    classId: String,
    student: Student,
    localStudentStars: List<StarRewardRecord>,
    activeGiftClaim: GiftEventClaim?,
    allStudents: List<Student>,
    sentBirthdayPeerGifts: List<BirthdayPeerGiftRecord> = emptyList(),
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val cardBg = CommDesignTokens.cardSurface(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)

    var innerTab by remember { mutableIntStateOf(0) } // 0 = Gelen, 1 = Gönderdiğim
    var cachedReceived by remember(classId, student.id) {
        mutableStateOf(BirthdayGiftPersistenceHelper.loadCachedReceivedGiftStars(context, classId, student.id))
    }
    var cachedSentClaims by remember(classId, student.id) {
        mutableStateOf(BirthdayGiftPersistenceHelper.loadCachedSentClaims(context, classId, student.id))
    }
    var cachedSentPeerGifts by remember(classId, student.id) {
        mutableStateOf(BirthdayGiftPersistenceHelper.loadCachedSentBirthdayPeerGifts(context, classId, student.id))
    }
    var isRefreshing by remember { mutableStateOf(false) }

    // Sekme açıldığında tek seferlik TTL korumalı bulut tazeleme
    LaunchedEffect(classId, student.id) {
        if (classId.isNotBlank() && student.id.isNotBlank()) {
            isRefreshing = true
            val (recv, sent) = BirthdayGiftPersistenceHelper.fetchParentGiftHistoryIfStale(
                context = context,
                classId = classId,
                studentId = student.id,
                force = false
            )
            val peerSent = BirthdayGiftPersistenceHelper.fetchSentBirthdayPeerGiftsIfStale(
                context = context,
                classId = classId,
                senderId = student.id,
                force = false
            )
            cachedReceived = recv
            cachedSentClaims = sent
            cachedSentPeerGifts = peerSent
            isRefreshing = false
        }
    }

    val studentsById = remember(allStudents) { allStudents.associateBy { it.id } }

    // Yerel + bulut gelen hediyeleri tekilleştirip en yeniden en eskiye sırala
    val receivedRows = remember(cachedReceived, localStudentStars, student.id) {
        val localGiftStars = localStudentStars.filter {
            it.studentId == student.id &&
                it.categoryId == GiftEventEngine.GIFT_CATEGORY_ID &&
                it.starCount > 0
        }
        (cachedReceived + localGiftStars)
            .distinctBy { it.id }
            .sortedByDescending { it.timestamp }
            .map { GiftEventEngine.parseReceivedGiftHistoryRow(it) }
    }

    // Yerel + bulut gönderilen hediyeleri (etkinlik + arkadaş doğum günleri) tekilleştirip en yeniden en eskiye sırala
    val sentRows = remember(cachedSentClaims, activeGiftClaim, cachedSentPeerGifts, sentBirthdayPeerGifts, studentsById) {
        val mergedClaims = buildList {
            addAll(cachedSentClaims)
            if (activeGiftClaim != null && activeGiftClaim.sharedAllocations.isNotEmpty()) {
                add(activeGiftClaim)
            }
        }.distinctBy { it.campaignId }
        val mergedPeerBirthdays = (sentBirthdayPeerGifts + cachedSentPeerGifts)
            .distinctBy { it.id }
        GiftEventEngine.buildSentGiftHistoryRows(
            claims = mergedClaims,
            studentsById = studentsById,
            birthdayPeerGifts = mergedPeerBirthdays
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Alt sekme çubuğu: Gelen | Gönderdiğim + Yenile
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                color = if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color(0xFFF1F5F9),
                border = BorderStroke(1.dp, cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val subTabs = listOf(
                        Triple("Gelen (${receivedRows.size})", Icons.Default.CardGiftcard, "gift_history_received_tab"),
                        Triple("Gönderdiğim (${sentRows.size})", Icons.AutoMirrored.Filled.Send, "gift_history_sent_tab")
                    )
                    subTabs.forEachIndexed { idx, (label, icon, tag) ->
                        val isSel = innerTab == idx
                        Surface(
                            onClick = { innerTab = idx },
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                isSel && idx == 0 -> BirizAmber
                                isSel -> Color(0xFF059669)
                                else -> Color.Transparent
                            },
                            shadowElevation = if (isSel) 2.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag(tag)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = when {
                                        isSel && idx == 0 -> BirizNavyDark
                                        isSel -> Color.White
                                        else -> secondaryText
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = when {
                                        isSel && idx == 0 -> BirizNavyDark
                                        isSel -> Color.White
                                        else -> secondaryText
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = (if (isDarkTheme) BirizTurquoise else BirizNavyPrimary).copy(alpha = 0.12f),
                border = BorderStroke(1.dp, (if (isDarkTheme) BirizTurquoise else BirizNavyPrimary).copy(alpha = 0.25f))
            ) {
                IconButton(
                    onClick = {
                        if (isRefreshing || classId.isBlank()) return@IconButton
                        scope.launch {
                            isRefreshing = true
                            val (recv, sent) = BirthdayGiftPersistenceHelper.fetchParentGiftHistoryIfStale(
                                context = context,
                                classId = classId,
                                studentId = student.id,
                                force = true
                            )
                            val peerSent = BirthdayGiftPersistenceHelper.fetchSentBirthdayPeerGiftsIfStale(
                                context = context,
                                classId = classId,
                                senderId = student.id,
                                force = true
                            )
                            cachedReceived = recv
                            cachedSentClaims = sent
                            cachedSentPeerGifts = peerSent
                            isRefreshing = false
                        }
                    },
                    modifier = Modifier.testTag("gift_history_refresh_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Hediyeleri Yenile",
                            tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        val activeList = if (innerTab == 0) receivedRows else sentRows

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (activeList.isEmpty()) {
                item(key = "empty_gifts_$innerTab") {
                    val emptyAccent = if (innerTab == 0) BirizAmber else Color(0xFF10B981)
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(emptyAccent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (innerTab == 0) Icons.Default.CardGiftcard else Icons.AutoMirrored.Filled.Send,
                                    contentDescription = null,
                                    tint = emptyAccent,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = if (innerTab == 0) {
                                    "Henüz gelen hediye yok"
                                } else {
                                    "Henüz gönderilen hediye yok"
                                },
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = primaryText,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                // Özet toplam bandı
                item(key = "gifts_total_banner_$innerTab") {
                    val totalStars = activeList.sumOf { it.stars }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        shadowElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (innerTab == 0) CommDesignTokens.amberGradient(isDarkTheme)
                                    else CommDesignTokens.emeraldGradient(isDarkTheme)
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (innerTab == 0) {
                                    "🎁 ${activeList.size} gelen hediye"
                                } else {
                                    "💌 ${activeList.size} gönderilen hediye"
                                },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = "+$totalStars ⭐",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Hediye satırları: Kişi — Açıklama — Yıldız Miktarı (En yeniden en eskiye)
                items(activeList, key = { "${innerTab}_${it.id}_${it.timestamp}" }) { row ->
                    GiftHistoryCompactRowCard(
                        row = row,
                        isReceivedTab = innerTab == 0,
                        isDarkTheme = isDarkTheme,
                        primaryText = primaryText,
                        secondaryText = secondaryText,
                        cardBg = cardBg,
                        cardBorder = cardBorder
                    )
                }
            }
        }
    }
}

@Composable
private fun GiftHistoryCompactRowCard(
    row: ParentGiftHistoryRow,
    isReceivedTab: Boolean,
    isDarkTheme: Boolean,
    primaryText: Color,
    secondaryText: Color,
    cardBg: Color,
    cardBorder: Color
) {
    val dateLabel = remember(row.timestamp) { GiftEventEngine.formatShortDayMonthTr(row.timestamp) }

    val accentColor = when {
        row.isFromTeacher -> BirizAmber
        isReceivedTab -> BirizTurquoise
        else -> Color(0xFF10B981)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, accentColor.copy(alpha = if (row.isFromTeacher) 0.45f else 0.25f)),
        shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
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
                    .background(accentColor)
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
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(row.emoji, fontSize = 18.sp)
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
                            text = row.personName,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (dateLabel.isNotBlank()) {
                            Text(
                                text = "• $dateLabel",
                                fontSize = 11.sp,
                                color = secondaryText
                            )
                        }
                    }
                    Text(
                        text = row.occasionText,
                        fontSize = 12.sp,
                        color = secondaryText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 16.sp
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isReceivedTab) {
                        if (isDarkTheme) Color(0x33F59E0B) else Color(0xFFFEF3C7)
                    } else {
                        if (isDarkTheme) Color(0x3310B981) else Color(0xFFD1FAE5)
                    }
                ) {
                    Text(
                        text = "+${row.stars} ⭐",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isReceivedTab) {
                            if (isDarkTheme) BirizAmber else Color(0xFF92400E)
                        } else {
                            if (isDarkTheme) Color(0xFF34D399) else Color(0xFF065F46)
                        },
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}
