package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.ClassRoom
import com.example.data.model.Student
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTurquoise
import com.example.util.LuckyStudentPersistenceHelper
import com.example.util.SoundHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class LuckyDrawMode(val title: String, val icon: String, val subtitle: String) {
    ROULETTE("Şans Çarkı", "🎡", "Animasyonlu hızlı isim çarkı"),
    MYSTERY_CARDS("Gizemli Kartlar", "🎴", "Dokunarak açılan gizli kartlar"),
    LIGHTNING("Şimşek Çekiliş", "⚡", "1 saniyede anında rastgele seçim"),
    TREASURE_CHEST("Hazine Sandığı", "🪙", "Dokunarak kapağı açılan gizemli altın sandıklar")
}

private fun LuckyDrawMode.shortLabel(): String = when (this) {
    LuckyDrawMode.ROULETTE -> "Çark"
    LuckyDrawMode.MYSTERY_CARDS -> "Kartlar"
    LuckyDrawMode.LIGHTNING -> "Şimşek"
    LuckyDrawMode.TREASURE_CHEST -> "Sandık"
}

private fun LuckyDrawMode.modeIcon(): ImageVector = when (this) {
    LuckyDrawMode.ROULETTE -> Icons.Default.Casino
    LuckyDrawMode.MYSTERY_CARDS -> Icons.Default.Style
    LuckyDrawMode.LIGHTNING -> Icons.Default.FlashOn
    LuckyDrawMode.TREASURE_CHEST -> Icons.Default.CardGiftcard
}

