package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BirthdayGiftEntry
import com.example.data.model.BirthdayGiftScheduleConfig
import com.example.data.model.BirthdayPeerGiftRecord
import com.example.data.model.ClassRoom
import com.example.data.model.GiftEventConfig
import com.example.data.model.GiftEventEngine
import com.example.data.model.Student
import com.example.data.model.StudentGiftTrackDetail
import com.example.data.model.TeacherGiftTrackingSnapshot
import com.example.data.repository.BirthdayGiftPersistenceHelper
import com.example.data.repository.GiftEventPersistenceHelper

private enum class CampaignTrackFilter(val label: String) {
    ALL("Tümü"),
    UNOPENED("Açmadı"),
    SHARING_PENDING("Paylaşım Bekliyor"),
    COMPLETED("Tamamladı")
}

private enum class BirthdayTrackFilter(val label: String) {
    ALL("Tümü"),
    AWAITING("Bekliyor"),
    OPENED("Aldı"),
    SECRET_FUTURE("Gizli Planlı"),
    UNSCHEDULED("Planlanmadı")
}

private data class PeerRecipientGroup(
    val key: String,
    val recipientId: String,
    val recipientName: String,
    val scheduledDateYmd: String,
    val isActiveWindow: Boolean,
    val gifts: List<BirthdayPeerGiftRecord>
) {
    val totalStars: Int get() = gifts.sumOf { it.stars }
}

