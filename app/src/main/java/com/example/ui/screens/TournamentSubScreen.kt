package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ClassRoom
import com.example.data.model.Student
import com.example.data.model.Tournament
import com.example.data.model.TournamentMatch
import com.example.data.model.TournamentStanding
import com.example.data.model.TournamentStatus
import com.example.data.model.TournamentType
import com.example.data.model.WinnerSelectionMethod
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizDarkBgBottom
import com.example.ui.theme.BirizDarkBgTop
import com.example.ui.theme.BirizGold
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTurquoise
import com.example.ui.viewmodel.DashboardSubPage
import com.example.util.ExcelPdfHelper
import com.example.util.TournamentEngine
import com.example.util.TournamentOutcomeHelper
import com.example.util.TournamentPersistenceHelper

internal val TournamentSilver = Color(0xFF94A3B8)
internal val TournamentBronze = Color(0xFFD97706)

@Composable
fun TournamentSubScreen(
    classRoom: ClassRoom,
    students: List<Student>,
    currentSubPage: DashboardSubPage = DashboardSubPage.TURNUVA_DEVAM_EDENLER,
    isDarkTheme: Boolean = false,
    onSelectSubPage: (DashboardSubPage) -> Unit = {},
    onBackToClassList: () -> Unit
) {
    val context = LocalContext.current

    var tournaments by remember { mutableStateOf<List<Tournament>>(emptyList()) }
    var selectedTournament by remember { mutableStateOf<Tournament?>(null) }
    var selectedTournamentMatches by remember { mutableStateOf<List<TournamentMatch>>(emptyList()) }

    var searchQuery by remember { mutableStateOf("") }
    var showCreateWizard by remember { mutableStateOf(false) }
    var matchToScore by remember { mutableStateOf<TournamentMatch?>(null) }
    var tournamentToDelete by remember { mutableStateOf<Tournament?>(null) }
    var showPodiumDialog by remember { mutableStateOf(false) }

    fun refreshData() {
        tournaments = TournamentPersistenceHelper.loadTournaments(context, classRoom.id)
        if (selectedTournament != null) {
            val updatedT = tournaments.find { it.id == selectedTournament!!.id }
            if (updatedT != null) {
                selectedTournament = updatedT
                selectedTournamentMatches = TournamentPersistenceHelper.loadMatches(context, updatedT.id)
            } else {
                selectedTournament = null
                selectedTournamentMatches = emptyList()
            }
        }
    }

    LaunchedEffect(classRoom.id) {
        if (classRoom.id.isNotBlank() && classRoom.id != "default") {
            val cleaned = TournamentPersistenceHelper.cleanupStaleAndOrphanedTournamentData(context, classRoom.id)
            if (cleaned > 0) {
                refreshData()
            }
        }
    }

    DisposableEffect(classRoom.id, selectedTournament?.id) {
        refreshData()
        val tournamentsListener = TournamentPersistenceHelper.observeFirestoreTournaments(context, classRoom.id) { updatedTournaments ->
            tournaments = updatedTournaments
            if (selectedTournament != null) {
                val updatedT = updatedTournaments.find { it.id == selectedTournament!!.id }
                if (updatedT != null) {
                    selectedTournament = updatedT
                }
            }
        }

        val matchesListener = if (selectedTournament != null) {
            TournamentPersistenceHelper.observeFirestoreMatches(context, selectedTournament!!.id) { updatedMatches ->
                selectedTournamentMatches = updatedMatches
            }
        } else null

        onDispose {
            tournamentsListener?.remove()
            matchesListener?.remove()
        }
    }

    BackHandler {
        if (selectedTournament != null) {
            selectedTournament = null
        } else {
            onBackToClassList()
        }
    }

    val activeTournaments = tournaments.filter { it.status == TournamentStatus.DEVAM_EDIYOR }
    val completedTournaments = tournaments.filter { it.status == TournamentStatus.TAMAMLANDI }
    val isCompletedView = currentSubPage == DashboardSubPage.TURNUVA_TAMAMLANANLAR

    val displayTournaments = remember(tournaments, currentSubPage, searchQuery) {
        val baseList = if (isCompletedView) completedTournaments else activeTournaments
        if (searchQuery.isBlank()) baseList else {
            baseList.filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                    it.description.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = if (isDarkTheme) listOf(BirizDarkBgTop, BirizDarkBgBottom)
                    else listOf(Color(0xFFF3F6FB), Color(0xFFEAF0F7))
                )
            )
            .testTag("tournament_sub_screen_root")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 68.dp)
        ) {
            if (selectedTournament == null) {
                TournamentListContent(
                    isCompletedView = isCompletedView,
                    activeCount = activeTournaments.size,
                    completedCount = completedTournaments.size,
                    displayTournaments = displayTournaments,
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    onCreateClick = { showCreateWizard = true },
                    onSelectTournament = { t ->
                        selectedTournament = t
                        selectedTournamentMatches = TournamentPersistenceHelper.loadMatches(context, t.id)
                    },
                    onDeleteTournament = { tournamentToDelete = it },
                    isDarkTheme = isDarkTheme
                )
            } else {
                TournamentDetailScreen(
                    tournament = selectedTournament!!,
                    matches = selectedTournamentMatches,
                    students = students,
                    isDarkTheme = isDarkTheme,
                    onBack = { selectedTournament = null },
                    onMatchClick = { match ->
                        if (TournamentEngine.isMatchLocked(match, selectedTournamentMatches)) {
                            Toast.makeText(
                                context,
                                "🔒 Sonraki tur başladığı için bu tur kilitlenmiştir.",
                                Toast.LENGTH_LONG
                            ).show()
                        } else {
                            matchToScore = match
                        }
                    },
                    onDelete = { tournamentToDelete = selectedTournament },
                    onOpenPodium = { showPodiumDialog = true },
                    onRefresh = { refreshData() }
                )
            }
        }
    }

    if (matchToScore != null && selectedTournament != null) {
        MatchScoreDialog(
            tournament = selectedTournament!!,
            match = matchToScore!!,
            isDarkTheme = isDarkTheme,
            onDismiss = { matchToScore = null },
            onSave = { s1, s2, winnerId ->
                val (updatedT, updatedM) = TournamentPersistenceHelper.recordMatchResult(
                    context = context,
                    classRoomId = classRoom.id,
                    tournamentId = selectedTournament!!.id,
                    matchId = matchToScore!!.id,
                    score1 = s1,
                    score2 = s2,
                    winnerId = winnerId
                )
                selectedTournament = updatedT
                selectedTournamentMatches = updatedM
                refreshData()
                matchToScore = null
                Toast.makeText(context, "⚽ Maç sonucu kaydedildi.", Toast.LENGTH_SHORT).show()
                if (updatedT.status == TournamentStatus.TAMAMLANDI) {
                    showPodiumDialog = true
                }
            }
        )
    }

    if (showPodiumDialog && selectedTournament != null) {
        val standings = remember(selectedTournamentMatches, selectedTournament, students) {
            val resolvedPairs = TournamentOutcomeHelper.resolveParticipantPairs(
                participantIds = selectedTournament!!.participants,
                matches = selectedTournamentMatches,
                students = students
            )
            TournamentEngine.calculateStandings(
                participants = resolvedPairs,
                matches = selectedTournamentMatches,
                pointsWin = selectedTournament!!.pointsWin,
                pointsDraw = selectedTournament!!.pointsDraw,
                pointsLoss = selectedTournament!!.pointsLoss
            )
        }
        val livePodium = remember(selectedTournament, selectedTournamentMatches, standings) {
            TournamentEngine.determinePodium(selectedTournament!!, selectedTournamentMatches, standings)
        }
        val podiumTournament = remember(selectedTournament, livePodium) {
            if (livePodium.first != null) {
                selectedTournament!!.copy(
                    winnerId = livePodium.first?.first,
                    winnerName = livePodium.first?.second,
                    runnerUpId = livePodium.second?.first,
                    runnerUpName = livePodium.second?.second,
                    thirdPlaceId = livePodium.third?.first,
                    thirdPlaceName = livePodium.third?.second
                )
            } else {
                selectedTournament!!
            }
        }
        TournamentPodiumDialog(
            tournament = podiumTournament,
            isDarkTheme = isDarkTheme,
            onDismiss = { showPodiumDialog = false }
        )
    }

    if (tournamentToDelete != null) {
        TournamentDeleteDialog(
            tournament = tournamentToDelete!!,
            isDarkTheme = isDarkTheme,
            onDismiss = { tournamentToDelete = null },
            onConfirmDelete = {
                TournamentPersistenceHelper.deleteTournament(context, classRoom.id, tournamentToDelete!!.id)
                if (selectedTournament?.id == tournamentToDelete!!.id) {
                    selectedTournament = null
                }
                tournamentToDelete = null
                refreshData()
                Toast.makeText(context, "Turnuva silindi ve dağıtılan yıldızlar geri çekildi.", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showCreateWizard) {
        TournamentCreateWizardDialog(
            students = students,
            isDarkTheme = isDarkTheme,
            onDismiss = { showCreateWizard = false },
            onCreate = { newTournament, participantsList ->
                val created = TournamentPersistenceHelper.createTournament(
                    context = context,
                    classRoomId = classRoom.id,
                    tournament = newTournament,
                    participantsPairs = participantsList
                )
                refreshData()
                showCreateWizard = false
                selectedTournament = created
                selectedTournamentMatches = TournamentPersistenceHelper.loadMatches(context, created.id)
                Toast.makeText(context, "🏆 Turnuva oluşturuldu!", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

// =============================================================
// LİSTE GÖRÜNÜMÜ: CANLI ARENA BAŞLIĞI + ARAMA + KARTLAR
// =============================================================
@Composable
private fun TournamentListContent(
    isCompletedView: Boolean,
    activeCount: Int,
    completedCount: Int,
    displayTournaments: List<Tournament>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onCreateClick: () -> Unit,
    onSelectTournament: (Tournament) -> Unit,
    onDeleteTournament: (Tournament) -> Unit,
    isDarkTheme: Boolean
) {
    val heroBrush = if (isCompletedView) CommDesignTokens.amberGradient(isDarkTheme)
    else CommDesignTokens.heroGradient(isDarkTheme)
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Canlı Degrade Arena Başlık Kartı
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.Transparent,
            shadowElevation = if (isDarkTheme) 0.dp else 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(heroBrush)
                    .drawBehind {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.09f),
                            radius = size.height * 0.95f,
                            center = Offset(size.width * 0.92f, size.height * 0.1f)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.06f),
                            radius = size.height * 0.65f,
                            center = Offset(size.width * 0.08f, size.height * 1.15f)
                        )
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(15.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.EmojiEvents,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = if (isCompletedView) "Tamamlananlar" else "Turnuva Arenası",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ArenaHeroCounterPill(text = "⚡ $activeCount Aktif")
                                ArenaHeroCounterPill(text = "🏆 $completedCount Biten")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Yüksek kontrastlı + Turnuva Kur aksiyon hapı (48.dp)
                    Surface(
                        onClick = onCreateClick,
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White,
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tournament_create_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Turnuva Kur",
                                tint = if (isCompletedView) CommDesignTokens.CoralAmber else CommDesignTokens.OceanNavy,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Kur",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isCompletedView) CommDesignTokens.CoralAmber else CommDesignTokens.OceanNavy
                            )
                        }
                    }
                }
            }
        }

        // Modern Yuvarlatılmış Arama Çubuğu (min 50.dp)
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .testTag("tournament_search_input"),
            placeholder = {
                Text(
                    text = "Turnuva ara...",
                    fontSize = 13.sp,
                    color = CommDesignTokens.mutedText(isDarkTheme),
                    maxLines = 1
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Ara",
                    tint = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal,
                    modifier = Modifier.size(19.dp)
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Temizle",
                            tint = secondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CommDesignTokens.cardSurface(isDarkTheme),
                unfocusedContainerColor = CommDesignTokens.cardSurface(isDarkTheme),
                focusedBorderColor = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal,
                unfocusedBorderColor = CommDesignTokens.cardBorder(isDarkTheme)
            )
        )

        if (displayTournaments.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = CommDesignTokens.cardSurface(isDarkTheme),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    shadowElevation = if (isDarkTheme) 0.dp else 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(heroBrush),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = when {
                                searchQuery.isNotEmpty() -> "Sonuç bulunamadı"
                                isCompletedView -> "Tamamlanan turnuva yok"
                                else -> "Aktif turnuva yok"
                            },
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.5.sp,
                            color = primaryText
                        )
                        if (searchQuery.isEmpty() && !isCompletedView) {
                            Spacer(modifier = Modifier.height(16.dp))
                            CommGradientActionButton(
                                text = "Turnuva Kur",
                                icon = Icons.Default.Add,
                                gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                                onClick = onCreateClick
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(displayTournaments, key = { it.id }) { t ->
                    TournamentCardItem(
                        tournament = t,
                        isDarkTheme = isDarkTheme,
                        onClick = { onSelectTournament(t) },
                        onDelete = { onDeleteTournament(t) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ArenaHeroCounterPill(text: String) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = Color.White.copy(alpha = 0.16f),
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f))
    ) {
        Text(
            text = text,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

// =============================================================
// BİLEŞEN: TURNUVA LİSTE KARTI (4.dp Sol Şerit + Canlı İlerleme)
// =============================================================
@Composable
private fun TournamentCardItem(
    tournament: Tournament,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val matches = remember(tournament.id, tournament.status) {
        TournamentPersistenceHelper.loadMatches(context, tournament.id)
    }
    val totalMatches = matches.size
    val completedMatches = matches.count { it.status == "completed" }
    val progress = if (totalMatches > 0) (completedMatches.toFloat() / totalMatches).coerceIn(0f, 1f) else 0f

    val isCompleted = tournament.status == TournamentStatus.TAMAMLANDI
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)

    val accentColor = if (isCompleted) CommDesignTokens.AmberGold
    else if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal
    val progressBrush = if (isCompleted) CommDesignTokens.amberGradient(isDarkTheme)
    else CommDesignTokens.primaryActionGradient(isDarkTheme)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = CommDesignTokens.cardSurface(isDarkTheme),
        border = BorderStroke(
            1.dp,
            if (isCompleted) BirizGold.copy(alpha = if (isDarkTheme) 0.45f else 0.55f)
            else CommDesignTokens.cardBorder(isDarkTheme)
        ),
        shadowElevation = if (isDarkTheme) 0.dp else 3.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tournament_card_${tournament.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // 4.dp sol durum şeridi
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accentColor)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        // Tinted ikon squircle
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = accentColor.copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.30f)),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = tournament.type.icon, fontSize = 21.sp)
                            }
                        }

                        Spacer(modifier = Modifier.width(11.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = tournament.name,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.5.sp,
                                color = primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${tournament.type.displayName} • ${tournament.matchType.displayName}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    // Durum rozeti
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isCompleted) {
                            if (isDarkTheme) CommDesignTokens.AmberSoftDark else CommDesignTokens.AmberSoftLight
                        } else {
                            if (isDarkTheme) CommDesignTokens.EmeraldSoftDark else CommDesignTokens.SkySoftLight
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isCompleted) BirizGold.copy(alpha = 0.55f) else accentColor.copy(alpha = 0.45f)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (isCompleted) BirizGold else CommDesignTokens.EmeraldBright)
                            )
                            Text(
                                text = if (isCompleted) "Bitti" else "Aktif",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isCompleted) {
                                    if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFFB45309)
                                } else {
                                    if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanNavy
                                }
                            )
                        }
                    }
                }

                // Modern degrade ilerleme çubuğu + sayaç
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "$completedMatches / $totalMatches Maç",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = secondaryText
                        )
                        Text(
                            text = "%${(progress * 100).toInt()}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Black,
                            color = accentColor
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isDarkTheme) Color(0xFF1C2F4C) else Color(0xFFE8EEF5))
                    ) {
                        if (progress > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(progressBrush)
                            )
                        }
                    }
                }

                // Altın Şampiyon Şeridi (Tamamlandıysa)
                if (isCompleted && tournament.winnerName != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(11.dp),
                        color = if (isDarkTheme) CommDesignTokens.AmberSoftDark else CommDesignTokens.AmberSoftLight,
                        border = BorderStroke(1.dp, BirizGold.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🥇", fontSize = 15.sp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tournament.winnerName,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 12.5.sp,
                                color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = BirizGold.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = "+${tournament.starRewards.firstPlaceStars} ⭐",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 11.sp,
                                    color = if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFFB45309),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// =============================================================
// DETAY EKRANI: DEGRADE BAŞLIK + CAM SEKMELER + İÇERİK
// =============================================================
@Composable
private fun TournamentDetailScreen(
    tournament: Tournament,
    matches: List<TournamentMatch>,
    students: List<Student>,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onMatchClick: (TournamentMatch) -> Unit,
    onDelete: () -> Unit,
    onOpenPodium: () -> Unit,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    var selectedDetailTab by remember { mutableIntStateOf(0) }

    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val totalMatches = matches.size
    val completedMatches = matches.count { it.status == "completed" }
    val progress = if (totalMatches > 0) (completedMatches.toFloat() / totalMatches).coerceIn(0f, 1f) else 0f
    val isCompleted = tournament.status == TournamentStatus.TAMAMLANDI

    val allRounds = remember(matches) { matches.map { it.round }.distinct().sorted() }
    var selectedRound by remember(allRounds) { mutableIntStateOf(allRounds.firstOrNull() ?: 1) }

    val roundMatches = remember(matches, selectedRound) {
        matches.filter { it.round == selectedRound }
    }

    val standings = remember(matches, tournament) {
        TournamentEngine.calculateStandings(
            participants = tournament.participants.map { id ->
                val name = if (id.startsWith("extra:")) id.removePrefix("extra:")
                else students.find { it.id == id }?.fullName ?: id
                Pair(id, name)
            },
            matches = matches,
            pointsWin = tournament.pointsWin,
            pointsDraw = tournament.pointsDraw,
            pointsLoss = tournament.pointsLoss
        )
    }

    val headerGradient = if (isCompleted) CommDesignTokens.amberGradient(isDarkTheme)
    else CommDesignTokens.heroGradient(isDarkTheme)

    Column(modifier = Modifier.fillMaxSize()) {
        // Tam genişlik canlı degrade üst başlık + gömülü sekmeler
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(headerGradient)
                .drawBehind {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.08f),
                        radius = size.height * 0.9f,
                        center = Offset(size.width * 0.92f, size.height * 0.1f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.05f),
                        radius = size.height * 0.65f,
                        center = Offset(size.width * 0.06f, size.height * 1.1f)
                    )
                }
                .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CommIconActionButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Geri",
                        onClick = onBack,
                        tint = Color.White,
                        containerColor = Color.White.copy(alpha = 0.16f),
                        borderColor = Color.White.copy(alpha = 0.24f),
                        visualSize = 38.dp,
                        iconSize = 19.dp
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${tournament.type.icon} ${tournament.name}",
                            fontWeight = FontWeight.Black,
                            fontSize = 15.5.sp,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${tournament.type.displayName} • $completedMatches/$totalMatches Maç",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.White.copy(alpha = 0.20f)
                            ) {
                                Text(
                                    text = "%${(progress * 100).toInt()}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }

                    // İkon konuşsun: PDF Dışa Aktar (48.dp dokunma alanı)
                    CommIconActionButton(
                        icon = Icons.Default.FileDownload,
                        contentDescription = "PDF İndir",
                        onClick = {
                            try {
                                val uri = ExcelPdfHelper.exportTournamentPdf(context, tournament, matches, standings, students)
                                ExcelPdfHelper.shareFile(context, uri, "application/pdf", "${tournament.name} Resmi Fikstür ve Puan Tablosu")
                            } catch (e: Exception) {
                                Toast.makeText(
                                    context,
                                    "PDF oluşturulamadı: ${e.localizedMessage ?: "Bilinmeyen hata"}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        tint = Color.White,
                        containerColor = Color.White.copy(alpha = 0.16f),
                        borderColor = Color.White.copy(alpha = 0.24f),
                        visualSize = 38.dp,
                        iconSize = 19.dp
                    )

                    // İkon konuşsun: Turnuvayı Sil (48.dp dokunma alanı)
                    CommIconActionButton(
                        icon = Icons.Default.Delete,
                        contentDescription = "Turnuvayı Sil",
                        onClick = onDelete,
                        tint = Color(0xFFFFD6DC),
                        containerColor = CommDesignTokens.Rose.copy(alpha = 0.28f),
                        borderColor = Color(0xFFFFA5B4).copy(alpha = 0.35f),
                        visualSize = 38.dp,
                        iconSize = 18.dp
                    )
                }

                // İnce cam ilerleme şeridi
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(Color.White.copy(alpha = 0.20f))
                ) {
                    if (progress > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White)
                        )
                    }
                }

                // Cam Segmentli 3 Sekme Çubuğu
                val secondTabTitle = when (tournament.type) {
                    TournamentType.ELEME -> "Elemeler"
                    TournamentType.LIG -> "Puan"
                    TournamentType.GRUP -> "Gruplar"
                    TournamentType.GRUP_ELEME -> "Grup+Eleme"
                }
                val tabs = listOf(
                    Pair(0, "Fikstür"),
                    Pair(1, secondTabTitle),
                    Pair(2, if (isCompleted) "🏆 Podyum" else "⭐ Ödüller")
                )

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.20f),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        tabs.forEach { (index, title) ->
                            val isSelected = selectedDetailTab == index
                            Surface(
                                onClick = { selectedDetailTab = index },
                                shape = RoundedCornerShape(11.dp),
                                color = if (isSelected) Color.White else Color.Transparent,
                                shadowElevation = if (isSelected) 2.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = title,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (isSelected) {
                                            if (isCompleted) CommDesignTokens.CoralAmber else CommDesignTokens.OceanNavy
                                        } else Color.White.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sekme İçerikleri
        when (selectedDetailTab) {
            0 -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (allRounds.size > 1) {
                        val maxR = allRounds.maxOrNull() ?: 1
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            allRounds.forEach { r ->
                                val isSelected = selectedRound == r
                                val rMatches = matches.filter { it.round == r }
                                val hasPending = rMatches.any { it.status != "completed" }
                                val label = if (tournament.type == TournamentType.ELEME) {
                                    when {
                                        r == maxR -> "🏆 Final"
                                        r == maxR - 1 && maxR >= 2 -> "Yarı Final"
                                        r == maxR - 2 && maxR >= 3 -> "Çeyrek Final"
                                        r == maxR - 3 && maxR >= 4 -> "Son 16"
                                        r == 1 && allRounds.size > 1 -> "Ön Eleme"
                                        else -> "$r. Tur"
                                    }
                                } else {
                                    "$r. Hafta"
                                }
                                CommFilterPill(
                                    label = label,
                                    selected = isSelected,
                                    isDark = isDarkTheme,
                                    accentColor = if (r == maxR && tournament.type == TournamentType.ELEME) CommDesignTokens.AmberGold
                                    else if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanNavy,
                                    showLiveDot = hasPending && !isSelected,
                                    onClick = { selectedRound = r }
                                )
                            }
                        }
                    }

                    if (roundMatches.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Bu turda maç yok.", color = secondaryText, fontSize = 13.sp)
                        }
                    } else {
                        val isRoundLocked = remember(roundMatches, matches) {
                            roundMatches.isNotEmpty() && roundMatches.all { TournamentEngine.isMatchLocked(it, matches) }
                        }

                        if (isRoundLocked) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CommDesignTokens.subtleSurface(isDarkTheme),
                                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = secondaryText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "Sonraki tur başladığı için bu tur kilitli",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = secondaryText
                                    )
                                }
                            }
                        }

                        val sortedRoundMatches = remember(roundMatches) {
                            roundMatches.sortedWith(
                                compareBy<TournamentMatch> { if (it.isThirdPlaceMatch) 0 else 1 }
                                    .thenBy { it.matchCode }
                            )
                        }

                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(9.dp),
                            contentPadding = PaddingValues(bottom = 10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(sortedRoundMatches, key = { it.id }) { match ->
                                val isLocked = TournamentEngine.isMatchLocked(match, matches)
                                TournamentMatchCard(
                                    tournament = tournament,
                                    match = match,
                                    allMatches = matches,
                                    students = students,
                                    isLocked = isLocked,
                                    isDarkTheme = isDarkTheme,
                                    onClick = { onMatchClick(match) }
                                )
                            }
                        }
                    }
                }
            }

            1 -> {
                when (tournament.type) {
                    TournamentType.ELEME -> TournamentEliminationsView(
                        tournament = tournament,
                        matches = matches,
                        isDarkTheme = isDarkTheme
                    )
                    TournamentType.LIG -> TournamentStandingsView(
                        standings = standings,
                        isDarkTheme = isDarkTheme
                    )
                    TournamentType.GRUP -> TournamentGroupStandingsView(
                        tournament = tournament,
                        matches = matches,
                        students = students,
                        isDarkTheme = isDarkTheme
                    )
                    TournamentType.GRUP_ELEME -> TournamentGroupAndKnockoutView(
                        tournament = tournament,
                        matches = matches,
                        students = students,
                        isDarkTheme = isDarkTheme,
                        onGenerateKnockout = {
                            TournamentPersistenceHelper.generateAndSaveKnockoutFromGroups(
                                context = context,
                                classRoomId = tournament.classRoomId,
                                tournamentId = tournament.id
                            )
                            onRefresh()
                        }
                    )
                }
            }

            2 -> {
                val livePodium = remember(tournament, matches, standings) {
                    TournamentEngine.determinePodium(tournament, matches, standings)
                }
                val syncedTournament = remember(tournament, livePodium) {
                    if (livePodium.first != null) {
                        tournament.copy(
                            winnerId = livePodium.first?.first,
                            winnerName = livePodium.first?.second,
                            runnerUpId = livePodium.second?.first,
                            runnerUpName = livePodium.second?.second,
                            thirdPlaceId = livePodium.third?.first,
                            thirdPlaceName = livePodium.third?.second
                        )
                    } else {
                        tournament
                    }
                }
                TournamentPodiumView(
                    tournament = syncedTournament,
                    isDarkTheme = isDarkTheme,
                    onOpenPodiumModal = onOpenPodium
                )
            }
        }
    }
}

