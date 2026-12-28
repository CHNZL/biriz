package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Announcement
import com.example.data.model.BirthdayGiftClaim
import com.example.data.model.BirthdayGiftEntry
import com.example.data.model.BirthdayGiftScheduleConfig
import com.example.data.model.BirthdayPeerGiftRecord
import com.example.data.model.Book
import com.example.data.model.ChatMessage
import com.example.data.model.ClassRoom
import com.example.data.model.DailyQuiz
import com.example.data.model.DailyQuizSubmission
import com.example.data.model.GiftEventClaim
import com.example.data.model.GiftEventConfig
import com.example.data.model.GiftEventEngine
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalLongitudinalAnalyticsEngine
import com.example.data.model.OpticalStudentScanResult
import com.example.data.model.ReadingRecord
import com.example.data.model.ScheduleConfig
import com.example.data.model.ScheduleLesson
import com.example.data.model.StarRewardRecord
import com.example.data.model.Student
import com.example.data.model.Tournament
import com.example.data.model.TournamentMatch
import com.example.data.model.TournamentStatus
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyLight
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.ui.theme.birizAtmosphericBackground
import com.example.ui.theme.birizTimeGreeting
import com.example.ui.theme.birizTintedCardBrush
import com.example.ui.theme.birizVibrantIconBrush
import com.example.util.CommunicationBadgeHelper
import com.example.util.DailyQuizAnalyticsHelper
import com.example.util.ScheduleHelper
import com.example.util.TournamentOutcomeHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// =========================================================================
// VELİ PORTALI ANA SAYFASI — ÖĞRENCİ DİJİTAL KİMLİK & CANLI GÜNLÜK AKIŞ
// =========================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentDashboardHomeView(
    student: Student,
    linkedStudents: List<Student>,
    classRoom: ClassRoom?,
    totalStars: Int,
    lastStarRecord: StarRewardRecord?,
    scheduleConfig: ScheduleConfig = ScheduleConfig(),
    todayLessons: List<ScheduleLesson>,
    studentSeatDesc: String,
    readingRecords: List<ReadingRecord>,
    totalBooksReadCount: Int = readingRecords.size,
    classBooks: List<Book> = emptyList(),
    activeTournament: Tournament?,
    activeTournamentMatches: List<TournamentMatch> = emptyList(),
    allStudents: List<Student> = emptyList(),
    lastAnnouncement: Announcement?,
    unreadAnnouncementsCount: Int = 0,
    unreadChatMessagesCount: Int = 0,
    lastChatMessage: ChatMessage?,
    dailyQuizzes: List<DailyQuiz> = emptyList(),
    dailyQuizSubmissions: List<DailyQuizSubmission> = emptyList(),
    publishedOpticalExams: List<OpticalExamDefinition> = emptyList(),
    opticalStudentResultsByExamId: Map<String, OpticalStudentScanResult> = emptyMap(),
    giftEventConfig: GiftEventConfig? = null,
    giftEventClaim: GiftEventClaim? = null,
    birthdayGiftConfig: BirthdayGiftScheduleConfig? = null,
    birthdayGiftEntry: BirthdayGiftEntry? = null,
    birthdayGiftClaim: BirthdayGiftClaim? = null,
    sentBirthdayPeerGifts: List<BirthdayPeerGiftRecord> = emptyList(),
    badgeConfig: com.example.util.StudentMilestoneBadgesHelper.ClassBadgeConfig =
        com.example.util.StudentMilestoneBadgesHelper.ClassBadgeConfig.DEFAULT,
    isDarkTheme: Boolean,
    onSelectActiveStudent: (String) -> Unit,
    onOpenLinkCodeDialog: () -> Unit,
    onUnlinkStudent: (Student) -> Unit,
    onNavigate: (ParentPortalTab) -> Unit,
    onOpenDailyQuiz: (Int) -> Unit = { onNavigate(ParentPortalTab.DAILY_QUIZ) },
    onOpenGiftEvent: () -> Unit = { onNavigate(ParentPortalTab.GIFT_EVENT) },
    onOpenBirthdayGift: () -> Unit = { onNavigate(ParentPortalTab.BIRTHDAY_GIFT) },
    onOpenSendBirthdayPeerGift: (BirthdayGiftEntry, Student) -> Unit = { _, _ -> },
    onNavigateToCommunication: (Boolean) -> Unit = { onNavigate(ParentPortalTab.COMMUNICATION) }
) {
    val isGirl = student.gender.equals("Kız", ignoreCase = true)

    val currentlyReadingBook = remember(classBooks, student.id) {
        classBooks.firstOrNull { book ->
            book.activeAssignments.any { it.studentId == student.id } || book.currentStudentId == student.id
        }
    }

    // Günün Yıldızlı Soruları & Birikimli Başarı Analizi
    val todayKey = DailyQuizAnalyticsHelper.todayDateKey()
    val activeTodayQuizzes = remember(dailyQuizzes, todayKey) {
        DailyQuizAnalyticsHelper.findActiveTodayQuizzes(dailyQuizzes, todayKey)
    }
    val studentSubs = remember(dailyQuizSubmissions, student.id) {
        dailyQuizSubmissions.filter { it.studentId == student.id }
    }
    val solvedQuizIds = remember(studentSubs) { studentSubs.map { it.quizId }.toSet() }
    val unsolvedToday = remember(activeTodayQuizzes, solvedQuizIds) {
        activeTodayQuizzes.filterNot { it.id in solvedQuizIds }
    }
    val masterySummary = remember(student, studentSubs) {
        DailyQuizAnalyticsHelper.computeStudentMastery(
            student = student,
            allSubmissions = studentSubs
        )
    }
    val hasUnsolvedQuiz = unsolvedToday.isNotEmpty()
    val hasSolvedTodayQuiz = activeTodayQuizzes.isNotEmpty() && !hasUnsolvedQuiz

    // Yayınlanmış Optik Sınavlar Genel Başarı Özeti (yalnızca öğretmenin yayınladığı sınavlar, 0 ek okuma)
    val opticalLongitudinalReport = remember(
        student.id,
        student.fullName,
        student.studentNumber,
        publishedOpticalExams,
        opticalStudentResultsByExamId
    ) {
        OpticalLongitudinalAnalyticsEngine.buildStudentLongitudinalReport(
            studentId = student.id,
            studentName = student.fullName,
            studentNumber = student.studentNumber,
            exams = publishedOpticalExams,
            studentResultsByExamId = opticalStudentResultsByExamId
        )
    }

    // Gün / Hafta sonu akıllı başlığı (Hafta sonu Pazartesi çanta hazırlığı gösterir)
    val dayOfWeek = remember { Calendar.getInstance().get(Calendar.DAY_OF_WEEK) }
    val isWeekend = dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY
    val scheduleDayCode = remember(dayOfWeek) {
        when (dayOfWeek) {
            Calendar.MONDAY -> "PZT"
            Calendar.TUESDAY -> "SAL"
            Calendar.WEDNESDAY -> "ÇAR"
            Calendar.THURSDAY -> "PER"
            Calendar.FRIDAY -> "CUM"
            else -> "PZT"
        }
    }
    val effectiveDaySchedule = remember(scheduleConfig, scheduleDayCode) {
        scheduleConfig.effectiveForDay(scheduleDayCode)
    }
    val visibleTodayLessons = remember(todayLessons, effectiveDaySchedule.dailyLessonCount) {
        todayLessons.filter { it.lessonIndex <= effectiveDaySchedule.dailyLessonCount }
    }
    val scheduleDayTitle = remember(dayOfWeek) {
        when (dayOfWeek) {
            Calendar.MONDAY -> "Pazartesi"
            Calendar.TUESDAY -> "Salı"
            Calendar.WEDNESDAY -> "Çarşamba"
            Calendar.THURSDAY -> "Perşembe"
            Calendar.FRIDAY -> "Cuma"
            else -> "Pazartesi"
        }
    }

    // Turnuva durumu değerlendirmesi
    val tournamentOutcome = remember(activeTournament, activeTournamentMatches, allStudents, student.id) {
        if (activeTournament != null && (activeTournamentMatches.isNotEmpty() || activeTournament.status == TournamentStatus.TAMAMLANDI)) {
            TournamentOutcomeHelper.evaluateChildTournamentOutcome(
                tournament = activeTournament,
                matches = activeTournamentMatches,
                students = allStudents,
                childId = student.id
            )
        } else null
    }

    var showStudentMenu by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .birizAtmosphericBackground(isDarkTheme),
        contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 7.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        // =========================================================================
        // 1. PREMIUM ÖĞRENCİ DİJİTAL KİMLİK & CANLI ÖZET HERO KARTI
        // =========================================================================
        item {
            val heroShape = RoundedCornerShape(20.dp)
            Surface(
                shape = heroShape,
                color = Color.Transparent,
                shadowElevation = if (isDarkTheme) 0.dp else 8.dp,
                border = BorderStroke(
                    1.dp,
                    if (isDarkTheme) BirizTurquoise.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.24f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("parent_home_hero_card")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CommDesignTokens.heroGradient(isDarkTheme))
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.08f),
                                radius = size.height * 0.85f,
                                center = Offset(size.width * 0.94f, size.height * 0.10f)
                            )
                            drawCircle(
                                color = BirizAmber.copy(alpha = 0.11f),
                                radius = size.height * 0.55f,
                                center = Offset(size.width * 0.06f, size.height * 1.05f)
                            )
                        }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // ÜST SATIR: Avatar + Öğrenci Kimliği & Değiştirici + Kardeş Ekle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Çift halkalı parlak öğrenci avatarı
                            val avatarRingColor = if (isGirl) Color(0xFFF472B6) else Color(0xFF38BDF8)
                            Surface(
                                shape = CircleShape,
                                color = avatarRingColor.copy(alpha = 0.22f),
                                border = BorderStroke(1.6.dp, avatarRingColor.copy(alpha = 0.85f)),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(3.dp)
                                        .clip(CircleShape)
                                        .background(if (isGirl) Color(0xFFFCE7F3) else Color(0xFFE0F2FE)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isGirl) "👧" else "👦",
                                        fontSize = 24.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            // Orta: Sınıf/No Rozeti + Öğretmen + Tıklanabilir Öğrenci Adı Menüsü
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(7.dp),
                                        color = BirizTurquoise.copy(alpha = 0.24f),
                                        border = BorderStroke(0.9.dp, BirizTurquoise.copy(alpha = 0.70f))
                                    ) {
                                        val classTag = classRoom?.let { "${it.gradeLevel}/${it.section}" } ?: "Sınıf"
                                        Text(
                                            text = "$classTag • NO ${student.studentNumber}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF5EEAD4),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                        )
                                    }
                                    val parentGreeting = birizTimeGreeting(isTeacher = false)
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color(0xFFF59E0B).copy(alpha = 0.22f),
                                        border = BorderStroke(0.8.dp, Color(0xFFFDE68A).copy(alpha = 0.42f))
                                    ) {
                                        Text(
                                            text = "${parentGreeting.emoji} ${parentGreeting.title}",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFFFEF3C7),
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                        )
                                    }
                                    val teacherLabel = classRoom?.teacherName?.takeIf { it.isNotBlank() }
                                    if (teacherLabel != null) {
                                        Text(
                                            text = teacherLabel,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White.copy(alpha = 0.78f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Box {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable { showStudentMenu = true }
                                            .padding(vertical = 2.dp)
                                            .testTag("parent_hero_student_switcher")
                                    ) {
                                        Text(
                                            text = student.fullName,
                                            fontSize = 17.5.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .weight(1f, fill = false)
                                                .testTag("parent_hero_student_name")
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        if (linkedStudents.size > 1) {
                                            Surface(
                                                shape = RoundedCornerShape(7.dp),
                                                color = Color.White.copy(alpha = 0.16f),
                                                border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.35f))
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "${linkedStudents.size} Kardeş",
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = Color(0xFF99F6E4)
                                                    )
                                                    Icon(
                                                        imageVector = Icons.Default.KeyboardArrowDown,
                                                        contentDescription = "Öğrenci Değiştir",
                                                        tint = Color(0xFF99F6E4),
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                }
                                            }
                                        } else {
                                            Surface(
                                                shape = CircleShape,
                                                color = Color.White.copy(alpha = 0.14f),
                                                modifier = Modifier.size(20.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Default.KeyboardArrowDown,
                                                        contentDescription = "Öğrenci İşlemleri",
                                                        tint = Color.White.copy(alpha = 0.85f),
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = showStudentMenu,
                                        onDismissRequest = { showStudentMenu = false }
                                    ) {
                                        linkedStudents.forEach { linkedStudent ->
                                            val isSelected = linkedStudent.id == student.id
                                            DropdownMenuItem(
                                                leadingIcon = {
                                                    Text(
                                                        text = if (linkedStudent.gender.equals("Kız", ignoreCase = true)) "👧" else "👦",
                                                        fontSize = 18.sp
                                                    )
                                                },
                                                text = {
                                                    Column {
                                                        Text(
                                                            text = linkedStudent.fullName,
                                                            fontSize = 13.5.sp,
                                                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold
                                                        )
                                                        Text(
                                                            text = "No: ${linkedStudent.studentNumber}",
                                                            fontSize = 11.sp,
                                                            color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                                                        )
                                                    }
                                                },
                                                trailingIcon = {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        if (isSelected) {
                                                            Icon(
                                                                imageVector = Icons.Default.CheckCircle,
                                                                contentDescription = "Seçili Öğrenci",
                                                                tint = BirizTurquoise,
                                                                modifier = Modifier.size(18.dp)
                                                            )
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                showStudentMenu = false
                                                                onUnlinkStudent(linkedStudent)
                                                            },
                                                            modifier = Modifier.testTag("chip_unlink_${linkedStudent.id}")
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Default.Close,
                                                                contentDescription = "Öğrenci Bağlantısını Kaldır",
                                                                tint = CommDesignTokens.Rose,
                                                                modifier = Modifier.size(17.dp)
                                                            )
                                                        }
                                                    }
                                                },
                                                onClick = {
                                                    onSelectActiveStudent(linkedStudent.id)
                                                    showStudentMenu = false
                                                }
                                            )
                                        }
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = Icons.Default.PersonAdd,
                                                    contentDescription = null,
                                                    tint = BirizTurquoise
                                                )
                                            },
                                            text = {
                                                Text(
                                                    text = "Kardeş / Öğrenci Ekle",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 13.sp
                                                )
                                            },
                                            onClick = {
                                                showStudentMenu = false
                                                onOpenLinkCodeDialog()
                                            }
                                        )
                                    }
                                }

                                val schoolName = classRoom?.schoolName?.takeIf { it.isNotBlank() }
                                if (schoolName != null) {
                                    Text(
                                        text = schoolName,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color.White.copy(alpha = 0.68f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(6.dp))

                            // Sağ Üst: Kardeş / Öğrenci Ekle Cam Butonu (48.dp erişilebilir dokunma alanı)
                            CommIconActionButton(
                                icon = Icons.Default.PersonAdd,
                                contentDescription = "Kardeş Ekle",
                                onClick = onOpenLinkCodeDialog,
                                tint = Color(0xFF99F6E4),
                                containerColor = Color.White.copy(alpha = 0.14f),
                                borderColor = BirizTurquoise.copy(alpha = 0.55f),
                                visualSize = 38.dp,
                                iconSize = 19.dp,
                                modifier = Modifier.testTag("parent_hero_add_sibling_button")
                            )
                        }

                        // ALT BÖLÜM: 2x2 CANLI CAM İSTATİSTİK IZGARASI (Yıldız • Kitaplık / Günün Soruları • Optik Sınavlar)
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ParentHeroMetricPill(
                                    emoji = "⭐",
                                    label = "Yıldız",
                                    value = "$totalStars",
                                    subLabel = lastStarRecord?.let { "${if (it.starCount >= 0) "+${it.starCount}" else "${it.starCount}"} son" } ?: "Toplam",
                                    accentColor = Color(0xFFFDE047),
                                    testTag = "parent_hero_metric_stars",
                                    modifier = Modifier.weight(1f),
                                    onClick = { onNavigate(ParentPortalTab.STARS) }
                                )

                                ParentHeroMetricPill(
                                    emoji = if (currentlyReadingBook != null) "📖" else "📚",
                                    label = "Kitaplık",
                                    value = "$totalBooksReadCount",
                                    subLabel = if (currentlyReadingBook != null) "● Okuyor" else "Okunan",
                                    accentColor = if (currentlyReadingBook != null) Color(0xFFFDBA74) else Color(0xFFC4B5FD),
                                    testTag = "parent_hero_metric_reading",
                                    modifier = Modifier.weight(1f),
                                    onClick = { onNavigate(ParentPortalTab.READING) }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                when {
                                    hasUnsolvedQuiz -> {
                                        val qCount = unsolvedToday.sumOf { it.questions.size }
                                        ParentHeroMetricPill(
                                            emoji = "🌟",
                                            label = "Günün Soruları",
                                            value = "$qCount Soru",
                                            subLabel = "● Bekliyor",
                                            accentColor = Color(0xFFFACC15),
                                            testTag = "parent_hero_metric_daily_quiz",
                                            modifier = Modifier.weight(1f),
                                            onClick = { onOpenDailyQuiz(0) }
                                        )
                                    }
                                    masterySummary.totalQuestions > 0 -> {
                                        ParentHeroMetricPill(
                                            emoji = "🎯",
                                            label = "Günün Soruları",
                                            value = "%${masterySummary.accuracyPercent}",
                                            subLabel = "${masterySummary.correctCount}/${masterySummary.totalQuestions} D",
                                            accentColor = Color(0xFF6EE7B7),
                                            testTag = "parent_hero_metric_daily_quiz",
                                            modifier = Modifier.weight(1f),
                                            onClick = { onOpenDailyQuiz(1) }
                                        )
                                    }
                                    else -> {
                                        ParentHeroMetricPill(
                                            emoji = "🎯",
                                            label = "Günün Soruları",
                                            value = "—",
                                            subLabel = "Henüz yok",
                                            accentColor = Color(0xFF6EE7B7),
                                            testTag = "parent_hero_metric_daily_quiz",
                                            modifier = Modifier.weight(1f),
                                            onClick = { onOpenDailyQuiz(0) }
                                        )
                                    }
                                }

                                when {
                                    opticalLongitudinalReport.participatedExamCount > 0 -> {
                                        val avgScore = opticalLongitudinalReport.overallAvgScore100
                                        val scoreStr = if (avgScore >= 99.95) {
                                            "100"
                                        } else {
                                            OpticalExamAnalyticsEngine.formatDecimalTr(avgScore, 1)
                                        }
                                        ParentHeroMetricPill(
                                            emoji = "📊",
                                            label = "Optik Sınavlar",
                                            value = "$scoreStr Puan",
                                            subLabel = "${opticalLongitudinalReport.participatedExamCount} Sınav",
                                            accentColor = Color(0xFF7DD3FC),
                                            testTag = "parent_hero_metric_optical_exams",
                                            modifier = Modifier.weight(1f),
                                            onClick = { onNavigate(ParentPortalTab.EXAMS) }
                                        )
                                    }
                                    publishedOpticalExams.isNotEmpty() -> {
                                        ParentHeroMetricPill(
                                            emoji = "📊",
                                            label = "Optik Sınavlar",
                                            value = "${publishedOpticalExams.size} Sınav",
                                            subLabel = "Sonuç yok",
                                            accentColor = Color(0xFF7DD3FC),
                                            testTag = "parent_hero_metric_optical_exams",
                                            modifier = Modifier.weight(1f),
                                            onClick = { onNavigate(ParentPortalTab.EXAMS) }
                                        )
                                    }
                                    else -> {
                                        ParentHeroMetricPill(
                                            emoji = "📊",
                                            label = "Optik Sınavlar",
                                            value = "—",
                                            subLabel = "Henüz yok",
                                            accentColor = Color(0xFF7DD3FC),
                                            testTag = "parent_hero_metric_optical_exams",
                                            modifier = Modifier.weight(1f),
                                            onClick = { onNavigate(ParentPortalTab.EXAMS) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 1a-0. SÜRPRİZ DOĞUM GÜNÜ HEDİYESİ BANNERI (GÜNÜ GELMEDEN KESİNLİKLE GÖRÜNMEZ)
        // =========================================================================
        if (birthdayGiftEntry != null &&
            GiftEventEngine.isBirthdayGiftRevealedToday(birthdayGiftEntry) &&
            birthdayGiftClaim?.isOpened != true
        ) {
            item(key = "parent_birthday_gift_banner_${birthdayGiftEntry.scheduledDateYmd}_${student.id}") {
                ParentBirthdayGiftHomeBanner(
                    student = student,
                    entry = birthdayGiftEntry,
                    claim = birthdayGiftClaim,
                    onOpenBirthdayGift = onOpenBirthdayGift
                )
            }
        }

        // =========================================================================
        // 1a-1. DOĞUM GÜNÜ OLAN ARKADAŞLARA HEDİYE GÖNDERME KARTI (1 HAFTALIK PENCERE)
        // =========================================================================
        val activePeerBirthdays = GiftEventEngine.activePeerBirthdayEntriesForSender(birthdayGiftConfig, student.id)
        if (birthdayGiftConfig != null && activePeerBirthdays.isNotEmpty()) {
            item(key = "parent_birthday_peers_${student.id}_${activePeerBirthdays.size}") {
                ParentBirthdayPeersHomeCard(
                    senderStudent = student,
                    senderAvailableStars = totalStars,
                    birthdayConfig = birthdayGiftConfig,
                    allStudents = allStudents,
                    sentBirthdayPeerGifts = sentBirthdayPeerGifts,
                    isDarkTheme = isDarkTheme,
                    onSendGiftClick = onOpenSendBirthdayPeerGift
                )
            }
        }

        // =========================================================================
        // 1a. SÜRPRİZ HEDİYE & PAYLAŞIM ETKİNLİĞİ BANNERI (AKTİF VEYA GERİ SAYIMDA)
        // =========================================================================
        if (giftEventConfig != null && GiftEventEngine.isVisibleForStudent(giftEventConfig, student.id)) {
            item(key = "parent_gift_event_banner_${giftEventConfig.campaignId}_${student.id}") {
                ParentGiftEventHomeBanner(
                    config = giftEventConfig,
                    claim = giftEventClaim,
                    studentId = student.id,
                    onOpenGiftEvent = onOpenGiftEvent
                )
            }
        }

        // =========================================================================
        // 1b. OKUMA & BAŞARI DÖNÜM NOKTASI ROZETLERİ (ÖĞRETMEN AYARLI + ÖZEL ÖDÜLLER)
        // =========================================================================
        if (badgeConfig.showInParentPortal) {
            item(key = "parent_milestone_badges_${student.id}_${badgeConfig.updatedAt}") {
                val milestoneSummary = remember(totalBooksReadCount, totalStars, studentSubs, student.id, badgeConfig) {
                    com.example.util.StudentMilestoneBadgesHelper.computeMilestones(
                        completedBooksCount = totalBooksReadCount,
                        totalStars = totalStars,
                        quizSubmissions = studentSubs,
                        studentId = student.id,
                        config = badgeConfig
                    )
                }
                if (milestoneSummary.earnedBadges.isNotEmpty() || milestoneSummary.nextReadingGoal != null || milestoneSummary.nextStreakGoal != null) {
                ParentDistinctCard(
                    accentColor = Color(0xFFD97706),
                    isDark = isDarkTheme,
                    testTag = "parent_milestone_badges_card",
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = CommDesignTokens.Amber.copy(alpha = if (isDarkTheme) 0.24f else 0.14f),
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.EmojiEvents,
                                            contentDescription = null,
                                            tint = CommDesignTokens.Amber,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Başarı Rozetleri",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = CommDesignTokens.primaryText(isDarkTheme)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = CommDesignTokens.Amber.copy(alpha = if (isDarkTheme) 0.22f else 0.14f)
                            ) {
                                Text(
                                    text = "${milestoneSummary.earnedBadges.size} Rozet",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFFB45309),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        if (milestoneSummary.earnedBadges.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                milestoneSummary.earnedBadges.forEach { badge ->
                                    val accent = Color(badge.accentHex)
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = accent.copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
                                        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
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
                                                color = if (isDarkTheme) Color(0xFFCBD5E1) else Color(0xFF475569)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        val nextGoal = milestoneSummary.nextReadingGoal ?: milestoneSummary.nextStreakGoal
                        if (nextGoal != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${nextGoal.emoji} Sıradaki hedef: ${nextGoal.title}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF475569)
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
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
                }
            }
        }

        // =========================================================================
        // 2. GÜNÜN YILDIZLI SORULARI & BİRİKİMLİ GELİŞİM KARTI
        // =========================================================================
        item {
            val quizAccent = when {
                hasUnsolvedQuiz -> Color(0xFF2563EB)
                hasSolvedTodayQuiz -> CommDesignTokens.Emerald
                else -> Color(0xFF4F46E5)
            }

            if (hasUnsolvedQuiz) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Transparent,
                    shadowElevation = if (isDarkTheme) 2.dp else 7.dp,
                    border = BorderStroke(1.5.dp, Color(0xFFFDE047).copy(alpha = 0.85f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parent_home_daily_quiz_card")
                        .clickable { onOpenDailyQuiz(0) }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CommDesignTokens.royalGradient(isDarkTheme))
                            .drawBehind {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.10f),
                                    radius = size.height * 0.72f,
                                    center = Offset(size.width * 0.94f, size.height * 0.14f)
                                )
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFFFACC15).copy(alpha = 0.24f),
                                        border = BorderStroke(1.dp, Color(0xFFFDE047).copy(alpha = 0.7f)),
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Quiz,
                                                contentDescription = null,
                                                tint = Color(0xFFFDE047),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Günün Yıldızlı Soruları",
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val qCount = unsolvedToday.sumOf { it.questions.size }
                                        val maxStars = unsolvedToday.sumOf { it.maxEarnableStars }
                                        Text(
                                            text = "$qCount soru • Maks. +$maxStars ⭐",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White.copy(alpha = 0.90f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFFFACC15)
                                ) {
                                    Text(
                                        text = "YENİ",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF0F172A),
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onOpenDailyQuiz(0) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFFACC15),
                                        contentColor = Color(0xFF0F172A)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("parent_home_open_daily_quiz_button")
                                ) {
                                    Text(
                                        text = "Soruları Çöz ⭐",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = { onOpenDailyQuiz(1) },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.65f)),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color.White.copy(alpha = 0.14f),
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("parent_home_open_mastery_button")
                                ) {
                                    Text(
                                        text = if (masterySummary.totalQuestions > 0) {
                                            "Başarı (%${masterySummary.accuracyPercent})"
                                        } else {
                                            "Başarı Analizi"
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                ParentDistinctCard(
                    accentColor = quizAccent,
                    isDark = isDarkTheme,
                    onClick = { onOpenDailyQuiz(0) },
                    testTag = "parent_home_daily_quiz_card",
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(11.dp),
                                    color = quizAccent.copy(alpha = if (isDarkTheme) 0.24f else 0.13f),
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Quiz,
                                            contentDescription = null,
                                            tint = quizAccent,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Günün Yıldızlı Soruları",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Black,
                                        color = CommDesignTokens.primaryText(isDarkTheme),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = when {
                                            hasSolvedTodayQuiz -> "Bugünün görevleri tamamlandı"
                                            masterySummary.totalQuestions > 0 ->
                                                "Soru Başarısı: %${masterySummary.accuracyPercent} (${masterySummary.correctCount}/${masterySummary.totalQuestions})"
                                            else -> "Günlük sorular ve başarı grafiği"
                                        },
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = CommDesignTokens.secondaryText(isDarkTheme),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (hasSolvedTodayQuiz) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = CommDesignTokens.Emerald.copy(alpha = if (isDarkTheme) 0.28f else 0.14f)
                                ) {
                                    Text(
                                        text = "Tamamlandı",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        if (masterySummary.totalQuestions > 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LinearProgressIndicator(
                                    progress = { (masterySummary.accuracyPercent / 100f).coerceIn(0f, 1f) },
                                    color = quizAccent,
                                    trackColor = if (isDarkTheme) Color(0x28FFFFFF) else quizAccent.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                                Text(
                                    text = "%${masterySummary.accuracyPercent}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) Color(0xFF93C5FD) else quizAccent
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CommGradientActionButton(
                                text = if (hasSolvedTodayQuiz) "Cevapları Gör" else "Günün Soruları",
                                icon = Icons.Default.Quiz,
                                gradient = if (hasSolvedTodayQuiz) {
                                    CommDesignTokens.emeraldGradient(isDarkTheme)
                                } else {
                                    CommDesignTokens.royalGradient(isDarkTheme)
                                },
                                onClick = { onOpenDailyQuiz(0) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("parent_home_open_daily_quiz_button")
                            )

                            OutlinedButton(
                                onClick = { onOpenDailyQuiz(1) },
                                shape = RoundedCornerShape(13.dp),
                                border = BorderStroke(
                                    1.1.dp,
                                    quizAccent.copy(alpha = if (isDarkTheme) 0.65f else 0.45f)
                                ),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = if (isDarkTheme) Color.White else quizAccent
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("parent_home_open_mastery_button")
                            ) {
                                Text(
                                    text = if (masterySummary.totalQuestions > 0) {
                                        "Başarı (%${masterySummary.accuracyPercent})"
                                    } else {
                                        "Başarı Analizi"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 3. CANLI DERS PROGRAMI & ÇANTA HAZIRLIĞI ÖNİZLEME KARTI
        // =========================================================================
        item {
            val scheduleAccent = Color(0xFF0284C7)
            ParentDistinctCard(
                accentColor = scheduleAccent,
                isDark = isDarkTheme,
                onClick = { onNavigate(ParentPortalTab.SCHEDULE) },
                testTag = "parent_home_schedule_card",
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
                            shape = RoundedCornerShape(10.dp),
                            color = scheduleAccent.copy(alpha = if (isDarkTheme) 0.24f else 0.13f),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = scheduleAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isWeekend) "Pazartesi Çanta Hazırlığı" else "Bugünün Ders Programı",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isDarkTheme) Color.White else BirizNavyPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val dayOverrideDesc = ScheduleHelper.describeDayOverride(scheduleConfig, scheduleDayCode)
                            Text(
                                text = if (dayOverrideDesc != null) {
                                    "$scheduleDayTitle • ${effectiveDaySchedule.firstLessonStartTime} • $dayOverrideDesc"
                                } else {
                                    "$scheduleDayTitle • İlk Ders ${effectiveDaySchedule.firstLessonStartTime} (${visibleTodayLessons.size} Ders)"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkTheme) BirizDarkTextSecondary else Color(0xFF475569),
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
                            text = "Haftalık →",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color(0xFF7DD3FC) else scheduleAccent,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (visibleTodayLessons.isEmpty()) {
                    Text(
                        text = "Bugün için henüz ders programı tanımlanmamış.",
                        fontSize = 11.sp,
                        color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted
                    )
                } else {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        visibleTodayLessons.forEach { lesson ->
                            val (bgHex, _) = ScheduleHelper.getColorsForTheme(lesson.colorTheme)
                            val pillColor = try {
                                Color(android.graphics.Color.parseColor(bgHex))
                            } catch (_: Exception) {
                                BirizNavyPrimary
                            }
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = pillColor.copy(alpha = if (isDarkTheme) 0.28f else 0.13f),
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

        // =========================================================================
        // 4. GELİŞİM & SINIF YAŞAMI (2x2 EŞİT YÜKSEKLİKLİ ZENGİN MODÜL KARTLARI)
        // =========================================================================
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ParentHomeSectionHeader(
                    title = "GELİŞİM & SINIF YAŞAMI",
                    isDark = isDarkTheme
                )

                // 1. Satır: Yıldız & Başarı + Kitap & Okuma
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val starSubtitle = if (lastStarRecord != null) {
                        val timeStr = SimpleDateFormat("dd.MM", Locale.getDefault()).format(Date(lastStarRecord.timestamp))
                        "${lastStarRecord.note.ifBlank { lastStarRecord.categoryName }} ($timeStr)"
                    } else {
                        "Henüz yeni ödül yok"
                    }
                    ParentBentoFeatureTile(
                        icon = Icons.Default.Star,
                        title = "Yıldız & Başarı",
                        highlightText = "$totalStars Yıldız ★",
                        subtitle = starSubtitle,
                        badgeText = lastStarRecord?.let { "${if (it.starCount >= 0) "+${it.starCount}" else "${it.starCount}"} ★" } ?: "Akış →",
                        accentColor = Color(0xFFD97706),
                        isDark = isDarkTheme,
                        onClick = { onNavigate(ParentPortalTab.STARS) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        testTag = "parent_home_stars_card"
                    )

                    val readingBadge = if (currentlyReadingBook != null) {
                        val activeAssign = currentlyReadingBook.activeAssignments.firstOrNull { it.studentId == student.id }
                        val rawMs = activeAssign?.assignmentDate ?: currentlyReadingBook.assignmentDate ?: System.currentTimeMillis()
                        val validMs = if (rawMs > 0L) rawMs else System.currentTimeMillis()
                        val days = ((System.currentTimeMillis() - validMs) / (1000L * 60L * 60L * 24L)).coerceAtLeast(1L)
                        "● $days. gün"
                    } else {
                        "Kitaplık →"
                    }
                    val readingHighlight = when {
                        currentlyReadingBook != null -> currentlyReadingBook.name
                        totalBooksReadCount > 0 -> "$totalBooksReadCount Kitap Bitti"
                        else -> "Kitap Seçilmedi"
                    }
                    val readingSub = when {
                        currentlyReadingBook != null -> "Okunuyor • $totalBooksReadCount bitti"
                        totalBooksReadCount > 0 -> "Okuma geçmişi"
                        else -> "Sınıf kitaplığını keşfet"
                    }
                    ParentBentoFeatureTile(
                        icon = Icons.Default.MenuBook,
                        title = "Kitap & Okuma",
                        highlightText = readingHighlight,
                        subtitle = readingSub,
                        badgeText = readingBadge,
                        accentColor = if (currentlyReadingBook != null) Color(0xFFEA580C) else Color(0xFF7C3AED),
                        isDark = isDarkTheme,
                        onClick = { onNavigate(ParentPortalTab.READING) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        testTag = "parent_home_reading_card"
                    )
                }

                // 2. Satır: Sınıftaki Yeri + Turnuvalar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    val hasSeat = !studentSeatDesc.contains("Henüz", ignoreCase = true) &&
                        !studentSeatDesc.contains("Belirtilmedi", ignoreCase = true)
                    ParentBentoFeatureTile(
                        icon = Icons.Default.EventSeat,
                        title = "Sınıftaki Yeri",
                        highlightText = if (hasSeat) studentSeatDesc else "Sıra Atanmadı",
                        subtitle = if (hasSeat) "Oturma düzeni" else "Atama bekleniyor",
                        badgeText = "Plan →",
                        accentColor = Color(0xFF0D9488),
                        isDark = isDarkTheme,
                        onClick = { onNavigate(ParentPortalTab.SEATING) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        testTag = "parent_home_seating_card"
                    )

                    val tourneyHighlight = activeTournament?.name ?: "Aktif Turnuva Yok"
                    val tourneySub = when {
                        tournamentOutcome != null -> "${tournamentOutcome.medalEmoji} ${tournamentOutcome.badgeText}"
                        activeTournament != null -> "Turnuva devam ediyor"
                        else -> "Fikstür ve sonuçlar"
                    }
                    val tourneyBadge = when {
                        tournamentOutcome != null -> tournamentOutcome.medalEmoji
                        activeTournament != null -> "● Canlı"
                        else -> "Fikstür →"
                    }
                    ParentBentoFeatureTile(
                        icon = Icons.Default.EmojiEvents,
                        title = "Turnuvalar",
                        highlightText = tourneyHighlight,
                        subtitle = tourneySub,
                        badgeText = tourneyBadge,
                        accentColor = Color(0xFFE11D48),
                        isDark = isDarkTheme,
                        onClick = { onNavigate(ParentPortalTab.TOURNAMENT) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        testTag = "parent_home_tournament_card"
                    )
                }
            }
        }

        // =========================================================================
        // 5. BİRLEŞİK SINIF İLETİŞİM MERKEZİ (DUYURULAR + ÖĞRETMEN MESAJLARI)
        // =========================================================================
        item {
            val commAccent = Color(0xFFDB2777)
            val totalUnread = unreadAnnouncementsCount + unreadChatMessagesCount

            ParentDistinctCard(
                accentColor = commAccent,
                isDark = isDarkTheme,
                testTag = "parent_home_communication_card",
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp)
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
                            shape = RoundedCornerShape(10.dp),
                            color = commAccent.copy(alpha = if (isDarkTheme) 0.24f else 0.13f),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.ChatBubble,
                                    contentDescription = null,
                                    tint = commAccent,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sınıf İletişim Merkezi",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isDarkTheme) Color.White else BirizNavyPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    totalUnread > 0 -> {
                                        val parts = buildList {
                                            if (unreadAnnouncementsCount > 0) add("$unreadAnnouncementsCount Yeni Duyuru")
                                            if (unreadChatMessagesCount > 0) add("$unreadChatMessagesCount Yeni Mesaj")
                                        }
                                        parts.joinToString(" • ")
                                    }
                                    else -> "Sınıf duyuruları ve öğretmeninize birebir mesaj"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (totalUnread > 0) {
                                    if (isDarkTheme) Color(0xFFF9A8D4) else commAccent
                                } else {
                                    if (isDarkTheme) BirizDarkTextSecondary else Color(0xFF475569)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (totalUnread > 0) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = BirizAmber
                        ) {
                            Text(
                                text = "${CommunicationBadgeHelper.formatBadgeLabel(totalUnread)} Yeni",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp)
                            )
                        }
                    }
                }

                // Son Duyuru Önizleme Şeridi
                if (lastAnnouncement != null) {
                    Spacer(modifier = Modifier.height(7.dp))
                    Surface(
                        onClick = { onNavigateToCommunication(false) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDarkTheme) Color(0x28FFFFFF) else Color(0xFFFDF2F8),
                        border = BorderStroke(
                            0.9.dp,
                            commAccent.copy(alpha = if (unreadAnnouncementsCount > 0) 0.55f else 0.25f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 9.dp, vertical = 6.5.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "📢 ${lastAnnouncement.title}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) Color.White else BirizNavyPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                if (lastAnnouncement.poll?.options?.isNotEmpty() == true) {
                                    Surface(
                                        shape = RoundedCornerShape(5.dp),
                                        color = Color(0xFF7C3AED).copy(alpha = if (isDarkTheme) 0.35f else 0.14f)
                                    ) {
                                        Text(
                                            text = "🗳️ Anket",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDarkTheme) Color(0xFFD8B4FE) else Color(0xFF7C3AED),
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                } else if (unreadAnnouncementsCount > 0) {
                                    Surface(
                                        shape = RoundedCornerShape(5.dp),
                                        color = commAccent.copy(alpha = if (isDarkTheme) 0.35f else 0.16f)
                                    ) {
                                        Text(
                                            text = "Okunmadı",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isDarkTheme) Color(0xFFF9A8D4) else commAccent,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = lastAnnouncement.content,
                                fontSize = 11.sp,
                                color = if (isDarkTheme) BirizDarkTextSecondary else Color(0xFF475569),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Son Öğretmen Mesajı Önizleme Satırı (varsa)
                if (lastChatMessage != null) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Surface(
                        onClick = { onNavigateToCommunication(true) },
                        shape = RoundedCornerShape(9.dp),
                        color = if (isDarkTheme) Color(0x2010B981) else Color(0xFFECFDF5),
                        border = BorderStroke(0.8.dp, Color(0xFF059669).copy(alpha = 0.30f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 9.dp, vertical = 5.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val senderPrefix = if (lastChatMessage.isFromTeacher) "Öğretmen" else "Siz"
                            Text(
                                text = "💬 $senderPrefix: ${lastChatMessage.text}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkTheme) Color(0xFFA7F3D0) else Color(0xFF065F46),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (unreadChatMessagesCount > 0) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF059669)
                                ) {
                                    Text(
                                        text = CommunicationBadgeHelper.formatBadgeLabel(unreadChatMessagesCount),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 5.5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(7.dp))

                // İkili Hızlı Aksiyon Butonları (>= 48.dp dokunma alanı)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CommGradientActionButton(
                        text = if (unreadAnnouncementsCount > 0) {
                            "Duyurular ($unreadAnnouncementsCount)"
                        } else {
                            "Duyurular"
                        },
                        icon = Icons.Default.Campaign,
                        gradient = CommDesignTokens.heroGradient(isDarkTheme),
                        onClick = { onNavigateToCommunication(false) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("parent_home_btn_announcements")
                    )

                    OutlinedButton(
                        onClick = { onNavigateToCommunication(true) },
                        shape = RoundedCornerShape(13.dp),
                        border = BorderStroke(
                            1.2.dp,
                            if (unreadChatMessagesCount > 0) {
                                CommDesignTokens.Emerald
                            } else if (isDarkTheme) {
                                BirizTurquoise.copy(alpha = 0.70f)
                            } else {
                                BirizNavyPrimary.copy(alpha = 0.45f)
                            }
                        ),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (unreadChatMessagesCount > 0) {
                                CommDesignTokens.Emerald.copy(alpha = if (isDarkTheme) 0.24f else 0.10f)
                            } else {
                                Color.Transparent
                            },
                            contentColor = if (unreadChatMessagesCount > 0) {
                                if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857)
                            } else if (isDarkTheme) {
                                Color.White
                            } else {
                                BirizNavyPrimary
                            }
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("parent_home_btn_chat")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ChatBubble,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (unreadChatMessagesCount > 0) {
                                "Mesajlar ($unreadChatMessagesCount)"
                            } else {
                                "Mesaj Yaz"
                            },
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

// =========================================================================
// YARDIMCI BİLEŞENLER — VELİ ANA SAYFA VİTRİN TASARIMI
// =========================================================================
@Composable
private fun ParentHeroMetricPill(
    emoji: String,
    label: String,
    value: String,
    subLabel: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.11f),
        border = BorderStroke(0.9.dp, accentColor.copy(alpha = 0.42f)),
        modifier = modifier
            .heightIn(min = 48.dp)
            .let { m -> if (testTag != null) m.testTag(testTag) else m }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(text = emoji, fontSize = 11.sp)
                Text(
                    text = label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = value,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Black,
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (subLabel.isNotBlank()) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = subLabel,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color.White.copy(alpha = 0.80f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ParentHomeSectionHeader(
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
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.7.sp,
            color = if (isDark) BirizTurquoise else BirizNavyPrimary
        )
    }
}

@Composable
private fun ParentDistinctCard(
    accentColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    testTag: String? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    val borderColor = if (isDark) {
        accentColor.copy(alpha = 0.42f)
    } else {
        accentColor.copy(alpha = 0.24f)
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 0.985f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "parent_card_press"
    )

    val cardModifier = modifier
        .fillMaxWidth()
        .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        }
        .clip(shape)
        .let { m -> if (testTag != null) m.testTag(testTag) else m }

    val cardContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .background(CommDesignTokens.cardSurface(isDark))
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = if (isDark) 0.13f else 0.08f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.94f, size.height * 0.14f),
                            radius = size.width * 0.45f
                        ),
                        radius = size.width * 0.45f,
                        center = Offset(size.width * 0.94f, size.height * 0.14f)
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            listOf(accentColor, lerp(accentColor, Color.White, 0.25f))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(contentPadding),
                content = content
            )
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            interactionSource = interactionSource,
            shape = shape,
            color = CommDesignTokens.cardSurface(isDark),
            shadowElevation = if (isDark) 0.dp else 3.dp,
            border = BorderStroke(1.dp, borderColor),
            modifier = cardModifier,
            content = cardContent
        )
    } else {
        Surface(
            shape = shape,
            color = CommDesignTokens.cardSurface(isDark),
            shadowElevation = if (isDark) 0.dp else 3.dp,
            border = BorderStroke(1.dp, borderColor),
            modifier = cardModifier,
            content = cardContent
        )
    }
}

@Composable
private fun ParentBentoFeatureTile(
    icon: ImageVector,
    title: String,
    highlightText: String,
    subtitle: String,
    badgeText: String,
    accentColor: Color,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String
) {
    val shape = RoundedCornerShape(18.dp)
    val iconBadgeBrush = birizVibrantIconBrush(
        accentColor = accentColor,
        isDarkTheme = isDark
    )
    val borderColor = if (isDark) {
        accentColor.copy(alpha = 0.44f)
    } else {
        accentColor.copy(alpha = 0.26f)
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "parent_bento_press"
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = shape,
        color = CommDesignTokens.cardSurface(isDark),
        shadowElevation = if (isDark) 0.dp else 3.dp,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(shape)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(CommDesignTokens.cardSurface(isDark))
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                accentColor.copy(alpha = if (isDark) 0.14f else 0.09f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.90f, size.height * 0.16f),
                            radius = size.width * 0.60f
                        ),
                        radius = size.width * 0.60f,
                        center = Offset(size.width * 0.90f, size.height * 0.16f)
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            listOf(accentColor, lerp(accentColor, Color.White, 0.28f))
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Transparent,
                        shadowElevation = if (isDark) 0.dp else 2.dp,
                        border = BorderStroke(0.9.dp, Color.White.copy(alpha = 0.45f)),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(iconBadgeBrush),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accentColor.copy(alpha = if (isDark) 0.25f else 0.13f),
                        border = BorderStroke(0.7.dp, accentColor.copy(alpha = 0.30f))
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDark) Color.White else accentColor,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = title,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CommDesignTokens.secondaryText(isDark),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = highlightText,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Black,
                    color = CommDesignTokens.primaryText(isDark),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = subtitle,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = CommDesignTokens.mutedText(isDark),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
