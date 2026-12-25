package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Student
import com.example.data.model.Tournament
import com.example.data.model.TournamentMatch
import com.example.data.model.TournamentStanding
import com.example.data.model.TournamentStatus
import com.example.data.model.TournamentType
import com.example.ui.theme.BirizGold
import com.example.ui.theme.BirizTurquoise
import com.example.util.ParentPrivacyHelper
import com.example.util.TournamentEngine
import com.example.util.TournamentOutcomeHelper

/**
 * Veli Portalı Turnuvalar Sekmesi:
 * - Turnuva türüne göre çocuğun güncel/nihai sonucunu ve yıldız ödülünü canlı, modern tasarımla sunar.
 * - Sınıf arkadaşlarının kişisel verilerini KVKK kurallarına uygun olarak maskeler.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ParentTournamentDetailView(
    student: Student,
    tournaments: List<Tournament>,
    selectedTournament: Tournament?,
    matches: List<TournamentMatch>,
    allStudents: List<Student>,
    linkedStudentIds: Set<String>,
    isDarkTheme: Boolean,
    onSelectTournament: (Tournament) -> Unit
) {
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)

    if (selectedTournament == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = CommDesignTokens.cardSurface(isDarkTheme),
                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(CommDesignTokens.heroGradient(isDarkTheme)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = "Kayıtlı turnuva yok",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryText
                    )
                }
            }
        }
        return
    }

    val outcome = remember(selectedTournament, matches, allStudents, student.id) {
        TournamentOutcomeHelper.evaluateChildTournamentOutcome(
            tournament = selectedTournament,
            matches = matches,
            students = allStudents,
            childId = student.id
        )
    }

    val childMatches = remember(matches, student.id) {
        matches.filter { it.player1Id == student.id || it.player2Id == student.id }
            .sortedWith(compareBy<TournamentMatch> { if (it.stage == "group") 0 else 1 }.thenBy { it.round }.thenBy { it.matchCode })
    }

    val resolvedPairs = remember(selectedTournament, matches, allStudents) {
        TournamentOutcomeHelper.resolveParticipantPairs(selectedTournament.participants, matches, allStudents)
    }

    val participantCount = remember(selectedTournament, matches) {
        TournamentOutcomeHelper.resolveParticipantCount(selectedTournament, matches)
    }

    val maskedLeagueStandings = remember(selectedTournament, matches, resolvedPairs, linkedStudentIds) {
        if (selectedTournament.type == TournamentType.LIG) {
            val raw = TournamentEngine.calculateStandings(
                participants = resolvedPairs,
                matches = matches,
                pointsWin = selectedTournament.pointsWin,
                pointsDraw = selectedTournament.pointsDraw,
                pointsLoss = selectedTournament.pointsLoss
            )
            ParentPrivacyHelper.maskStandings(raw, linkedStudentIds)
        } else emptyList()
    }

    val groupReports = remember(selectedTournament, matches, allStudents) {
        if (selectedTournament.type == TournamentType.GRUP || selectedTournament.type == TournamentType.GRUP_ELEME) {
            TournamentOutcomeHelper.buildGroupReports(selectedTournament, matches, allStudents)
        } else emptyList()
    }

    var selectedGroupId by remember(selectedTournament.id, outcome.groupName, groupReports) {
        val childGroup = groupReports.firstOrNull { g -> g.standings.any { it.playerId == student.id } }
        mutableStateOf(childGroup?.groupId ?: groupReports.firstOrNull()?.groupId)
    }

    val isTournamentDone = selectedTournament.status == TournamentStatus.TAMAMLANDI
    val completedMatchCount = matches.count { it.status == "completed" }
    val progress = if (matches.isNotEmpty()) (completedMatchCount.toFloat() / matches.size).coerceIn(0f, 1f) else 0f

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("parent_tournament_detail_list"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Birden fazla turnuva varsa modern filtre hapları
        if (tournaments.size > 1) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tournaments.forEach { t ->
                        val isSelected = t.id == selectedTournament.id
                        val isDone = t.status == TournamentStatus.TAMAMLANDI
                        CommFilterPill(
                            label = "${if (isDone) "🏆" else "⚡"} ${t.name}",
                            selected = isSelected,
                            isDark = isDarkTheme,
                            accentColor = if (isDone) CommDesignTokens.AmberGold
                            else if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanNavy,
                            showLiveDot = !isDone && !isSelected,
                            onClick = { onSelectTournament(t) }
                        )
                    }
                }
            }
        }

        // 1. Canlı Degrade Turnuva Başlık Kartı
        item {
            val heroBrush = if (isTournamentDone) CommDesignTokens.amberGradient(isDarkTheme)
            else CommDesignTokens.heroGradient(isDarkTheme)

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.Transparent,
                shadowElevation = if (isDarkTheme) 0.dp else 5.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(heroBrush)
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.09f),
                                radius = size.height * 0.9f,
                                center = Offset(size.width * 0.92f, size.height * 0.1f)
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.06f),
                                radius = size.height * 0.65f,
                                center = Offset(size.width * 0.08f, size.height * 1.15f)
                            )
                        }
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color.White.copy(alpha = 0.22f)
                                    ) {
                                        Text(
                                            text = if (isTournamentDone) "✓ Tamamlandı" else "⚡ Devam Ediyor",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    if (participantCount > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color.Black.copy(alpha = 0.20f)
                                        ) {
                                            Text(
                                                text = "👥 $participantCount Katılımcı",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier
                                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                                                    .testTag("parent_tournament_participant_count")
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = selectedTournament.name,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Text(
                                    text = "${selectedTournament.type.displayName} • ${selectedTournament.matchType.displayName} • $completedMatchCount/${matches.size} Maç",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                                modifier = Modifier.size(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (isTournamentDone) "🏆" else selectedTournament.type.icon,
                                        fontSize = 26.sp
                                    )
                                }
                            }
                        }

                        // İnce cam ilerleme şeridi
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color.White.copy(alpha = 0.22f))
                        ) {
                            if (progress > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progress)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Çocuğun Turnuva Sonuç / Durum Kartı
        item {
            ChildTournamentOutcomeCard(
                studentName = student.fullName,
                tournamentType = selectedTournament.type,
                outcome = outcome,
                isDarkTheme = isDarkTheme
            )
        }

        // 3. Turnuva Türüne Göre Puan Tablosu (KVKK Maskeli)
        when (selectedTournament.type) {
            TournamentType.LIG -> {
                if (maskedLeagueStandings.isNotEmpty()) {
                    item {
                        ParentMaskedStandingsCard(
                            title = "Lig Puan Durumu",
                            badgeText = null,
                            standings = maskedLeagueStandings,
                            childId = student.id,
                            advancingCutoff = 0,
                            isDarkTheme = isDarkTheme
                        )
                    }
                }
            }

            TournamentType.GRUP, TournamentType.GRUP_ELEME -> {
                if (groupReports.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (groupReports.size > 1) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    groupReports.forEach { g ->
                                        val isMyGroup = g.standings.any { it.playerId == student.id }
                                        CommFilterPill(
                                            label = if (isMyGroup) "⭐ ${g.groupName}" else g.groupName,
                                            selected = selectedGroupId == g.groupId,
                                            isDark = isDarkTheme,
                                            accentColor = if (isMyGroup) CommDesignTokens.AmberGold
                                            else if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanNavy,
                                            onClick = { selectedGroupId = g.groupId }
                                        )
                                    }
                                }
                            }

                            val activeGroup = groupReports.firstOrNull { it.groupId == selectedGroupId } ?: groupReports.first()
                            val maskedGroupRows = ParentPrivacyHelper.maskStandings(activeGroup.standings, linkedStudentIds)
                            val cutoff = if (selectedTournament.type == TournamentType.GRUP_ELEME) selectedTournament.advancingPerGroup else 0
                            ParentMaskedStandingsCard(
                                title = activeGroup.groupName,
                                badgeText = if (cutoff > 0) "↑ İlk $cutoff" else "${activeGroup.completedCount}/${activeGroup.matches.size}",
                                standings = maskedGroupRows,
                                childId = student.id,
                                advancingCutoff = cutoff,
                                isDarkTheme = isDarkTheme
                            )
                        }
                    }
                }
            }

            TournamentType.ELEME -> Unit
        }

        // 4. Çocuğun Maçları Başlık Şeridi
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "⚔️ Maçlar",
                    fontWeight = FontWeight.Black,
                    fontSize = 15.sp,
                    color = primaryText
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = CommDesignTokens.subtleSurface(isDarkTheme),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = "KVKK",
                            tint = secondaryText,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "KVKK",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = secondaryText
                        )
                    }
                }
            }
        }

        if (childMatches.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CommDesignTokens.cardSurface(isDarkTheme),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Henüz planlanmış maç yok.",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = secondaryText,
                        modifier = Modifier.padding(18.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val allKoMatches = matches.filter { it.stage != "group" }
            val maxKoRound = allKoMatches.maxOfOrNull { it.round } ?: 1
            val hasPreElim = TournamentOutcomeHelper.hasPreEliminationRound(allKoMatches)

            items(childMatches, key = { it.id }) { m ->
                val isGroupMatch = m.stage == "group"
                val isKnockoutMatch = !isGroupMatch && (selectedTournament.type == TournamentType.ELEME || selectedTournament.type == TournamentType.GRUP_ELEME)
                val roundLabel = when {
                    m.isThirdPlaceMatch -> "🥉 3.lük"
                    isKnockoutMatch -> TournamentOutcomeHelper.getRoundDisplayName(m.round, maxKoRound, true, hasPreElim)
                    isGroupMatch -> "${m.groupName ?: "Grup"} • ${m.round}. Hft"
                    else -> "${m.round}. Hafta"
                }

                val p1Display = formatParentSafeSlot(m, true, matches, linkedStudentIds)
                val p2Display = formatParentSafeSlot(m, false, matches, linkedStudentIds)
                val isCompleted = m.status == "completed"
                val isBye = m.player1Id == "BYE" || m.player2Id == "BYE"
                val isDraw = isCompleted && !isBye && m.winnerId == null && m.score1 != null && m.score1 == m.score2
                val isWon = isCompleted && (m.winnerId == student.id || isBye)

                val ribbonColor = when {
                    isBye -> CommDesignTokens.Sky
                    isWon -> CommDesignTokens.EmeraldBright
                    isDraw -> CommDesignTokens.AmberGold
                    isCompleted -> CommDesignTokens.Rose
                    else -> CommDesignTokens.mutedText(isDarkTheme)
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = CommDesignTokens.cardSurface(isDarkTheme),
                    border = BorderStroke(
                        1.dp,
                        if (isWon) CommDesignTokens.Emerald.copy(alpha = 0.45f) else CommDesignTokens.cardBorder(isDarkTheme)
                    ),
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
                                .background(ribbonColor)
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$roundLabel • ${m.matchCode}${if (m.isTieBreaker) " (Karar)" else if (m.matchCode.endsWith("-R")) " (Rövanş)" else ""}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = secondaryText
                                )

                                val (badgeBg, badgeFg, badgeTxt) = when {
                                    isBye -> Triple(
                                        if (isDarkTheme) Color(0x280284C7) else CommDesignTokens.SkySoftLight,
                                        if (isDarkTheme) CommDesignTokens.SkyBright else CommDesignTokens.Sky,
                                        "BAY ✓"
                                    )
                                    isWon -> Triple(
                                        if (isDarkTheme) CommDesignTokens.EmeraldSoftDark else CommDesignTokens.EmeraldSoftLight,
                                        if (isDarkTheme) Color(0xFF34D399) else CommDesignTokens.Emerald,
                                        "Kazandı ✓"
                                    )
                                    isDraw -> Triple(
                                        if (isDarkTheme) CommDesignTokens.AmberSoftDark else CommDesignTokens.AmberSoftLight,
                                        if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFFB45309),
                                        "Berabere"
                                    )
                                    isCompleted -> Triple(
                                        if (isDarkTheme) Color(0x2AE11D48) else CommDesignTokens.RoseSoftLight,
                                        if (isDarkTheme) CommDesignTokens.RoseBright else CommDesignTokens.Rose,
                                        "Kaybetti"
                                    )
                                    else -> Triple(
                                        CommDesignTokens.subtleSurface(isDarkTheme),
                                        secondaryText,
                                        "Bekliyor"
                                    )
                                }

                                Surface(shape = RoundedCornerShape(7.dp), color = badgeBg) {
                                    Text(
                                        text = badgeTxt,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = badgeFg,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "$p1Display  vs  $p2Display",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp,
                                    color = primaryText,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (m.score1 != null && m.score2 != null) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(9.dp),
                                        color = ribbonColor.copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
                                        border = BorderStroke(1.dp, ribbonColor.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = "${m.score1} - ${m.score2}",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.5.sp,
                                            color = if (isDarkTheme) Color.White else ribbonColor,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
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

private fun formatParentSafeSlot(
    match: TournamentMatch,
    isPlayer1: Boolean,
    allMatches: List<TournamentMatch>,
    linkedStudentIds: Set<String>
): String {
    val pId = if (isPlayer1) match.player1Id else match.player2Id
    if (pId == "BYE") return "BAY (Tur Atladı)"
    if (TournamentOutcomeHelper.isPlaceholderPlayerId(pId)) {
        return TournamentOutcomeHelper.formatMatchSlotLabel(match, isPlayer1, allMatches, emptyList(), compact = false)
    }
    val pName = if (isPlayer1) match.player1Name else match.player2Name
    return ParentPrivacyHelper.maskStudentName(pId, pName, linkedStudentIds)
}

@Composable
private fun ChildTournamentOutcomeCard(
    studentName: String,
    tournamentType: TournamentType,
    outcome: TournamentOutcomeHelper.ChildTournamentOutcome,
    isDarkTheme: Boolean
) {
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)

    val (gradientColors, accentColor) = when (outcome.tone) {
        TournamentOutcomeHelper.OutcomeTone.GOLD -> Pair(
            if (isDarkTheme) listOf(Color(0xFF2B200B), Color(0xFF1A1508)) else listOf(Color(0xFFFFFBEB), Color(0xFFFEF3C7)),
            BirizGold
        )
        TournamentOutcomeHelper.OutcomeTone.SILVER -> Pair(
            if (isDarkTheme) listOf(Color(0xFF1E293B), Color(0xFF0F172A)) else listOf(Color(0xFFF8FAFC), Color(0xFFE2E8F0)),
            TournamentSilver
        )
        TournamentOutcomeHelper.OutcomeTone.BRONZE -> Pair(
            if (isDarkTheme) listOf(Color(0xFF2D190A), Color(0xFF1B1008)) else listOf(Color(0xFFFFF7ED), Color(0xFFFED7AA)),
            TournamentBronze
        )
        TournamentOutcomeHelper.OutcomeTone.SUCCESS -> Pair(
            if (isDarkTheme) listOf(Color(0xFF0B2B23), Color(0xFF081F1A)) else listOf(Color(0xFFECFDF5), Color(0xFFD1FAE5)),
            CommDesignTokens.Emerald
        )
        TournamentOutcomeHelper.OutcomeTone.INFO -> Pair(
            if (isDarkTheme) listOf(Color(0xFF0C2242), Color(0xFF0F1D33)) else listOf(Color(0xFFF0F9FF), Color(0xFFE0F2FE)),
            if (isDarkTheme) BirizTurquoise else CommDesignTokens.OceanTeal
        )
        TournamentOutcomeHelper.OutcomeTone.NEUTRAL -> Pair(
            if (isDarkTheme) listOf(Color(0xFF102038), Color(0xFF0D1A2E)) else listOf(Color.White, Color(0xFFF4F7FB)),
            secondaryText
        )
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.6f)),
        shadowElevation = if (isDarkTheme) 0.dp else 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("parent_child_tournament_outcome_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .background(Brush.linearGradient(gradientColors))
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
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${outcome.medalEmoji} ${studentName.uppercase()}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isDarkTheme && outcome.tone == TournamentOutcomeHelper.OutcomeTone.GOLD) Color(0xFFFBBF24) else accentColor,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = 0.18f),
                        border = BorderStroke(0.8.dp, accentColor.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = outcome.badgeText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color.White else accentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Text(
                    text = outcome.headline,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Black,
                    color = primaryText,
                    lineHeight = 20.sp
                )

                Text(
                    text = outcome.detailText,
                    fontSize = 12.sp,
                    color = secondaryText,
                    lineHeight = 16.sp
                )

                outcome.standingRow?.let { st ->
                    val displayRank = outcome.groupRank ?: outcome.overallRank
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (displayRank != null) {
                            OutcomeStatChip("Sıra", "#$displayRank", isDarkTheme, Modifier.weight(1f))
                        }
                        OutcomeStatChip("Maç", "${st.played}", isDarkTheme, Modifier.weight(1f))
                        OutcomeStatChip("G/B/M", "${st.won}/${st.drawn}/${st.lost}", isDarkTheme, Modifier.weight(1.3f))
                        OutcomeStatChip("AV", if (st.goalDiff > 0) "+${st.goalDiff}" else "${st.goalDiff}", isDarkTheme, Modifier.weight(1f))
                        OutcomeStatChip("Puan", "${st.points}", isDarkTheme, Modifier.weight(1f))
                    }
                }

                outcome.earnedStarsLabel?.let { starLabel ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDarkTheme) CommDesignTokens.AmberSoftDark else CommDesignTokens.AmberSoftLight,
                        border = BorderStroke(1.dp, BirizGold.copy(alpha = 0.65f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "⭐ Başarı Ödülü",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E)
                            )
                            Text(
                                text = starLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFFB45309)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OutcomeStatChip(
    label: String,
    value: String,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = CommDesignTokens.cardSurface(isDarkTheme).copy(alpha = if (isDarkTheme) 0.7f else 0.92f),
        border = BorderStroke(0.8.dp, CommDesignTokens.cardBorder(isDarkTheme))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, fontSize = 9.5.sp, color = CommDesignTokens.secondaryText(isDarkTheme))
            Text(
                text = value,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
                color = CommDesignTokens.primaryText(isDarkTheme)
            )
        }
    }
}

@Composable
private fun ParentMaskedStandingsCard(
    title: String,
    badgeText: String?,
    standings: List<TournamentStanding>,
    childId: String,
    advancingCutoff: Int,
    isDarkTheme: Boolean
) {
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CommDesignTokens.cardSurface(isDarkTheme),
        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
        shadowElevation = if (isDarkTheme) 0.dp else 3.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            // Canlı Degrade Başlık Şeridi
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CommDesignTokens.heroGradient(isDarkTheme))
                    .padding(horizontal = 13.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    color = Color.White
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!badgeText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = CommDesignTokens.EmeraldBright.copy(alpha = 0.28f)
                        ) {
                            Text(
                                text = badgeText,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = Color.White.copy(alpha = 0.16f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "KVKK",
                                tint = Color.White,
                                modifier = Modifier.size(10.dp)
                            )
                            Text(
                                text = "KVKK",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            // Sütun Başlıkları
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CommDesignTokens.subtleSurface(isDarkTheme))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("#", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = secondaryText, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
                Text("Katılımcı", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = secondaryText, modifier = Modifier.weight(1f))
                Text("O", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = secondaryText, modifier = Modifier.width(22.dp), textAlign = TextAlign.Center)
                Text("G", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = secondaryText, modifier = Modifier.width(22.dp), textAlign = TextAlign.Center)
                Text("B", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = secondaryText, modifier = Modifier.width(22.dp), textAlign = TextAlign.Center)
                Text("M", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = secondaryText, modifier = Modifier.width(22.dp), textAlign = TextAlign.Center)
                Text("AV", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = secondaryText, modifier = Modifier.width(28.dp), textAlign = TextAlign.Center)
                Text("P", fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanNavy, modifier = Modifier.width(28.dp), textAlign = TextAlign.Center)
            }

            Column(modifier = Modifier.padding(vertical = 3.dp)) {
                standings.forEachIndexed { idx, row ->
                    val isChild = row.playerId == childId
                    val isAdvancing = advancingCutoff > 0 && idx < advancingCutoff
                    val rowBg = when {
                        isChild -> if (isDarkTheme) Color(0x350EA5E9) else CommDesignTokens.SkySoftLight
                        isAdvancing -> if (isDarkTheme) CommDesignTokens.EmeraldSoftDark.copy(alpha = 0.65f) else CommDesignTokens.EmeraldSoftLight
                        else -> Color.Transparent
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(rowBg)
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.width(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isAdvancing || isChild) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isChild) CommDesignTokens.Sky else CommDesignTokens.Emerald,
                                    modifier = Modifier.size(19.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("${idx + 1}", fontSize = 10.sp, fontWeight = FontWeight.Black, color = Color.White)
                                    }
                                }
                            } else {
                                Text("${idx + 1}", fontSize = 10.5.sp, color = secondaryText)
                            }
                        }

                        Text(
                            text = if (isChild) "${row.playerName} (Çocuğunuz)" else row.playerName,
                            fontSize = 11.5.sp,
                            fontWeight = if (isChild) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (isChild) {
                                if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanNavy
                            } else secondaryText,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 4.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text("${row.played}", fontSize = 10.5.sp, color = secondaryText, modifier = Modifier.width(22.dp), textAlign = TextAlign.Center)
                        Text("${row.won}", fontSize = 10.5.sp, color = CommDesignTokens.Emerald, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(22.dp), textAlign = TextAlign.Center)
                        Text("${row.drawn}", fontSize = 10.5.sp, color = secondaryText, modifier = Modifier.width(22.dp), textAlign = TextAlign.Center)
                        Text("${row.lost}", fontSize = 10.5.sp, color = secondaryText, modifier = Modifier.width(22.dp), textAlign = TextAlign.Center)
                        Text(
                            text = if (row.goalDiff > 0) "+${row.goalDiff}" else "${row.goalDiff}",
                            fontSize = 10.5.sp,
                            color = secondaryText,
                            modifier = Modifier.width(28.dp),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "${row.points}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isChild) {
                                if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanNavy
                            } else primaryText,
                            modifier = Modifier.width(28.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                    if (idx < standings.size - 1) {
                        HorizontalDivider(color = CommDesignTokens.cardBorder(isDarkTheme).copy(alpha = 0.45f))
                    }
                }
            }
        }
    }
}