// =============================================================
// BİLEŞEN: MAÇ KARTI (4.dp Semantik Şerit + Skor Tabelası)
// =============================================================
@Composable
private fun TournamentMatchCard(
    tournament: Tournament,
    match: TournamentMatch,
    allMatches: List<TournamentMatch> = emptyList(),
    students: List<Student> = emptyList(),
    isLocked: Boolean = false,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    val isCompleted = match.status == "completed"
    val isTieBreaker = match.isTieBreaker
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val p1Display = TournamentOutcomeHelper.formatMatchSlotLabel(match, true, allMatches, students)
    val p2Display = TournamentOutcomeHelper.formatMatchSlotLabel(match, false, allMatches, students)

    val ribbonColor = when {
        isLocked -> if (isDarkTheme) Color(0xFF475569) else Color(0xFF94A3B8)
        isTieBreaker -> CommDesignTokens.Rose
        match.isThirdPlaceMatch -> CommDesignTokens.AmberGold
        isCompleted -> CommDesignTokens.EmeraldBright
        else -> if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.Sky
    }

    val p1Won = isCompleted && match.winnerId == match.player1Id
    val p2Won = isCompleted && match.winnerId == match.player2Id

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (isLocked) CommDesignTokens.subtleSurface(isDarkTheme) else CommDesignTokens.cardSurface(isDarkTheme),
        border = BorderStroke(
            1.dp,
            when {
                isTieBreaker -> CommDesignTokens.Rose.copy(alpha = 0.55f)
                isCompleted && !isLocked -> CommDesignTokens.Emerald.copy(alpha = 0.35f)
                else -> CommDesignTokens.cardBorder(isDarkTheme)
            }
        ),
        shadowElevation = if (isDarkTheme || isLocked) 0.dp else 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("match_card_${match.matchCode}")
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
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                // Üst Meta Satırı
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${match.groupName?.let { "$it • " } ?: ""}${match.matchCode}${if (match.isDoubleMatch && match.matchCode.endsWith("-R")) " (Rövanş)" else ""}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = secondaryText
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (isLocked) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFE2E8F0)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "Kilitli",
                                        tint = secondaryText,
                                        modifier = Modifier.size(11.dp)
                                    )
                                }
                            }
                        }

                        val (badgeBg, badgeFg, badgeLabel) = when {
                            match.isThirdPlaceMatch -> Triple(
                                if (isDarkTheme) CommDesignTokens.AmberSoftDark else Color(0xFFFEF3C7),
                                if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFF92400E),
                                "🥉 3.lük"
                            )
                            isTieBreaker -> Triple(
                                if (isDarkTheme) Color(0x35E11D48) else CommDesignTokens.RoseSoftLight,
                                if (isDarkTheme) CommDesignTokens.RoseBright else CommDesignTokens.Rose,
                                "⚖️ Karar"
                            )
                            isCompleted -> Triple(
                                if (isDarkTheme) CommDesignTokens.EmeraldSoftDark else CommDesignTokens.EmeraldSoftLight,
                                if (isDarkTheme) Color(0xFF34D399) else CommDesignTokens.Emerald,
                                "✓ Bitti"
                            )
                            else -> Triple(
                                if (isDarkTheme) Color(0x280284C7) else CommDesignTokens.SkySoftLight,
                                if (isDarkTheme) CommDesignTokens.SkyBright else CommDesignTokens.Sky,
                                "Skor Gir"
                            )
                        }

                        Surface(shape = RoundedCornerShape(7.dp), color = badgeBg) {
                            Text(
                                text = badgeLabel,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = badgeFg,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // 1. Oyuncu Satırı
                MatchPlayerRow(
                    playerName = p1Display,
                    score = if (tournament.winnerSelectionMethod == WinnerSelectionMethod.SCORE) match.score1 else null,
                    isWinner = p1Won,
                    showWinnerCheck = tournament.winnerSelectionMethod != WinnerSelectionMethod.SCORE && p1Won,
                    isDarkTheme = isDarkTheme,
                    primaryText = primaryText
                )

                // 2. Oyuncu Satırı
                MatchPlayerRow(
                    playerName = p2Display,
                    score = if (tournament.winnerSelectionMethod == WinnerSelectionMethod.SCORE) match.score2 else null,
                    isWinner = p2Won,
                    showWinnerCheck = tournament.winnerSelectionMethod != WinnerSelectionMethod.SCORE && p2Won,
                    isDarkTheme = isDarkTheme,
                    primaryText = primaryText
                )
            }
        }
    }
}

