package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ActivityPreset
import com.example.data.model.Student
import com.example.data.model.Tournament
import com.example.data.model.TournamentMatch
import com.example.data.model.TournamentMatchType
import com.example.data.model.TournamentStarRewards
import com.example.data.model.TournamentType
import com.example.data.model.WinnerSelectionMethod
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizAmberLight
import com.example.ui.theme.BirizError
import com.example.ui.theme.BirizGold
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTurquoise

// =============================================================
// DİYALOG 1: TURNUVA SİLME VE YILDIZ GERİ ALMA ONAYI
// =============================================================
@Composable
internal fun TournamentDeleteDialog(
    tournament: Tournament,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit
) {
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 440.dp),
            shape = RoundedCornerShape(24.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
            shadowElevation = 12.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Turnuvayı Sil",
                    subtitle = tournament.name,
                    icon = Icons.Default.Delete,
                    gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Turnuva ve tüm maç kayıtları kalıcı olarak silinecek.",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = primaryText,
                        lineHeight = 19.sp
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDarkTheme) CommDesignTokens.AmberSoftDark else CommDesignTokens.AmberSoftLight,
                        border = BorderStroke(1.dp, BirizGold.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = null,
                                tint = CommDesignTokens.AmberGold,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Dağıtılan tüm turnuva yıldızları öğrenci bakiyelerinden otomatik geri alınır.",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                                lineHeight = 16.sp
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(13.dp),
                            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = "Vazgeç",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = secondaryText
                            )
                        }

                        CommGradientActionButton(
                            text = "Sil",
                            icon = Icons.Default.Delete,
                            gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                            onClick = onConfirmDelete,
                            modifier = Modifier.weight(1.2f)
                        )
                    }
                }
            }
        }
    }
}

