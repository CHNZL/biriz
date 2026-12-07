package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.DailyQuestionAnswerRecord
import com.example.data.model.DailyQuestionType
import com.example.data.model.DailyQuiz
import com.example.data.model.DailyQuizSubmission
import com.example.data.model.StarCategory
import com.example.data.model.Student
import com.example.ui.components.DailyQuizStartDateFilterBar
import com.example.ui.components.QuizAudioPlayerChip
import com.example.ui.components.QuizPhotoAttachmentView
import com.example.util.DailyQuizAnalyticsHelper
import com.example.util.DailyQuizPersistenceHelper
import com.example.util.DailyQuizSubmitResult
import com.example.util.QuizMediaHelper
import kotlin.random.Random

/**
 * Veli / Öğrenci Günün Yıldızlı Soruları & Birikimli Başarı Ekranı.
 * 2 Sekme:
 * 1) Günün Soruları (Bugünkü aktif görevler + adım adım cevaplama + geçmiş çözülenler)
 * 2) Genel Başarı (Yalnızca kendi öğrencisinin ders/kategori bazlı birikimli gelişimi — kıyaslama yok)
 */
@Composable
fun ParentDailyQuizSubScreen(
    classId: String,
    student: Student,
    parentEmail: String,
    parentName: String,
    quizzes: List<DailyQuiz>,
    submissions: List<DailyQuizSubmission>,
    isDarkTheme: Boolean,
    initialTab: Int = 0,
    isSyncing: Boolean = false,
    onRefreshFromCloud: (() -> Unit)? = null,
    onSubmissionSaved: (DailyQuizSubmission) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var activeQuizToRun by remember { mutableStateOf<DailyQuiz?>(null) }
    var reviewPair by remember { mutableStateOf<Pair<DailyQuiz, DailyQuizSubmission>?>(null) }

    BackHandler {
        when {
            activeQuizToRun != null -> {
                QuizMediaHelper.stopAudioPlayback()
                activeQuizToRun = null
            }
            reviewPair != null -> {
                QuizMediaHelper.stopAudioPlayback()
                reviewPair = null
            }
            else -> onBack()
        }
    }

    // Aktif Soru Çözme Ekranı
    val runningQuiz = activeQuizToRun
    if (runningQuiz != null) {
        ParentQuizRunnerView(
            classId = classId,
            quiz = runningQuiz,
            student = student,
            parentEmail = parentEmail,
            parentName = parentName,
            isDarkTheme = isDarkTheme,
            onCompleted = { result ->
                result.submission?.let { onSubmissionSaved(it) }
            },
            onClose = {
                QuizMediaHelper.stopAudioPlayback()
                activeQuizToRun = null
            }
        )
        return
    }

    // Tamamlanan Quiz Cevap İnceleme Ekranı
    val activeReview = reviewPair
    if (activeReview != null) {
        ParentQuizReviewScreen(
            classId = classId,
            quiz = activeReview.first,
            submission = activeReview.second,
            isDarkTheme = isDarkTheme,
            onClose = {
                QuizMediaHelper.stopAudioPlayback()
                reviewPair = null
            }
        )
        return
    }

    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    val studentSubmissions = remember(submissions, student.id) {
        submissions.filter { it.studentId == student.id }
    }
    val subByQuizId = remember(studentSubmissions) {
        studentSubmissions.associateBy { it.quizId }
    }
    val todayKey = DailyQuizAnalyticsHelper.todayDateKey()
    val todayQuizzes = remember(quizzes, todayKey, subByQuizId) {
        val rawToday = DailyQuizAnalyticsHelper.findActiveTodayQuizzes(quizzes, todayKey)
        DailyQuizAnalyticsHelper.sortTodayQuizzesForParent(rawToday, subByQuizId.keys)
    }
    val pendingTodayCount = remember(todayQuizzes, subByQuizId) {
        todayQuizzes.count { it.id !in subByQuizId }
    }
    val pastQuizzes = remember(quizzes, todayKey) {
        DailyQuizAnalyticsHelper.findPastPublishedQuizzes(quizzes, todayKey)
    }
    val missedPastQuizzes = remember(quizzes, todayKey, subByQuizId) {
        DailyQuizAnalyticsHelper.findMissedPastQuizzes(quizzes, subByQuizId.keys, todayKey)
    }
    val solvedPastQuizzes = remember(pastQuizzes, subByQuizId) {
        pastQuizzes.mapNotNull { q -> subByQuizId[q.id]?.let { q to it } }
    }
    val parentPublishedQuizzes = remember(todayQuizzes, pastQuizzes) {
        (todayQuizzes + pastQuizzes).distinctBy { it.id }
    }
    val parentStartDateOptions = remember(parentPublishedQuizzes, todayKey) {
        DailyQuizAnalyticsHelper.collectStartDateOptions(parentPublishedQuizzes, todayKey)
    }
    var selectedStartDateKey by remember(student.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(parentStartDateOptions) {
        if (selectedStartDateKey != null && parentStartDateOptions.none { it.dateKey == selectedStartDateKey }) {
            selectedStartDateKey = null
        }
    }
    val filteredTodayQuizzes = remember(todayQuizzes, selectedStartDateKey) {
        if (selectedStartDateKey == null) todayQuizzes
        else todayQuizzes.filter { it.publishDateKey.trim() == selectedStartDateKey }
    }
    val filteredPendingTodayCount = remember(filteredTodayQuizzes, subByQuizId) {
        filteredTodayQuizzes.count { it.id !in subByQuizId }
    }
    val filteredMissedPastQuizzes = remember(missedPastQuizzes, selectedStartDateKey) {
        if (selectedStartDateKey == null) missedPastQuizzes
        else missedPastQuizzes.filter { it.publishDateKey.trim() == selectedStartDateKey }
    }
    val filteredSolvedPastQuizzes = remember(solvedPastQuizzes, selectedStartDateKey) {
        if (selectedStartDateKey == null) solvedPastQuizzes
        else solvedPastQuizzes.filter { it.first.publishDateKey.trim() == selectedStartDateKey }
    }
    var showAllMissedQuizzes by remember(student.id) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Üst Başlık + Geri
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("parent_daily_quiz_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Ana sayfaya dön",
                    tint = textPrimary
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Günün Yıldızlı Soruları",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary
                )
                Text(
                    text = "${student.fullName} • Günlük Görevler ve Gelişim",
                    fontSize = 12.sp,
                    color = textSecondary
                )
            }
            if (onRefreshFromCloud != null) {
                IconButton(
                    onClick = { if (!isSyncing) onRefreshFromCloud() },
                    modifier = Modifier.testTag("parent_daily_quiz_refresh_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.2.dp,
                            color = Color(0xFF0EA5E9)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Soruları sunucudan yenile",
                            tint = textPrimary
                        )
                    }
                }
            }
        }

        // 2 Sekmeli Seçici: Günün Soruları | Genel Başarı
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tabs = listOf(
                Triple(0, "Günün Soruları", Icons.Default.Quiz),
                Triple(1, "Genel Başarı", Icons.Default.Insights)
            )
            tabs.forEach { (idx, title, icon) ->
                val active = selectedTab == idx
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (active) Color(0xFF0EA5E9) else cardBg,
                    border = BorderStroke(1.dp, if (active) Color(0xFF0EA5E9) else borderCol),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 46.dp)
                        .testTag("parent_daily_quiz_tab_$idx")
                        .clickable { selectedTab = idx }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (active) Color.White else textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = title,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) Color.White else textPrimary
                        )
                    }
                }
            }
        }

        if (selectedTab == 0) {
            // SEKME 1: GÜNÜN SORULARI & GEÇMİŞ ARŞİV
            val isFilteredToSingleDate = selectedStartDateKey != null
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 84.dp)
            ) {
                // Başlangıç Günü Filtresi (2+ farklı başlangıç günü olduğunda görünür)
                if (parentStartDateOptions.size > 1) {
                    item(key = "parent_start_date_filter_bar") {
                        DailyQuizStartDateFilterBar(
                            options = parentStartDateOptions,
                            totalQuizCount = parentPublishedQuizzes.size,
                            selectedDateKey = selectedStartDateKey,
                            onSelectDateKey = { selectedStartDateKey = it },
                            isDarkTheme = isDarkTheme,
                            testTagPrefix = "parent_daily_quiz_date_filter"
                        )
                    }
                }

                // 1. BÖLÜM (EN ÜST): BUGÜNÜN YILDIZLI GÖREVLERİ
                if (!isFilteredToSingleDate || filteredTodayQuizzes.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(Color(0xFFF59E0B).copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = "Yıldızlı görevler",
                                        tint = Color(0xFFF59E0B),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Aktif Yıldızlı Görevler",
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = textPrimary
                                    )
                                    Text(
                                        text = DailyQuizAnalyticsHelper.formatDateKeyWithDayName(todayKey),
                                        fontSize = 11.5.sp,
                                        color = textSecondary
                                    )
                                }
                            }

                            if (filteredTodayQuizzes.isNotEmpty()) {
                                val badgeColor = if (filteredPendingTodayCount > 0) Color(0xFFD97706) else Color(0xFF10B981)
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = badgeColor.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f)),
                                    modifier = Modifier.testTag("today_quiz_counter_pill")
                                ) {
                                    Text(
                                        text = if (filteredPendingTodayCount > 0) {
                                            "⭐ $filteredPendingTodayCount/${filteredTodayQuizzes.size} Bekliyor"
                                        } else {
                                            "Tümü Tamam ✅"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = badgeColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (filteredTodayQuizzes.isEmpty()) {
                        item {
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = cardBg),
                                border = BorderStroke(1.dp, borderCol)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (isSyncing) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(32.dp),
                                            strokeWidth = 3.dp,
                                            color = Color(0xFF0EA5E9)
                                        )
                                        Text(
                                            text = "Günün soruları sunucudan yükleniyor...",
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textPrimary,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = "Lütfen kısa bir süre bekleyin, sorularınız kontrol ediliyor.",
                                            fontSize = 12.sp,
                                            color = textSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = Color(0xFF0EA5E9),
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Text(
                                            text = "Aktif yıldızlı görev bulunmuyor",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textPrimary,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = "Öğretmeniniz günün sorularını paylaştığında burada yıldızlı kart olarak hemen görünecektir.",
                                            fontSize = 12.sp,
                                            color = textSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                        if (onRefreshFromCloud != null) {
                                            OutlinedButton(
                                                onClick = onRefreshFromCloud,
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier
                                                    .heightIn(min = 44.dp)
                                                    .testTag("empty_daily_quiz_refresh_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Refresh,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Soruları Yenile", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        items(filteredTodayQuizzes, key = { it.id }) { quiz ->
                            val existingSub = subByQuizId[quiz.id]
                            ParentDailyQuizCard(
                                quiz = quiz,
                                submission = existingSub,
                                isToday = true,
                                todayKey = todayKey,
                                isDarkTheme = isDarkTheme,
                                onStart = { activeQuizToRun = quiz },
                                onReview = {
                                    if (existingSub != null) reviewPair = quiz to existingSub
                                }
                            )
                        }
                    }
                }

                // 2. BÖLÜM: SÜRESİ GEÇEN GÖREVLER (TELAFİ — YILDIZSIZ, İSTATİSTİĞE YANSIR)
                if (filteredMissedPastQuizzes.isNotEmpty()) {
                    val visibleMissed = if (isFilteredToSingleDate || showAllMissedQuizzes) {
                        filteredMissedPastQuizzes
                    } else {
                        filteredMissedPastQuizzes.take(5)
                    }
                    item {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(Color(0xFF64748B).copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = "Süresi geçen görevler",
                                    tint = Color(0xFF64748B),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Süresi Geçen Görevler (${filteredMissedPastQuizzes.size})",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = textPrimary
                                )
                                Text(
                                    text = "Telafi olarak çözülebilir • Yıldız kazandırmaz, başarı grafiğine işlenir",
                                    fontSize = 11.sp,
                                    color = textSecondary
                                )
                            }
                        }
                    }
                    items(visibleMissed, key = { "missed_${it.id}" }) { quiz ->
                        ParentDailyQuizCard(
                            quiz = quiz,
                            submission = null,
                            isToday = false,
                            todayKey = todayKey,
                            isDarkTheme = isDarkTheme,
                            onStart = { activeQuizToRun = quiz },
                            onReview = {}
                        )
                    }
                    if (!isFilteredToSingleDate && filteredMissedPastQuizzes.size > 5) {
                        item {
                            OutlinedButton(
                                onClick = { showAllMissedQuizzes = !showAllMissedQuizzes },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("toggle_all_missed_quizzes_button")
                            ) {
                                Icon(
                                    imageVector = if (showAllMissedQuizzes) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (showAllMissedQuizzes) {
                                        "Daha Az Göster"
                                    } else {
                                        "Tüm Süresi Geçen Görevleri Göster (+${filteredMissedPastQuizzes.size - 5})"
                                    },
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // 3. BÖLÜM: ÖNCEKİ ÇÖZÜLEN GÖREVLER ARŞİVİ
                if (filteredSolvedPastQuizzes.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = "Önceki çözülenler",
                                tint = textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Önceki Çözülen Görevler (${filteredSolvedPastQuizzes.size})",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary
                            )
                        }
                    }
                    items(filteredSolvedPastQuizzes, key = { "solved_${it.first.id}" }) { (quiz, sub) ->
                        ParentDailyQuizCard(
                            quiz = quiz,
                            submission = sub,
                            isToday = false,
                            todayKey = todayKey,
                            isDarkTheme = isDarkTheme,
                            onStart = {},
                            onReview = { reviewPair = quiz to sub }
                        )
                    }
                }
            }
        } else {
            // SEKME 2: KENDİ ÖĞRENCİSİNİN BİRİKİMLİ BAŞARI & GELİŞİM HARİTASI (KIYASLAMA YOK)
            ParentStudentMasteryView(
                student = student,
                submissions = studentSubmissions,
                isDarkTheme = isDarkTheme
            )
        }
    }
}

@Composable
private fun ParentDailyQuizCard(
    quiz: DailyQuiz,
    submission: DailyQuizSubmission?,
    isToday: Boolean,
    todayKey: String = DailyQuizAnalyticsHelper.todayDateKey(),
    isDarkTheme: Boolean,
    onStart: () -> Unit,
    onReview: () -> Unit
) {
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
    val isSolved = submission != null
    val isStarEarningToday = isToday && !isSolved
    val isMissedPast = !isToday && !isSolved
    val dateRangeLabel = DailyQuizAnalyticsHelper.formatDateRangeForDisplay(quiz.publishDateKey, quiz.effectiveEndDateKey)
    val countdownLabel = DailyQuizAnalyticsHelper.formatDeadlineCountdownLabel(quiz.effectiveEndDateKey, todayKey)

    val cardBg = when {
        isStarEarningToday -> if (isDarkTheme) Color(0xFF282012) else Color(0xFFFFFBEB)
        isMissedPast -> if (isDarkTheme) Color(0xFF1A2332) else Color(0xFFF8FAFC)
        else -> if (isDarkTheme) Color(0xFF1E293B) else Color.White
    }
    val accent = when {
        isSolved -> Color(0xFF10B981)
        isStarEarningToday -> Color(0xFFF59E0B)
        else -> Color(0xFF64748B)
    }
    val borderWidth = if (isStarEarningToday) 2.dp else 1.2.dp
    val borderColor = when {
        isStarEarningToday -> Color(0xFFF59E0B)
        isMissedPast -> if (isDarkTheme) Color(0xFF334155) else Color(0xFFCBD5E1)
        else -> accent.copy(alpha = 0.5f)
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(borderWidth, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isStarEarningToday) 3.dp else 0.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Aktif yıldızlı görev kartlarında gözden kaçmaması için zarif yarı saydam yıldız filigranı
            if (isStarEarningToday) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = null,
                    tint = Color(0xFFF59E0B).copy(alpha = if (isDarkTheme) 0.10f else 0.12f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 28.dp, end = 10.dp)
                        .size(72.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isStarEarningToday) Color(0xFFF59E0B).copy(alpha = 0.22f) else accent.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = when {
                                isSolved && submission!!.isLateSubmission ->
                                    "✅ Telafi Tamamlandı • $dateRangeLabel"
                                isSolved ->
                                    "✅ Tamamlandı • $dateRangeLabel"
                                isStarEarningToday ->
                                    "⭐ Yıldızlı Görev • $countdownLabel"
                                else ->
                                    "🕒 Süresi Doldu • Son Gün: ${DailyQuizAnalyticsHelper.formatDateKeyForDisplay(quiz.effectiveEndDateKey)}"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isStarEarningToday) {
                                if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                            } else accent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }

                    when {
                        isStarEarningToday -> {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFFF59E0B)
                            ) {
                                Text(
                                    text = "⭐ Maks. +${quiz.maxEarnableStars}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        isSolved && submission!!.isLateSubmission -> {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFF64748B).copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "Telafi • 0 ⭐",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textSecondary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                        isSolved -> {
                            Text(
                                text = "+${submission!!.totalStarsEarned} ⭐",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFFD97706)
                            )
                        }
                        else -> {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFF64748B).copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "Yıldızsız (0 ⭐)",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textSecondary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = quiz.title,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary
                )

                val catNames = quiz.questions.map { StarCategory.findById(it.categoryId).name }.distinct().joinToString(" • ")
                Text(
                    text = "${quiz.questions.size} Soru • $catNames" +
                        if (quiz.isMultiDay && isStarEarningToday) " • 📅 $dateRangeLabel" else "",
                    fontSize = 12.sp,
                    color = textSecondary
                )

                // Aktif yıldızlı görevde tam puan bonusu duyurusu (telafi görevinde gösterilmez)
                if (isStarEarningToday && quiz.bonusEnabled && quiz.bonusStars > 0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFF59E0B).copy(alpha = if (isDarkTheme) 0.20f else 0.16f)
                    ) {
                        Text(
                            text = "🎁 Tüm soruları süre bitmeden doğru bilirsen +${quiz.bonusStars} Bonus Yıldız daha kazanırsın!",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }

                // Süresi geçen telafi görevinde şeffaf bilgilendirme
                if (isMissedPast) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF64748B).copy(alpha = if (isDarkTheme) 0.18f else 0.10f)
                    ) {
                        Text(
                            text = "Bu görevin yıldızlı süresi dolduğu için yıldız kazandırmaz; ancak çözümlerin başarı istatistiklerine işlenir.",
                            fontSize = 11.5.sp,
                            color = textSecondary,
                            lineHeight = 16.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }

                if (isSolved && submission != null) {
                    Text(
                        text = "Sonuç: ${submission.correctCount} Doğru • ${submission.wrongCount} Yanlış (%${submission.accuracyPercent})",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF10B981)
                    )
                    OutlinedButton(
                        onClick = onReview,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cevaplarımı İncele", fontWeight = FontWeight.Bold)
                    }
                } else if (isStarEarningToday) {
                    Button(
                        onClick = onStart,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("start_daily_quiz_button_${quiz.id}")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Yıldız Kazanmaya Başla ⭐", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                    }
                } else {
                    FilledTonalButton(
                        onClick = onStart,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color(0xFF475569).copy(alpha = if (isDarkTheme) 0.35f else 0.14f),
                            contentColor = if (isDarkTheme) Color(0xFFE2E8F0) else Color(0xFF1E293B)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("start_makeup_quiz_button_${quiz.id}")
                    ) {
                        Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Telafi Çözümü Yap", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/**
 * Pedagojik Adım Adım Soru Çözme Ekranı:
 * - Çocuk şıkkı seçer (kararsızsa değiştirebilir)
 * - "Cevapla" butonuna basar -> Doğruysa YEŞİL, yanlışsa seçtiği KIRMIZI ve gerçek doğru cevap YEŞİL olur
 * - Otomatik geçiş YOKTUR! Yanında "Sonraki Soru →" / "Bitir ve Yıldızları Al ⭐" belirir.
 */
@Composable
private fun ParentQuizRunnerView(
    classId: String,
    quiz: DailyQuiz,
    student: Student,
    parentEmail: String,
    parentName: String,
    isDarkTheme: Boolean,
    onCompleted: (DailyQuizSubmitResult) -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val questions = quiz.questions
    if (questions.isEmpty()) {
        onClose()
        return
    }

    var currentIndex by remember(quiz.id) { mutableIntStateOf(0) }
    var selectedOptionId by remember(quiz.id, currentIndex) { mutableStateOf<String?>(null) }
    var typedAnswer by remember(quiz.id, currentIndex) { mutableStateOf("") }
    var isAnswerChecked by remember(quiz.id, currentIndex) { mutableStateOf(false) }
    var currentIsCorrect by remember(quiz.id, currentIndex) { mutableStateOf(false) }

    val collectedAnswers = remember(quiz.id) { mutableStateListOf<DailyQuestionAnswerRecord>() }
    var submitResult by remember(quiz.id) { mutableStateOf<DailyQuizSubmitResult?>(null) }

    // Tamamlama Kutlama Ekranı
    val finished = submitResult
    if (finished != null && finished.submission != null) {
        ParentQuizCelebrationScreen(
            quiz = quiz,
            submission = finished.submission,
            message = finished.message,
            isDarkTheme = isDarkTheme,
            onDone = onClose
        )
        return
    }

    val question = questions[currentIndex]
    val displayOptions = remember(question.id, quiz.shuffleOptions, student.id) {
        if (quiz.shuffleOptions && question.type == DailyQuestionType.MULTIPLE_CHOICE) {
            val seed = (quiz.id + student.id + question.id).hashCode().toLong()
            question.options.shuffled(Random(seed))
        } else {
            question.options
        }
    }

    val cat = StarCategory.findById(question.categoryId)
    val catColor = Color(cat.colorHex)
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    val canSubmitAnswer = when (question.type) {
        DailyQuestionType.MULTIPLE_CHOICE, DailyQuestionType.TRUE_FALSE -> !selectedOptionId.isNullOrBlank()
        DailyQuestionType.SHORT_ANSWER -> typedAnswer.isNotBlank()
    }

    val isLastQuestion = currentIndex == questions.lastIndex
    val isLateMode = DailyQuizAnalyticsHelper.isQuizLate(quiz)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Üst İlerleme Çubuğu
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Çık", tint = textPrimary)
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Soru ${currentIndex + 1} / ${questions.size}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary
                )
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { (currentIndex + 1f) / questions.size.toFloat() },
                    color = if (isLateMode) Color(0xFF64748B) else Color(0xFF0EA5E9),
                    trackColor = borderCol,
                    modifier = Modifier
                        .fillMaxWidth(0.85f)
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp))
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isLateMode) Color(0xFF64748B).copy(alpha = 0.16f) else Color(0xFFF59E0B).copy(alpha = 0.16f)
            ) {
                Text(
                    text = if (isLateMode) "Telafi • 0 ⭐" else "+${question.starReward} ⭐",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isLateMode) textSecondary else Color(0xFFD97706),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }

        if (isLateMode) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFF64748B).copy(alpha = if (isDarkTheme) 0.22f else 0.11f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "🕒 Telafi Çözümü: Süresi geçtiği için yıldız verilmez, ancak cevapların başarı grafiğine işlenir.",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textSecondary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }

        // Kaydırılabilir Soru & Şık Alanı
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Soru Kartı
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                border = BorderStroke(1.dp, catColor.copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Ders/Kategori Rozeti
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = catColor.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(cat.icon, contentDescription = null, tint = catColor, modifier = Modifier.size(15.dp))
                            Text(
                                text = cat.name,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = catColor
                            )
                        }
                    }

                    // Soru Ses Kaydı (Varsa)
                    if (!question.audioMediaId.isNullOrBlank()) {
                        QuizAudioPlayerChip(
                            classId = classId,
                            mediaId = question.audioMediaId,
                            label = "Soruyu Sesli Dinle",
                            isDarkTheme = isDarkTheme
                        )
                    }

                    // Soru Fotoğrafı (Varsa)
                    if (!question.imageMediaId.isNullOrBlank()) {
                        QuizPhotoAttachmentView(
                            classId = classId,
                            mediaId = question.imageMediaId,
                            isDarkTheme = isDarkTheme,
                            compact = false
                        )
                    }

                    // Soru Metni
                    if (question.prompt.isNotBlank()) {
                        Text(
                            text = question.prompt,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 24.sp,
                            color = textPrimary
                        )
                    }
                }
            }

            // Şıklar veya Kısa Cevap Girişi
            when (question.type) {
                DailyQuestionType.MULTIPLE_CHOICE, DailyQuestionType.TRUE_FALSE -> {
                    val letters = listOf("A", "B", "C", "D")
                    displayOptions.forEachIndexed { optIdx, opt ->
                        val isSelected = selectedOptionId == opt.id
                        val isRealCorrect = question.correctOptionId == opt.id

                        val (optBg, optBorder, badgeBg, badgeTextColor) = when {
                            isAnswerChecked && isRealCorrect -> QuadStyle(
                                bg = Color(0xFF10B981).copy(alpha = if (isDarkTheme) 0.28f else 0.18f),
                                border = Color(0xFF10B981),
                                badgeBg = Color(0xFF10B981),
                                badgeText = Color.White
                            )
                            isAnswerChecked && isSelected && !isRealCorrect -> QuadStyle(
                                bg = Color(0xFFEF4444).copy(alpha = if (isDarkTheme) 0.28f else 0.16f),
                                border = Color(0xFFEF4444),
                                badgeBg = Color(0xFFEF4444),
                                badgeText = Color.White
                            )
                            !isAnswerChecked && isSelected -> QuadStyle(
                                bg = Color(0xFF0EA5E9).copy(alpha = if (isDarkTheme) 0.24f else 0.12f),
                                border = Color(0xFF0EA5E9),
                                badgeBg = Color(0xFF0EA5E9),
                                badgeText = Color.White
                            )
                            else -> QuadStyle(
                                bg = cardBg,
                                border = borderCol,
                                badgeBg = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0),
                                badgeText = textPrimary
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = optBg,
                            border = BorderStroke(
                                width = if (isSelected || (isAnswerChecked && isRealCorrect)) 2.dp else 1.dp,
                                color = optBorder
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("quiz_option_$optIdx")
                                .clickable(enabled = !isAnswerChecked) {
                                    selectedOptionId = opt.id
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(badgeBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = letters.getOrElse(optIdx) { "${optIdx + 1}" },
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.sp,
                                            color = badgeTextColor
                                        )
                                    }
                                    Text(
                                        text = opt.text.ifBlank { "Görsel / Sesli Şık" },
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isAnswerChecked && isRealCorrect) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Doğru cevap",
                                            tint = Color(0xFF10B981),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    } else if (isAnswerChecked && isSelected && !isRealCorrect) {
                                        Icon(
                                            imageVector = Icons.Default.Cancel,
                                            contentDescription = "Yanlış seçim",
                                            tint = Color(0xFFEF4444),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }

                                if (!opt.imageMediaId.isNullOrBlank()) {
                                    QuizPhotoAttachmentView(
                                        classId = classId,
                                        mediaId = opt.imageMediaId,
                                        isDarkTheme = isDarkTheme,
                                        compact = true
                                    )
                                }

                                if (!opt.audioMediaId.isNullOrBlank()) {
                                    QuizAudioPlayerChip(
                                        classId = classId,
                                        mediaId = opt.audioMediaId,
                                        label = "${letters.getOrElse(optIdx) { "" }} Şıkkını Dinle",
                                        isDarkTheme = isDarkTheme
                                    )
                                }
                            }
                        }
                    }
                }

                DailyQuestionType.SHORT_ANSWER -> {
                    OutlinedTextField(
                        value = typedAnswer,
                        onValueChange = { if (!isAnswerChecked) typedAnswer = it },
                        enabled = !isAnswerChecked,
                        label = { Text("Cevabını buraya yaz") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quiz_short_answer_input")
                    )
                    if (isAnswerChecked && !currentIsCorrect) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.16f),
                            border = BorderStroke(1.5.dp, Color(0xFF10B981))
                        ) {
                            Text(
                                text = "✅ Doğru Cevap: ${question.correctTextAnswer.split(",", ";", "|").firstOrNull()?.trim() ?: question.correctTextAnswer}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            )
                        }
                    }
                }
            }

            // Cevap Kontrol Edildikten Sonra Pedagojik Geri Bildirim Kutusu
            if (isAnswerChecked) {
                val fbBg = if (currentIsCorrect) {
                    Color(0xFF10B981).copy(alpha = if (isDarkTheme) 0.22f else 0.14f)
                } else {
                    Color(0xFFEF4444).copy(alpha = if (isDarkTheme) 0.22f else 0.12f)
                }
                val fbBorder = if (currentIsCorrect) Color(0xFF10B981) else Color(0xFFEF4444)
                val fbTitleColor = if (currentIsCorrect) {
                    if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857)
                } else {
                    if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = fbBg,
                    border = BorderStroke(1.5.dp, fbBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = when {
                                currentIsCorrect && isLateMode ->
                                    "🎉 Harika! Doğru bildin (${cat.name} başarı grafiğine işlendi)"
                                currentIsCorrect ->
                                    "🎉 Harika! Doğru bildin (+${question.starReward} ⭐ ${cat.name})"
                                else ->
                                    "💡 Bu kez olmadı, doğru cevabı yeşil ile işaretledik."
                            },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = fbTitleColor
                        )
                        if (question.explanation.isNotBlank()) {
                            Text(
                                text = "Öğretmen Notu: ${question.explanation}",
                                fontSize = 13.sp,
                                color = textPrimary
                            )
                        }
                    }
                }
            }
        }

        // Alt Kontrol Çubuğu: "Cevapla" + yanında beliren "Sonraki Soru →" (Otomatik geçiş YOK!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = {
                    val isCorrect = DailyQuizAnalyticsHelper.evaluateQuestionAnswer(
                        question = question,
                        selectedOptionId = selectedOptionId,
                        typedAnswer = typedAnswer
                    )
                    currentIsCorrect = isCorrect
                    isAnswerChecked = true
                    QuizMediaHelper.stopAudioPlayback()
                    val rec = DailyQuestionAnswerRecord(
                        questionId = question.id,
                        categoryId = question.categoryId,
                        selectedOptionId = selectedOptionId,
                        typedAnswer = typedAnswer.trim(),
                        isCorrect = isCorrect,
                        earnedStars = if (isCorrect && !isLateMode) question.starReward.coerceAtLeast(1) else 0
                    )
                    val existingIdx = collectedAnswers.indexOfFirst { it.questionId == question.id }
                    if (existingIdx >= 0) collectedAnswers[existingIdx] = rec else collectedAnswers.add(rec)
                },
                enabled = !isAnswerChecked && canSubmitAnswer,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isAnswerChecked) {
                        if (currentIsCorrect) Color(0xFF10B981) else Color(0xFFEF4444)
                    } else Color(0xFF0EA5E9),
                    disabledContainerColor = if (isAnswerChecked) {
                        if (currentIsCorrect) Color(0xFF10B981).copy(alpha = 0.85f) else Color(0xFFEF4444).copy(alpha = 0.85f)
                    } else Color(0xFF94A3B8).copy(alpha = 0.35f),
                    disabledContentColor = if (isAnswerChecked) Color.White else textSecondary
                ),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 52.dp)
                    .testTag("quiz_check_answer_button")
            ) {
                Text(
                    text = when {
                        !isAnswerChecked -> "Cevapla"
                        currentIsCorrect -> "✓ Doğru!"
                        else -> "✗ Yanlış"
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            // Cevapla'ya basıldıktan hemen sonra yanında beliren Sonraki Soru / Bitir butonu
            if (isAnswerChecked) {
                Button(
                    onClick = {
                        QuizMediaHelper.stopAudioPlayback()
                        if (!isLastQuestion) {
                            currentIndex += 1
                        } else {
                            val res = DailyQuizPersistenceHelper.submitStudentQuiz(
                                context = context,
                                quiz = quiz,
                                student = student,
                                answers = collectedAnswers.toList(),
                                parentEmail = parentEmail,
                                parentName = parentName
                            )
                            submitResult = res
                            onCompleted(res)
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = when {
                            isLastQuestion && isLateMode -> Color(0xFF0D9488)
                            isLastQuestion -> Color(0xFFF59E0B)
                            else -> Color(0xFF6366F1)
                        }
                    ),
                    modifier = Modifier
                        .weight(1.25f)
                        .heightIn(min = 52.dp)
                        .testTag("quiz_next_or_finish_button")
                ) {
                    Text(
                        text = when {
                            isLastQuestion && isLateMode -> "Telafiyi Tamamla ✓"
                            isLastQuestion -> "Bitir ve Yıldızları Al ⭐"
                            else -> "Sonraki Soru"
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!isLastQuestion) {
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

private data class QuadStyle(
    val bg: Color,
    val border: Color,
    val badgeBg: Color,
    val badgeText: Color
)

@Composable
private fun ParentQuizCelebrationScreen(
    quiz: DailyQuiz,
    submission: DailyQuizSubmission,
    message: String,
    isDarkTheme: Boolean,
    onDone: () -> Unit
) {
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    val starsByCategory = remember(submission) {
        submission.answers
            .filter { it.isCorrect && it.earnedStars > 0 }
            .groupBy { it.categoryId }
            .map { (catId, list) -> StarCategory.findById(catId) to list.sumOf { it.earnedStars } }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        val isLate = submission.isLateSubmission
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(
                    if (isLate) {
                        Brush.linearGradient(listOf(Color(0xFF0D9488), Color(0xFF0EA5E9)))
                    } else {
                        Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFFB923C)))
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isLate) Icons.Default.School else Icons.Default.EmojiEvents,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(46.dp)
            )
        }

        Text(
            text = if (isLate) "Telafi Çözümü Tamamlandı!" else "Görev Tamamlandı! 🎉",
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = textPrimary
        )
        Text(
            text = message,
            fontSize = 14.sp,
            color = textSecondary,
            textAlign = TextAlign.Center
        )

        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = cardBg),
            border = BorderStroke(
                1.5.dp,
                if (isLate) Color(0xFF0D9488).copy(alpha = 0.45f) else Color(0xFFF59E0B).copy(alpha = 0.5f)
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${submission.correctCount}/${submission.totalQuestions}", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF10B981))
                        Text("Doğru", fontSize = 12.sp, color = textSecondary)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("%${submission.accuracyPercent}", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0EA5E9))
                        Text("Başarı", fontSize = 12.sp, color = textSecondary)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (isLate) "0 ⭐" else "+${submission.totalStarsEarned} ⭐",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isLate) textSecondary else Color(0xFFF59E0B)
                        )
                        Text(if (isLate) "Telafi" else "Kazanılan", fontSize = 12.sp, color = textSecondary)
                    }
                }

                if (isLate) {
                    HorizontalDivider()
                    Text(
                        text = "Doğru ve yanlışların ders bazlı Genel Başarı grafiğine işlendi. Yıldız ödülleri yalnızca belirlenen tarih aralığında çözülen görevlerde kazanılır.",
                        fontSize = 12.5.sp,
                        color = textSecondary,
                        lineHeight = 18.sp
                    )
                }

                if (starsByCategory.isNotEmpty() || submission.bonusStarsEarned > 0) {
                    HorizontalDivider()
                    Text(
                        text = "Kategorilere İşlenen Yıldızlar",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )
                    starsByCategory.forEach { (cat, stars) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(cat.icon, contentDescription = null, tint = Color(cat.colorHex), modifier = Modifier.size(18.dp))
                                Text(cat.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = textPrimary)
                            }
                            Text("+$stars ⭐", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFD97706))
                        }
                    }
                    if (submission.bonusStarsEarned > 0) {
                        val bonusCat = StarCategory.findById(quiz.bonusCategoryId)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "🎁 Tam Puan Bonusu (${bonusCat.name})",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF10B981)
                            )
                            Text(
                                text = "+${submission.bonusStarsEarned} ⭐",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF10B981)
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = onDone,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .testTag("quiz_celebration_done_button")
        ) {
            Text("Harika, Devam Et!", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun ParentQuizReviewScreen(
    classId: String,
    quiz: DailyQuiz,
    submission: DailyQuizSubmission,
    isDarkTheme: Boolean,
    onClose: () -> Unit
) {
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
    val answerByQId = remember(submission) { submission.answers.associateBy { it.questionId } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Geri", tint = textPrimary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(quiz.title, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = textPrimary)
                Text(
                    text = if (submission.isLateSubmission) {
                        "${submission.correctCount} Doğru • ${submission.wrongCount} Yanlış • Telafi (0 ⭐)"
                    } else {
                        "${submission.correctCount} Doğru • ${submission.wrongCount} Yanlış • +${submission.totalStarsEarned} ⭐"
                    },
                    fontSize = 12.sp,
                    color = Color(0xFF10B981),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 84.dp)
        ) {
            items(quiz.questions.size) { idx ->
                val q = quiz.questions[idx]
                val ans = answerByQId[q.id]
                val isCorrect = ans?.isCorrect == true
                val accent = if (isCorrect) Color(0xFF10B981) else Color(0xFFEF4444)
                val cat = StarCategory.findById(q.categoryId)

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(1.2.dp, accent.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${idx + 1}. Soru • ${cat.name}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                            Text(
                                text = if (isCorrect) "✅ Doğru (+${ans?.earnedStars ?: q.starReward} ⭐)" else "❌ Yanlış",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = accent
                            )
                        }
                        if (!q.imageMediaId.isNullOrBlank()) {
                            QuizPhotoAttachmentView(classId = classId, mediaId = q.imageMediaId, isDarkTheme = isDarkTheme, compact = true)
                        }
                        if (!q.audioMediaId.isNullOrBlank()) {
                            QuizAudioPlayerChip(classId = classId, mediaId = q.audioMediaId, label = "Soruyu Dinle", isDarkTheme = isDarkTheme)
                        }
                        if (q.prompt.isNotBlank()) {
                            Text(q.prompt, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textPrimary)
                        }

                        if (q.type == DailyQuestionType.SHORT_ANSWER) {
                            Text("Senin Cevabın: ${ans?.typedAnswer.orEmpty()}", fontSize = 13.sp, color = accent, fontWeight = FontWeight.SemiBold)
                            if (!isCorrect) {
                                Text("Doğru Cevap: ${q.correctTextAnswer}", fontSize = 13.sp, color = Color(0xFF10B981), fontWeight = FontWeight.Bold)
                            }
                        } else {
                            q.options.forEach { opt ->
                                val picked = ans?.selectedOptionId == opt.id
                                val realCorrect = q.correctOptionId == opt.id
                                if (picked || realCorrect) {
                                    val c = if (realCorrect) Color(0xFF10B981) else Color(0xFFEF4444)
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = c.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, c)
                                    ) {
                                        Text(
                                            text = "${if (realCorrect) "✅ Doğru Cevap" else "❌ Seçimin"}: ${opt.text.ifBlank { "Görsel/Sesli Şık" }}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = c,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (q.explanation.isNotBlank()) {
                            HorizontalDivider(color = borderCol)
                            Text("Öğretmen Notu: ${q.explanation}", fontSize = 12.sp, color = textSecondary)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Veli Kendi Öğrencisinin Birikimli Kategori Başarı ve Gelişim Ekranı.
 * Sınıf arkadaşlarıyla kıyaslama içermez; tamamen kendi gelişimine ve destek alanlarına odaklanır.
 */
@Composable
private fun ParentStudentMasteryView(
    student: Student,
    submissions: List<DailyQuizSubmission>,
    isDarkTheme: Boolean
) {
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    var selectedPeriod by remember { mutableStateOf(DailyQuizAnalyticsHelper.MasteryPeriod.ALL) }
    val summary = remember(student, submissions, selectedPeriod) {
        DailyQuizAnalyticsHelper.computeStudentMastery(
            student = student,
            allSubmissions = submissions,
            period = selectedPeriod
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        // Dönem Filtresi
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DailyQuizAnalyticsHelper.MasteryPeriod.entries.forEach { period ->
                    FilterChip(
                        selected = selectedPeriod == period,
                        onClick = { selectedPeriod = period },
                        label = { Text(period.label, fontSize = 12.sp) }
                    )
                }
            }
        }

        // Genel Özet Hero Kartı
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                border = BorderStroke(1.2.dp, Color(0xFF6366F1).copy(alpha = 0.45f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Genel Başarı Durumu", fontSize = 12.sp, color = textSecondary)
                            Text(
                                text = if (summary.totalQuestions > 0) "%${summary.accuracyPercent}" else "—",
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = masteryLevelColor(summary.level)
                            )
                        }
                        if (summary.streakDays > 0) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFF97316).copy(alpha = 0.14f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = Color(0xFFF97316), modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "${summary.streakDays} Gün Seri",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFEA580C)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatMiniItem("Çözülen", "${summary.totalQuestions}", Color(0xFF0EA5E9), textSecondary)
                        StatMiniItem("Doğru", "${summary.correctCount}", Color(0xFF10B981), textSecondary)
                        StatMiniItem("Yanlış", "${summary.wrongCount}", Color(0xFFEF4444), textSecondary)
                        StatMiniItem("Yıldız", "${summary.totalStarsEarned} ⭐", Color(0xFFF59E0B), textSecondary)
                    }
                }
            }
        }

        // Yapıcı Veli Rehberlik Kutusu (En Güçlü & Birlikte Destekleyelim)
        if (summary.strongestCategory != null || summary.supportNeededCategory != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    summary.strongestCategory?.let { st ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF10B981).copy(alpha = if (isDarkTheme) 0.18f else 0.11f),
                            border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.4f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "🌟 En Güçlü Alanı: ${st.categoryName}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857)
                                )
                                Text(
                                    text = "${st.totalQuestions} soruda ${st.correctCount} doğru (%${st.accuracyPercent}) ile harika bir ilerleme gösteriyor!",
                                    fontSize = 12.sp,
                                    color = textPrimary
                                )
                            }
                        }
                    }
                    summary.supportNeededCategory?.let { sp ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFF59E0B).copy(alpha = if (isDarkTheme) 0.18f else 0.12f),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "💡 Birlikte Destekleyelim: ${sp.categoryName}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                                )
                                Text(
                                    text = "Bu alanda %${sp.accuracyPercent} başarı (${sp.wrongCount} yanlış) bulunuyor. Evde kısa tekrarlarla hızla güçlendirebilirsiniz.",
                                    fontSize = 12.sp,
                                    color = textPrimary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Ders / Kategori Bazlı Birikimli İlerleme Kartları
        item {
            Text(
                text = "Kategori Bazlı Birikimli Gelişim",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary
            )
        }

        if (summary.categoryStats.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(1.dp, borderCol)
                ) {
                    Text(
                        text = "Henüz çözülmüş soru bulunmuyor. Günün Soruları çözüldükçe her dersin birikimli başarısı burada otomatik olarak oluşacaktır.",
                        fontSize = 13.sp,
                        color = textSecondary,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(summary.categoryStats, key = { it.categoryId }) { stat ->
                val cat = StarCategory.findById(stat.categoryId)
                val levelCol = masteryLevelColor(stat.level)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(1.dp, borderCol)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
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
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(cat.colorHex).copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(cat.icon, contentDescription = null, tint = Color(cat.colorHex), modifier = Modifier.size(18.dp))
                                }
                                Column {
                                    Text(cat.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textPrimary)
                                    Text(
                                        text = "${stat.totalQuestions} Soru • ${stat.correctCount} Doğru • ${stat.wrongCount} Yanlış",
                                        fontSize = 11.sp,
                                        color = textSecondary
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "%${stat.accuracyPercent}",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = levelCol
                                )
                                Text(
                                    text = "+${stat.totalStarsEarned} ⭐",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFD97706)
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { stat.accuracyPercent / 100f },
                            color = levelCol,
                            trackColor = levelCol.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMiniItem(label: String, value: String, color: Color, labelColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = color)
        Text(label, fontSize = 11.sp, color = labelColor)
    }
}