@Composable
private fun MatchPlayerRow(
    playerName: String,
    score: Int?,
    isWinner: Boolean,
    showWinnerCheck: Boolean,
    isDarkTheme: Boolean,
    primaryText: Color
) {
    val rowBg = if (isWinner) {
        if (isDarkTheme) CommDesignTokens.EmeraldSoftDark else CommDesignTokens.EmeraldSoftLight
    } else {
        CommDesignTokens.subtleSurface(isDarkTheme)
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = rowBg,
        border = if (isWinner) BorderStroke(1.dp, CommDesignTokens.Emerald.copy(alpha = 0.45f)) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(
                            if (isWinner) CommDesignTokens.EmeraldBright.copy(alpha = 0.22f)
                            else if (isDarkTheme) Color.White.copy(alpha = 0.08f)
                            else Color(0xFFE2E8F0)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isWinner) "🏆" else "•",
                        fontSize = if (isWinner) 11.sp else 14.sp,
                        fontWeight = FontWeight.Black,
                        color = CommDesignTokens.mutedText(isDarkTheme)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = playerName,
                    fontWeight = if (isWinner) FontWeight.ExtraBold else FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = if (isWinner) {
                        if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF065F46)
                    } else primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (score != null) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isWinner) CommDesignTokens.Emerald
                    else if (isDarkTheme) Color(0xFF1A2D4A) else Color.White,
                    border = if (!isWinner) BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)) else null,
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Text(
                        text = "$score",
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        color = if (isWinner) Color.White else primaryText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                    )
                }
            } else if (showWinnerCheck) {
                Surface(
                    shape = CircleShape,
                    color = CommDesignTokens.Emerald,
                    modifier = Modifier.size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Kazandı",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

// =============================================================
// BİLEŞEN: LİG PUAN DURUMU TABLOSU
// =============================================================
@Composable
private fun TournamentStandingsView(
    standings: List<TournamentStanding>,
    isDarkTheme: Boolean
) {
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = CommDesignTokens.cardSurface(isDarkTheme),
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
            shadowElevation = if (isDarkTheme) 0.dp else 3.dp
        ) {
            Column {
                // Canlı başlık şeridi
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CommDesignTokens.heroGradient(isDarkTheme))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("#", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.width(26.dp), textAlign = TextAlign.Center)
                    Text("Oyuncu", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, modifier = Modifier.weight(1f))
                    Text("O", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.width(26.dp), textAlign = TextAlign.Center)
                    Text("G", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.width(26.dp), textAlign = TextAlign.Center)
                    Text("B", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.width(26.dp), textAlign = TextAlign.Center)
                    Text("M", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.width(26.dp), textAlign = TextAlign.Center)
                    Text("AV", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.width(30.dp), textAlign = TextAlign.Center)
                    Text("P", fontSize = 11.5.sp, fontWeight = FontWeight.Black, color = Color(0xFFFDE68A), modifier = Modifier.width(34.dp), textAlign = TextAlign.Center)
                }

                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(standings.size) { idx ->
                        val item = standings[idx]
                        val rankColor = when (idx) {
                            0 -> BirizGold
                            1 -> TournamentSilver
                            2 -> TournamentBronze
                            else -> Color.Transparent
                        }
                        val rowBg = if (idx == 0) {
                            if (isDarkTheme) CommDesignTokens.AmberSoftDark.copy(alpha = 0.7f) else CommDesignTokens.AmberSoftLight
                        } else Color.Transparent

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.width(26.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (idx < 3) {
                                    Surface(
                                        shape = CircleShape,
                                        color = rankColor,
                                        modifier = Modifier.size(21.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "${idx + 1}",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color.White
                                            )
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "${idx + 1}",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = secondaryText
                                    )
                                }
                            }
                            Text(
                                text = item.playerName,
                                fontSize = 12.5.sp,
                                fontWeight = if (idx < 3) FontWeight.ExtraBold else FontWeight.Medium,
                                color = primaryText,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(start = 4.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text("${item.played}", fontSize = 11.5.sp, color = secondaryText, modifier = Modifier.width(26.dp), textAlign = TextAlign.Center)
                            Text("${item.won}", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = CommDesignTokens.Emerald, modifier = Modifier.width(26.dp), textAlign = TextAlign.Center)
                            Text("${item.drawn}", fontSize = 11.5.sp, color = secondaryText, modifier = Modifier.width(26.dp), textAlign = TextAlign.Center)
                            Text("${item.lost}", fontSize = 11.5.sp, color = secondaryText, modifier = Modifier.width(26.dp), textAlign = TextAlign.Center)
                            Text(
                                text = if (item.goalDiff > 0) "+${item.goalDiff}" else "${item.goalDiff}",
                                fontSize = 11.sp,
                                color = secondaryText,
                                modifier = Modifier.width(30.dp),
                                textAlign = TextAlign.Center
                            )
                            Box(
                                modifier = Modifier.width(34.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = if (idx == 0) BirizGold.copy(alpha = 0.22f)
                                    else if (isDarkTheme) Color(0xFF1A2E4C) else Color(0xFFEFF5FB)
                                ) {
                                    Text(
                                        text = "${item.points}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (idx == 0) {
                                            if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFFB45309)
                                        } else if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanNavy,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        if (idx < standings.size - 1) {
                            HorizontalDivider(color = CommDesignTokens.cardBorder(isDarkTheme).copy(alpha = 0.55f))
                        }
                    }
                }
            }
        }
    }
}