@Composable
fun TeacherGiftTrackingTab(
    classRoom: ClassRoom,
    savedConfig: GiftEventConfig,
    birthdayConfig: BirthdayGiftScheduleConfig,
    trackingSnapshot: TeacherGiftTrackingSnapshot,
    sortedStudents: List<Student>,
    isLoading: Boolean,
    onRefreshAll: () -> Unit,
    isSyncingStars: Boolean = false,
    onSyncMissingStars: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val surfaceColor = MaterialTheme.colorScheme.surface
    val cardBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
    val emerald = Color(0xFF059669)
    val amber = Color(0xFFD97706)
    val blue = Color(0xFF2563EB)
    val rose = Color(0xFFDB2777)
    val slate = Color(0xFF64748B)

    var subTab by remember { mutableIntStateOf(0) } // 0 = Etkinlikler, 1 = Doğum Günleri, 2 = Arkadaş
    var selectedCampaignId by remember(savedConfig.campaignId) { mutableStateOf(savedConfig.campaignId) }
    var campaignFilter by remember { mutableStateOf(CampaignTrackFilter.ALL) }
    var birthdayFilter by remember { mutableStateOf(BirthdayTrackFilter.ALL) }
    var peerMode by remember { mutableIntStateOf(0) } // 0 = Aktif 7 Gün, 1 = Tüm Geçmiş
    var activeDetail by remember { mutableStateOf<StudentGiftTrackDetail?>(null) }

    val studentsById = remember(sortedStudents) { sortedStudents.associateBy { it.id } }
    val campaignSummaries = remember(savedConfig, trackingSnapshot.campaignClaimsById) {
        GiftEventEngine.buildCampaignTrackSummaries(savedConfig, trackingSnapshot.campaignClaimsById)
    }
    val effectiveCampaign = remember(campaignSummaries, selectedCampaignId) {
        campaignSummaries.firstOrNull { it.campaignId == selectedCampaignId } ?: campaignSummaries.firstOrNull()
    }

    // Doğum günü özetleri
    val bdayClaimsByKey = remember(trackingSnapshot.birthdayClaims) {
        trackingSnapshot.birthdayClaims.associateBy { "${it.studentId}_${it.scheduledDateYmd}" }
    }
    val peerGiftsReceivedByStudent = remember(trackingSnapshot.birthdayPeerGifts) {
        trackingSnapshot.birthdayPeerGifts.groupBy { it.recipientId }
    }
    val awaitingBirthdayStudents = remember(sortedStudents, birthdayConfig.entries, bdayClaimsByKey) {
        sortedStudents.filter { st ->
            val entry = birthdayConfig.entries[st.id]
            entry != null &&
                GiftEventEngine.isBirthdayGiftRevealedToday(entry) &&
                bdayClaimsByKey["${st.id}_${entry.scheduledDateYmd}"]?.isOpened != true
        }
    }
    val activePeerEntries = remember(birthdayConfig) {
        birthdayConfig.entries.values
            .filter { GiftEventEngine.isBirthdayPeerGiftingActiveNow(it, birthdayConfig.peerWindowDays) }
            .sortedByDescending { it.scheduledDateYmd }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Alt Sekme Çubuğu + Tek Dokunuşla Yenileme
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, cardBorderColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TrackingSubTabPill(
                        label = "🎁 Etkinlik",
                        selected = subTab == 0,
                        badgeCount = 0,
                        onClick = { subTab = 0 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("track_subtab_events")
                    )
                    TrackingSubTabPill(
                        label = "🎂 Doğum G.",
                        selected = subTab == 1,
                        badgeCount = awaitingBirthdayStudents.size,
                        onClick = { subTab = 1 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("track_subtab_birthdays")
                    )
                    TrackingSubTabPill(
                        label = "💌 Arkadaş",
                        selected = subTab == 2,
                        badgeCount = activePeerEntries.size,
                        onClick = { subTab = 2 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("track_subtab_peer")
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
            ) {
                IconButton(
                    onClick = { if (!isLoading) onRefreshAll() },
                    modifier = Modifier.testTag("teacher_gift_refresh_claims_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Takip Verilerini Yenile",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }

        when (subTab) {
            // =================================================================
            // ALT SEKME 1: TÜM ETKİNLİKLER (AKTİF + GEÇMİŞ TURLAR)
            // =================================================================
            0 -> {
                val activeCampId = effectiveCampaign?.campaignId.orEmpty()
                val isSelectedActive = effectiveCampaign?.isActiveConfig == true
                val campClaims = remember(trackingSnapshot.campaignClaimsById, activeCampId) {
                    trackingSnapshot.campaignClaimsById[activeCampId].orEmpty()
                }
                val claimsByStudentId = remember(campClaims) { campClaims.associateBy { it.studentId } }
                val receivedFromPeersMap = remember(campClaims) {
                    val map = mutableMapOf<String, Int>()
                    campClaims.forEach { claim ->
                        claim.sharedAllocations.forEach { (rid, stars) ->
                            if (stars > 0) map[rid] = (map[rid] ?: 0) + stars
                        }
                    }
                    map
                }

                val openedList = remember(sortedStudents, claimsByStudentId) {
                    sortedStudents.filter { claimsByStudentId[it.id]?.isOpened == true }
                }
                val unopenedList = remember(sortedStudents, claimsByStudentId) {
                    sortedStudents.filter { claimsByStudentId[it.id]?.isOpened != true }
                }
                val sharingPendingList = remember(sortedStudents, claimsByStudentId) {
                    sortedStudents.filter { st ->
                        val c = claimsByStudentId[st.id]
                        c != null && c.isOpened && c.remainingShareStars > 0
                    }
                }
                val completedList = remember(sortedStudents, claimsByStudentId) {
                    sortedStudents.filter { claimsByStudentId[it.id]?.isFullyShared == true }
                }
                val totalSharedAll = remember(campClaims) { campClaims.sumOf { it.totalSharedStars } }

                val visibleStudents = remember(sortedStudents, claimsByStudentId, campaignFilter) {
                    when (campaignFilter) {
                        CampaignTrackFilter.ALL -> sortedStudents
                        CampaignTrackFilter.UNOPENED -> unopenedList
                        CampaignTrackFilter.SHARING_PENDING -> sharingPendingList
                        CampaignTrackFilter.COMPLETED -> completedList
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (campaignSummaries.isNotEmpty()) {
                        item(key = "campaign_switcher") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                campaignSummaries.forEach { summary ->
                                    val isSel = summary.campaignId == activeCampId
                                    val suffix = if (summary.isActiveConfig) " • Aktif" else ""
                                    Surface(
                                        onClick = { selectedCampaignId = summary.campaignId },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isSel) MaterialTheme.colorScheme.primary else surfaceColor,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isSel) MaterialTheme.colorScheme.primary else cardBorderColor
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("track_campaign_chip_${summary.campaignId}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(text = summary.emoji, fontSize = 14.sp)
                                            Text(
                                                text = "${summary.label}$suffix",
                                                color = if (isSel) MaterialTheme.colorScheme.onPrimary
                                                else MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "events_kpis") {
                        Surface(
                            color = surfaceColor,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, cardBorderColor)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = effectiveCampaign?.let { "${it.emoji} ${it.label}" } ?: "Etkinlik Özeti",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        color = (if (isSelectedActive) emerald else slate).copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = if (isSelectedActive) "Aktif Tur" else "Geçmiş Tur",
                                            color = if (isSelectedActive) emerald else slate,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TrackingKpiPill("Kutu Açan", "${openedList.size}/${sortedStudents.size}", blue, Modifier.weight(1f))
                                    TrackingKpiPill("Tamamlayan", "${completedList.size}/${sortedStudents.size}", emerald, Modifier.weight(1f))
                                    TrackingKpiPill("Paylaşılan", "$totalSharedAll ⭐", amber, Modifier.weight(1f))
                                }

                                if (isSelectedActive) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                val count = GiftEventPersistenceHelper.sendTargetedReminderPush(
                                                    classId = classRoom.id,
                                                    config = savedConfig,
                                                    targetStudentIds = unopenedList.map { it.id },
                                                    isForSharing = false
                                                )
                                                Toast.makeText(
                                                    context,
                                                    if (count > 0) "$count öğrenciye kutu açma hatırlatması gönderildi!"
                                                    else "Hatırlatılacak öğrenci bulunmuyor.",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            },
                                            enabled = savedConfig.isEnabled && unopenedList.isNotEmpty(),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("teacher_gift_remind_unopened_button")
                                        ) {
                                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Açmayanlara (${unopenedList.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                val count = GiftEventPersistenceHelper.sendTargetedReminderPush(
                                                    classId = classRoom.id,
                                                    config = savedConfig,
                                                    targetStudentIds = sharingPendingList.map { it.id },
                                                    isForSharing = true
                                                )
                                                Toast.makeText(
                                                    context,
                                                    if (count > 0) "$count öğrenciye yıldız paylaşımı hatırlatması gönderildi!"
                                                    else "Paylaşımı bekleyen öğrenci yok.",
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            },
                                            enabled = savedConfig.isEnabled && sharingPendingList.isNotEmpty(),
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("teacher_gift_remind_unshared_button")
                                        ) {
                                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Paylaşmayan (${sharingPendingList.size})", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "Geçmiş tur arşivini inceliyorsunuz. Öğrenciye dokunarak tüm hediyeleşmeleri görebilirsiniz.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    item(key = "events_filters") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CampaignTrackFilter.entries.forEach { f ->
                                FilterChipPill(
                                    label = f.label,
                                    selected = campaignFilter == f,
                                    onClick = { campaignFilter = f }
                                )
                            }
                        }
                    }

                    items(visibleStudents, key = { "ev_${activeCampId}_${it.id}" }) { st ->
                        val stClaim = claimsByStudentId[st.id]
                        val isOpened = stClaim?.isOpened == true
                        val isDone = stClaim?.isFullyShared == true
                        val receivedPeerStars = receivedFromPeersMap[st.id] ?: 0
                        val badgeColor = when {
                            isDone -> emerald
                            isOpened -> amber
                            else -> slate
                        }
                        val statusDesc = when {
                            isDone -> "Tamamladı • +${stClaim!!.wonStars} ⭐, ${stClaim.totalSharedStars} ⭐ paylaştı (${stClaim.sharedRecipientCount} kişi)"
                            isOpened -> "Açtı (+${stClaim!!.wonStars} ⭐) • ${stClaim.totalSharedStars} ⭐ paylaştı, ${stClaim.remainingShareStars} ⭐ kaldı"
                            else -> "Henüz hediye kutusunu açmadı"
                        }

                        Surface(
                            onClick = {
                                activeDetail = GiftEventEngine.buildStudentCampaignTrackDetail(
                                    student = st,
                                    campaignLabel = effectiveCampaign?.label ?: savedConfig.effectiveTitle,
                                    campaignEmoji = effectiveCampaign?.emoji ?: savedConfig.theme.emoji,
                                    campaignClaims = campClaims,
                                    studentsById = studentsById
                                )
                            },
                            color = surfaceColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.25f)),
                            shadowElevation = 1.dp,
                            modifier = Modifier.testTag("track_campaign_student_${st.id}")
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
                                        .background(badgeColor)
                                )
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 58.dp)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(badgeColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isDone) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = badgeColor, modifier = Modifier.size(20.dp))
                                    } else {
                                        Text(
                                            text = st.studentNumber.ifBlank { st.fullName.take(1) },
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp,
                                            color = badgeColor
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = st.fullName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = statusDesc,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeColor
                                    )
                                    if (receivedPeerStars > 0) {
                                        Text(
                                            text = "📥 Arkadaşlarından +$receivedPeerStars ⭐ aldı",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = emerald,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                if (isSelectedActive && !isDone && savedConfig.isEnabled) {
                                    IconButton(
                                        onClick = {
                                            val sent = GiftEventPersistenceHelper.sendTargetedReminderPush(
                                                classId = classRoom.id,
                                                config = savedConfig,
                                                targetStudentIds = listOf(st.id),
                                                isForSharing = isOpened
                                            )
                                            Toast.makeText(
                                                context,
                                                if (sent > 0) "${st.fullName} için hatırlatma gönderildi!"
                                                else "Hatırlatma gönderilemedi.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.NotificationsActive,
                                            contentDescription = "Hatırlatma Gönder",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = "Detay Gör",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            }
                        }
                    }
                }
            }

            // =================================================================
            // ALT SEKME 2: DOĞUM GÜNÜ TAKİBİ & TEK TIK HATIRLATMA
            // =================================================================
            1 -> {
                val scheduledCount = remember(sortedStudents, birthdayConfig.entries) {
                    sortedStudents.count { birthdayConfig.entries[it.id]?.isScheduled == true }
                }
                val openedBirthdayStudents = remember(sortedStudents, birthdayConfig.entries, bdayClaimsByKey) {
                    sortedStudents.filter { st ->
                        val entry = birthdayConfig.entries[st.id]
                        entry != null && bdayClaimsByKey["${st.id}_${entry.scheduledDateYmd}"]?.isOpened == true
                    }
                }
                val secretFutureStudents = remember(sortedStudents, birthdayConfig.entries) {
                    sortedStudents.filter { st ->
                        val entry = birthdayConfig.entries[st.id]
                        entry != null && entry.isScheduled && !GiftEventEngine.isBirthdayGiftRevealedToday(entry)
                    }
                }
                val unscheduledStudents = remember(sortedStudents, birthdayConfig.entries) {
                    sortedStudents.filter { birthdayConfig.entries[it.id]?.isScheduled != true }
                }

                val visibleBirthdayStudents = remember(
                    sortedStudents,
                    awaitingBirthdayStudents,
                    openedBirthdayStudents,
                    secretFutureStudents,
                    unscheduledStudents,
                    birthdayFilter
                ) {
                    when (birthdayFilter) {
                        BirthdayTrackFilter.ALL -> sortedStudents
                        BirthdayTrackFilter.AWAITING -> awaitingBirthdayStudents
                        BirthdayTrackFilter.OPENED -> openedBirthdayStudents
                        BirthdayTrackFilter.SECRET_FUTURE -> secretFutureStudents
                        BirthdayTrackFilter.UNSCHEDULED -> unscheduledStudents
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "bday_kpis") {
                        Surface(
                            color = surfaceColor,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, cardBorderColor)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "🎂 Doğum Günü Hediyesi Durumu",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TrackingKpiPill("Planlı", "$scheduledCount/${sortedStudents.size}", blue, Modifier.weight(1f))
                                    TrackingKpiPill("Bekliyor", "${awaitingBirthdayStudents.size}", amber, Modifier.weight(1f))
                                    TrackingKpiPill("Aldı", "${openedBirthdayStudents.size}", emerald, Modifier.weight(1f))
                                }
                                Button(
                                    onClick = {
                                        val sent = BirthdayGiftPersistenceHelper.sendBirthdayReminderPush(
                                            classId = classRoom.id,
                                            targetStudentIds = awaitingBirthdayStudents.map { it.id }
                                        )
                                        Toast.makeText(
                                            context,
                                            if (sent > 0) "$sent öğrenciye doğum günü hatırlatması gönderildi!"
                                            else "Açılmayı bekleyen doğum günü hediyesi yok.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    enabled = awaitingBirthdayStudents.isNotEmpty(),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("track_bday_remind_all_button")
                                ) {
                                    Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Açılmayı Bekleyenlere Hatırlat (${awaitingBirthdayStudents.size})",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "🔒 Tarihi henüz gelmemiş gizli doğum günlerine asla hatırlatma bildirimi gönderilmez.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    item(key = "bday_filters") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BirthdayTrackFilter.entries.forEach { f ->
                                FilterChipPill(
                                    label = f.label,
                                    selected = birthdayFilter == f,
                                    onClick = { birthdayFilter = f }
                                )
                            }
                        }
                    }

                    items(visibleBirthdayStudents, key = { "bday_row_${it.id}" }) { st ->
                        val entry = birthdayConfig.entries[st.id]?.takeIf { it.isScheduled }
                        val claim = entry?.let { bdayClaimsByKey["${st.id}_${it.scheduledDateYmd}"] }
                        val isOpened = claim?.isOpened == true
                        val isRevealed = GiftEventEngine.isBirthdayGiftRevealedToday(entry)
                        val isAwaiting = entry != null && isRevealed && !isOpened
                        val peerList = peerGiftsReceivedByStudent[st.id].orEmpty()
                        val peerTotalStars = peerList.sumOf { it.stars }

                        val statusColor = when {
                            isOpened -> emerald
                            isAwaiting -> amber
                            entry != null -> blue
                            else -> slate
                        }
                        val statusLine = when {
                            isOpened -> "Aldı (+${claim!!.awardedStars} ⭐) • ${GiftEventEngine.formatYmdTr(entry!!.scheduledDateYmd)}"
                            isAwaiting -> "Açılmayı bekliyor (${entry!!.starCount} ⭐) • ${GiftEventEngine.formatYmdTr(entry.scheduledDateYmd)}"
                            entry != null -> "🔒 Gizli planlı (${entry.starCount} ⭐) • ${GiftEventEngine.formatYmdTr(entry.scheduledDateYmd)}"
                            else -> "Doğum günü henüz planlanmadı"
                        }

                        Surface(
                            onClick = {
                                activeDetail = GiftEventEngine.buildStudentBirthdayTrackDetail(
                                    student = st,
                                    entry = entry,
                                    teacherClaim = claim,
                                    allPeerGifts = trackingSnapshot.birthdayPeerGifts,
                                    studentsById = studentsById
                                )
                            },
                            color = surfaceColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.28f)),
                            shadowElevation = 1.dp,
                            modifier = Modifier.testTag("track_bday_student_${st.id}")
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
                                        .background(statusColor)
                                )
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 58.dp)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(statusColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isOpened) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = statusColor, modifier = Modifier.size(20.dp))
                                    } else {
                                        Text(
                                            text = if (isAwaiting) "🎂" else st.studentNumber.ifBlank { st.fullName.take(1) },
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = if (isAwaiting) 16.sp else 12.sp,
                                            color = statusColor
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = st.fullName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = statusLine,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor
                                    )
                                    if (peerTotalStars > 0) {
                                        Text(
                                            text = "💌 Arkadaşlardan +$peerTotalStars ⭐ (${peerList.size} arkadaş)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = rose,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                if (isAwaiting) {
                                    IconButton(
                                        onClick = {
                                            val sent = BirthdayGiftPersistenceHelper.sendBirthdayReminderPush(
                                                classId = classRoom.id,
                                                targetStudentIds = listOf(st.id)
                                            )
                                            Toast.makeText(
                                                context,
                                                if (sent > 0) "${st.fullName} için doğum günü hatırlatması gönderildi!"
                                                else "Hatırlatma gönderilemedi.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        modifier = Modifier.testTag("track_bday_remind_${st.id}")
                                    ) {
                                        Icon(
                                            Icons.Default.NotificationsActive,
                                            contentDescription = "Doğum Günü Hatırlatması Gönder",
                                            tint = amber,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = "Detay Gör",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            }
                        }
                    }
                }
            }

            // =================================================================
            // ALT SEKME 3: 7 GÜNLÜK ARKADAŞ DOĞUM GÜNÜ HEDİYELEŞMELERİ
            // =================================================================
            else -> {
                val allPeerGroups = remember(
                    activePeerEntries,
                    trackingSnapshot.birthdayPeerGifts,
                    birthdayConfig,
                    studentsById
                ) {
                    val giftsByKey = trackingSnapshot.birthdayPeerGifts.groupBy {
                        "${it.recipientId}_${it.scheduledDateYmd}"
                    }
                    val allKeys = LinkedHashSet<String>()
                    activePeerEntries.forEach { allKeys.add("${it.studentId}_${it.scheduledDateYmd}") }
                    giftsByKey.keys.forEach { allKeys.add(it) }

                    allKeys.mapNotNull { key ->
                        val gifts = giftsByKey[key].orEmpty().sortedByDescending { it.sentAt }
                        val activeEntry = activePeerEntries.firstOrNull { "${it.studentId}_${it.scheduledDateYmd}" == key }
                        val rid = activeEntry?.studentId ?: gifts.firstOrNull()?.recipientId.orEmpty()
                        val ymd = activeEntry?.scheduledDateYmd ?: gifts.firstOrNull()?.scheduledDateYmd.orEmpty()
                        if (rid.isBlank() || ymd.isBlank()) return@mapNotNull null
                        val rName = studentsById[rid]?.fullName?.trim()?.ifBlank { null }
                            ?: gifts.firstOrNull()?.recipientName?.trim()?.ifBlank { "Öğrenci" }
                            ?: "Öğrenci"
                        val entryObj = birthdayConfig.entries[rid]?.takeIf { it.scheduledDateYmd == ymd }
                            ?: BirthdayGiftEntry(studentId = rid, scheduledDateYmd = ymd)
                        val isActiveWin = GiftEventEngine.isBirthdayPeerGiftingActiveNow(
                            entryObj,
                            birthdayConfig.peerWindowDays
                        )
                        PeerRecipientGroup(
                            key = key,
                            recipientId = rid,
                            recipientName = rName,
                            scheduledDateYmd = ymd,
                            isActiveWindow = isActiveWin,
                            gifts = gifts
                        )
                    }.sortedWith(
                        compareByDescending<PeerRecipientGroup> { it.isActiveWindow }
                            .thenByDescending { it.scheduledDateYmd }
                            .thenBy { it.recipientName.lowercase() }
                    )
                }

                val visibleGroups = remember(allPeerGroups, peerMode) {
                    if (peerMode == 0) allPeerGroups.filter { it.isActiveWindow } else allPeerGroups
                }
                val totalPeerCount = trackingSnapshot.birthdayPeerGifts.size
                val totalPeerStars = remember(trackingSnapshot.birthdayPeerGifts) {
                    trackingSnapshot.birthdayPeerGifts.sumOf { it.stars }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "peer_kpis") {
                        Surface(
                            color = surfaceColor,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, cardBorderColor)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "💌 7 Günlük Arkadaş Doğum Günü Hediyeleri",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TrackingKpiPill("Aktif 7 Gün", "${activePeerEntries.size} kişi", rose, Modifier.weight(1f))
                                    TrackingKpiPill("Gönderim", "$totalPeerCount adet", blue, Modifier.weight(1f))
                                    TrackingKpiPill("Paylaşılan", "$totalPeerStars ⭐", amber, Modifier.weight(1f))
                                }
                                if (!birthdayConfig.peerGiftingEnabled) {
                                    Text(
                                        text = "ℹ️ Arkadaş doğum günü hediyeleşmesi şu an Doğum Günü sekmesinden kapalı durumda.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = amber
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChipPill(
                                        label = "⏳ Aktif 7 Gün (${activePeerEntries.size})",
                                        selected = peerMode == 0,
                                        onClick = { peerMode = 0 },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("track_peer_mode_active")
                                    )
                                    FilterChipPill(
                                        label = "📜 Tüm Geçmiş (${allPeerGroups.size})",
                                        selected = peerMode == 1,
                                        onClick = { peerMode = 1 },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("track_peer_mode_all")
                                    )
                                }
                            }
                        }
                    }

                    if (visibleGroups.isEmpty()) {
                        item(key = "peer_empty") {
                            Surface(
                                color = surfaceColor,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, cardBorderColor)
                            ) {
                                Text(
                                    text = if (peerMode == 0) {
                                        "Şu an 7 günlük aktif doğum günü hediyeleşme penceresinde olan öğrenci bulunmuyor. Geçmiş gönderimleri görmek için 'Tüm Geçmiş' sekmesine geçebilirsiniz."
                                    } else {
                                        "Henüz öğrenciler arasında gönderilmiş doğum günü hediyesi bulunmuyor."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.fillMaxWidth().padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(visibleGroups, key = { "peer_grp_${it.key}" }) { grp ->
                            val countdown = if (grp.isActiveWindow) {
                                "⏳ ${GiftEventEngine.formatBirthdayPeerRemainingCountdown(grp.scheduledDateYmd, birthdayConfig.peerWindowDays)}"
                            } else {
                                "Tamamlandı"
                            }
                            Surface(
                                color = surfaceColor,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, if (grp.isActiveWindow) rose.copy(alpha = 0.45f) else cardBorderColor)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    // Alıcı Başlık Satırı (Tıklanınca Detay Modalı)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                val recStudent = studentsById[grp.recipientId] ?: Student(
                                                    id = grp.recipientId,
                                                    fullName = grp.recipientName,
                                                    gender = "",
                                                    studentNumber = ""
                                                )
                                                val bEntry = birthdayConfig.entries[grp.recipientId]
                                                val bClaim = bdayClaimsByKey["${grp.recipientId}_${grp.scheduledDateYmd}"]
                                                activeDetail = GiftEventEngine.buildStudentBirthdayTrackDetail(
                                                    student = recStudent,
                                                    entry = bEntry,
                                                    teacherClaim = bClaim,
                                                    allPeerGifts = trackingSnapshot.birthdayPeerGifts,
                                                    studentsById = studentsById
                                                )
                                            }
                                            .padding(horizontal = 4.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "🎂 ${grp.recipientName}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${GiftEventEngine.formatYmdTr(grp.scheduledDateYmd)} • $countdown",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (grp.isActiveWindow) rose else slate,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Surface(
                                            color = emerald.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text(
                                                text = "+${grp.totalStars} ⭐ (${grp.gifts.size})",
                                                color = emerald,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 12.sp,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                            )
                                        }
                                    }

                                    if (grp.gifts.isEmpty()) {
                                        Text(
                                            text = "Henüz arkadaşlarından yıldız hediyesi gelmedi.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    } else {
                                        HorizontalDivider(color = cardBorderColor)
                                        grp.gifts.forEach { gift ->
                                            val senderDisplay = gift.senderName.trim().ifBlank {
                                                studentsById[gift.senderId]?.fullName ?: "Öğrenci"
                                            }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        val senderSt = studentsById[gift.senderId] ?: Student(
                                                            id = gift.senderId,
                                                            fullName = senderDisplay,
                                                            gender = "",
                                                            studentNumber = ""
                                                        )
                                                        val sEntry = birthdayConfig.entries[gift.senderId]
                                                        val sClaim = sEntry?.let { bdayClaimsByKey["${gift.senderId}_${it.scheduledDateYmd}"] }
                                                        activeDetail = GiftEventEngine.buildStudentBirthdayTrackDetail(
                                                            student = senderSt,
                                                            entry = sEntry,
                                                            teacherClaim = sClaim,
                                                            allPeerGifts = trackingSnapshot.birthdayPeerGifts,
                                                            studentsById = studentsById
                                                        )
                                                    }
                                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = senderDisplay,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (gift.wishNote.isNotBlank()) {
                                                        Text(
                                                            text = "“${gift.wishNote}”",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontStyle = FontStyle.Italic,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = GiftEventEngine.formatShortDayMonthTr(gift.sentAt),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Surface(
                                                    color = amber.copy(alpha = 0.14f),
                                                    shape = RoundedCornerShape(8.dp)
                                                ) {
                                                    Text(
                                                        text = "+${gift.stars} ⭐",
                                                        color = amber,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 11.sp,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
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

    // Öğrenci Detay Modalı (0 Ek Firestore Okuması)
    activeDetail?.let { detail ->
        StudentGiftTrackDetailDialog(
            detail = detail,
            isSyncingStars = isSyncingStars,
            onSyncMissingStars = onSyncMissingStars,
            onDismiss = { activeDetail = null }
        )
    }
}

@Composable
private fun TrackingSubTabPill(
    label: String,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = bg,
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                color = fg,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
                fontSize = 11.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (badgeCount > 0) {
                Spacer(modifier = Modifier.width(4.dp))
                Surface(
                    color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)
                    else Color(0xFFD97706).copy(alpha = 0.18f),
                    shape = CircleShape
                ) {
                    Text(
                        text = "$badgeCount",
                        color = if (selected) MaterialTheme.colorScheme.onPrimary else Color(0xFFD97706),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        ),
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TrackingKpiPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = accent.copy(alpha = 0.10f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.24f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = label, fontSize = 11.sp, color = accent, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(text = value, fontSize = 15.sp, color = accent, fontWeight = FontWeight.Black, maxLines = 1)
        }
    }
}