@Composable
fun LuckyStudentSubScreen(
    classRoom: ClassRoom,
    students: List<Student>,
    isDarkTheme: Boolean = false,
    onBackToClassList: () -> Unit
) {
    BackHandler { onBackToClassList() }

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    val savedState = remember(classRoom.id) {
        LuckyStudentPersistenceHelper.loadState(context, classRoom.id)
    }

    var selectedMode by remember {
        mutableStateOf(
            savedState?.selectedModeName?.let { name ->
                try {
                    LuckyDrawMode.valueOf(name)
                } catch (_: Exception) {
                    LuckyDrawMode.ROULETTE
                }
            } ?: LuckyDrawMode.ROULETTE
        )
    }

    val drawnStudentsHistory = remember {
        mutableStateListOf<Student>().apply {
            if (savedState != null) {
                val studentMap = students.associateBy { it.id }
                savedState.drawnStudentIds.mapNotNull { studentMap[it] }.forEach { add(it) }
            }
        }
    }

    val excludedStudentIds = remember {
        mutableStateListOf<String>().apply {
            if (savedState != null) {
                addAll(savedState.excludedStudentIds)
            }
        }
    }

    fun persistCurrentState() {
        LuckyStudentPersistenceHelper.saveState(
            context = context,
            classId = classRoom.id,
            drawnStudentIds = drawnStudentsHistory.map { it.id },
            excludedStudentIds = excludedStudentIds.toSet(),
            selectedModeName = selectedMode.name
        )
    }

    val latestStudents by rememberUpdatedState(students)
    DisposableEffect(classRoom.id) {
        val listener = LuckyStudentPersistenceHelper.observeFirestoreLuckyState(context, classRoom.id) { cloudState ->
            val studentMap = latestStudents.associateBy { it.id }
            drawnStudentsHistory.clear()
            cloudState.drawnStudentIds.mapNotNull { studentMap[it] }.forEach { drawnStudentsHistory.add(it) }
            excludedStudentIds.clear()
            excludedStudentIds.addAll(cloudState.excludedStudentIds)
            try {
                selectedMode = LuckyDrawMode.valueOf(cloudState.selectedModeName)
            } catch (_: Exception) {
            }
        }
        onDispose {
            listener?.remove()
        }
    }

    val candidatePool = remember(students, excludedStudentIds.toList()) {
        students.filter { it.id !in excludedStudentIds }
    }

    val sortedStudentsByNumber = remember(students) {
        students.sortedBy { it.studentNumber.toIntOrNull() ?: Int.MAX_VALUE }
    }

    var isSpinning by remember { mutableStateOf(false) }
    var displayedRollingName by remember { mutableStateOf<String?>(null) }
    var displayedRollingNo by remember { mutableStateOf<String?>(null) }

    var currentWinner by remember { mutableStateOf<Student?>(null) }
    var showWinnerDialog by remember { mutableStateOf(false) }
    var showClearAllConfirmationDialog by remember { mutableStateOf(false) }

    var bottomActiveTab by remember { mutableIntStateOf(0) }
    var activeFlippingCardIndex by remember { mutableStateOf<Int?>(null) }

    fun pickWinner(
        isInstant: Boolean = false,
        onFinished: (Student) -> Unit = {}
    ) {
        if (candidatePool.isEmpty()) {
            Toast.makeText(context, "Aday havuzunda öğrenci kalmadı", Toast.LENGTH_SHORT).show()
            return
        }
        if (isSpinning) return

        val savedSession = com.example.util.SmartBoardHelper.getSavedSessionCode(context)
        if (!savedSession.isNullOrBlank()) {
            com.example.util.SmartBoardHelper.updateLiveBoardState(
                context = context,
                classId = classRoom.id,
                sessionCode = savedSession,
                isLiveMirrorActive = com.example.util.SmartBoardHelper.isMirrorActive(context),
                currentSubPage = "SANSLI_OGRENCI",
                currentSubPageTitle = "Şanslı Öğrenci",
                students = students,
                extraData = mapOf("isRolling" to true, "luckyStudent" to null)
            )
        }

        isSpinning = true
        coroutineScope.launch {
            if (isInstant) {
                SoundHelper.playTickSound()
                delay(200)
            } else {
                val totalSteps = if (selectedMode == LuckyDrawMode.LIGHTNING) 7 else 20
                val delayBase = if (selectedMode == LuckyDrawMode.LIGHTNING) 50L else 45L

                for (i in 0 until totalSteps) {
                    val candidate = candidatePool.random()
                    displayedRollingName = candidate.fullName
                    displayedRollingNo = candidate.studentNumber
                    SoundHelper.playTickSound()
                    val currentDelay = if (selectedMode == LuckyDrawMode.LIGHTNING) delayBase else delayBase + (i * i * 0.4f).toLong()
                    delay(currentDelay)
                }
            }

            val winner = candidatePool.random()
            displayedRollingName = winner.fullName
            displayedRollingNo = winner.studentNumber
            SoundHelper.playFanfareSound()

            isSpinning = false
            activeFlippingCardIndex = null

            excludedStudentIds.add(winner.id)
            drawnStudentsHistory.add(0, winner)
            persistCurrentState()

            currentWinner = winner
            showWinnerDialog = true
            onFinished(winner)

            if (!savedSession.isNullOrBlank()) {
                com.example.util.SmartBoardHelper.updateLiveBoardState(
                    context = context,
                    classId = classRoom.id,
                    sessionCode = savedSession,
                    isLiveMirrorActive = com.example.util.SmartBoardHelper.isMirrorActive(context),
                    currentSubPage = "SANSLI_OGRENCI",
                    currentSubPageTitle = "Şanslı Öğrenci",
                    students = students,
                    extraData = mapOf(
                        "isRolling" to false,
                        "rollingCandidate" to null,
                        "luckyStudent" to mapOf(
                            "id" to winner.id,
                            "fullName" to winner.fullName,
                            "studentNo" to (winner.studentNumber.toIntOrNull() ?: 0),
                            "studentNumber" to winner.studentNumber,
                            "gender" to winner.gender
                        )
                    )
                )
            }
        }
    }

    val stageAccent = when (selectedMode) {
        LuckyDrawMode.ROULETTE -> CommDesignTokens.AmberGold
        LuckyDrawMode.MYSTERY_CARDS -> CommDesignTokens.OceanTeal
        LuckyDrawMode.LIGHTNING -> CommDesignTokens.Rose
        LuckyDrawMode.TREASURE_CHEST -> Color(0xFFD97706)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("screen_lucky_student")
            .padding(horizontal = 12.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. CANLI ŞANSLI ÖĞRENCİ HERO & MOD SEÇİCİ
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                shadowElevation = if (isDarkTheme) 0.dp else 5.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CommDesignTokens.heroGradient(isDarkTheme))
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.08f),
                                radius = size.height * 0.9f,
                                center = Offset(size.width * 0.92f, size.height * 0.1f)
                            )
                            drawCircle(
                                color = CommDesignTokens.AmberGold.copy(alpha = 0.11f),
                                radius = size.height * 0.6f,
                                center = Offset(size.width * 0.12f, size.height * 1.1f)
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = "Şanslı Öğrenci",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = CommDesignTokens.EmeraldBright.copy(alpha = 0.28f)
                                    ) {
                                        Text(
                                            text = "${candidatePool.size} Aday",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFFA7F3D0),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = CommDesignTokens.AmberGold.copy(alpha = 0.26f)
                                    ) {
                                        Text(
                                            text = "${drawnStudentsHistory.size} Seçilen",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFFFEF08A),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            if (drawnStudentsHistory.isNotEmpty()) {
                                CommIconActionButton(
                                    icon = Icons.Default.RestartAlt,
                                    contentDescription = "Seçilenleri Sıfırla",
                                    onClick = { showClearAllConfirmationDialog = true },
                                    tint = Color(0xFFFCA5A5),
                                    containerColor = Color(0xFFEF4444).copy(alpha = 0.24f),
                                    borderColor = Color(0xFFFCA5A5).copy(alpha = 0.4f),
                                    visualSize = 36.dp,
                                    iconSize = 19.dp,
                                    modifier = Modifier.testTag("btn_clear_lucky_history")
                                )
                            }
                        }

                        // 4 Modlu Cam Segmented Seçici
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Black.copy(alpha = 0.22f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                LuckyDrawMode.entries.forEach { mode ->
                                    val isSelected = selectedMode == mode
                                    Surface(
                                        onClick = {
                                            if (!isSpinning) {
                                                selectedMode = mode
                                                persistCurrentState()
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) Color.White else Color.Transparent,
                                        shadowElevation = if (isSelected) 2.dp else 0.dp,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 42.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center
                                        ) {
                                            Icon(
                                                imageVector = mode.modeIcon(),
                                                contentDescription = mode.title,
                                                tint = if (isSelected) CommDesignTokens.OceanNavy else Color.White.copy(alpha = 0.8f),
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = mode.shortLabel(),
                                                fontSize = 11.5.sp,
                                                fontWeight = if (isSelected) FontWeight.Black else FontWeight.SemiBold,
                                                color = if (isSelected) CommDesignTokens.OceanNavy else Color.White.copy(alpha = 0.85f),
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

        // 2. ANA ÇEKİLİŞ SAHNESİ
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = CommDesignTokens.cardSurface(isDarkTheme),
                border = BorderStroke(1.2.dp, stageAccent.copy(alpha = if (isDarkTheme) 0.45f else 0.32f)),
                shadowElevation = if (isDarkTheme) 0.dp else 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Sahne Başlığı
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = stageAccent.copy(alpha = if (isDarkTheme) 0.22f else 0.14f),
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = selectedMode.modeIcon(),
                                    contentDescription = null,
                                    tint = stageAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = selectedMode.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                            color = CommDesignTokens.primaryText(isDarkTheme)
                        )
                    }

                    when (selectedMode) {
                        // MOD 1: ŞANS ÇARKI
                        LuckyDrawMode.ROULETTE -> {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color.Transparent,
                                border = BorderStroke(
                                    2.dp,
                                    if (isSpinning) CommDesignTokens.AmberGold else CommDesignTokens.OceanTeal.copy(alpha = 0.45f)
                                ),
                                shadowElevation = if (isSpinning) 6.dp else 2.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.linearGradient(
                                                listOf(Color(0xFF0A1D37), Color(0xFF0E3A5C), Color(0xFF0D5B6E))
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (candidatePool.isEmpty()) {
                                        Text(
                                            text = "Tüm Sınıf Seçildi",
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color(0xFFFDE047)
                                        )
                                    } else if (displayedRollingName != null) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier.padding(horizontal = 16.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = Color.White.copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = "NO ${displayedRollingNo ?: ""}",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color(0xFF67E8F9),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = displayedRollingName ?: "",
                                                fontSize = 21.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color.White,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AutoAwesome,
                                                contentDescription = null,
                                                tint = Color(0xFFFDE047),
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Text(
                                                text = "Çekilişe Hazır",
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White.copy(alpha = 0.9f)
                                            )
                                        }
                                    }
                                }
                            }

                            CommGradientActionButton(
                                text = if (isSpinning) "Çark Dönüyor..." else "Şanslı Öğrenciyi Seç",
                                icon = if (isSpinning) Icons.Default.Refresh else Icons.Default.AutoAwesome,
                                gradient = CommDesignTokens.amberGradient(isDarkTheme),
                                enabled = !isSpinning && candidatePool.isNotEmpty(),
                                onClick = { pickWinner(isInstant = false) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("btn_start_roulette_draw")
                            )
                        }

                        // MOD 2: GİZEMLİ KARTLAR
                        LuckyDrawMode.MYSTERY_CARDS -> {
                            if (candidatePool.isEmpty()) {
                                Text(
                                    text = "Tüm öğrenciler seçildi",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CommDesignTokens.AmberGold
                                )
                            } else {
                                val cardLabels = listOf("BİRİZ", "ŞANS", "YILDIZ", "BİLGİ", "CESARET", "ZAFER")
                                val cardGradients = listOf(
                                    listOf(Color(0xFF1E3A8A), Color(0xFF0F172A)),
                                    listOf(Color(0xFF065F46), Color(0xFF022C22)),
                                    listOf(Color(0xFF9A3412), Color(0xFF431407)),
                                    listOf(Color(0xFF5B21B6), Color(0xFF2E1065)),
                                    listOf(Color(0xFF9D174D), Color(0xFF500724)),
                                    listOf(Color(0xFF0F766E), Color(0xFF042F2E))
                                )

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    for (row in 0 until 2) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            for (col in 0 until 3) {
                                                val cardIndex = row * 3 + col
                                                val isCardActive = activeFlippingCardIndex == cardIndex

                                                Surface(
                                                    onClick = {
                                                        if (!isSpinning && candidatePool.isNotEmpty()) {
                                                            activeFlippingCardIndex = cardIndex
                                                            pickWinner(isInstant = true)
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(16.dp),
                                                    border = BorderStroke(
                                                        1.8.dp,
                                                        if (isCardActive) SolidColor(BirizAmber) else Brush.linearGradient(
                                                            listOf(BirizAmber.copy(alpha = 0.85f), BirizTurquoise.copy(alpha = 0.85f))
                                                        )
                                                    ),
                                                    shadowElevation = if (isCardActive) 6.dp else 3.dp,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(82.dp)
                                                        .testTag("mystery_card_$cardIndex")
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxSize()
                                                            .background(
                                                                Brush.verticalGradient(cardGradients[cardIndex % cardGradients.size])
                                                            )
                                                            .drawBehind {
                                                                drawCircle(
                                                                    color = Color.White.copy(alpha = 0.1f),
                                                                    radius = size.width * 0.45f,
                                                                    center = Offset(size.width * 0.85f, size.height * 0.15f)
                                                                )
                                                            },
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                            Icon(
                                                                imageVector = Icons.Default.Star,
                                                                contentDescription = null,
                                                                tint = Color(0xFFFDE047),
                                                                modifier = Modifier.size(24.dp)
                                                            )
                                                            Spacer(modifier = Modifier.height(3.dp))
                                                            Text(
                                                                text = cardLabels[cardIndex],
                                                                fontSize = 10.5.sp,
                                                                fontWeight = FontWeight.Black,
                                                                color = Color(0xFFFEF08A),
                                                                letterSpacing = 1.sp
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

                        // MOD 3: ŞİMŞEK ÇEKİLİŞ
                        LuckyDrawMode.LIGHTNING -> {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(106.dp)
                                        .clip(CircleShape)
                                        .background(CommDesignTokens.Rose.copy(alpha = if (isDarkTheme) 0.18f else 0.12f))
                                )
                                Surface(
                                    onClick = {
                                        if (!isSpinning && candidatePool.isNotEmpty()) {
                                            pickWinner(isInstant = false)
                                        }
                                    },
                                    shape = CircleShape,
                                    color = Color.Transparent,
                                    shadowElevation = 6.dp,
                                    modifier = Modifier
                                        .size(84.dp)
                                        .testTag("btn_lightning_draw")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(CommDesignTokens.crimsonGradient(isDarkTheme)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FlashOn,
                                            contentDescription = "Şimşek Çekiliş",
                                            tint = Color.White,
                                            modifier = Modifier.size(40.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = if (isSpinning) "Seçiliyor..." else "Anında Seç",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = CommDesignTokens.Rose
                            )
                        }

                        // MOD 4: HAZİNE SANDIĞI
                        LuckyDrawMode.TREASURE_CHEST -> {
                            if (candidatePool.isEmpty()) {
                                Text(
                                    text = "Tüm öğrenciler seçildi",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CommDesignTokens.AmberGold
                                )
                            } else {
                                val chestTitles = listOf("Altın Sandık", "Mücevher Sandığı", "Zafer Sandığı", "Kral Sandığı")
                                val chestGradients = listOf(
                                    listOf(Color(0xFFD97706), Color(0xFF78350F)),
                                    listOf(Color(0xFFEA580C), Color(0xFF7C2D12)),
                                    listOf(Color(0xFFCA8A04), Color(0xFF713F12)),
                                    listOf(Color(0xFFF59E0B), Color(0xFF92400E))
                                )

                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(2),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(198.dp)
                                ) {
                                    itemsIndexed(chestTitles) { idx, title ->
                                        val gradient = chestGradients[idx % chestGradients.size]
                                        Surface(
                                            onClick = {
                                                if (!isSpinning) {
                                                    activeFlippingCardIndex = idx
                                                    pickWinner(isInstant = true)
                                                }
                                            },
                                            shape = RoundedCornerShape(16.dp),
                                            color = Color.Transparent,
                                            border = BorderStroke(1.8.dp, Color(0xFFFDE047)),
                                            shadowElevation = 4.dp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(92.dp)
                                                .testTag("treasure_chest_card_$idx")
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(Brush.verticalGradient(gradient))
                                                    .drawBehind {
                                                        drawCircle(
                                                            color = Color.White.copy(alpha = 0.14f),
                                                            radius = size.height * 0.7f,
                                                            center = Offset(size.width * 0.85f, size.height * 0.15f)
                                                        )
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.CardGiftcard,
                                                        contentDescription = null,
                                                        tint = Color(0xFFFEF08A),
                                                        modifier = Modifier.size(28.dp)
                                                    )
                                                    Text(
                                                        text = title,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = Color.White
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

        // 3. ALT SEKMELER: SEÇİLENLER / KALAN ADAYLAR
        item {
            Surface(
                shape = RoundedCornerShape(15.dp),
                color = CommDesignTokens.subtleSurface(isDarkTheme),
                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        0 to "Seçilenler (${drawnStudentsHistory.size})",
                        1 to "Aday Havuzu (${candidatePool.size})"
                    ).forEach { (idx, label) ->
                        val selected = bottomActiveTab == idx
                        Surface(
                            onClick = { bottomActiveTab = idx },
                            shape = RoundedCornerShape(11.dp),
                            color = if (selected) {
                                if (isDarkTheme) CommDesignTokens.OceanTeal else CommDesignTokens.OceanNavy
                            } else Color.Transparent,
                            shadowElevation = if (selected) 2.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (selected) Color.White else CommDesignTokens.secondaryText(isDarkTheme)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. SEKME İÇERİĞİ
        if (bottomActiveTab == 0) {
            if (drawnStudentsHistory.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CommDesignTokens.cardSurface(isDarkTheme),
                        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = CommDesignTokens.AmberGold,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = "Henüz Seçilen Yok",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = CommDesignTokens.primaryText(isDarkTheme)
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(drawnStudentsHistory, key = { _, s -> "drawn_${s.id}" }) { index, student ->
                    val isKiz = student.gender.equals("Kız", ignoreCase = true)
                    val ribbonColor = if (isKiz) Color(0xFFEC4899) else CommDesignTokens.Sky

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = CommDesignTokens.cardSurface(isDarkTheme),
                        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                        shadowElevation = if (isDarkTheme) 0.dp else 1.5.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .fillMaxHeight()
                                    .background(ribbonColor)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "${index + 1}.",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = CommDesignTokens.mutedText(isDarkTheme),
                                        modifier = Modifier.width(22.dp)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = ribbonColor.copy(alpha = if (isDarkTheme) 0.22f else 0.12f)
                                    ) {
                                        Text(
                                            text = student.studentNumber,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Black,
                                            color = ribbonColor,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = student.fullName,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CommDesignTokens.primaryText(isDarkTheme),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                IconButton(
                                    onClick = {
                                        drawnStudentsHistory.remove(student)
                                        excludedStudentIds.remove(student.id)
                                        persistCurrentState()
                                        Toast.makeText(context, "${student.fullName} havuza eklendi", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Undo,
                                        contentDescription = "Havuza Geri Al",
                                        tint = CommDesignTokens.OceanTeal,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CommGradientActionButton(
                        text = "Tümünü Seç",
                        icon = Icons.Default.SelectAll,
                        gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                        onClick = {
                            excludedStudentIds.clear()
                            persistCurrentState()
                            Toast.makeText(context, "Tüm öğrenciler havuza alındı", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = {
                            excludedStudentIds.clear()
                            excludedStudentIds.addAll(students.map { it.id })
                            persistCurrentState()
                            Toast.makeText(context, "Tüm öğrenciler havuzdan çıkarıldı", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(13.dp),
                        border = BorderStroke(1.dp, CommDesignTokens.Rose.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.RemoveCircleOutline,
                            contentDescription = null,
                            tint = CommDesignTokens.Rose,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Tümünü Çıkar",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = CommDesignTokens.Rose
                        )
                    }
                }
            }

            itemsIndexed(sortedStudentsByNumber, key = { _, s -> "candidate_${s.id}" }) { _, student ->
                val isKiz = student.gender.equals("Kız", ignoreCase = true)
                val isInPool = student.id !in excludedStudentIds
                val ribbonColor = if (isInPool) CommDesignTokens.Emerald else CommDesignTokens.Rose
                val numberColor = if (isKiz) Color(0xFFDB2777) else Color(0xFF0284C7)

                Surface(
                    onClick = {
                        if (isInPool) {
                            excludedStudentIds.add(student.id)
                        } else {
                            excludedStudentIds.remove(student.id)
                            drawnStudentsHistory.removeAll { it.id == student.id }
                        }
                        persistCurrentState()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = CommDesignTokens.cardSurface(isDarkTheme),
                    border = BorderStroke(
                        1.dp,
                        if (isInPool) CommDesignTokens.cardBorder(isDarkTheme) else CommDesignTokens.Rose.copy(alpha = 0.35f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .fillMaxHeight()
                                .background(ribbonColor)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(7.dp),
                                    color = numberColor.copy(alpha = if (isDarkTheme) 0.22f else 0.12f)
                                ) {
                                    Text(
                                        text = student.studentNumber,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = numberColor,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = student.fullName,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isInPool) CommDesignTokens.primaryText(isDarkTheme) else CommDesignTokens.mutedText(isDarkTheme),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ribbonColor.copy(alpha = if (isDarkTheme) 0.22f else 0.12f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isInPool) Icons.Default.Check else Icons.Default.Close,
                                        contentDescription = null,
                                        tint = ribbonColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = if (isInPool) "Havuzda" else "Dışarıda",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = ribbonColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // KAZANAN KUTLAMA MODALI
    if (showWinnerDialog && currentWinner != null) {
        val winner = currentWinner!!
        val isKiz = winner.gender.equals("Kız", ignoreCase = true)
        val accent = if (isKiz) Color(0xFFEC4899) else CommDesignTokens.Sky

        Dialog(onDismissRequest = { showWinnerDialog = false }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CommDesignTokens.dialogSurface(isDarkTheme),
                border = BorderStroke(1.5.dp, CommDesignTokens.AmberGold.copy(alpha = 0.6f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CommGradientDialogHeader(
                        title = "Tebrikler!",
                        subtitle = "Günün Şanslı Öğrencisi",
                        badgeText = "TALİHLİ",
                        icon = Icons.Default.EmojiEvents,
                        gradient = CommDesignTokens.amberGradient(isDarkTheme),
                        onDismiss = { showWinnerDialog = false }
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = CommDesignTokens.subtleSurface(isDarkTheme),
                            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = accent.copy(alpha = if (isDarkTheme) 0.24f else 0.14f)
                                ) {
                                    Text(
                                        text = "NO ${winner.studentNumber}",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Black,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }

                                Text(
                                    text = winner.fullName,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Black,
                                    color = CommDesignTokens.primaryText(isDarkTheme),
                                    textAlign = TextAlign.Center
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${classRoom.gradeLevel}/${classRoom.section}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CommDesignTokens.secondaryText(isDarkTheme)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = CommDesignTokens.Emerald.copy(alpha = 0.14f)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = null,
                                                tint = CommDesignTokens.Emerald,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "Havuzdan çıkarıldı",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = CommDesignTokens.Emerald
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    excludedStudentIds.remove(winner.id)
                                    drawnStudentsHistory.remove(winner)
                                    persistCurrentState()
                                    showWinnerDialog = false
                                    Toast.makeText(context, "${winner.fullName} tekrar havuza alındı", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Geri Al", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }

                            CommGradientActionButton(
                                text = "Devam",
                                icon = Icons.Default.Check,
                                gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                                onClick = { showWinnerDialog = false },
                                modifier = Modifier.weight(1.2f)
                            )
                        }
                    }
                }
            }
        }
    }

    // TÜM SEÇİLENLERİ SIFIRLAMA ONAY MODALI
    if (showClearAllConfirmationDialog) {
        Dialog(onDismissRequest = { showClearAllConfirmationDialog = false }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = CommDesignTokens.dialogSurface(isDarkTheme),
                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CommGradientDialogHeader(
                        title = "Listeyi Sıfırla",
                        subtitle = "${drawnStudentsHistory.size} öğrenci havuza dönecek",
                        icon = Icons.Default.DeleteOutline,
                        gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                        onDismiss = { showClearAllConfirmationDialog = false }
                    )
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Seçilen tüm öğrenciler tekrar aday havuzuna alınacak.",
                            fontSize = 13.sp,
                            color = CommDesignTokens.secondaryText(isDarkTheme)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showClearAllConfirmationDialog = false },
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("İptal", fontWeight = FontWeight.Bold)
                            }
                            CommGradientActionButton(
                                text = "Sıfırla",
                                icon = Icons.Default.RestartAlt,
                                gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                                onClick = {
                                    val count = drawnStudentsHistory.size
                                    excludedStudentIds.removeAll(drawnStudentsHistory.map { it.id }.toSet())
                                    drawnStudentsHistory.clear()
                                    persistCurrentState()
                                    currentWinner = null
                                    showClearAllConfirmationDialog = false
                                    Toast.makeText(context, "$count öğrenci havuza eklendi", Toast.LENGTH_SHORT).show()

                                    val savedSession = com.example.util.SmartBoardHelper.getSavedSessionCode(context)
                                    if (!savedSession.isNullOrBlank()) {
                                        com.example.util.SmartBoardHelper.updateLiveBoardState(
                                            context = context,
                                            classId = classRoom.id,
                                            sessionCode = savedSession,
                                            isLiveMirrorActive = com.example.util.SmartBoardHelper.isMirrorActive(context),
                                            currentSubPage = "SANSLI_OGRENCI",
                                            currentSubPageTitle = "Şanslı Öğrenci",
                                            students = students,
                                            extraData = mapOf("isRolling" to false, "luckyStudent" to null)
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1.2f)
                            )
                        }
                    }
                }
            }
        }
    }
}