// =============================================================
// BİLEŞEN: ELEMELER AĞACI GÖRÜNÜMÜ (Temiz & Canlı)
// =============================================================
@Composable
private fun TournamentEliminationsView(
    tournament: Tournament,
    matches: List<TournamentMatch>,
    isDarkTheme: Boolean
) {
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)

    val knockoutMatches = remember(matches) {
        matches.filter { it.stage != "group" }
    }

    if (knockoutMatches.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🏆", fontSize = 38.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Henüz eleme maçı yok", fontWeight = FontWeight.Bold, color = primaryText, fontSize = 14.5.sp)
            }
        }
        return
    }

    val rounds = remember(knockoutMatches) {
        knockoutMatches.map { it.round }.distinct().sorted()
    }
    val maxRound = rounds.maxOrNull() ?: 1

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 10.dp)
    ) {
        items(rounds, key = { it }) { r ->
            val roundMatches = knockoutMatches.filter { it.round == r }
            val isFinalRound = (r == maxRound)
            val thirdPlaceMatches = roundMatches.filter { it.isThirdPlaceMatch }
            val regularMatches = roundMatches.filter { !it.isThirdPlaceMatch }

            if (isFinalRound && thirdPlaceMatches.isNotEmpty()) {
                EliminationRoundSection(
                    title = "🥉 3.lük Maçı",
                    completedCount = thirdPlaceMatches.count { it.status == "completed" },
                    totalCount = thirdPlaceMatches.size,
                    accentBrush = Brush.horizontalGradient(listOf(Color(0xFF9A3412), Color(0xFFD97706))),
                    matches = thirdPlaceMatches,
                    tournament = tournament,
                    isDarkTheme = isDarkTheme
                )
                Spacer(modifier = Modifier.height(10.dp))
                EliminationRoundSection(
                    title = "🏆 Final",
                    completedCount = regularMatches.count { it.status == "completed" },
                    totalCount = regularMatches.size,
                    accentBrush = CommDesignTokens.amberGradient(isDarkTheme),
                    matches = regularMatches,
                    tournament = tournament,
                    isDarkTheme = isDarkTheme
                )
            } else {
                val roundTitle = when {
                    r == maxRound -> "🏆 Final"
                    r == maxRound - 1 && maxRound >= 2 -> "🥈 Yarı Final"
                    r == maxRound - 2 && maxRound >= 3 -> "🥉 Çeyrek Final"
                    r == maxRound - 3 && maxRound >= 4 -> "Son 16"
                    r == 1 && rounds.size > 1 -> "⚡ Ön Eleme"
                    else -> "$r. Eleme Turu"
                }
                EliminationRoundSection(
                    title = roundTitle,
                    completedCount = roundMatches.count { it.status == "completed" },
                    totalCount = roundMatches.size,
                    accentBrush = if (r == maxRound) CommDesignTokens.amberGradient(isDarkTheme)
                    else CommDesignTokens.heroGradient(isDarkTheme),
                    matches = roundMatches,
                    tournament = tournament,
                    isDarkTheme = isDarkTheme
                )
            }
        }
    }
}