// =============================================================
// DİYALOG 2: MAÇ SONUCU GİRİŞİ (SKOR TABELASI / GALİP SEÇİMİ)
// =============================================================
@Composable
internal fun MatchScoreDialog(
    tournament: Tournament,
    match: TournamentMatch,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSave: (score1: Int?, score2: Int?, winnerId: String?) -> Unit
) {
    var score1Str by remember { mutableStateOf(match.score1?.toString() ?: "") }
    var score2Str by remember { mutableStateOf(match.score2?.toString() ?: "") }
    var selectedWinnerId by remember { mutableStateOf(match.winnerId) }

    val isScoreMode = tournament.winnerSelectionMethod == WinnerSelectionMethod.SCORE
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)

    val canSave = if (isScoreMode) {
        val s1 = score1Str.toIntOrNull()
        val s2 = score2Str.toIntOrNull()
        score1Str.isNotBlank() && score2Str.isNotBlank() && (
            s1 != s2 || match.stage != "knockout" || match.isDoubleMatch || selectedWinnerId != null
        )
    } else {
        selectedWinnerId != null
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 18.dp)
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(24.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
            shadowElevation = 12.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Maç Sonucu",
                    badgeText = match.matchCode,
                    subtitle = match.groupName ?: tournament.name,
                    icon = Icons.Default.EmojiEvents,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (isScoreMode) {
                        // Skor Tabelası Kartları (+ / − hızlı dokunma + direkt yazma)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ScorePlayerTile(
                                playerName = match.player1Name,
                                scoreStr = score1Str,
                                isLeading = (score1Str.toIntOrNull() ?: -1) > (score2Str.toIntOrNull() ?: -1),
                                isDarkTheme = isDarkTheme,
                                onScoreChange = { score1Str = it },
                                modifier = Modifier.weight(1f)
                            )

                            Text(
                                text = ":",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Black,
                                color = secondaryText
                            )

                            ScorePlayerTile(
                                playerName = match.player2Name,
                                scoreStr = score2Str,
                                isLeading = (score2Str.toIntOrNull() ?: -1) > (score1Str.toIntOrNull() ?: -1),
                                isDarkTheme = isDarkTheme,
                                onScoreChange = { score2Str = it },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        val s1Val = score1Str.toIntOrNull()
                        val s2Val = score2Str.toIntOrNull()
                        val isTied = (s1Val != null && s2Val != null && s1Val == s2Val)
                        val isSingleKnockout = (match.stage == "knockout" && !match.isDoubleMatch)

                        if (isTied && isSingleKnockout) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isDarkTheme) CommDesignTokens.AmberSoftDark else CommDesignTokens.AmberSoftLight,
                                border = BorderStroke(1.dp, BirizGold),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "⚖️ Eşitlik Bozan — Tur Atlayanı Seçin",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp,
                                        color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E)
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        TieBreakerPickButton(
                                            name = match.player1Name,
                                            selected = selectedWinnerId == match.player1Id,
                                            isDarkTheme = isDarkTheme,
                                            onClick = { selectedWinnerId = match.player1Id },
                                            modifier = Modifier.weight(1f)
                                        )
                                        TieBreakerPickButton(
                                            name = match.player2Name,
                                            selected = selectedWinnerId == match.player2Id,
                                            isDarkTheme = isDarkTheme,
                                            onClick = { selectedWinnerId = match.player2Id },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Galip Seçim Kartları
                        WinnerPickCard(
                            emoji = if (selectedWinnerId == match.player1Id) "🏆" else "👤",
                            title = match.player1Name,
                            selected = selectedWinnerId == match.player1Id,
                            isDarkTheme = isDarkTheme,
                            onClick = { selectedWinnerId = match.player1Id }
                        )

                        WinnerPickCard(
                            emoji = if (selectedWinnerId == match.player2Id) "🏆" else "👤",
                            title = match.player2Name,
                            selected = selectedWinnerId == match.player2Id,
                            isDarkTheme = isDarkTheme,
                            onClick = { selectedWinnerId = match.player2Id }
                        )

                        if (tournament.type == TournamentType.LIG || tournament.type == TournamentType.GRUP) {
                            WinnerPickCard(
                                emoji = "🤝",
                                title = "Berabere",
                                selected = selectedWinnerId == "DRAW",
                                isDarkTheme = isDarkTheme,
                                accentColor = CommDesignTokens.AmberGold,
                                onClick = { selectedWinnerId = "DRAW" }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(13.dp),
                            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = "Vazgeç",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = secondaryText
                            )
                        }

                        CommGradientActionButton(
                            text = "Kaydet",
                            icon = Icons.Default.Check,
                            gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                            enabled = canSave,
                            onClick = {
                                if (isScoreMode) {
                                    val s1 = score1Str.toIntOrNull()
                                    val s2 = score2Str.toIntOrNull()
                                    val wId = when {
                                        s1 != null && s2 != null && s1 > s2 -> match.player1Id
                                        s1 != null && s2 != null && s2 > s1 -> match.player2Id
                                        s1 != null && s2 != null && s1 == s2 -> selectedWinnerId
                                        else -> null
                                    }
                                    onSave(s1, s2, wId)
                                } else {
                                    val wId = if (selectedWinnerId == "DRAW") null else selectedWinnerId
                                    onSave(null, null, wId)
                                }
                            },
                            modifier = Modifier.weight(1.3f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScorePlayerTile(
    playerName: String,
    scoreStr: String,
    isLeading: Boolean,
    isDarkTheme: Boolean,
    onScoreChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val current = scoreStr.toIntOrNull() ?: 0
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (isLeading) {
            if (isDarkTheme) CommDesignTokens.EmeraldSoftDark else CommDesignTokens.EmeraldSoftLight
        } else CommDesignTokens.subtleSurface(isDarkTheme),
        border = BorderStroke(
            width = if (isLeading) 1.4.dp else 1.dp,
            color = if (isLeading) CommDesignTokens.EmeraldBright else CommDesignTokens.cardBorder(isDarkTheme)
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = playerName,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.5.sp,
                color = primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = CommDesignTokens.cardSurface(isDarkTheme),
                border = BorderStroke(1.2.dp, if (isLeading) CommDesignTokens.EmeraldBright else CommDesignTokens.cardBorder(isDarkTheme)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    BasicTextField(
                        value = scoreStr,
                        onValueChange = { onScoreChange(it.filter { ch -> ch.isDigit() }.take(3)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        cursorBrush = SolidColor(CommDesignTokens.Turquoise),
                        textStyle = TextStyle(
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Black,
                            fontSize = 22.sp,
                            color = if (isLeading) CommDesignTokens.Emerald else primaryText
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (scoreStr.isEmpty()) {
                        Text(
                            text = "0",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            color = CommDesignTokens.mutedText(isDarkTheme).copy(alpha = 0.45f)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ScoreStepButton(
                    symbol = "−",
                    isDarkTheme = isDarkTheme,
                    onClick = { onScoreChange((current - 1).coerceAtLeast(0).toString()) },
                    modifier = Modifier.weight(1f)
                )
                ScoreStepButton(
                    symbol = "+",
                    isDarkTheme = isDarkTheme,
                    isPrimary = true,
                    onClick = { onScoreChange((current + 1).toString()) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ScoreStepButton(
    symbol: String,
    isDarkTheme: Boolean,
    isPrimary: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (isPrimary) {
            if (isDarkTheme) CommDesignTokens.Turquoise.copy(alpha = 0.22f) else CommDesignTokens.OceanNavy
        } else CommDesignTokens.cardSurface(isDarkTheme),
        border = BorderStroke(
            1.dp,
            if (isPrimary && isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.cardBorder(isDarkTheme)
        ),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 40.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = symbol,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                color = if (isPrimary) {
                    if (isDarkTheme) CommDesignTokens.Turquoise else Color.White
                } else CommDesignTokens.primaryText(isDarkTheme)
            )
        }
    }
}

@Composable
private fun TieBreakerPickButton(
    name: String,
    selected: Boolean,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = if (selected) CommDesignTokens.Emerald else CommDesignTokens.cardSurface(isDarkTheme),
        border = BorderStroke(1.dp, if (selected) CommDesignTokens.Emerald else CommDesignTokens.cardBorder(isDarkTheme)),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Text(
                text = "🏆 $name",
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (selected) Color.White else CommDesignTokens.primaryText(isDarkTheme),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun WinnerPickCard(
    emoji: String,
    title: String,
    selected: Boolean,
    isDarkTheme: Boolean,
    accentColor: Color = CommDesignTokens.Emerald,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accentColor.copy(alpha = if (isDarkTheme) 0.24f else 0.12f)
        else CommDesignTokens.subtleSurface(isDarkTheme),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) accentColor else CommDesignTokens.cardBorder(isDarkTheme)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Text(text = emoji, fontSize = 19.sp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    fontSize = 14.sp,
                    color = if (selected) {
                        if (isDarkTheme) Color.White else accentColor
                    } else CommDesignTokens.primaryText(isDarkTheme),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Surface(
                    shape = CircleShape,
                    color = accentColor,
                    modifier = Modifier.size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Seçili",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
    }
}

// =============================================================
// DİYALOG 3: ŞAMPİYONLUK PODYUMU & KUTLAMA MODALI
// =============================================================
@Composable
internal fun TournamentPodiumDialog(
    tournament: Tournament,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 440.dp),
            shape = RoundedCornerShape(24.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.2.dp, BirizGold.copy(alpha = 0.55f)),
            shadowElevation = 14.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Şampiyonluk Kürsüsü",
                    subtitle = tournament.name,
                    icon = Icons.Default.EmojiEvents,
                    gradient = CommDesignTokens.amberGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PodiumWinnerRow(
                        medal = "🥇",
                        rankLabel = "Şampiyon",
                        name = tournament.winnerName ?: "—",
                        stars = tournament.starRewards.firstPlaceStars,
                        accent = BirizGold,
                        isDarkTheme = isDarkTheme
                    )

                    tournament.runnerUpName?.let { rName ->
                        PodiumWinnerRow(
                            medal = "🥈",
                            rankLabel = "2. Sıra",
                            name = rName,
                            stars = tournament.starRewards.secondPlaceStars,
                            accent = TournamentSilver,
                            isDarkTheme = isDarkTheme
                        )
                    }

                    tournament.thirdPlaceName?.let { thName ->
                        PodiumWinnerRow(
                            medal = "🥉",
                            rankLabel = "3. Sıra",
                            name = thName,
                            stars = tournament.starRewards.thirdPlaceStars,
                            accent = TournamentBronze,
                            isDarkTheme = isDarkTheme
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    CommGradientActionButton(
                        text = "Harika!",
                        icon = Icons.Default.EmojiEvents,
                        gradient = CommDesignTokens.amberGradient(isDarkTheme),
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun PodiumWinnerRow(
    medal: String,
    rankLabel: String,
    name: String,
    stars: Int,
    accent: Color,
    isDarkTheme: Boolean
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = if (isDarkTheme) 0.16f else 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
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
                    .background(accent)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = medal, fontSize = 24.sp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rankLabel,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = CommDesignTokens.secondaryText(isDarkTheme)
                    )
                    Text(
                        text = name,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        color = CommDesignTokens.primaryText(isDarkTheme),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = accent.copy(alpha = 0.22f)
                ) {
                    Text(
                        text = "+$stars ⭐",
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        color = if (isDarkTheme) Color.White else accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

// =============================================================
// DİYALOG 4: TURNUVA OLUŞTURMA SİHİRBAZI (4 ADIMLI MODERN STÜDYO)
// =============================================================
@Composable
internal fun TournamentCreateWizardDialog(
    students: List<Student>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onCreate: (Tournament, List<Pair<String, String>>) -> Unit
) {
    var step by remember { mutableIntStateOf(1) }

    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var tournamentType by remember { mutableStateOf(TournamentType.ELEME) }
    var matchType by remember { mutableStateOf(TournamentMatchType.TEK_MAC) }
    var winnerMethod by remember { mutableStateOf(WinnerSelectionMethod.WINNER) }

    var groupCount by remember { mutableIntStateOf(2) }
    var groupNaming by remember { mutableStateOf("letters") }
    var advancingPerGroup by remember { mutableIntStateOf(2) }

    val selectedStudentIds = remember { mutableStateOf(students.map { it.id }.toSet()) }
    var guestNameInput by remember { mutableStateOf("") }
    val extraParticipants = remember { mutableStateOf<List<String>>(emptyList()) }

    var starsEnabled by remember { mutableStateOf(true) }
    var firstPlaceStarsStr by remember { mutableStateOf("10") }
    var secondPlaceStarsStr by remember { mutableStateOf("6") }
    var thirdPlaceStarsStr by remember { mutableStateOf("4") }
    var participationStarsStr by remember { mutableStateOf("1") }

    val primaryTextColor = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryTextColor = CommDesignTokens.secondaryText(isDarkTheme)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .padding(horizontal = 14.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            val maxDialogHeight = maxHeight * 0.92f

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .heightIn(max = maxDialogHeight),
                shape = RoundedCornerShape(24.dp),
                color = CommDesignTokens.dialogSurface(isDarkTheme),
                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                shadowElevation = 14.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CommGradientDialogHeader(
                        title = "Turnuva Kur",
                        badgeText = "$step/4",
                        subtitle = when (step) {
                            1 -> "Branş & İsim"
                            2 -> "Format & Kurallar"
                            3 -> "Katılımcılar"
                            else -> "Yıldız Ödülleri"
                        },
                        icon = Icons.Default.EmojiEvents,
                        gradient = if (step == 4) CommDesignTokens.amberGradient(isDarkTheme)
                        else CommDesignTokens.heroGradient(isDarkTheme),
                        onDismiss = onDismiss
                    )

                    // 4 Segmentli Canlı İlerleme Çubuğu
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        for (i in 1..4) {
                            val barColor = when {
                                i == step -> if (step == 4) BirizGold else CommDesignTokens.Turquoise
                                i < step -> CommDesignTokens.EmeraldBright
                                else -> CommDesignTokens.cardBorder(isDarkTheme)
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(barColor)
                            )
                        }
                    }

                    // Kaydırılabilir Orta İçerik
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        when (step) {
                            1 -> {
                                OutlinedTextField(
                                    value = name,
                                    onValueChange = { name = it },
                                    label = { Text("Turnuva Adı *", fontSize = 12.sp) },
                                    placeholder = { Text("Örn: Bahar Satranç Turnuvası", fontSize = 12.5.sp) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = CommDesignTokens.Turquoise,
                                        unfocusedBorderColor = CommDesignTokens.cardBorder(isDarkTheme)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    ActivityPreset.PRESETS.forEach { preset ->
                                        val isSelected = name.startsWith(preset.title)
                                        Surface(
                                            onClick = {
                                                name = "${preset.title} Turnuvası"
                                                description = preset.description
                                                tournamentType = preset.defaultType
                                                matchType = preset.defaultMatchType
                                                winnerMethod = preset.defaultWinnerMethod
                                            },
                                            shape = RoundedCornerShape(13.dp),
                                            color = if (isSelected) {
                                                if (isDarkTheme) CommDesignTokens.Turquoise.copy(alpha = 0.20f)
                                                else CommDesignTokens.SkySoftLight
                                            } else CommDesignTokens.subtleSurface(isDarkTheme),
                                            border = BorderStroke(
                                                width = if (isSelected) 1.4.dp else 1.dp,
                                                color = if (isSelected) CommDesignTokens.Turquoise else CommDesignTokens.cardBorder(isDarkTheme)
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 52.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(
                                                            if (isSelected) CommDesignTokens.Turquoise.copy(alpha = 0.22f)
                                                            else CommDesignTokens.cardSurface(isDarkTheme)
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(preset.icon, fontSize = 19.sp)
                                                }
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = preset.title,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        fontSize = 13.sp,
                                                        color = primaryTextColor
                                                    )
                                                    Text(
                                                        text = "${preset.defaultType.displayName} • ${preset.defaultMatchType.displayName}",
                                                        fontSize = 10.5.sp,
                                                        color = secondaryTextColor,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Default.CheckCircle,
                                                        contentDescription = "Seçili",
                                                        tint = CommDesignTokens.Turquoise,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            2 -> {
                                SelectionGroupCard(
                                    title = "Format",
                                    icon = "🏆",
                                    isDarkTheme = isDarkTheme
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        val allTypes = TournamentType.values().toList()
                                        allTypes.chunked(2).forEach { rowTypes ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                rowTypes.forEach { tType ->
                                                    CompactOptionButton(
                                                        title = "${tType.icon} ${tType.displayName}",
                                                        isSelected = tournamentType == tType,
                                                        isDarkTheme = isDarkTheme,
                                                        modifier = Modifier.weight(1f),
                                                        onClick = { tournamentType = tType }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (tournamentType == TournamentType.GRUP || tournamentType == TournamentType.GRUP_ELEME) {
                                    SelectionGroupCard(
                                        title = "Grup Sayısı",
                                        icon = "👥",
                                        isDarkTheme = isDarkTheme
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            listOf(2, 3, 4, 6).forEach { gc ->
                                                CompactOptionButton(
                                                    title = "$gc Grup",
                                                    isSelected = groupCount == gc,
                                                    isDarkTheme = isDarkTheme,
                                                    modifier = Modifier.weight(1f),
                                                    onClick = { groupCount = gc }
                                                )
                                            }
                                        }
                                    }
                                }

                                SelectionGroupCard(
                                    title = "Karşılaşma",
                                    icon = "⚔️",
                                    isDarkTheme = isDarkTheme
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        TournamentMatchType.values().forEach { mType ->
                                            CompactOptionButton(
                                                title = mType.displayName,
                                                isSelected = matchType == mType,
                                                isDarkTheme = isDarkTheme,
                                                modifier = Modifier.weight(1f),
                                                onClick = { matchType = mType }
                                            )
                                        }
                                    }
                                }

                                SelectionGroupCard(
                                    title = "Kazanan Belirleme",
                                    icon = "🎯",
                                    isDarkTheme = isDarkTheme
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        WinnerSelectionMethod.values().forEach { wMethod ->
                                            CompactOptionButton(
                                                title = wMethod.displayName,
                                                isSelected = winnerMethod == wMethod,
                                                isDarkTheme = isDarkTheme,
                                                modifier = Modifier.weight(1f),
                                                onClick = { winnerMethod = wMethod }
                                            )
                                        }
                                    }
                                }
                            }

                            3 -> {
                                val totalSelected = selectedStudentIds.value.size + extraParticipants.value.size
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (totalSelected >= 2) {
                                            if (isDarkTheme) CommDesignTokens.EmeraldSoftDark else CommDesignTokens.EmeraldSoftLight
                                        } else CommDesignTokens.RoseSoftLight
                                    ) {
                                        Text(
                                            text = "$totalSelected katılımcı seçili",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (totalSelected >= 2) CommDesignTokens.Emerald else BirizError,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }

                                    TextButton(
                                        onClick = {
                                            selectedStudentIds.value = if (selectedStudentIds.value.size == students.size) emptySet()
                                            else students.map { it.id }.toSet()
                                        }
                                    ) {
                                        Text(
                                            text = if (selectedStudentIds.value.size == students.size) "Temizle" else "Tümünü Seç",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = CommDesignTokens.subtleSurface(isDarkTheme),
                                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 110.dp, max = 180.dp)
                                ) {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        items(students, key = { it.id }) { st ->
                                            val isSelected = selectedStudentIds.value.contains(st.id)
                                            val isGirl = st.gender.equals("KIZ", ignoreCase = true)
                                            Surface(
                                                onClick = {
                                                    val current = selectedStudentIds.value.toMutableSet()
                                                    if (isSelected) current.remove(st.id) else current.add(st.id)
                                                    selectedStudentIds.value = current
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (isSelected) {
                                                    if (isDarkTheme) CommDesignTokens.Turquoise.copy(alpha = 0.22f)
                                                    else CommDesignTokens.SkySoftLight
                                                } else Color.Transparent,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (isSelected) CommDesignTokens.Turquoise.copy(alpha = 0.6f) else Color.Transparent
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Checkbox(
                                                        checked = isSelected,
                                                        onCheckedChange = null,
                                                        colors = CheckboxDefaults.colors(checkedColor = CommDesignTokens.Turquoise)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = if (isGirl) Color(0xFFFCE7F3) else Color(0xFFE0F2FE),
                                                        modifier = Modifier.size(26.dp)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Text(
                                                                text = st.studentNumber,
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = if (isGirl) Color(0xFFDB2777) else Color(0xFF0284C7)
                                                            )
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.width(9.dp))
                                                    Text(
                                                        text = st.fullName,
                                                        fontSize = 12.5.sp,
                                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                                        color = primaryTextColor,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Misafir Katılımcı Ekleme
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = guestNameInput,
                                        onValueChange = { guestNameInput = it },
                                        placeholder = { Text("Misafir katılımcı ekle...", fontSize = 12.sp) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(13.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 50.dp)
                                    )
                                    CommIconActionButton(
                                        icon = Icons.Default.Add,
                                        contentDescription = "Misafir Ekle",
                                        enabled = guestNameInput.isNotBlank(),
                                        onClick = {
                                            if (guestNameInput.isNotBlank()) {
                                                extraParticipants.value = extraParticipants.value + guestNameInput.trim()
                                                guestNameInput = ""
                                            }
                                        },
                                        tint = Color.White,
                                        containerColor = CommDesignTokens.OceanTeal,
                                        visualSize = 44.dp,
                                        iconSize = 20.dp
                                    )
                                }

                                if (extraParticipants.value.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        extraParticipants.value.forEach { extra ->
                                            Surface(
                                                onClick = {
                                                    extraParticipants.value = extraParticipants.value.filter { it != extra }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (isDarkTheme) CommDesignTokens.Turquoise.copy(alpha = 0.20f) else Color(0xFFCCFBF1),
                                                border = BorderStroke(1.dp, CommDesignTokens.Turquoise),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .heightIn(min = 38.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Text(
                                                        text = extra,
                                                        fontSize = 11.5.sp,
                                                        color = if (isDarkTheme) CommDesignTokens.Turquoise else Color(0xFF0F766E),
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Kaldır",
                                                        tint = if (isDarkTheme) CommDesignTokens.Turquoise else Color(0xFF0F766E),
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            4 -> {
                                Surface(
                                    onClick = { starsEnabled = !starsEnabled },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (starsEnabled) {
                                        if (isDarkTheme) CommDesignTokens.AmberSoftDark else CommDesignTokens.AmberSoftLight
                                    } else CommDesignTokens.subtleSurface(isDarkTheme),
                                    border = BorderStroke(
                                        1.dp,
                                        if (starsEnabled) BirizGold else CommDesignTokens.cardBorder(isDarkTheme)
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Icon(
                                                imageVector = Icons.Default.Star,
                                                contentDescription = null,
                                                tint = BirizGold,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = "Otomatik Yıldız Ödülü",
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 13.sp,
                                                color = primaryTextColor
                                            )
                                        }
                                        Switch(
                                            checked = starsEnabled,
                                            onCheckedChange = { starsEnabled = it },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color.White,
                                                checkedTrackColor = BirizAmber
                                            )
                                        )
                                    }
                                }

                                if (starsEnabled) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StarRewardInputField(
                                            label = "🥇 1. Şampiyon",
                                            value = firstPlaceStarsStr,
                                            onValueChange = { firstPlaceStarsStr = it },
                                            isDarkTheme = isDarkTheme
                                        )
                                        StarRewardInputField(
                                            label = "🥈 2. İkinci",
                                            value = secondPlaceStarsStr,
                                            onValueChange = { secondPlaceStarsStr = it },
                                            isDarkTheme = isDarkTheme
                                        )
                                        StarRewardInputField(
                                            label = "🥉 3. Üçüncü",
                                            value = thirdPlaceStarsStr,
                                            onValueChange = { thirdPlaceStarsStr = it },
                                            isDarkTheme = isDarkTheme
                                        )
                                        StarRewardInputField(
                                            label = "🎖️ Katılım",
                                            value = participationStarsStr,
                                            onValueChange = { participationStarsStr = it },
                                            isDarkTheme = isDarkTheme
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Sabit Alt Aksiyon Barı (48.dp)
                    HorizontalDivider(
                        color = CommDesignTokens.cardBorder(isDarkTheme),
                        modifier = Modifier.padding(top = 8.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { if (step > 1) step-- else onDismiss() },
                            shape = RoundedCornerShape(13.dp),
                            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            if (step > 1) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                            }
                            Text(
                                text = if (step > 1) "Geri" else "Vazgeç",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = secondaryTextColor
                            )
                        }

                        if (step < 4) {
                            val isStepValid = when (step) {
                                1 -> name.isNotBlank()
                                3 -> (selectedStudentIds.value.size + extraParticipants.value.size) >= 2
                                else -> true
                            }
                            CommGradientActionButton(
                                text = "İleri",
                                icon = Icons.AutoMirrored.Filled.ArrowForward,
                                gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                                enabled = isStepValid,
                                onClick = { step++ },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            CommGradientActionButton(
                                text = "Turnuvayı Başlat",
                                icon = Icons.Default.EmojiEvents,
                                gradient = CommDesignTokens.amberGradient(isDarkTheme),
                                onClick = {
                                    val partPairs = mutableListOf<Pair<String, String>>()
                                    students.filter { selectedStudentIds.value.contains(it.id) }.forEach {
                                        partPairs.add(Pair(it.id, it.fullName))
                                    }
                                    extraParticipants.value.forEach { extra ->
                                        partPairs.add(Pair("extra:$extra", extra))
                                    }

                                    val starRewards = TournamentStarRewards(
                                        enabled = starsEnabled,
                                        firstPlaceStars = firstPlaceStarsStr.toIntOrNull() ?: 10,
                                        secondPlaceStars = secondPlaceStarsStr.toIntOrNull() ?: 6,
                                        thirdPlaceStars = thirdPlaceStarsStr.toIntOrNull() ?: 4,
                                        participationStars = participationStarsStr.toIntOrNull() ?: 1
                                    )

                                    val newT = Tournament(
                                        classRoomId = "",
                                        name = name.trim(),
                                        description = description.trim(),
                                        type = tournamentType,
                                        matchType = matchType,
                                        winnerSelectionMethod = winnerMethod,
                                        participants = partPairs.map { it.first },
                                        extraParticipants = extraParticipants.value,
                                        groupCount = groupCount,
                                        groupNaming = groupNaming,
                                        advancingPerGroup = advancingPerGroup,
                                        starRewards = starRewards
                                    )

                                    onCreate(newT, partPairs)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectionGroupCard(
    title: String,
    icon: String,
    isDarkTheme: Boolean,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = CommDesignTokens.subtleSurface(isDarkTheme),
        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(icon, fontSize = 14.sp)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = CommDesignTokens.primaryText(isDarkTheme)
                )
            }
            content()
        }
    }
}

@Composable
private fun CompactOptionButton(
    title: String,
    isSelected: Boolean,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bgColor = if (isSelected) {
        if (isDarkTheme) CommDesignTokens.Turquoise.copy(alpha = 0.24f) else CommDesignTokens.OceanNavy
    } else CommDesignTokens.cardSurface(isDarkTheme)
    val borderColor = if (isSelected) {
        if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanNavy
    } else CommDesignTokens.cardBorder(isDarkTheme)
    val textColor = if (isSelected) {
        if (isDarkTheme) CommDesignTokens.Turquoise else Color.White
    } else CommDesignTokens.secondaryText(isDarkTheme)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 42.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)) {
            Text(
                text = title,
                fontSize = 11.5.sp,
                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = textColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StarRewardInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    isDarkTheme: Boolean
) {
    val currentInt = value.toIntOrNull() ?: 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(CommDesignTokens.subtleSurface(isDarkTheme))
            .border(1.dp, CommDesignTokens.cardBorder(isDarkTheme), RoundedCornerShape(13.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = CommDesignTokens.primaryText(isDarkTheme),
            modifier = Modifier.weight(1f)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // 48.dp erişilebilir eksi düğmesi
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onValueChange((currentInt - 1).coerceAtLeast(0).toString()) }
            ) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = CommDesignTokens.cardSurface(isDarkTheme),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "−",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = CommDesignTokens.primaryText(isDarkTheme)
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CommDesignTokens.cardSurface(isDarkTheme),
                border = BorderStroke(1.2.dp, if (isDarkTheme) CommDesignTokens.Turquoise else BirizGold),
                modifier = Modifier
                    .width(68.dp)
                    .height(38.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    BasicTextField(
                        value = value,
                        onValueChange = { newVal ->
                            onValueChange(newVal.filter { it.isDigit() }.take(3))
                        },
                        textStyle = TextStyle(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isDarkTheme) BirizAmberLight else BirizNavyPrimary,
                            textAlign = TextAlign.Center
                        ),
                        singleLine = true,
                        cursorBrush = SolidColor(if (isDarkTheme) BirizTurquoise else BirizAmber),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.widthIn(min = 18.dp, max = 34.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(text = "⭐", fontSize = 11.5.sp)
                }
            }

            // 48.dp erişilebilir artı düğmesi
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onValueChange((currentInt + 1).toString()) }
            ) {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = if (isDarkTheme) CommDesignTokens.Turquoise.copy(alpha = 0.22f) else CommDesignTokens.OceanNavy,
                    border = BorderStroke(
                        1.dp,
                        if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanNavy
                    ),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "+",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isDarkTheme) CommDesignTokens.Turquoise else Color.White
                        )
                    }
                }
            }
        }
    }
}
