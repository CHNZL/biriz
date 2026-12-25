package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ClassRoom
import com.example.data.model.DailyQuizSubmission
import com.example.data.model.ReadingRecord
import com.example.data.model.Student
import com.example.data.repository.ClassBadgeConfigPersistenceHelper
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkSurface
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTurquoise
import com.example.util.DailyQuizAnalyticsHelper
import com.example.util.DailyQuizPersistenceHelper
import com.example.util.LibraryPersistenceHelper
import com.example.util.StudentMilestoneBadgesHelper
import com.example.util.StudentMilestoneBadgesHelper.BadgeDomain
import com.example.util.StudentMilestoneBadgesHelper.ClassBadgeConfig
import com.example.util.StudentMilestoneBadgesHelper.TeacherSpecialBadgeAward
import kotlinx.coroutines.launch
import java.util.UUID

private enum class BadgeBoardFilter(val label: String) {
    ALL("Tümü"),
    EARNED("Rozetli"),
    TEACHER_AWARDED("Özel Ödüllü"),
    NEAR_GOAL("Hedefe Yakın")
}

private data class StudentBadgeBoardRow(
    val student: Student,
    val completedBooks: Int,
    val totalStars: Int,
    val streakDays: Int,
    val summary: StudentMilestoneBadgesHelper.StudentMilestoneSummary,
    val specialAwards: List<TeacherSpecialBadgeAward>
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeacherBadgesManagementDialog(
    classRoom: ClassRoom,
    students: List<Student>,
    studentStarMap: Map<String, Int>,
    initialConfig: ClassBadgeConfig,
    isDarkTheme: Boolean,
    onConfigUpdated: (ClassBadgeConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var config by remember(initialConfig) { mutableStateOf(initialConfig) }
    var draftConfig by remember(initialConfig) { mutableStateOf(initialConfig) }
    var activeTab by remember { mutableIntStateOf(0) } // 0: Pano, 1: Ayarlar
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(BadgeBoardFilter.ALL) }
    var isSaving by remember { mutableStateOf(false) }

    var studentForAwardDialog by remember { mutableStateOf<Student?>(null) }
    var awardToRevoke by remember { mutableStateOf<Pair<Student, TeacherSpecialBadgeAward>?>(null) }

    // Yerel okuma kayıtları ve günlük soru çözümlerini 0 Firestore okumasıyla yükle
    val readingRecords: List<ReadingRecord> = remember(classRoom.id) {
        LibraryPersistenceHelper.loadReadingRecords(context, classRoom.id)
    }
    val quizSubmissions: List<DailyQuizSubmission> = remember(classRoom.id) {
        DailyQuizPersistenceHelper.loadSubmissions(context, classRoom.id)
    }
    val todayKey = remember { DailyQuizAnalyticsHelper.todayDateKey() }

    val studentRows = remember(students, studentStarMap, readingRecords, quizSubmissions, config, todayKey) {
        val booksByStudent = readingRecords
            .distinctBy { it.id }
            .groupBy { it.studentId }
            .mapValues { it.value.size }
        val subsByStudent = quizSubmissions.groupBy { it.studentId }

        students.map { st ->
            val books = booksByStudent[st.id] ?: 0
            val stars = studentStarMap[st.id] ?: 0
            val stSubs = subsByStudent[st.id].orEmpty()
            val streak = DailyQuizAnalyticsHelper.calculateStreakDays(stSubs, todayKey)
            val perfectCount = stSubs.count { it.totalQuestions > 0 && it.correctCount == it.totalQuestions }
            val awards = config.awardsForStudent(st.id)
            val summary = StudentMilestoneBadgesHelper.computeMilestonesFromMetrics(
                completedBooksCount = books,
                totalStars = stars,
                quizStreakDays = streak,
                perfectQuizCount = perfectCount,
                config = config,
                teacherAwards = awards
            )
            StudentBadgeBoardRow(
                student = st,
                completedBooks = books,
                totalStars = stars,
                streakDays = streak,
                summary = summary,
                specialAwards = awards
            )
        }.sortedWith(
            compareByDescending<StudentBadgeBoardRow> { it.summary.earnedBadges.size }
                .thenByDescending { it.specialAwards.size }
                .thenBy { it.student.studentNumber.toIntOrNull() ?: Int.MAX_VALUE }
        )
    }

    val filteredRows = remember(studentRows, searchQuery, selectedFilter) {
        studentRows.filter { row ->
            val matchesQuery = searchQuery.isBlank() ||
                row.student.fullName.contains(searchQuery, ignoreCase = true) ||
                row.student.studentNumber.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (selectedFilter) {
                BadgeBoardFilter.ALL -> true
                BadgeBoardFilter.EARNED -> row.summary.earnedBadges.isNotEmpty()
                BadgeBoardFilter.TEACHER_AWARDED -> row.specialAwards.isNotEmpty()
                BadgeBoardFilter.NEAR_GOAL -> {
                    val g = row.summary.nextReadingGoal ?: row.summary.nextStreakGoal
                    g != null && g.remaining in 1..2
                }
            }
            matchesQuery && matchesFilter
        }
    }

    val totalEarnedAcrossClass = remember(studentRows) { studentRows.sumOf { it.summary.earnedBadges.size } }
    val totalSpecialAwards = remember(config) { config.teacherAwardsByStudent.values.sumOf { it.size } }
    val studentsWithBadges = remember(studentRows) { studentRows.count { it.summary.earnedBadges.isNotEmpty() } }

    fun persistConfig(newConfig: ClassBadgeConfig, successMsg: String) {
        scope.launch {
            isSaving = true
            val result = ClassBadgeConfigPersistenceHelper.saveForTeacher(context, classRoom.id, newConfig)
            isSaving = false
            val finalCfg = result.getOrElse { newConfig }
            config = finalCfg
            draftConfig = finalCfg
            onConfigUpdated(finalCfg)
            Toast.makeText(
                context,
                if (result.isSuccess) successMsg else "Yerelde kaydedildi, internet gelince velilere yansıyacak.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val bgColor = if (isDarkTheme) Color(0xFF070E1B) else Color(0xFFF1F5F9)
    val cardBg = if (isDarkTheme) BirizDarkSurface else Color.White
    val cardBorder = if (isDarkTheme) BirizDarkCardBorder else BirizBorder
    val primaryText = if (isDarkTheme) Color(0xFFF8FAFC) else BirizNavyPrimary
    val mutedText = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = bgColor
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                // --- ÜST CANLI BAŞLIK ---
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
                                color = CommDesignTokens.AmberGold.copy(alpha = 0.12f),
                                radius = size.height * 0.6f,
                                center = Offset(size.width * 0.12f, size.height * 1.1f)
                            )
                        }
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                                    shape = RoundedCornerShape(12.dp),
                                    color = BirizAmber.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, BirizAmber.copy(alpha = 0.5f)),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.WorkspacePremium,
                                            contentDescription = null,
                                            tint = Color(0xFFFDE68A),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Okuma & Başarı Rozetleri",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${classRoom.gradeLevel}/${classRoom.section} • Öğretmen Kontrol Paneli",
                                        fontSize = 11.5.sp,
                                        color = Color(0xFFCBD5E1),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("btn_close_badges_dialog")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Kapat",
                                    tint = Color.White
                                )
                            }
                        }

                        // Özet KPI Şeridi
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BadgeKpiChip(
                                emoji = "🏅",
                                label = "Kazanılan",
                                value = "$totalEarnedAcrossClass",
                                modifier = Modifier.weight(1f)
                            )
                            BadgeKpiChip(
                                emoji = "🎖️",
                                label = "Özel Ödül",
                                value = "$totalSpecialAwards",
                                modifier = Modifier.weight(1f)
                            )
                            BadgeKpiChip(
                                emoji = if (config.showInParentPortal) "👁️" else "🙈",
                                label = "Veli Ekranı",
                                value = if (config.showInParentPortal) "Açık" else "Gizli",
                                highlightColor = if (config.showInParentPortal) Color(0xFF34D399) else Color(0xFFF87171),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // 2 Sekmeli Geçiş Çubuğu
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BadgeTabButton(
                                title = "Sınıf Panosu ($studentsWithBadges/${students.size})",
                                icon = Icons.Default.EmojiEvents,
                                selected = activeTab == 0,
                                onClick = { activeTab = 0 },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tab_badges_board")
                            )
                            BadgeTabButton(
                                title = "Rozet Ayarları",
                                icon = Icons.Default.Settings,
                                selected = activeTab == 1,
                                onClick = {
                                    draftConfig = config
                                    activeTab = 1
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("tab_badges_settings")
                            )
                        }
                    }
                }

                if (activeTab == 0) {
                    // =============================================================
                    // SEKME 0: SINIF ROZET PANOSU & ÖZEL ROZET VERME
                    // =============================================================
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Öğrenci adı veya numara ara...", fontSize = 13.sp) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Ara",
                                    tint = mutedText
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Temizle")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BadgeBoardFilter.entries.forEach { filter ->
                                FilterChip(
                                    selected = selectedFilter == filter,
                                    onClick = { selectedFilter = filter },
                                    label = {
                                        Text(
                                            text = filter.label,
                                            fontSize = 12.sp,
                                            fontWeight = if (selectedFilter == filter) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BirizTurquoise.copy(alpha = 0.2f),
                                        selectedLabelColor = if (isDarkTheme) Color.White else BirizNavyPrimary
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }

                    if (filteredRows.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Bu filtreye uyan öğrenci bulunamadı.",
                                color = mutedText,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filteredRows, key = { it.student.id }) { row ->
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = cardBg,
                                    border = BorderStroke(1.dp, cardBorder),
                                    shadowElevation = if (isDarkTheme) 0.dp else 1.5.dp,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                                    shape = CircleShape,
                                                    color = BirizNavyPrimary.copy(alpha = if (isDarkTheme) 0.45f else 0.12f),
                                                    modifier = Modifier.size(38.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = row.student.studentNumber.ifBlank { "•" },
                                                            fontSize = 12.5.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = if (isDarkTheme) Color(0xFF93C5FD) else BirizNavyPrimary
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = row.student.fullName,
                                                        fontSize = 14.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = primaryText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "📚 ${row.completedBooks} kitap  •  ⭐ ${row.totalStars} yıldız  •  🔥 ${row.streakDays} gün seri",
                                                        fontSize = 11.sp,
                                                        color = mutedText,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }

                                            Button(
                                                onClick = { studentForAwardDialog = row.student },
                                                enabled = !isSaving,
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = Color(0xFF7C3AED),
                                                    contentColor = Color.White
                                                ),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("btn_award_badge_${row.student.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Add,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                    text = "Rozet Ver",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }

                                        if (row.summary.earnedBadges.isNotEmpty()) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                row.summary.earnedBadges.forEach { badge ->
                                                    val accent = Color(badge.accentHex)
                                                    val isSpecial = badge.domain == BadgeDomain.TEACHER_AWARD
                                                    val matchingAward = if (isSpecial) {
                                                        row.specialAwards.firstOrNull { "teacher_${it.id}" == badge.id }
                                                    } else null

                                                    Surface(
                                                        shape = RoundedCornerShape(10.dp),
                                                        color = accent.copy(alpha = if (isDarkTheme) 0.24f else 0.12f),
                                                        border = BorderStroke(
                                                            width = if (isSpecial) 1.4.dp else 1.dp,
                                                            color = accent.copy(alpha = if (isSpecial) 0.7f else 0.4f)
                                                        ),
                                                        modifier = if (matchingAward != null) {
                                                            Modifier
                                                                .minimumInteractiveComponentSize()
                                                                .clickable { awardToRevoke = row.student to matchingAward }
                                                        } else {
                                                            Modifier
                                                        }
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            Text(badge.emoji, fontSize = 13.sp)
                                                            Text(
                                                                text = badge.title,
                                                                fontSize = 11.5.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                color = if (isDarkTheme) Color.White else accent
                                                            )
                                                            Text(
                                                                text = "• ${badge.subtitle}",
                                                                fontSize = 10.sp,
                                                                color = mutedText,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            if (matchingAward != null) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Close,
                                                                    contentDescription = "Özel rozeti kaldır",
                                                                    tint = accent,
                                                                    modifier = Modifier.size(13.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        } else {
                                            Text(
                                                text = "Henüz kazanılmış rozet yok. İsterseniz özel öğretmen rozeti verebilirsiniz.",
                                                fontSize = 11.5.sp,
                                                color = mutedText
                                            )
                                        }

                                        val nextGoal = row.summary.nextReadingGoal ?: row.summary.nextStreakGoal
                                        if (nextGoal != null) {
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "${nextGoal.emoji} Sıradaki: ${nextGoal.title}",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = mutedText
                                                    )
                                                    Text(
                                                        text = "${nextGoal.current}/${nextGoal.target}",
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = BirizTurquoise
                                                    )
                                                }
                                                LinearProgressIndicator(
                                                    progress = { nextGoal.fraction },
                                                    color = BirizTurquoise,
                                                    trackColor = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFE2E8F0),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(5.dp)
                                                        .clip(RoundedCornerShape(4.dp))
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            item { Spacer(modifier = Modifier.height(16.dp)) }
                        }
                    }
                } else {
                    // =============================================================
                    // SEKME 1: ROZET AYARLARI & EŞİK DEĞERLERİ
                    // =============================================================
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Görünürlük Ana Anahtarı
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cardBg,
                            border = BorderStroke(
                                1.2.dp,
                                if (draftConfig.showInParentPortal) Color(0xFF10B981).copy(alpha = 0.5f) else cardBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (draftConfig.showInParentPortal) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                        contentDescription = null,
                                        tint = if (draftConfig.showInParentPortal) Color(0xFF10B981) else mutedText,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Veli Ekranında Göster",
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = primaryText
                                        )
                                        Text(
                                            text = "Kapalıysa veli ana sayfasındaki rozet kartı gizlenir.",
                                            fontSize = 11.5.sp,
                                            color = mutedText
                                        )
                                    }
                                }
                                Switch(
                                    checked = draftConfig.showInParentPortal,
                                    onCheckedChange = { draftConfig = draftConfig.copy(showInParentPortal = it) },
                                    colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF10B981)),
                                    modifier = Modifier.testTag("switch_badges_parent_visibility")
                                )
                            }
                        }

                        // Kategori 1: Kitap Okuma
                        val rT = draftConfig.normalizedReadingThresholds()
                        BadgeSettingsCategoryCard(
                            title = "📚 Kitap Okuma Rozetleri",
                            subtitle = "Tamamlanan kitap sayısına göre otomatik rozetler",
                            enabled = draftConfig.enableReadingBadges,
                            onEnabledChange = { draftConfig = draftConfig.copy(enableReadingBadges = it) },
                            isDarkTheme = isDarkTheme,
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            primaryText = primaryText,
                            mutedText = mutedText
                        ) {
                            val labels = listOf("📖 Kitap Kurdu", "📚 Okuma Yıldızı", "🏆 Kitaplık Şampiyonu", "👑 Efsane Okur")
                            rT.forEachIndexed { idx, value ->
                                ThresholdStepperRow(
                                    label = labels[idx],
                                    valueText = "$value Kitap",
                                    onDecrement = {
                                        val updated = rT.toMutableList()
                                        updated[idx] = (value - 1).coerceAtLeast(1)
                                        draftConfig = draftConfig.copy(readingThresholds = updated)
                                    },
                                    onIncrement = {
                                        val updated = rT.toMutableList()
                                        updated[idx] = (value + 1).coerceAtMost(200)
                                        draftConfig = draftConfig.copy(readingThresholds = updated)
                                    },
                                    primaryText = primaryText,
                                    mutedText = mutedText
                                )
                            }
                        }

                        // Kategori 2: Günün Soruları Serisi
                        val sT = draftConfig.normalizedStreakThresholds()
                        BadgeSettingsCategoryCard(
                            title = "🔥 Günün Soruları Seri Rozetleri",
                            subtitle = "Üst üste çözüm gün sayısına göre otomatik rozetler",
                            enabled = draftConfig.enableStreakBadges,
                            onEnabledChange = { draftConfig = draftConfig.copy(enableStreakBadges = it) },
                            isDarkTheme = isDarkTheme,
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            primaryText = primaryText,
                            mutedText = mutedText
                        ) {
                            val labels = listOf("🔥 Düzenli Kaşif", "⚡ Süper Seri", "🚀 Durdurulamaz")
                            sT.forEachIndexed { idx, value ->
                                ThresholdStepperRow(
                                    label = labels[idx],
                                    valueText = "$value Gün",
                                    onDecrement = {
                                        val updated = sT.toMutableList()
                                        updated[idx] = (value - 1).coerceAtLeast(1)
                                        draftConfig = draftConfig.copy(streakThresholds = updated)
                                    },
                                    onIncrement = {
                                        val updated = sT.toMutableList()
                                        updated[idx] = (value + 1).coerceAtMost(60)
                                        draftConfig = draftConfig.copy(streakThresholds = updated)
                                    },
                                    primaryText = primaryText,
                                    mutedText = mutedText
                                )
                            }
                        }

                        // Kategori 3: Yıldız & Tam Puan
                        val starT = draftConfig.normalizedStarThresholds()
                        BadgeSettingsCategoryCard(
                            title = "⭐ Yıldız & Tam Puan Rozetleri",
                            subtitle = "Toplam yıldız ve tam puanlı quiz başarısı rozetleri",
                            enabled = draftConfig.enableExcellenceBadges,
                            onEnabledChange = { draftConfig = draftConfig.copy(enableExcellenceBadges = it) },
                            isDarkTheme = isDarkTheme,
                            cardBg = cardBg,
                            cardBorder = cardBorder,
                            primaryText = primaryText,
                            mutedText = mutedText
                        ) {
                            ThresholdStepperRow(
                                label = "🎯 Tam Puan Ustası",
                                valueText = "${draftConfig.perfectQuizThreshold} Quiz",
                                onDecrement = {
                                    draftConfig = draftConfig.copy(
                                        perfectQuizThreshold = (draftConfig.perfectQuizThreshold - 1).coerceAtLeast(1)
                                    )
                                },
                                onIncrement = {
                                    draftConfig = draftConfig.copy(
                                        perfectQuizThreshold = (draftConfig.perfectQuizThreshold + 1).coerceAtMost(30)
                                    )
                                },
                                primaryText = primaryText,
                                mutedText = mutedText
                            )
                            ThresholdStepperRow(
                                label = "⭐ Parlayan Yıldız",
                                valueText = "${starT[0]} Yıldız",
                                onDecrement = {
                                    draftConfig = draftConfig.copy(
                                        starThresholds = listOf((starT[0] - 5).coerceAtLeast(5), starT[1])
                                    )
                                },
                                onIncrement = {
                                    draftConfig = draftConfig.copy(
                                        starThresholds = listOf((starT[0] + 5).coerceAtMost(1000), starT[1])
                                    )
                                },
                                primaryText = primaryText,
                                mutedText = mutedText
                            )
                            ThresholdStepperRow(
                                label = "🌟 Sınıf Öncüsü",
                                valueText = "${starT[1]} Yıldız",
                                onDecrement = {
                                    draftConfig = draftConfig.copy(
                                        starThresholds = listOf(starT[0], (starT[1] - 10).coerceAtLeast(starT[0] + 5))
                                    )
                                },
                                onIncrement = {
                                    draftConfig = draftConfig.copy(
                                        starThresholds = listOf(starT[0], (starT[1] + 10).coerceAtMost(2000))
                                    )
                                },
                                primaryText = primaryText,
                                mutedText = mutedText
                            )
                        }

                        // Alt Aksiyon Butonları
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    draftConfig = ClassBadgeConfig.DEFAULT.copy(
                                        teacherAwardsByStudent = config.teacherAwardsByStudent
                                    )
                                },
                                enabled = !isSaving,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Varsayılan", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }

                            Button(
                                onClick = {
                                    val merged = draftConfig.copy(
                                        teacherAwardsByStudent = config.teacherAwardsByStudent
                                    )
                                    persistConfig(merged, "Rozet ayarları kaydedildi ve velilere uygulandı.")
                                },
                                enabled = !isSaving,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF059669),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1.6f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_save_badge_config")
                            ) {
                                if (isSaving) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Kaydet & Uygula", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // --- ÖZEL ÖĞRETMEN ROZETİ VERME DİYALOĞU ---
    studentForAwardDialog?.let { targetStudent ->
        AwardSpecialBadgeDialog(
            student = targetStudent,
            isDarkTheme = isDarkTheme,
            onDismiss = { studentForAwardDialog = null },
            onConfirmAward = { emoji, title, note, accentHex ->
                val newAward = TeacherSpecialBadgeAward(
                    id = UUID.randomUUID().toString().take(8),
                    emoji = emoji,
                    title = title,
                    note = note,
                    accentHex = accentHex,
                    awardedAt = System.currentTimeMillis()
                )
                val existingList = config.awardsForStudent(targetStudent.id)
                val updatedMap = config.teacherAwardsByStudent.toMutableMap().apply {
                    put(targetStudent.id, listOf(newAward) + existingList)
                }
                studentForAwardDialog = null
                persistConfig(
                    config.copy(teacherAwardsByStudent = updatedMap),
                    "${targetStudent.fullName} öğrencisine \"$title\" rozeti verildi!"
                )
            }
        )
    }

    // --- ÖZEL ROZET KALDIRMA ONAYI ---
    awardToRevoke?.let { (student, award) ->
        Dialog(onDismissRequest = { awardToRevoke = null }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = CommDesignTokens.dialogSurface(isDarkTheme),
                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CommGradientDialogHeader(
                        title = "Rozeti Kaldır",
                        subtitle = student.fullName,
                        icon = Icons.Default.DeleteOutline,
                        gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                        onDismiss = { awardToRevoke = null }
                    )
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "\"${award.emoji} ${award.title}\" rozeti kaldırılacak.",
                            fontSize = 13.sp,
                            color = CommDesignTokens.secondaryText(isDarkTheme)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { awardToRevoke = null },
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Vazgeç", fontWeight = FontWeight.Bold)
                            }
                            CommGradientActionButton(
                                text = "Kaldır",
                                icon = Icons.Default.Delete,
                                gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                                onClick = {
                                    val remaining = config.awardsForStudent(student.id).filterNot { it.id == award.id }
                                    val updatedMap = config.teacherAwardsByStudent.toMutableMap().apply {
                                        if (remaining.isEmpty()) remove(student.id) else put(student.id, remaining)
                                    }
                                    awardToRevoke = null
                                    persistConfig(
                                        config.copy(teacherAwardsByStudent = updatedMap),
                                        "Özel rozet kaldırıldı."
                                    )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AwardSpecialBadgeDialog(
    student: Student,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirmAward: (emoji: String, title: String, note: String, accentHex: Long) -> Unit
) {
    val customEmojis = listOf("🎖️", "🌟", "🏆", "💎", "🦁", "🚀", "🎨", "❤️")
    var selectedPreset by remember { mutableStateOf<StudentMilestoneBadgesHelper.TeacherBadgePreset?>(StudentMilestoneBadgesHelper.PRESET_TEACHER_BADGES.first()) }
    var useCustom by remember { mutableStateOf(false) }
    var customEmoji by remember { mutableStateOf("🎖️") }
    var customTitle by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val canSubmit = if (useCustom) customTitle.trim().length >= 2 else selectedPreset != null

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = CommDesignTokens.dialogSurface(isDarkTheme),
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Özel Rozet Ver",
                    subtitle = student.fullName,
                    icon = Icons.Default.WorkspacePremium,
                    gradient = CommDesignTokens.violetGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CommFilterPill(
                                label = "Hazır Rozetler",
                                selected = !useCustom,
                                isDark = isDarkTheme,
                                accentColor = Color(0xFF7C3AED),
                                onClick = { useCustom = false },
                                modifier = Modifier.weight(1f)
                            )
                            CommFilterPill(
                                label = "Özel Oluştur",
                                selected = useCustom,
                                isDark = isDarkTheme,
                                accentColor = Color(0xFF7C3AED),
                                onClick = { useCustom = true },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (!useCustom) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                StudentMilestoneBadgesHelper.PRESET_TEACHER_BADGES.forEach { preset ->
                                    val isSelected = selectedPreset?.id == preset.id
                                    val accent = Color(preset.accentHex)
                                    Surface(
                                        onClick = { selectedPreset = preset },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isSelected) accent.copy(alpha = 0.22f) else CommDesignTokens.subtleSurface(isDarkTheme),
                                        border = BorderStroke(
                                            width = if (isSelected) 1.6.dp else 1.dp,
                                            color = if (isSelected) accent else CommDesignTokens.cardBorder(isDarkTheme)
                                        ),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(preset.emoji, fontSize = 15.sp)
                                            Text(
                                                text = preset.title,
                                                fontSize = 12.sp,
                                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
                                                color = CommDesignTokens.primaryText(isDarkTheme)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                customEmojis.forEach { em ->
                                    Surface(
                                        onClick = { customEmoji = em },
                                        shape = CircleShape,
                                        color = if (customEmoji == em) Color(0xFF7C3AED).copy(alpha = 0.22f) else Color.Transparent,
                                        border = BorderStroke(
                                            1.dp,
                                            if (customEmoji == em) Color(0xFF7C3AED) else CommDesignTokens.cardBorder(isDarkTheme)
                                        ),
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(em, fontSize = 20.sp)
                                        }
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = customTitle,
                                onValueChange = { if (it.length <= 28) customTitle = it },
                                label = { Text("Rozet Başlığı") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        OutlinedTextField(
                            value = note,
                            onValueChange = { if (it.length <= 60) note = it },
                            label = { Text("Kısa Not (İsteğe bağlı)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(13.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text("İptal", fontWeight = FontWeight.Bold)
                        }
                        CommGradientActionButton(
                            text = "Rozeti Ver",
                            icon = Icons.Default.WorkspacePremium,
                            gradient = CommDesignTokens.violetGradient(isDarkTheme),
                            enabled = canSubmit,
                            onClick = {
                                if (useCustom) {
                                    onConfirmAward(customEmoji, customTitle.trim(), note.trim(), 0xFF7C3AED)
                                } else {
                                    val p = selectedPreset ?: return@CommGradientActionButton
                                    onConfirmAward(p.emoji, p.title, note.trim(), p.accentHex)
                                }
                            },
                            modifier = Modifier.weight(1.4f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeKpiChip(
    emoji: String,
    label: String,
    value: String,
    highlightColor: Color = Color.White,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(emoji, fontSize = 15.sp)
            Column {
                Text(
                    text = value,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = highlightColor,
                    maxLines = 1
                )
                Text(
                    text = label,
                    fontSize = 10.sp,
                    color = Color(0xFFCBD5E1),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun BadgeTabButton(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = if (selected) Color.White else Color.Transparent,
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) BirizNavyPrimary else Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = if (selected) BirizNavyPrimary else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BadgeSettingsCategoryCard(
    title: String,
    subtitle: String,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    isDarkTheme: Boolean,
    cardBg: Color,
    cardBorder: Color,
    primaryText: Color,
    mutedText: Color,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryText
                    )
                    Text(
                        text = subtitle,
                        fontSize = 11.5.sp,
                        color = mutedText
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onEnabledChange,
                    colors = SwitchDefaults.colors(checkedTrackColor = BirizTurquoise)
                )
            }
            if (enabled) {
                HorizontalDivider(color = cardBorder.copy(alpha = 0.7f))
                content()
            }
        }
    }
}

@Composable
private fun ThresholdStepperRow(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    primaryText: Color,
    mutedText: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = primaryText,
            modifier = Modifier.weight(1f)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(onClick = onDecrement) {
                Icon(
                    imageVector = Icons.Default.Remove,
                    contentDescription = "$label azalt",
                    tint = mutedText,
                    modifier = Modifier.size(18.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = BirizTurquoise.copy(alpha = 0.14f)
            ) {
                Text(
                    text = valueText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = primaryText,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
            IconButton(onClick = onIncrement) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "$label artır",
                    tint = BirizTurquoise,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