@Composable
private fun EliminationRoundSection(
    title: String,
    completedCount: Int,
    totalCount: Int,
    accentBrush: Brush,
    matches: List<TournamentMatch>,
    tournament: Tournament,
    isDarkTheme: Boolean
) {
    val allDone = totalCount > 0 && completedCount == totalCount

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color.Transparent,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accentBrush)
                    .padding(horizontal = 13.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.5.sp,
                    color = Color.White
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (allDone) CommDesignTokens.EmeraldBright.copy(alpha = 0.28f)
                    else Color.White.copy(alpha = 0.20f)
                ) {
                    Text(
                        text = if (allDone) "✓ $completedCount/$totalCount" else "$completedCount/$totalCount",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }

        matches.forEach { match ->
            EliminationMatchCard(
                tournament = tournament,
                match = match,
                isDarkTheme = isDarkTheme
            )
        }
    }
}

@Composable
private fun EliminationMatchCard(
    tournament: Tournament,
    match: TournamentMatch,
    isDarkTheme: Boolean
) {
    val isCompleted = match.status == "completed"
    val isBye = match.player2Id == "BYE" || match.player1Id == "BYE"

    val winnerId = match.winnerId ?: when {
        match.score1 != null && match.score2 != null && match.score1 > match.score2 -> match.player1Id
        match.score1 != null && match.score2 != null && match.score2 > match.score1 -> match.player2Id
        else -> null
    }

    val isWinner1 = isCompleted && winnerId == match.player1Id
    val isWinner2 = isCompleted && winnerId == match.player2Id
    val isDraw = isCompleted && winnerId == null && match.score1 != null && match.score1 == match.score2
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)

    val ribbonColor = when {
        isBye -> CommDesignTokens.Sky
        isCompleted -> CommDesignTokens.EmeraldBright
        else -> CommDesignTokens.mutedText(isDarkTheme)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CommDesignTokens.cardSurface(isDarkTheme),
        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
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
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = "${match.matchCode}${if (match.isDoubleMatch && match.matchCode.endsWith("-R")) " (Rövanş)" else ""}",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = secondaryText
                        )
                        if (match.isThirdPlaceMatch) {
                            Surface(shape = RoundedCornerShape(5.dp), color = Color(0xFFFEF3C7)) {
                                Text("🥉 3.lük", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF92400E), modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                            }
                        } else if (match.isTieBreaker) {
                            Surface(shape = RoundedCornerShape(5.dp), color = CommDesignTokens.RoseSoftLight) {
                                Text("⚖️ Karar", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = CommDesignTokens.Rose, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                            }
                        }
                    }

                    Text(
                        text = when {
                            isBye -> "BAY"
                            isCompleted -> "✓ Bitti"
                            else -> "Bekliyor"
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = when {
                            isBye -> CommDesignTokens.Sky
                            isCompleted -> CommDesignTokens.EmeraldBright
                            else -> secondaryText
                        }
                    )
                }

                EliminationParticipantRow(
                    playerName = TournamentOutcomeHelper.formatMatchSlotLabel(
                        match = match,
                        isPlayer1 = true,
                        allMatches = listOf(match),
                        students = emptyList(),
                        compact = false
                    ),
                    score = match.score1,
                    isCompleted = isCompleted,
                    isWinner = isWinner1,
                    isLoser = isCompleted && !isWinner1 && !isDraw,
                    isDarkTheme = isDarkTheme
                )

                EliminationParticipantRow(
                    playerName = TournamentOutcomeHelper.formatMatchSlotLabel(
                        match = match,
                        isPlayer1 = false,
                        allMatches = listOf(match),
                        students = emptyList(),
                        compact = false
                    ),
                    score = match.score2,
                    isCompleted = isCompleted,
                    isWinner = isWinner2,
                    isLoser = isCompleted && !isWinner2 && !isDraw,
                    isDarkTheme = isDarkTheme
                )
            }
        }
    }
}

