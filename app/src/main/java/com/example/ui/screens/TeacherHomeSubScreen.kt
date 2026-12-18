package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Announcement
import com.example.data.model.Book
import com.example.data.model.ChatMessage
import com.example.data.model.ClassRoom
import com.example.data.model.DailyQuiz
import com.example.data.model.DailyQuizSubmission
import com.example.data.model.GroupMakerState
import com.example.data.model.MessageStatus
import com.example.data.model.ReadingRecord
import com.example.data.model.ScheduleConfig
import com.example.data.model.ScheduleLesson
import com.example.data.model.SeatingPlanState
import com.example.data.model.Student
import com.example.data.model.Tournament
import com.example.data.model.TournamentStatus
import com.example.data.repository.StarRewardPersistenceHelper
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyLight
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.ui.viewmodel.DashboardSubPage
import android.widget.Toast
import com.example.data.model.StarCategory
import com.example.data.model.StarRewardRecord
import com.example.ui.components.ClassroomDutyRotationDialog
import com.example.ui.components.SilenceBarometerDialog
import com.example.util.ClassroomDutyRotationHelper
import com.example.util.DailyQuizAnalyticsHelper
import com.example.util.DailyQuizPersistenceHelper
import com.example.util.LibraryPersistenceHelper
import com.example.util.ScheduleHelper
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.util.SilenceBarometerService
import com.example.util.SmartBoardHelper
import com.example.util.TournamentPersistenceHelper
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeacherHomeSubScreen(
    classRoom: ClassRoom,
    students: List<Student>,
    scheduleConfig: ScheduleConfig,
    scheduleLessons: List<ScheduleLesson>,
    seatingPlanState: SeatingPlanState,
    groupMakerState: GroupMakerState,
    announcements: List<Announcement>,
    chatMessages: List<ChatMessage>,
    isDarkTheme: Boolean,
    connectedBoardSessionCode: String? = null,
    onSelectSubPage: (DashboardSubPage) -> Unit,
    onOpenAddStudentDialog: () -> Unit
) {
    val context = LocalContext.current
    val classId = classRoom.id

    var showDutyRotationDialog by remember { mutableStateOf(false) }
    var showSilenceBarometerDialog by remember { mutableStateOf(false) }
    remember(context) {
        com.example.util.SilenceBarometerService.ensurePreferencesLoaded(context)
        true
    }
    val barometerState by com.example.util.SilenceBarometerService.state.collectAsStateWithLifecycle()
    var dutyState by remember(classId, students.size) {
        mutableStateOf(
            ClassroomDutyRotationHelper.loadOrAutoRotateForCurrentWeek(
                context = context,
                classId = classId,
                students = students
            )
        )
    }

    // Canlı saat (Veli aktiflik durumunu anlık değerlendirmek için)
    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(3_000L)
            value = System.currentTimeMillis()
        }
    }

    // Firestore Canlı Dinleyicileri: 1-belgelik Yıldız / Kitaplık / Okuma Özeti, Turnuva, Günün Soruları
    var allClassStars by remember(classId) {
        mutableStateOf(StarRewardPersistenceHelper.loadStarRecords(context, classId))
    }
    var starTotalsSummary by remember(classId) {
        mutableStateOf(StarRewardPersistenceHelper.loadClassStarTotalsSummary(context, classId))
    }
    var classBooks by remember(classId) {
        mutableStateOf<List<Book>>(emptyList())
    }
    var readingRecordsCount by remember(classId) {
        mutableStateOf(LibraryPersistenceHelper.loadReadingSummaryCount(context, classId))
    }
    var classTournaments by remember(classId) {
        mutableStateOf<List<Tournament>>(emptyList())
    }
    var dailyQuizzes by remember(classId) {
        mutableStateOf(DailyQuizPersistenceHelper.loadQuizzes(context, classId))
    }
    var dailyQuizSubmissions by remember(classId) {
        mutableStateOf(DailyQuizPersistenceHelper.loadSubmissions(context, classId))
    }

    LaunchedEffect(classId, students.size) {
        if (classId.isNotBlank() && classId != "default") {
            val libReport = LibraryPersistenceHelper.cleanupStaleAndOrphanedLibraryData(
                context = context,
                classId = classId,
                validStudents = students,
                resequenceNumbers = false
            )
            val tourneyCleaned = TournamentPersistenceHelper.cleanupStaleAndOrphanedTournamentData(
                context = context,
                classId = classId
            )
            val validStudentIds = students.map { it.id }.toSet()
            val starCleaned = StarRewardPersistenceHelper.cleanupStaleAndOrphanedStarRecords(
                context = context,
                classId = classId,
                validStudentIds = validStudentIds
            )
            if (libReport.hasChanges || tourneyCleaned > 0 || starCleaned > 0) {
                classBooks = LibraryPersistenceHelper.loadBooks(context, classId)
                readingRecordsCount = LibraryPersistenceHelper.loadReadingSummaryCount(context, classId)
                classTournaments = TournamentPersistenceHelper.loadTournaments(context, classId)
                allClassStars = StarRewardPersistenceHelper.loadStarRecords(context, classId)
                starTotalsSummary = StarRewardPersistenceHelper.loadClassStarTotalsSummary(context, classId)
            }
        }
    }

    DisposableEffect(classId) {
        classBooks = LibraryPersistenceHelper.loadBooks(context, classId)
        readingRecordsCount = LibraryPersistenceHelper.loadReadingSummaryCount(context, classId)
        starTotalsSummary = StarRewardPersistenceHelper.loadClassStarTotalsSummary(context, classId)
        classTournaments = TournamentPersistenceHelper.loadTournaments(context, classId)
        dailyQuizzes = DailyQuizPersistenceHelper.loadQuizzes(context, classId)
        dailyQuizSubmissions = DailyQuizPersistenceHelper.loadSubmissions(context, classId)

        val starsReg = StarRewardPersistenceHelper.observeFirestoreStarsSummaryForParent(context, classId) { totals ->
            starTotalsSummary = totals
        }
        val booksReg = LibraryPersistenceHelper.observeFirestoreBooksSummaryForParent(context, classId) { updated ->
            classBooks = updated
        }
        val recordsReg = LibraryPersistenceHelper.observeFirestoreReadingSummaryCount(context, classId) { count ->
            readingRecordsCount = count
        }
        // Turnuva özeti Ana Sayfada nadiren değişir: kalıcı dinleyici yerine 15 dk TTL tek seferlik çekim
        TournamentPersistenceHelper.syncTournamentsFromFirestoreIfStale(context, classId) { updated ->
            classTournaments = updated
        }
        val quizzesReg = DailyQuizPersistenceHelper.observeRecentFirestoreQuizzesForHome(context, classId) { updated ->
            dailyQuizzes = updated
        }
        onDispose {
            starsReg?.remove()
            booksReg?.remove()
            recordsReg?.remove()
            quizzesReg?.remove()
        }
    }

    // Öğrenci & Veli İstatistikleri
    val girlsCount = remember(students) { students.count { it.gender.equals("Kız", ignoreCase = true) } }
    val boysCount = remember(students) { students.size - girlsCount }
    val linkedStudentsCount = remember(students) { students.count { it.isParentLinked } }
    val unlinkedStudentsCount = remember(students, linkedStudentsCount) { (students.size - linkedStudentsCount).coerceAtLeast(0) }
    val activeOnlineParentsCount = remember(students, nowMillis) {
        students.count { it.isParentCurrentlyActive(nowMillis) }
    }

    // Okunmamış Veli Mesajı Sayısı
    val unreadParentMessagesCount = remember(chatMessages) {
        chatMessages.count { !it.isFromTeacher && it.status != MessageStatus.READ }
    }

    // Yıldız İstatistikleri (1 belgelik sınıf özetinden)
    val totalClassStars = remember(starTotalsSummary, allClassStars) {
        if (starTotalsSummary.isNotEmpty()) starTotalsSummary.values.sum() else allClassStars.sumOf { it.starCount }
    }

    // Aktif Turnuva
    val activeTournament = remember(classTournaments) {
        classTournaments.firstOrNull { it.status == TournamentStatus.DEVAM_EDIYOR }
            ?: classTournaments.firstOrNull()
    }

    // Günün Yıldızlı Soruları Özeti
    val todayDateKey = remember(nowMillis / 60_000L) { DailyQuizAnalyticsHelper.todayDateKey() }
    val todayActiveQuizzes = remember(dailyQuizzes, todayDateKey) {
        DailyQuizAnalyticsHelper.findActiveTodayQuizzes(dailyQuizzes, todayDateKey)
    }
    val todayActiveQuizIds = remember(todayActiveQuizzes) {
        todayActiveQuizzes.map { it.id }.distinct().sorted()
    }
    // Yalnızca bugün aktif görev varsa o görevlerin çözümlerini dinle (0 aktif görev = 0 okuma & 0 dinleyici)
    DisposableEffect(classId, todayActiveQuizIds) {
        val activeSubsReg = if (todayActiveQuizIds.isNotEmpty()) {
            DailyQuizPersistenceHelper.observeSubmissionsForActiveQuizIds(
                context = context,
                classId = classId,
                activeQuizIds = todayActiveQuizIds
            ) { updated ->
                dailyQuizSubmissions = updated
            }
        } else {
            null
        }
        onDispose {
            activeSubsReg?.remove()
        }
    }
    val scheduledQuizCount = remember(dailyQuizzes, todayDateKey) {
        dailyQuizzes.count { it.publishDateKey > todayDateKey }
    }
    val todayQuizSolvedCount = remember(todayActiveQuizzes, dailyQuizSubmissions) {
        val activeIds = todayActiveQuizzes.map { it.id }.toSet()
        if (activeIds.isEmpty()) 0
        else dailyQuizSubmissions.filter { it.quizId in activeIds }.map { it.studentId }.distinct().size
    }

    // Günün Ders Programı
    val todayCode = remember {
        when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "PZT"
            Calendar.TUESDAY -> "SAL"
            Calendar.WEDNESDAY -> "ÇAR"
            Calendar.THURSDAY -> "PER"
            Calendar.FRIDAY -> "CUM"
            else -> "PZT"
        }
    }
    val todayTitle = remember(todayCode) {
        when (todayCode) {
            "PZT" -> "Pazartesi"
            "SAL" -> "Salı"
            "ÇAR" -> "Çarşamba"
            "PER" -> "Perşembe"
            "CUM" -> "Cuma"
            else -> "Pazartesi"
        }
    }
    val effectiveTodaySchedule = remember(scheduleConfig, todayCode) {
        scheduleConfig.effectiveForDay(todayCode)
    }
    val todayLessons = remember(scheduleLessons, todayCode, effectiveTodaySchedule.dailyLessonCount) {
        scheduleLessons.filter {
            (it.dayOfWeek == todayCode || (todayCode == "ÇAR" && it.dayOfWeek == "CAR")) &&
                    it.lessonIndex <= effectiveTodaySchedule.dailyLessonCount
        }.sortedBy { it.lessonIndex }
    }

    val canvasBackground = if (isDarkTheme) Color(0xFF070E1B) else Color(0xFFEAF0F6)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasBackground)
            .padding(horizontal = 10.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 94.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // --- 1. KOMPAKT HERO SINIF & HIZLI AKSİYON KARTI ---
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isDarkTheme) Color(0xFF0F2447) else BirizNavyPrimary,
                shadowElevation = if (isDarkTheme) 0.dp else 5.dp,
                border = BorderStroke(
                    1.dp,
                    if (isDarkTheme) BirizTurquoise.copy(alpha = 0.45f) else Color(0x40FFFFFF)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("teacher_home_hero_card")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                if (isDarkTheme) {
                                    listOf(Color(0xFF0F2447), Color(0xFF09152B), Color(0xFF0B3B49))
                                } else {
                                    listOf(BirizNavyPrimary, BirizNavyLight, Color(0xFF0F4C5C))
                                }
                            )
                        )
                        .padding(horizontal = 11.dp, vertical = 9.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // Satır 1: Şube + İlçe/İl & Aktif Veli Rozeti
                        val locationHeader = listOf(classRoom.cityName, classRoom.districtName)
                            .filter { it.isNotBlank() }
                            .joinToString(" • ")

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = BirizTurquoise.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, BirizTurquoise.copy(alpha = 0.6f))
                                ) {
                                    Text(
                                        text = "🏫 ${classRoom.gradeLevel}/${classRoom.section}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF5EEAD4),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                                    )
                                }
                                if (locationHeader.isNotBlank()) {
                                    Text(
                                        text = locationHeader,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White.copy(alpha = 0.78f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (activeOnlineParentsCount > 0) {
                                    Color(0x3510B981)
                                } else {
                                    Color.White.copy(alpha = 0.14f)
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (activeOnlineParentsCount > 0) Color(0xFF34D399) else Color.White.copy(alpha = 0.28f)
                                )
                            ) {
                                Text(
                                    text = if (activeOnlineParentsCount > 0) {
                                        "● $activeOnlineParentsCount Veli Aktif"
                                    } else {
                                        "$linkedStudentsCount/${students.size} Veli Bağlı"
                                    },
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (activeOnlineParentsCount > 0) Color(0xFF6EE7B7) else Color.White,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                                )
                            }
                        }

                        // Satır 2: Okul Adı (tek kompakt satır)
                        Text(
                            text = classRoom.schoolName,
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        // Satır 3: Kompakt 3'lü Canlı İstatistik Şeridi (kırpılmasız net metinler)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            TeacherHeroStatPill(
                                title = "Öğrenci",
                                value = "${students.size}",
                                detail = " (${girlsCount}K•${boysCount}E)",
                                accentColor = Color(0xFF38BDF8),
                                modifier = Modifier.weight(1f),
                                onClick = { onSelectSubPage(DashboardSubPage.SINIF_LISTESI) }
                            )
                            TeacherHeroStatPill(
                                title = "Veli",
                                value = "$linkedStudentsCount/${students.size}",
                                detail = if (unlinkedStudentsCount > 0) " • ${unlinkedStudentsCount}B" else " ✓",
                                accentColor = Color(0xFF34D399),
                                modifier = Modifier.weight(1f),
                                onClick = { onSelectSubPage(DashboardSubPage.SINIF_LISTESI) }
                            )
                            TeacherHeroStatPill(
                                title = "İletişim",
                                value = if (unreadParentMessagesCount > 0) "$unreadParentMessagesCount Yeni" else "${announcements.size} Duyuru",
                                detail = if (unreadParentMessagesCount > 0) " Msj" else "",
                                accentColor = if (unreadParentMessagesCount > 0) BirizAmber else Color(0xFFC084FC),
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    if (unreadParentMessagesCount > 0) {
                                        onSelectSubPage(DashboardSubPage.ILETISIM_MESAJLAR)
                                    } else {
                                        onSelectSubPage(DashboardSubPage.ILETISIM_DUYURULAR)
                                    }
                                }
                            )
                        }

                        // Satır 4: Daraltılmış Sınıf Listesi + Öğrenci Ekle + Kompakt Saat (Zamanlayıcı) İkonu
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { onSelectSubPage(DashboardSubPage.SINIF_LISTESI) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BirizTurquoise,
                                    contentColor = BirizNavyDark
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .testTag("teacher_home_btn_class_list")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.People,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Sınıf Listesi (${students.size})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = onOpenAddStudentDialog,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.1.dp, Color.White.copy(alpha = 0.5f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color.White.copy(alpha = 0.12f),
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .testTag("teacher_home_btn_add_student")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Öğrenci Ekle",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Kompakt Zamanlayıcı (Saat Simgesi) Kısayol Butonu
                            Surface(
                                onClick = { onSelectSubPage(DashboardSubPage.ZAMANLAYICI) },
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF2563EB).copy(alpha = 0.45f),
                                border = BorderStroke(1.1.dp, Color(0xFF93C5FD).copy(alpha = 0.78f)),
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("teacher_bento_timer")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Timer,
                                        contentDescription = "Zamanlayıcı",
                                        tint = Color(0xFFE0F2FE),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- 1B. AKILLI SINIF ARAÇLARI: NÖBETÇİ ROTASYONU & SESSİZLİK BAROMETRESİ ---
        item {
            val activeDuties = dutyState.assignments.filter { it.studentId.isNotBlank() }
            val dutySubtitle = if (activeDuties.isNotEmpty()) {
                activeDuties.take(2).joinToString(" • ") { a ->
                    val shortName = a.studentName.trim().split(" ").firstOrNull().orEmpty()
                    "${a.roleEmoji} $shortName"
                }
            } else {
                "Haftalık adil görev rotasyonu"
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 1) Sınıf Nöbetçisi & Görevli Rotasyonu
                val dutyAccent = Color(0xFF7C3AED)
                DistinctTeacherCard(
                    accentColor = dutyAccent,
                    isDark = isDarkTheme,
                    onClick = { showDutyRotationDialog = true },
                    testTag = "teacher_home_duty_rotation_card",
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = dutyAccent.copy(alpha = if (isDarkTheme) 0.28f else 0.14f),
                            border = BorderStroke(1.dp, dutyAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = "🏅", fontSize = 15.sp)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sınıf Nöbetçileri",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = dutySubtitle,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 2) Sınıf Sessizlik Barometresi
                val isBarometerActive = barometerState.isListening
                val silenceAccent = if (isBarometerActive) Color(0xFF10B981) else Color(0xFF059669)
                val barometerSubtitle = if (isBarometerActive) {
                    val m = barometerState.calmSeconds / 60
                    val s = barometerState.calmSeconds % 60
                    "🎙️ Ölçüyor • ${String.format("%02d:%02d", m, s)}"
                } else if (!connectedBoardSessionCode.isNullOrBlank()) {
                    "Tahtaya yansıt • +${barometerState.rewardStarCount} ⭐"
                } else {
                    "Odak ölçer • +${barometerState.rewardStarCount} ⭐"
                }
                DistinctTeacherCard(
                    accentColor = silenceAccent,
                    isDark = isDarkTheme,
                    onClick = { showSilenceBarometerDialog = true },
                    testTag = "teacher_home_silence_barometer_card",
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = silenceAccent.copy(alpha = if (isDarkTheme) 0.28f else 0.14f),
                            border = BorderStroke(1.dp, silenceAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.size(30.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (isBarometerActive) barometerState.currentZone.emoji else "🌿",
                                    fontSize = 15.sp
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sessizlik Barometresi",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = barometerSubtitle,
                                fontSize = 10.5.sp,
                                fontWeight = if (isBarometerActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (isBarometerActive) silenceAccent else if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // --- 2. KOMPAKT GÜNÜN DERS PROGRAMI KARTI ---
        item {
            val scheduleAccent = Color(0xFF0284C7)
            DistinctTeacherCard(
                accentColor = scheduleAccent,
                isDark = isDarkTheme,
                onClick = { onSelectSubPage(DashboardSubPage.DERS_PROGRAMI) },
                testTag = "teacher_home_schedule_card",
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = scheduleAccent.copy(alpha = if (isDarkTheme) 0.25f else 0.14f),
                            border = BorderStroke(1.dp, scheduleAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = "📅", fontSize = 14.sp)
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Günün Ders Programı",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$todayTitle • ${effectiveTodaySchedule.firstLessonStartTime} (${effectiveTodaySchedule.dailyLessonCount} Ders)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = scheduleAccent.copy(alpha = if (isDarkTheme) 0.28f else 0.14f)
                    ) {
                        Text(
                            text = "Program →",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color(0xFF7DD3FC) else scheduleAccent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (todayLessons.isEmpty()) {
                    Text(
                        text = "Bugün için henüz ders tanımlanmamış. Dokunarak düzenleyin.",
                        fontSize = 11.sp,
                        color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
                    )
                } else {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        todayLessons.forEach { lesson ->
                            val (bgHex, _) = ScheduleHelper.getColorsForTheme(lesson.colorTheme)
                            val pillColor = try {
                                Color(android.graphics.Color.parseColor(bgHex))
                            } catch (_: Exception) {
                                BirizNavyPrimary
                            }
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = pillColor.copy(alpha = if (isDarkTheme) 0.28f else 0.14f),
                                border = BorderStroke(0.9.dp, pillColor.copy(alpha = 0.55f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = pillColor,
                                        modifier = Modifier.size(14.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "${lesson.lessonIndex}",
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = lesson.subjectName,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkTheme) Color.White else BirizNavyPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- 3. YANYANA: GÜNÜN SORULARI & ŞANSLI ÖĞRENCİ ---
        item {
            val quizAccent = Color(0xFF4F46E5)
            val luckyAccent = Color(0xFF059669)
            val activeQuiz = todayActiveQuizzes.firstOrNull()
            val totalQuestionsToday = todayActiveQuizzes.sumOf { it.questions.size }
            val studentTotal = students.size
            val solveRatio = if (studentTotal > 0) {
                (todayQuizSolvedCount.toFloat() / studentTotal.toFloat()).coerceIn(0f, 1f)
            } else 0f

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                // Sol Kart: Günün Soruları
                DistinctTeacherCard(
                    accentColor = quizAccent,
                    isDark = isDarkTheme,
                    onClick = { onSelectSubPage(DashboardSubPage.GUNUN_SORULARI) },
                    testTag = "teacher_home_daily_quiz_card",
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 7.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = quizAccent.copy(alpha = if (isDarkTheme) 0.28f else 0.14f),
                            border = BorderStroke(1.dp, quizAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.size(26.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = "🌟", fontSize = 13.5.sp)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (activeQuiz != null) {
                                Color(0xFF10B981).copy(alpha = if (isDarkTheme) 0.25f else 0.16f)
                            } else {
                                quizAccent.copy(alpha = if (isDarkTheme) 0.28f else 0.14f)
                            }
                        ) {
                            Text(
                                text = if (activeQuiz != null) "● Yayında" else "Hazırla →",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (activeQuiz != null) {
                                    if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857)
                                } else {
                                    if (isDarkTheme) Color(0xFFA5B4FC) else quizAccent
                                },
                                modifier = Modifier.padding(horizontal = 5.5.dp, vertical = 1.5.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Günün Soruları",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isDarkTheme) Color.White else BirizNavyPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = when {
                            activeQuiz != null -> "$totalQuestionsToday Soru • $todayQuizSolvedCount/$studentTotal Çözdü"
                            scheduledQuizCount > 0 -> "$scheduledQuizCount Planlı Soru"
                            else -> "Soru hazırla / tara"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDarkTheme) BirizDarkTextSecondary else Color(0xFF475569),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (activeQuiz != null && studentTotal > 0) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            LinearProgressIndicator(
                                progress = { solveRatio },
                                color = Color(0xFF10B981),
                                trackColor = if (isDarkTheme) Color(0x33FFFFFF) else quizAccent.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.5.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                            Text(
                                text = "%${(solveRatio * 100).toInt()}",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857)
                            )
                        }
                    }
                }

                // Sağ Kart: Şanslı Öğrenci
                DistinctTeacherCard(
                    accentColor = luckyAccent,
                    isDark = isDarkTheme,
                    onClick = { onSelectSubPage(DashboardSubPage.SANSLI_OGRENCI) },
                    testTag = "teacher_bento_lucky_student",
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 7.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = luckyAccent.copy(alpha = if (isDarkTheme) 0.28f else 0.14f),
                            border = BorderStroke(1.dp, luckyAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.size(26.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = "🎯", fontSize = 13.5.sp)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = luckyAccent.copy(alpha = if (isDarkTheme) 0.28f else 0.14f)
                        ) {
                            Text(
                                text = "Kura →",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkTheme) Color(0xFF6EE7B7) else luckyAccent,
                                modifier = Modifier.padding(horizontal = 5.5.dp, vertical = 1.5.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Şanslı Öğrenci",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        color = if (isDarkTheme) Color.White else BirizNavyPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = "Adil Kura Çek",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDarkTheme) BirizDarkTextSecondary else Color(0xFF475569),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // --- 3b. SÜRPRİZ HEDİYE & PAYLAŞIM ETKİNLİĞİ HIZLI KARTI ---
        item {
            val giftAccent = Color(0xFFD97706)
            DistinctTeacherCard(
                accentColor = giftAccent,
                isDark = isDarkTheme,
                onClick = { onSelectSubPage(DashboardSubPage.SURPRIZ_HEDIYE) },
                testTag = "teacher_home_gift_event_card",
                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = giftAccent.copy(alpha = if (isDarkTheme) 0.28f else 0.14f),
                        border = BorderStroke(1.dp, giftAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = "🎁", fontSize = 17.sp)
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Sürpriz Hediye & Paylaşım",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isDarkTheme) Color.White else BirizNavyPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Yılbaşı, bayram ve özel gün kutuları • Canlı takip",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDarkTheme) BirizDarkTextSecondary else Color(0xFF475569),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = giftAccent.copy(alpha = if (isDarkTheme) 0.28f else 0.15f)
                    ) {
                        Text(
                            text = "Yönet →",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // --- 4. SINIF & DERS YÖNETİM MODÜLLERİ (2x3 KOMPAKT BENTO KUTULARI) ---
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TeacherSectionHeader(
                    title = "SINIF & DERS MODÜLLERİ",
                    isDark = isDarkTheme
                )

                // 1. Satır: Sınıf Listesi & Oturma Planı
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val classSubtitle = if (students.isEmpty()) {
                        "Henüz öğrenci yok"
                    } else {
                        "${students.size} Öğrenci • $linkedStudentsCount Veli"
                    }
                    TeacherModuleBentoTile(
                        emoji = "👥",
                        title = "Sınıf Listesi",
                        subtitle = classSubtitle,
                        badgeText = if (activeOnlineParentsCount > 0) "● $activeOnlineParentsCount Aktif" else "Aç →",
                        accentColor = Color(0xFF0284C7),
                        isDark = isDarkTheme,
                        onClick = { onSelectSubPage(DashboardSubPage.SINIF_LISTESI) },
                        modifier = Modifier.weight(1f),
                        testTag = "teacher_bento_class_list"
                    )

                    val seatedCount = seatingPlanState.assignments.size
                    TeacherModuleBentoTile(
                        emoji = "🪑",
                        title = "Oturma Planı",
                        subtitle = "$seatedCount / ${students.size} Yerleşti",
                        badgeText = "Planla →",
                        accentColor = Color(0xFF0D9488),
                        isDark = isDarkTheme,
                        onClick = { onSelectSubPage(DashboardSubPage.OTURMA_PLANI) },
                        modifier = Modifier.weight(1f),
                        testTag = "teacher_bento_seating_plan"
                    )
                }

                // 2. Satır: Yıldızlar Sınıfı & Sınıf Kitaplığı
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    TeacherModuleBentoTile(
                        emoji = "⭐",
                        title = "Yıldızlar Sınıfı",
                        subtitle = "$totalClassStars Toplam Yıldız ★",
                        badgeText = "Ödül →",
                        accentColor = Color(0xFFD97706),
                        isDark = isDarkTheme,
                        onClick = { onSelectSubPage(DashboardSubPage.YILDIZLAR_SINIFI) },
                        modifier = Modifier.weight(1f),
                        testTag = "teacher_bento_stars"
                    )

                    val activeLoansCount = classBooks.count { it.activeAssignments.isNotEmpty() }
                    TeacherModuleBentoTile(
                        emoji = "📚",
                        title = "Sınıf Kitaplığı",
                        subtitle = "${classBooks.size} Kitap • $readingRecordsCount Okuma",
                        badgeText = if (activeLoansCount > 0) "$activeLoansCount Okunuyor" else "Aç →",
                        accentColor = Color(0xFF7C3AED),
                        isDark = isDarkTheme,
                        onClick = { onSelectSubPage(DashboardSubPage.KITAPLIK_LISTE) },
                        modifier = Modifier.weight(1f),
                        testTag = "teacher_bento_library"
                    )
                }

                // 3. Satır: Grup Oluşturma & Turnuvalar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    TeacherModuleBentoTile(
                        emoji = "🎲",
                        title = "Grup Oluşturma",
                        subtitle = if (groupMakerState.groups.isNotEmpty()) {
                            "${groupMakerState.groups.size} Çalışma Grubu"
                        } else {
                            "Dengeli Takım Kur"
                        },
                        badgeText = "Gruplar →",
                        accentColor = Color(0xFFEA580C),
                        isDark = isDarkTheme,
                        onClick = { onSelectSubPage(DashboardSubPage.GRUP_OLUSTURMA) },
                        modifier = Modifier.weight(1f),
                        testTag = "teacher_bento_groups"
                    )

                    TeacherModuleBentoTile(
                        emoji = "🏆",
                        title = "Turnuvalar",
                        subtitle = activeTournament?.name ?: "${classTournaments.size} Turnuva Kaydı",
                        badgeText = "Fikstür →",
                        accentColor = Color(0xFFE11D48),
                        isDark = isDarkTheme,
                        onClick = { onSelectSubPage(DashboardSubPage.TURNUVA_DEVAM_EDENLER) },
                        modifier = Modifier.weight(1f),
                        testTag = "teacher_bento_tournaments"
                    )
                }
            }
        }

        // --- 5. KOMPAKT VELİ İLETİŞİM & DUYURU MERKEZİ KARTI ---
        item {
            val commAccent = Color(0xFFDB2777)
            DistinctTeacherCard(
                accentColor = commAccent,
                isDark = isDarkTheme,
                testTag = "teacher_home_communication_card",
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = commAccent.copy(alpha = if (isDarkTheme) 0.26f else 0.14f),
                            border = BorderStroke(1.dp, commAccent.copy(alpha = 0.45f)),
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = "💬", fontSize = 14.sp)
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Veli İletişim & Duyurular",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                            )
                            Text(
                                text = "${announcements.size} Duyuru • $unreadParentMessagesCount Okunmamış Mesaj",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                            )
                        }
                    }

                    if (unreadParentMessagesCount > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(7.dp),
                            color = BirizAmber
                        ) {
                            Text(
                                text = "$unreadParentMessagesCount Yeni",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                val latestAnnouncement = announcements.firstOrNull()
                if (latestAnnouncement != null) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isDarkTheme) Color(0x450F172A) else Color.White.copy(alpha = 0.85f),
                        border = BorderStroke(0.9.dp, if (isDarkTheme) BirizDarkCardBorder else commAccent.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectSubPage(DashboardSubPage.ILETISIM_DUYURULAR) }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "📢 ${latestAnnouncement.title}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isDarkTheme) Color.White else BirizNavyPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${latestAnnouncement.readReceipts.size} Okundu",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF10B981)
                                )
                            }
                            Text(
                                text = latestAnnouncement.content,
                                fontSize = 11.sp,
                                color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Button(
                        onClick = { onSelectSubPage(DashboardSubPage.ILETISIM_DUYURULAR) },
                        shape = RoundedCornerShape(9.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                            contentColor = if (isDarkTheme) BirizNavyDark else Color.White
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Campaign,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Duyurular (${announcements.size})",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = { onSelectSubPage(DashboardSubPage.ILETISIM_MESAJLAR) },
                        shape = RoundedCornerShape(9.dp),
                        border = BorderStroke(
                            1.1.dp,
                            if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChatBubble,
                            contentDescription = null,
                            tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Veli Mesajları",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                        )
                    }
                }
            }
        }
    }

    if (showDutyRotationDialog) {
        ClassroomDutyRotationDialog(
            classRoom = classRoom,
            students = students,
            isDarkTheme = isDarkTheme,
            isSmartBoardConnected = !connectedBoardSessionCode.isNullOrBlank(),
            onDutyStateChanged = { updated ->
                dutyState = updated
                SmartBoardHelper.triggerDeltaRefresh(context, classId, students)
            },
            onDismiss = { showDutyRotationDialog = false }
        )
    }

    if (showSilenceBarometerDialog) {
        SilenceBarometerDialog(
            classRoom = classRoom,
            students = students,
            isDarkTheme = isDarkTheme,
            connectedBoardSessionCode = connectedBoardSessionCode,
            onAwardWholeClassResponsibilityStar = { calmMinutes, rewardStars, selectedStudents ->
                if (selectedStudents.isNotEmpty()) {
                    val safeStars = rewardStars.coerceIn(1, 50)
                    val sorumluluk = StarCategory.findById("sorumluluk")
                    val now = System.currentTimeMillis()
                    val records = selectedStudents.map { student ->
                        StarRewardRecord(
                            id = "star_silence_${UUID.randomUUID().toString().take(8)}",
                            classId = classId,
                            studentId = student.id,
                            studentName = student.fullName,
                            studentNumber = student.studentNumber,
                            categoryId = sorumluluk.id,
                            categoryName = sorumluluk.name,
                            starCount = safeStars,
                            note = "Sessizlik Barometresi ($calmMinutes dk odaklanma • +$safeStars ⭐)",
                            timestamp = now
                        )
                    }
                    allClassStars = StarRewardPersistenceHelper.addStarRecords(context, classId, records)
                    starTotalsSummary = StarRewardPersistenceHelper.loadClassStarTotalsSummary(context, classId)
                    SmartBoardHelper.triggerDeltaRefresh(context, classId, students)
                    val msg = if (selectedStudents.size == students.size) {
                        "⭐ Tüm sınıfa (${selectedStudents.size} öğrenci) +$safeStars Sorumluluk Yıldızı verildi!"
                    } else {
                        "⭐ Seçilen ${selectedStudents.size} / ${students.size} öğrenciye +$safeStars Sorumluluk Yıldızı verildi!"
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
            },
            onDismiss = { showSilenceBarometerDialog = false }
        )
    }
}

@Composable
private fun TeacherSectionHeader(
    title: String,
    isDark: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 2.dp, top = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(11.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (isDark) BirizTurquoise else BirizNavyPrimary)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = title,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
            color = if (isDark) BirizTurquoise else BirizNavyPrimary
        )
    }
}

@Composable
private fun DistinctTeacherCard(
    accentColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(13.dp)
    val cardBrush = if (isDark) {
        Brush.linearGradient(
            listOf(
                Color(0xFF132240),
                lerp(Color(0xFF132240), accentColor, 0.16f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White,
                lerp(Color.White, accentColor, 0.08f)
            )
        )
    }
    val borderColor = if (isDark) {
        accentColor.copy(alpha = 0.50f)
    } else {
        accentColor.copy(alpha = 0.34f)
    }

    val taggedModifier = if (testTag != null) modifier.testTag(testTag) else modifier

    Surface(
        modifier = taggedModifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        shape = shape,
        color = if (isDark) Color(0xFF132240) else Color.White,
        shadowElevation = if (isDark) 0.dp else 3.dp,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBrush)
        ) {
            // Üstte ince vurgulu renk şeridi — her kartı anında birbirinden ayırır
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(accentColor.copy(alpha = if (isDark) 0.88f else 0.82f))
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(contentPadding)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun TeacherHeroStatPill(
    title: String,
    value: String,
    detail: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = Color.White.copy(alpha = 0.11f),
        border = BorderStroke(0.9.dp, accentColor.copy(alpha = 0.50f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.5.dp)
        ) {
            Text(
                text = title,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.80f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentColor
                        )
                    ) {
                        append(value)
                    }
                    if (detail.isNotEmpty()) {
                        withStyle(
                            SpanStyle(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        ) {
                            append(detail)
                        }
                    }
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TeacherModuleBentoTile(
    emoji: String,
    title: String,
    subtitle: String,
    badgeText: String,
    accentColor: Color,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val shape = RoundedCornerShape(13.dp)
    val tileBrush = if (isDark) {
        Brush.linearGradient(
            listOf(
                Color(0xFF132240),
                lerp(Color(0xFF132240), accentColor, 0.18f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White,
                lerp(Color.White, accentColor, 0.10f)
            )
        )
    }
    val borderColor = if (isDark) {
        accentColor.copy(alpha = 0.52f)
    } else {
        accentColor.copy(alpha = 0.36f)
    }

    val taggedModifier = if (testTag != null) modifier.testTag(testTag) else modifier

    Surface(
        modifier = taggedModifier
            .clip(shape)
            .clickable { onClick() },
        shape = shape,
        color = if (isDark) Color(0xFF132240) else Color.White,
        shadowElevation = if (isDark) 0.dp else 2.5.dp,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(tileBrush)
        ) {
            // Her modül kartını görsel olarak ayıran renkli üst şerit
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(accentColor.copy(alpha = if (isDark) 0.90f else 0.85f))
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 9.dp, vertical = 7.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = if (isDark) 0.28f else 0.14f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                        modifier = Modifier.size(26.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = emoji, fontSize = 13.5.sp)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accentColor.copy(alpha = if (isDark) 0.28f else 0.14f)
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) Color.White else accentColor,
                            modifier = Modifier.padding(horizontal = 5.5.dp, vertical = 1.5.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    color = if (isDark) Color.White else BirizNavyPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(1.dp))

                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDark) BirizDarkTextSecondary else Color(0xFF475569),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