@Composable
private fun EliminationParticipantRow(
    playerName: String,
    score: Int?,
    isCompleted: Boolean,
    isWinner: Boolean,
    isLoser: Boolean,
    isDarkTheme: Boolean
) {
    val bgColor = when {
        !isCompleted -> CommDesignTokens.subtleSurface(isDarkTheme)
        isWinner -> if (isDarkTheme) CommDesignTokens.EmeraldSoftDark else CommDesignTokens.EmeraldSoftLight
        isLoser -> if (isDarkTheme) Color(0x2AE11D48) else CommDesignTokens.RoseSoftLight
        else -> if (isDarkTheme) CommDesignTokens.AmberSoftDark else CommDesignTokens.AmberSoftLight
    }

    val borderColor = when {
        !isCompleted -> CommDesignTokens.cardBorder(isDarkTheme)
        isWinner -> CommDesignTokens.EmeraldBright
        isLoser -> CommDesignTokens.RoseBright
        else -> CommDesignTokens.AmberGold
    }

    val textColor = when {
        !isCompleted -> CommDesignTokens.primaryText(isDarkTheme)
        isWinner -> if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF065F46)
        isLoser -> if (isDarkTheme) Color(0xFFFDA4AF) else Color(0xFF9F1239)
        else -> if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E)
    }

    Surface(
        shape = RoundedCornerShape(9.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor.copy(alpha = if (isCompleted) 0.65f else 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                if (isCompleted) {
                    Text(
                        text = if (isWinner) "🏆" else if (isLoser) "✕" else "🤝",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = textColor,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
                Text(
                    text = playerName,
                    fontSize = 12.5.sp,
                    fontWeight = if (isWinner) FontWeight.ExtraBold else FontWeight.Medium,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (score != null) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isWinner) CommDesignTokens.Emerald
                    else if (isDarkTheme) Color(0xFF1E293B) else Color.White,
                    modifier = Modifier.padding(start = 6.dp)
                ) {
                    Text(
                        text = "$score",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isWinner) Color.White else textColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            } else if (isCompleted) {
                Text(
                    text = if (isWinner) "Tur Atladı" else "Elendi",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textColor
                )
            }
        }
    }
}

// =============================================================
// BİLEŞEN: GRUPLAR PUAN DURUMU GÖRÜNÜMÜ
// =============================================================
@Composable
private fun TournamentGroupStandingsView(
    tournament: Tournament,
    matches: List<TournamentMatch>,
    students: List<Student>,
    isDarkTheme: Boolean
) {
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)

    val groupMatches = remember(matches) { matches.filter { it.stage != "knockout" } }
    val groupsMap = remember(groupMatches) {
        groupMatches.groupBy { it.groupName ?: it.groupId ?: "A Grubu" }
    }

    if (groupsMap.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("👥", fontSize = 38.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Grup verisi bulunamadı", fontWeight = FontWeight.Bold, color = primaryText, fontSize = 14.sp)
            }
        }
        return
    }

    val groupNames = remember(groupsMap) {
        if (groupsMap.size > 1) listOf("Tümü") + groupsMap.keys.sorted() else groupsMap.keys.toList()
    }
    var selectedGroupFilter by remember { mutableStateOf(groupNames.first()) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (groupNames.size > 2) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                groupNames.forEach { name ->
                    CommFilterPill(
                        label = name,
                        selected = selectedGroupFilter == name,
                        isDark = isDarkTheme,
                        onClick = { selectedGroupFilter = name }
                    )
                }
            }
        }

        val displayGroups = if (selectedGroupFilter == "Tümü") {
            groupsMap.keys.sorted()
        } else {
            listOf(selectedGroupFilter)
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 10.dp)
        ) {
            items(displayGroups, key = { it }) { gName ->
                val gMatches = groupsMap[gName] ?: emptyList()
                val gParticipants = remember(gMatches) {
                    gMatches.flatMap {
                        listOf(Pair(it.player1Id, it.player1Name), Pair(it.player2Id, it.player2Name))
                    }.filter { it.first.isNotBlank() && it.first != "BYE" }.distinctBy { it.first }
                }

                val gStandings = remember(gParticipants, gMatches) {
                    TournamentEngine.calculateStandings(
                        participants = gParticipants,
                        matches = gMatches,
                        pointsWin = tournament.pointsWin,
                        pointsDraw = tournament.pointsDraw,
                        pointsLoss = tournament.pointsLoss
                    )
                }

                val completedMatchesCount = gMatches.count { it.status == "completed" }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = CommDesignTokens.cardSurface(isDarkTheme),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    shadowElevation = if (isDarkTheme) 0.dp else 3.dp
                ) {
                    Column {
                        // Canlı Grup Başlığı
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CommDesignTokens.heroGradient(isDarkTheme))
                                .padding(horizontal = 13.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = gName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                                if (tournament.type == TournamentType.GRUP_ELEME) {
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = CommDesignTokens.EmeraldBright.copy(alpha = 0.28f)
                                    ) {
                                        Text(
                                            text = "↑ İlk ${tournament.advancingPerGroup}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = Color.White.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "$completedMatchesCount/${gMatches.size}",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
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
                            Text("#", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = secondaryText, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
                            Text("Oyuncu", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = secondaryText, modifier = Modifier.weight(1f))
                            Text("O", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = secondaryText, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
                            Text("G", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = secondaryText, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
                            Text("B", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = secondaryText, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
                            Text("M", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = secondaryText, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
                            Text("AV", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = secondaryText, modifier = Modifier.width(28.dp), textAlign = TextAlign.Center)
                            Text("P", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanNavy, modifier = Modifier.width(30.dp), textAlign = TextAlign.Center)
                        }

                        Column(modifier = Modifier.padding(vertical = 3.dp)) {
                            gStandings.forEachIndexed { idx, item ->
                                val isAdvancing = tournament.type == TournamentType.GRUP_ELEME && idx < tournament.advancingPerGroup
                                val rowBg = if (isAdvancing) {
                                    if (isDarkTheme) CommDesignTokens.EmeraldSoftDark.copy(alpha = 0.7f)
                                    else CommDesignTokens.EmeraldSoftLight
                                } else Color.Transparent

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
                                        if (isAdvancing) {
                                            Surface(
                                                shape = CircleShape,
                                                color = CommDesignTokens.Emerald,
                                                modifier = Modifier.size(19.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text("${idx + 1}", fontSize = 10.sp, fontWeight = FontWeight.Black, color = Color.White)
                                                }
                                            }
                                        } else {
                                            Text("${idx + 1}", fontSize = 11.sp, color = secondaryText)
                                        }
                                    }
                                    Text(
                                        text = item.playerName,
                                        fontSize = 12.sp,
                                        fontWeight = if (idx == 0 || isAdvancing) FontWeight.Bold else FontWeight.Medium,
                                        color = primaryText,
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(start = 4.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text("${item.played}", fontSize = 11.sp, color = secondaryText, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
                                    Text("${item.won}", fontSize = 11.sp, color = CommDesignTokens.Emerald, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
                                    Text("${item.drawn}", fontSize = 11.sp, color = secondaryText, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
                                    Text("${item.lost}", fontSize = 11.sp, color = secondaryText, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
                                    Text("${if (item.goalDiff > 0) "+${item.goalDiff}" else item.goalDiff}", fontSize = 10.5.sp, color = secondaryText, modifier = Modifier.width(28.dp), textAlign = TextAlign.Center)
                                    Text(
                                        text = "${item.points}",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanNavy,
                                        modifier = Modifier.width(30.dp),
                                        textAlign = TextAlign.Center
                                    )
                                }
                                if (idx < gStandings.size - 1) {
                                    HorizontalDivider(color = CommDesignTokens.cardBorder(isDarkTheme).copy(alpha = 0.45f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =============================================================
// BİLEŞEN: GRUP + ELEME ALT SEKMELİ GÖRÜNÜM
// =============================================================
@Composable
private fun TournamentGroupAndKnockoutView(
    tournament: Tournament,
    matches: List<TournamentMatch>,
    students: List<Student>,
    isDarkTheme: Boolean,
    onGenerateKnockout: () -> Unit
) {
    var subTab by remember { mutableIntStateOf(0) }
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)

    val knockoutMatches = remember(matches) { matches.filter { it.stage == "knockout" } }
    val groupMatches = remember(matches) { matches.filter { it.stage != "knockout" } }
    val allGroupMatchesCompleted = groupMatches.isNotEmpty() && groupMatches.all { it.status == "completed" }

    Column(modifier = Modifier.fillMaxSize()) {
        // Erişilebilir modern 2'li hap değiştirici
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CommFilterPill(
                label = "👥 Gruplar",
                selected = subTab == 0,
                isDark = isDarkTheme,
                onClick = { subTab = 0 },
                modifier = Modifier.weight(1f)
            )
            CommFilterPill(
                label = "🏆 Play-Off",
                selected = subTab == 1,
                isDark = isDarkTheme,
                accentColor = CommDesignTokens.AmberGold,
                showLiveDot = allGroupMatchesCompleted && knockoutMatches.isEmpty() && subTab != 1,
                onClick = { subTab = 1 },
                modifier = Modifier.weight(1f)
            )
        }

        when (subTab) {
            0 -> TournamentGroupStandingsView(
                tournament = tournament,
                matches = matches,
                students = students,
                isDarkTheme = isDarkTheme
            )
            1 -> {
                if (knockoutMatches.isNotEmpty()) {
                    TournamentEliminationsView(
                        tournament = tournament,
                        matches = matches,
                        isDarkTheme = isDarkTheme
                    )
                } else if (allGroupMatchesCompleted) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = CommDesignTokens.cardSurface(isDarkTheme),
                            border = BorderStroke(1.2.dp, CommDesignTokens.Emerald.copy(alpha = 0.5f)),
                            shadowElevation = if (isDarkTheme) 0.dp else 4.dp
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(CommDesignTokens.emeraldGradient(isDarkTheme)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.EmojiEvents,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                Text(
                                    text = "Gruplar Tamamlandı!",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp,
                                    color = primaryText
                                )
                                CommGradientActionButton(
                                    text = "Play-Off Ağacını Başlat",
                                    icon = Icons.Default.EmojiEvents,
                                    gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                                    onClick = onGenerateKnockout,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                } else {
                    val done = groupMatches.count { it.status == "completed" }
                    val total = groupMatches.size.coerceAtLeast(1)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = CommDesignTokens.cardSurface(isDarkTheme),
                            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme))
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("⏳", fontSize = 34.sp)
                                Text(
                                    text = "Grup Aşaması Sürüyor",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp,
                                    color = primaryText
                                )
                                Text(
                                    text = "$done / ${groupMatches.size} grup maçı tamamlandı",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = secondaryText
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.75f)
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(CommDesignTokens.subtleSurface(isDarkTheme))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((done.toFloat() / total).coerceIn(0f, 1f))
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(CommDesignTokens.amberGradient(isDarkTheme))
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

// =============================================================
// BİLEŞEN: ŞAMPİYONLUK PODYUMU & YILDIZ ÖDÜLLERİ
// =============================================================
@Composable
private fun TournamentPodiumView(
    tournament: Tournament,
    isDarkTheme: Boolean,
    onOpenPodiumModal: () -> Unit
) {
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val rewards = tournament.starRewards
    val isCompleted = tournament.status == TournamentStatus.TAMAMLANDI

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Dramatik Şampiyonluk Kürsüsü Kartı
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = Color.Transparent,
            shadowElevation = if (isDarkTheme) 0.dp else 5.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CommDesignTokens.heroGradient(isDarkTheme))
                    .drawBehind {
                        drawCircle(
                            color = BirizGold.copy(alpha = 0.14f),
                            radius = size.width * 0.45f,
                            center = Offset(size.width * 0.5f, size.height * 0.2f)
                        )
                    }
                    .padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 0.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = Color(0xFFFDE68A),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Şampiyonluk Kürsüsü",
                            fontWeight = FontWeight.Black,
                            fontSize = 15.5.sp,
                            color = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PodiumPedestalColumn(
                            medal = "🥈",
                            rank = "2",
                            name = tournament.runnerUpName ?: "—",
                            stars = "+${rewards.secondPlaceStars} ⭐",
                            pedestalHeight = 82.dp,
                            pedestalBrush = Brush.verticalGradient(listOf(Color(0xFFCBD5E1), Color(0xFF64748B))),
                            modifier = Modifier.weight(1f)
                        )
                        PodiumPedestalColumn(
                            medal = "👑",
                            rank = "1",
                            name = tournament.winnerName ?: "—",
                            stars = "+${rewards.firstPlaceStars} ⭐",
                            pedestalHeight = 114.dp,
                            pedestalBrush = Brush.verticalGradient(listOf(Color(0xFFFDE047), Color(0xFFD97706))),
                            isChampion = true,
                            modifier = Modifier.weight(1.18f)
                        )
                        PodiumPedestalColumn(
                            medal = "🥉",
                            rank = "3",
                            name = tournament.thirdPlaceName ?: "—",
                            stars = "+${rewards.thirdPlaceStars} ⭐",
                            pedestalHeight = 64.dp,
                            pedestalBrush = Brush.verticalGradient(listOf(Color(0xFFF59E0B), Color(0xFF9A3412))),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (isCompleted) {
            CommGradientActionButton(
                text = "Kutlama Ekranını Aç",
                icon = Icons.Default.EmojiEvents,
                gradient = CommDesignTokens.amberGradient(isDarkTheme),
                onClick = onOpenPodiumModal,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Yıldız Ödülleri Özeti
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = CommDesignTokens.cardSurface(isDarkTheme),
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
            shadowElevation = if (isDarkTheme) 0.dp else 2.dp
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = BirizGold,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Yıldız Ödülleri",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = primaryText
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isCompleted) {
                            if (isDarkTheme) CommDesignTokens.EmeraldSoftDark else CommDesignTokens.EmeraldSoftLight
                        } else {
                            if (isDarkTheme) CommDesignTokens.AmberSoftDark else CommDesignTokens.AmberSoftLight
                        }
                    ) {
                        Text(
                            text = if (isCompleted) "✓ Dağıtıldı" else "Otomatik",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isCompleted) CommDesignTokens.Emerald else CommDesignTokens.AmberGold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RewardStatTile("🥇 1.", "+${rewards.firstPlaceStars}⭐", BirizGold, isDarkTheme, Modifier.weight(1f))
                    RewardStatTile("🥈 2.", "+${rewards.secondPlaceStars}⭐", TournamentSilver, isDarkTheme, Modifier.weight(1f))
                    RewardStatTile("🥉 3.", "+${rewards.thirdPlaceStars}⭐", TournamentBronze, isDarkTheme, Modifier.weight(1f))
                    if (rewards.participationStars > 0) {
                        RewardStatTile(
                            "🎖️ Kat.",
                            "+${rewards.participationStars}⭐",
                            if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal,
                            isDarkTheme,
                            Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PodiumPedestalColumn(
    medal: String,
    rank: String,
    name: String,
    stars: String,
    pedestalHeight: androidx.compose.ui.unit.Dp,
    pedestalBrush: Brush,
    isChampion: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Text(text = medal, fontSize = if (isChampion) 30.sp else 24.sp)
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = name,
            fontSize = if (isChampion) 12.5.sp else 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (isChampion) Color(0xFFFDE68A) else Color.White,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(pedestalHeight)
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
                .background(pedestalBrush),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = rank,
                    fontSize = if (isChampion) 28.sp else 22.sp,
                    fontWeight = FontWeight.Black,
                    color = if (isChampion) Color(0xFF78350F) else Color.White
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = Color.Black.copy(alpha = 0.22f)
                ) {
                    Text(
                        text = stars,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RewardStatTile(
    label: String,
    value: String,
    accent: Color,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = if (isDarkTheme) 0.18f else 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = CommDesignTokens.secondaryText(isDarkTheme),
                maxLines = 1
            )
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                color = if (isDarkTheme) Color.White else accent,
                maxLines = 1
            )
        }
    }
}
