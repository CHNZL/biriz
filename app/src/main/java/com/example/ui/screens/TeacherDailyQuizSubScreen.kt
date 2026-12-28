package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DailyQuestionType
import com.example.data.model.DailyQuiz
import com.example.data.model.DailyQuizSubmission
import com.example.data.model.NotificationType
import com.example.data.model.StarCategory
import com.example.data.model.Student
import com.example.ui.components.DailyQuizDatePickerCard
import com.example.ui.components.DailyQuizStartDateFilterBar
import com.example.util.CloudflarePushRelayHelper
import com.example.util.DailyQuizAnalyticsHelper
import com.example.util.DailyQuizPersistenceHelper
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Öğretmen Paneli -> Ders -> Günün Soruları Ana Ekranı.
 * 3 alt bölüm sunar:
 * 1) Sorular & Planla (Bugün, ileri tarihli planlananlar ve geçmiş paketler)
 * 2) Günlük Rapor (Çözenler / Çözmeyenler / Soru bazlı zorlanma analizi)
 * 3) Genel Başarı (Tüm sınıfın tek sayfada kategori bazlı birikimli başarı haritası)
 */
@Composable
fun TeacherDailyQuizSubScreen(
    classId: String,
    teacherName: String,
    students: List<Student>,
    isDarkTheme: Boolean,
    initialDraftQuiz: DailyQuiz? = null,
    onDraftConsumed: () -> Unit = {}
) {
    val context = LocalContext.current

    var quizzes by remember(classId) {
        mutableStateOf(DailyQuizPersistenceHelper.loadQuizzes(context, classId))
    }
    var submissions by remember(classId) {
        mutableStateOf(DailyQuizPersistenceHelper.loadSubmissions(context, classId))
    }

    // Firestore gerçek zamanlı dinleyicileri
    DisposableEffect(classId) {
        val quizReg = DailyQuizPersistenceHelper.observeFirestoreQuizzes(context, classId) { updated ->
            quizzes = updated
        }
        val subReg = DailyQuizPersistenceHelper.observeFirestoreSubmissions(context, classId) { updated ->
            submissions = updated
        }
        onDispose {
            quizReg?.remove()
            subReg?.remove()
        }
    }

    var starRecords by remember(classId) {
        mutableStateOf(com.example.data.repository.StarRewardPersistenceHelper.loadStarRecords(context, classId))
    }
    LaunchedEffect(classId, submissions.size) {
        starRecords = com.example.data.repository.StarRewardPersistenceHelper.loadStarRecords(context, classId)
    }

    val missedStarItems = remember(quizzes, submissions, students, starRecords) {
        DailyQuizAnalyticsHelper.findMismarkedLateSubmissions(
            quizzes = quizzes,
            submissions = submissions,
            students = students,
            existingStarRecords = starRecords
        )
    }
    val missedStarItemsBySubmissionId = remember(missedStarItems) {
        missedStarItems.associateBy { it.originalSubmission.id }
    }

    val coroutineScope = rememberCoroutineScope()
    var isRefreshing by remember { mutableStateOf(false) }

    var selectedTab by remember { mutableIntStateOf(0) } // 0: Sorular & Planla, 1: Günlük Rapor, 2: Genel Başarı
    var editorQuiz by remember { mutableStateOf<DailyQuiz?>(null) }
    var isEditorOpen by remember { mutableStateOf(false) }
    var deleteConfirmQuiz by remember { mutableStateOf<DailyQuiz?>(null) }
    var deadlineEditQuiz by remember { mutableStateOf<DailyQuiz?>(null) }

    LaunchedEffect(initialDraftQuiz?.id) {
        if (initialDraftQuiz != null) {
            editorQuiz = initialDraftQuiz
            isEditorOpen = true
            onDraftConsumed()
            Toast.makeText(
                context,
                "📷 Kitapçıktan sorunun fotoğrafını ekleyip kaydedebilirsiniz!",
                Toast.LENGTH_LONG
            ).show()
        }
    }
    var selectedReportQuizId by remember { mutableStateOf<String?>(null) }
    var selectedStudentMastery by remember { mutableStateOf<DailyQuizAnalyticsHelper.StudentMasterySummary?>(null) }
    var showMissedStarsRecoveryDialog by remember { mutableStateOf(false) }
    var lastRecoveryResult by remember { mutableStateOf<DailyQuizPersistenceHelper.MissedQuizStarRecoveryResult?>(null) }

    fun executeMissedStarsRecovery(itemsToRecover: List<DailyQuizAnalyticsHelper.MissedQuizStarRecoveryItem>) {
        if (itemsToRecover.isEmpty()) return
        val res = DailyQuizPersistenceHelper.recoverMissedQuizStars(
            context = context,
            classId = classId,
            items = itemsToRecover
        )
        submissions = res.updatedSubmissions
        starRecords = com.example.data.repository.StarRewardPersistenceHelper.loadStarRecords(context, classId)
        showMissedStarsRecoveryDialog = false
        lastRecoveryResult = res
        val toastText = if (res.totalStarsAwarded > 0) {
            "⭐ ${res.repairedSubmissionCount} öğrenci için toplam +${res.totalStarsAwarded} yıldız verildi!"
        } else {
            "✅ ${res.repairedSubmissionCount} telafi kaydı düzeltildi."
        }
        Toast.makeText(context, toastText, Toast.LENGTH_LONG).show()
    }

    // Tam geçmiş henüz indirilmediyse veya seçili görev bugün hâlâ aktifse, canlı pencere dışına düşebilecek
    // görevlerin çözümlerini tek seferlik (5 dk önbellekli) olarak tamamla
    LaunchedEffect(classId, selectedTab, selectedReportQuizId, quizzes.size) {
        val targetQuizId = selectedReportQuizId?.trim().orEmpty()
        if (selectedTab != 1 || targetQuizId.isBlank()) return@LaunchedEffect
        val newestTwoIds = quizzes.take(2).map { it.id }.toSet()
        if (targetQuizId !in newestTwoIds) {
            val targetQuiz = quizzes.firstOrNull { it.id == targetQuizId }
            val isTargetActiveToday = targetQuiz != null &&
                DailyQuizAnalyticsHelper.getQuizLifecycleStatus(targetQuiz) ==
                DailyQuizAnalyticsHelper.QuizLifecycleStatus.ACTIVE_TODAY
            val backfillDone = DailyQuizPersistenceHelper.hasCompletedSubmissionFullBackfillV2(context, classId)
            if (!backfillDone || isTargetActiveToday) {
                DailyQuizPersistenceHelper.fetchSubmissionsForQuizFromCloud(
                    context = context,
                    classId = classId,
                    quizId = targetQuizId,
                    force = false
                ).onSuccess { merged ->
                    if (merged.size >= submissions.size) {
                        submissions = merged
                    }
                }
            }
        }
    }

    val todayKey = DailyQuizAnalyticsHelper.todayDateKey()
    val startDateOptions = remember(quizzes, todayKey) {
        DailyQuizAnalyticsHelper.collectStartDateOptions(quizzes, todayKey)
    }
    var selectedStartDateKey by remember(classId) {
        mutableStateOf(
            DailyQuizAnalyticsHelper.resolveDefaultTeacherStartDateKey(
                options = DailyQuizAnalyticsHelper.collectStartDateOptions(quizzes, todayKey),
                quizzes = quizzes,
                todayKey = todayKey
            )
        )
    }
    var hasUserSelectedDateFilter by remember(classId) { mutableStateOf(false) }

    LaunchedEffect(startDateOptions, todayKey) {
        val availableKeys = startDateOptions.map { it.dateKey }.toSet()
        if (!hasUserSelectedDateFilter) {
            selectedStartDateKey = DailyQuizAnalyticsHelper.resolveDefaultTeacherStartDateKey(
                options = startDateOptions,
                quizzes = quizzes,
                todayKey = todayKey
            )
        } else if (selectedStartDateKey != null && selectedStartDateKey !in availableKeys) {
            selectedStartDateKey = DailyQuizAnalyticsHelper.resolveDefaultTeacherStartDateKey(
                options = startDateOptions,
                quizzes = quizzes,
                todayKey = todayKey
            )
        }
    }

    // Tam ekran soru düzenleyici açıksa onu göster
    if (isEditorOpen) {
        val currentSolvedCount = editorQuiz?.let { eq -> submissions.count { it.quizId == eq.id } } ?: 0
        TeacherDailyQuizEditorScreen(
            classId = classId,
            teacherName = teacherName,
            initialQuiz = editorQuiz,
            isDarkTheme = isDarkTheme,
            existingSubmissionCount = currentSolvedCount,
            onDismiss = {
                isEditorOpen = false
                editorQuiz = null
            },
            onSave = { savedQuiz, pendingAssets ->
                quizzes = DailyQuizPersistenceHelper.saveQuiz(context, classId, savedQuiz, pendingAssets)
                if (selectedStartDateKey != null && savedQuiz.publishDateKey.trim().length == 10) {
                    selectedStartDateKey = savedQuiz.publishDateKey.trim()
                    hasUserSelectedDateFilter = true
                }
                isEditorOpen = false
                editorQuiz = null
                val status = DailyQuizAnalyticsHelper.getQuizLifecycleStatus(savedQuiz)
                val rangeText = DailyQuizAnalyticsHelper.formatDateRangeForDisplay(
                    savedQuiz.publishDateKey,
                    savedQuiz.effectiveEndDateKey
                )
                val msg = if (status == DailyQuizAnalyticsHelper.QuizLifecycleStatus.SCHEDULED) {
                    "📅 İleri tarih ($rangeText) için planlandı!"
                } else {
                    "⭐ Günün Yıldızlı Soruları yayınlandı ($rangeText)!"
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        )
        return
    }

    val cardBg = if (isDarkTheme) Color(0xFF111827) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF1F2D45) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
    val activeTodayCount = remember(quizzes, todayKey) {
        quizzes.count {
            DailyQuizAnalyticsHelper.getQuizLifecycleStatus(it, todayKey) ==
                DailyQuizAnalyticsHelper.QuizLifecycleStatus.ACTIVE_TODAY
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Canlı Ocean-Teal Hero Kartı
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.Transparent,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CommDesignTokens.heroGradient(isDarkTheme))
            ) {
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .align(Alignment.TopEnd)
                        .offset(x = 24.dp, y = (-24).dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Quiz,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Günün Soruları",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${quizzes.size} paket • $activeTodayCount aktif • ${submissions.size} çözüm",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.80f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Modern Segmented Tab Çubuğu (48.dp dokunma alanı)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFEFF4F9),
            border = BorderStroke(1.dp, borderCol),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val tabs = listOf(
                    Triple(0, "Sorular", Icons.Default.Quiz),
                    Triple(1, "Rapor", Icons.Default.Assessment),
                    Triple(2, "Başarı", Icons.Default.Insights)
                )
                tabs.forEach { (idx, label, icon) ->
                    val active = selectedTab == idx
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) Color(0xFF0E7490) else Color.Transparent,
                        shadowElevation = if (active) 3.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .testTag("teacher_daily_quiz_tab_$idx")
                            .clickable { selectedTab = idx }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (active) Color.White else textSecondary,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Black else FontWeight.Bold,
                                color = if (active) Color.White else textPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Süresiz / Aktif Görevde Yanlışlıkla Telafi (0 ⭐) İşlenen Öğrenciler İçin Kurtarma Uyarısı
        if (missedStarItems.isNotEmpty()) {
            val totalPendingMissingStars = missedStarItems.sumOf { it.totalMissingStars }
            val previewNames = missedStarItems.take(3).joinToString(", ") { item ->
                val num = item.repairedSubmission.studentNumber.takeIf { it.isNotBlank() }?.let { "$it " } ?: ""
                val starPart = if (item.totalMissingStars > 0) " (+${item.totalMissingStars} ⭐)" else ""
                "$num${item.repairedSubmission.studentName}$starPart"
            }
            val extraCount = (missedStarItems.size - 3).coerceAtLeast(0)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFEF4444).copy(alpha = if (isDarkTheme) 0.18f else 0.09f),
                border = BorderStroke(1.2.dp, Color(0xFFEF4444).copy(alpha = 0.50f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("missed_quiz_stars_banner")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = "Eksik yıldız uyarısı",
                            tint = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFDC2626),
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Eksik Yıldız Tespit Edildi (${missedStarItems.size} kayıt • +$totalPendingMissingStars ⭐)",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isDarkTheme) Color(0xFFFECACA) else Color(0xFF991B1B)
                            )
                            Text(
                                text = "Süresiz/aktif görevde eski sürüm veli uygulaması nedeniyle Telafi (0 ⭐) işlenen öğrenciler: $previewNames" +
                                    if (extraCount > 0) " ve +$extraCount kişi daha" else "",
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = textPrimary
                            )
                        }
                    }
                    Button(
                        onClick = { showMissedStarsRecoveryDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 42.dp)
                            .testTag("missed_quiz_stars_open_recovery_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = Color(0xFFFDE68A),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (totalPendingMissingStars > 0) {
                                "Listeyi İncele ve Eksik Yıldızları Ver (+$totalPendingMissingStars ⭐)"
                            } else {
                                "Telafi Kayıtlarını İncele ve Düzelt (${missedStarItems.size})"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> TeacherQuizListSection(
                quizzes = quizzes,
                submissions = submissions,
                totalStudents = students.size,
                startDateOptions = startDateOptions,
                selectedStartDateKey = selectedStartDateKey,
                onSelectStartDateKey = { picked ->
                    selectedStartDateKey = picked
                    hasUserSelectedDateFilter = true
                },
                isDarkTheme = isDarkTheme,
                isRefreshing = isRefreshing,
                onRefresh = {
                    if (!isRefreshing) {
                        isRefreshing = true
                        coroutineScope.launch {
                            val quizRes = DailyQuizPersistenceHelper.refreshQuizzesFromCloud(context, classId, force = true)
                            quizRes.onSuccess { quizzes = it }
                            val subRes = DailyQuizPersistenceHelper.refreshSubmissionsFromCloud(context, classId, force = true)
                            subRes.onSuccess { submissions = it }
                            isRefreshing = false
                            val msg = when {
                                com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown() ->
                                    com.example.util.FirestoreQuotaGuard.QUOTA_USER_MESSAGE
                                quizRes.isSuccess || subRes.isSuccess -> "Günün soruları güncellendi."
                                else -> "Sunucuya ulaşılamadı, yerel kayıtlar gösteriliyor."
                            }
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onCreateNew = {
                    editorQuiz = null
                    isEditorOpen = true
                },
                onEditDateRange = { quiz ->
                    deadlineEditQuiz = quiz
                },
                onEditQuiz = { quiz ->
                    editorQuiz = quiz
                    isEditorOpen = true
                },
                onDuplicateQuiz = { quiz ->
                    val today = DailyQuizAnalyticsHelper.todayDateKey()
                    editorQuiz = quiz.copy(
                        id = "dq_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                        title = "${quiz.title} (Kopya)",
                        publishDateKey = today,
                        endDateKey = DailyQuiz.UNLIMITED_END_DATE_KEY,
                        createdAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis()
                    )
                    isEditorOpen = true
                },
                onOpenReport = { quiz ->
                    selectedReportQuizId = quiz.id
                    if (selectedStartDateKey != null && quiz.publishDateKey.trim().length == 10) {
                        selectedStartDateKey = quiz.publishDateKey.trim()
                        hasUserSelectedDateFilter = true
                    }
                    selectedTab = 1
                },
                onDeleteQuiz = { quiz ->
                    deleteConfirmQuiz = quiz
                }
            )

            1 -> TeacherDailyReportSection(
                classId = classId,
                teacherName = teacherName,
                quizzes = quizzes,
                students = students,
                submissions = submissions,
                missedStarItemsBySubmissionId = missedStarItemsBySubmissionId,
                onRecoverSingleSubmission = { recoveryItem ->
                    executeMissedStarsRecovery(listOf(recoveryItem))
                },
                startDateOptions = startDateOptions,
                selectedStartDateKey = selectedStartDateKey,
                onSelectStartDateKey = { picked ->
                    selectedStartDateKey = picked
                    hasUserSelectedDateFilter = true
                },
                selectedQuizId = selectedReportQuizId,
                onSelectQuizId = { selectedReportQuizId = it },
                onCreateReinforcementQuiz = { draftQuiz ->
                    editorQuiz = draftQuiz
                    isEditorOpen = true
                },
                isDarkTheme = isDarkTheme
            )

            2 -> TeacherClassMasterySection(
                quizzes = quizzes,
                students = students,
                submissions = submissions,
                isDarkTheme = isDarkTheme,
                onSelectStudent = { selectedStudentMastery = it }
            )
        }
    }

    // Silme Onayı (Full-bleed Crimson Gradient Dialog)
    val toDelete = deleteConfirmQuiz
    if (toDelete != null) {
        Dialog(
            onDismissRequest = { deleteConfirmQuiz = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cardBg,
                border = BorderStroke(1.dp, borderCol),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth(0.90f)
                    .widthIn(max = 420.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CommGradientDialogHeader(
                        title = "Paketi Sil",
                        subtitle = toDelete.title,
                        icon = Icons.Default.Delete,
                        gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                        onDismiss = { deleteConfirmQuiz = null }
                    )
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "\"${toDelete.title}\" paketi silinecek. Daha önce kazanılan öğrenci yıldızları korunur.",
                            fontSize = 13.5.sp,
                            color = textPrimary,
                            lineHeight = 19.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { deleteConfirmQuiz = null },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, borderCol),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Text("Vazgeç", fontWeight = FontWeight.Bold)
                            }
                            CommGradientActionButton(
                                text = "Sil",
                                icon = Icons.Default.Delete,
                                gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                                onClick = {
                                    quizzes = DailyQuizPersistenceHelper.deleteQuiz(context, classId, toDelete.id)
                                    deleteConfirmQuiz = null
                                    Toast.makeText(context, "Soru paketi silindi.", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.weight(1.2f)
                            )
                        }
                    }
                }
            }
        }
    }

    // Mevcut / Cevaplanmış Etkinlik İçin Hızlı Bitiş Süresi Düzenleme Diyaloğu
    val quickDateQuiz = deadlineEditQuiz
    if (quickDateQuiz != null) {
        val solvedCountForQuiz = submissions.count { it.quizId == quickDateQuiz.id }
        QuickQuizDateRangeDialog(
            quiz = quickDateQuiz,
            solvedCount = solvedCountForQuiz,
            totalStudents = students.size,
            isDarkTheme = isDarkTheme,
            onDismiss = { deadlineEditQuiz = null },
            onSaveRange = { newStart, newEnd ->
                quizzes = DailyQuizPersistenceHelper.updateQuizDateRange(
                    context = context,
                    classId = classId,
                    quizId = quickDateQuiz.id,
                    publishDateKey = newStart,
                    endDateKey = newEnd
                )
                if (selectedStartDateKey != null && newStart.trim().length == 10) {
                    selectedStartDateKey = newStart.trim()
                    hasUserSelectedDateFilter = true
                }
                deadlineEditQuiz = null
                val rangeStr = DailyQuizAnalyticsHelper.formatDateRangeForDisplay(newStart, newEnd)
                Toast.makeText(
                    context,
                    "✅ Yıldızlı etkinlik süresi güncellendi ($rangeStr)",
                    Toast.LENGTH_LONG
                ).show()
            }
        )
    }

    // Öğrenci Kişisel Birikimli Başarı Karnesi Diyaloğu
    val detailStudent = selectedStudentMastery
    if (detailStudent != null) {
        StudentMasteryDetailDialog(
            summary = detailStudent,
            isDarkTheme = isDarkTheme,
            onDismiss = { selectedStudentMastery = null }
        )
    }

    // Eksik Yıldız Kurtarma Onay Diyaloğu (Tüm etkilenen öğrencileri listeler)
    if (showMissedStarsRecoveryDialog && missedStarItems.isNotEmpty()) {
        MissedQuizStarsRecoveryDialog(
            items = missedStarItems,
            isDarkTheme = isDarkTheme,
            onDismiss = { showMissedStarsRecoveryDialog = false },
            onRecoverAll = { executeMissedStarsRecovery(missedStarItems) },
            onRecoverSingle = { singleItem -> executeMissedStarsRecovery(listOf(singleItem)) }
        )
    }

    // Yıldız Verilen Öğrencilerin Kesin Özet Listesi (Öğretmenin yıldız geçmişini kontrol edebilmesi için)
    val completedRecovery = lastRecoveryResult
    if (completedRecovery != null) {
        MissedQuizStarsAwardedSummaryDialog(
            result = completedRecovery,
            isDarkTheme = isDarkTheme,
            onDismiss = { lastRecoveryResult = null }
        )
    }
}

@Composable
private fun TeacherQuizListSection(
    quizzes: List<DailyQuiz>,
    submissions: List<DailyQuizSubmission>,
    totalStudents: Int,
    startDateOptions: List<DailyQuizAnalyticsHelper.QuizStartDateOption>,
    selectedStartDateKey: String?,
    onSelectStartDateKey: (String?) -> Unit,
    isDarkTheme: Boolean,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onCreateNew: () -> Unit,
    onEditDateRange: (DailyQuiz) -> Unit,
    onEditQuiz: (DailyQuiz) -> Unit,
    onDuplicateQuiz: (DailyQuiz) -> Unit,
    onOpenReport: (DailyQuiz) -> Unit,
    onDeleteQuiz: (DailyQuiz) -> Unit
) {
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
    val todayKey = DailyQuizAnalyticsHelper.todayDateKey()

    val filteredQuizzes = remember(quizzes, selectedStartDateKey) {
        if (selectedStartDateKey == null) quizzes
        else quizzes.filter { it.publishDateKey.trim() == selectedStartDateKey }
    }
    val otherActiveMultiDayCount = remember(quizzes, selectedStartDateKey, todayKey) {
        if (selectedStartDateKey == null) 0
        else quizzes.count {
            it.publishDateKey.trim() != selectedStartDateKey &&
                DailyQuizAnalyticsHelper.getQuizLifecycleStatus(it, todayKey) ==
                DailyQuizAnalyticsHelper.QuizLifecycleStatus.ACTIVE_TODAY
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        // Yeni Soru Paketi Oluşturma Butonu + Yenile
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CommGradientActionButton(
                    text = "Yeni Soru Paketi",
                    icon = Icons.Default.Add,
                    gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                    onClick = onCreateNew,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("create_daily_quiz_button")
                )
                Surface(
                    onClick = { if (!isRefreshing) onRefresh() },
                    shape = RoundedCornerShape(14.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, borderCol),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("teacher_daily_quiz_refresh_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isRefreshing) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Sunucudan yenile",
                                tint = textPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        if (quizzes.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(1.dp, borderCol)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Henüz Günün Sorusu Hazırlanmadı",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                        Text(
                            text = "Bugün veya ileri bir tarih için fotoğraf ve ses destekli sorular hazırlayın; öğrenciler çözdükçe ders kategorilerine yıldızlar otomatik işlensin.",
                            fontSize = 12.sp,
                            color = textSecondary
                        )
                    }
                }
            }
        } else {
            if (startDateOptions.isNotEmpty()) {
                item(key = "teacher_start_date_filter_bar") {
                    DailyQuizStartDateFilterBar(
                        options = startDateOptions,
                        totalQuizCount = quizzes.size,
                        selectedDateKey = selectedStartDateKey,
                        onSelectDateKey = onSelectStartDateKey,
                        isDarkTheme = isDarkTheme,
                        testTagPrefix = "teacher_daily_quiz_date_filter"
                    )
                }
            }

            if (otherActiveMultiDayCount > 0) {
                item(key = "other_active_multiday_hint") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF10B981).copy(alpha = if (isDarkTheme) 0.16f else 0.10f),
                        border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .testTag("other_active_multiday_quizzes_hint")
                            .clickable { onSelectStartDateKey(null) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = Color(0xFF10B981),
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Başka başlangıç günlerinden bugün hâlâ aktif $otherActiveMultiDayCount paket var",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDarkTheme) Color(0xFFA7F3D0) else Color(0xFF047857)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Tümünü Gör",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF10B981)
                            )
                        }
                    }
                }
            }

            items(filteredQuizzes, key = { it.id }) { quiz ->
                val status = DailyQuizAnalyticsHelper.getQuizLifecycleStatus(quiz, todayKey)
                val statusColor = when (status) {
                    DailyQuizAnalyticsHelper.QuizLifecycleStatus.ACTIVE_TODAY -> Color(0xFF10B981)
                    DailyQuizAnalyticsHelper.QuizLifecycleStatus.SCHEDULED -> Color(0xFF0EA5E9)
                    DailyQuizAnalyticsHelper.QuizLifecycleStatus.PAST -> Color(0xFF64748B)
                }
                val dateRangeLabel = DailyQuizAnalyticsHelper.formatDateRangeForDisplay(
                    quiz.publishDateKey,
                    quiz.effectiveEndDateKey
                )
                val solvedCount = submissions.count { it.quizId == quiz.id }
                val hasImages = quiz.questions.any { q -> q.imageMediaId != null || q.options.any { it.imageMediaId != null } }
                val hasAudio = quiz.questions.any { q -> q.audioMediaId != null || q.options.any { it.audioMediaId != null } }
                val distinctCats = quiz.questions.map { StarCategory.findById(it.categoryId) }.distinctBy { it.id }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
                    shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .fillMaxHeight()
                                .background(statusColor)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = statusColor.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .clickable { onEditDateRange(quiz) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (status == DailyQuizAnalyticsHelper.QuizLifecycleStatus.SCHEDULED) {
                                                Icons.Default.Schedule
                                            } else Icons.Default.CalendarMonth,
                                            contentDescription = null,
                                            tint = statusColor,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "$dateRangeLabel • ${status.label}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = statusColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "$solvedCount / $totalStudents",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (solvedCount > 0) Color(0xFF10B981) else textSecondary
                                )
                            }

                            Text(
                                text = quiz.title,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                InfoPill("${quiz.questions.size} Soru", Color(0xFF6366F1), isDarkTheme)
                                InfoPill("Maks. ${quiz.maxEarnableStars} ⭐", Color(0xFFF59E0B), isDarkTheme)
                                if (quiz.bonusEnabled && quiz.bonusStars > 0) {
                                    InfoPill("+${quiz.bonusStars} Bonus", Color(0xFF10B981), isDarkTheme)
                                }
                                if (hasImages) InfoPill("Görselli", Color(0xFF0EA5E9), isDarkTheme)
                                if (hasAudio) InfoPill("Sesli", Color(0xFFEC4899), isDarkTheme)
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                distinctCats.forEach { cat ->
                                    val c = Color(cat.colorHex)
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = c.copy(alpha = 0.12f)
                                    ) {
                                        Text(
                                            text = cat.name,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = c,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            HorizontalDivider(color = borderCol)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilledTonalButton(
                                    onClick = { onEditDateRange(quiz) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = Color(0xFFF59E0B).copy(alpha = if (isDarkTheme) 0.24f else 0.15f),
                                        contentColor = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("extend_quiz_deadline_button_${quiz.id}")
                                ) {
                                    Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Süre", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = { onOpenReport(quiz) },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(0.95f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.Assessment, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Rapor", fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                                IconButton(onClick = { onEditQuiz(quiz) }) {
                                    Icon(
                                        imageVector = Icons.Default.Edit,
                                        contentDescription = "Soruları düzenle",
                                        tint = Color(0xFF0EA5E9),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(onClick = { onDuplicateQuiz(quiz) }) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Kopyala",
                                        tint = textSecondary,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                IconButton(onClick = { onDeleteQuiz(quiz) }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Sil",
                                        tint = Color(0xFFEF4444),
                                        modifier = Modifier.size(19.dp)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeacherDailyReportSection(
    classId: String,
    teacherName: String,
    quizzes: List<DailyQuiz>,
    students: List<Student>,
    submissions: List<DailyQuizSubmission>,
    missedStarItemsBySubmissionId: Map<String, DailyQuizAnalyticsHelper.MissedQuizStarRecoveryItem> = emptyMap(),
    onRecoverSingleSubmission: (DailyQuizAnalyticsHelper.MissedQuizStarRecoveryItem) -> Unit = {},
    startDateOptions: List<DailyQuizAnalyticsHelper.QuizStartDateOption>,
    selectedStartDateKey: String?,
    onSelectStartDateKey: (String?) -> Unit,
    selectedQuizId: String?,
    onSelectQuizId: (String) -> Unit,
    onCreateReinforcementQuiz: (DailyQuiz) -> Unit,
    isDarkTheme: Boolean
) {
    val context = LocalContext.current
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val subtleSurfaceBg = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    if (quizzes.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Rapor görüntülemek için önce bir Günün Sorusu paketi oluşturun.", color = textSecondary, fontSize = 13.sp)
        }
        return
    }

    val filteredQuizzes = remember(quizzes, selectedStartDateKey) {
        if (selectedStartDateKey == null) quizzes
        else quizzes.filter { it.publishDateKey.trim() == selectedStartDateKey }
    }
    val effectiveQuizzes = if (filteredQuizzes.isNotEmpty()) filteredQuizzes else quizzes
    val activeQuiz = effectiveQuizzes.firstOrNull { it.id == selectedQuizId } ?: effectiveQuizzes.first()

    LaunchedEffect(activeQuiz.id, selectedQuizId) {
        if (selectedQuizId != activeQuiz.id) {
            onSelectQuizId(activeQuiz.id)
        }
    }

    val report = remember(activeQuiz, students, submissions) {
        DailyQuizAnalyticsHelper.computeDailyQuizReport(activeQuiz, students, submissions)
    }
    val bankItems = remember(activeQuiz.id) {
        com.example.util.DailyQuizQuestionBankHelper.loadBank(context)
    }
    val weakCategoryInsights = remember(report, bankItems) {
        com.example.util.ReinforcementQuizBuilder.analyzeWeakCategoriesAndSuggest(
            report = report,
            bankItems = bankItems
        )
    }

    var expandedQuestionIds by remember(activeQuiz.id) { mutableStateOf<Set<String>>(emptySet()) }
    var showReminderConfirmDialog by remember(activeQuiz.id) { mutableStateOf(false) }
    var showSmartBoardReviewDialog by remember(activeQuiz.id) { mutableStateOf(false) }
    val reminderPrefs = remember(context) {
        context.getSharedPreferences("biriz_quiz_reminder_prefs", android.content.Context.MODE_PRIVATE)
    }
    val reminderPrefKey = remember(classId, activeQuiz.id) { "last_remind_${classId}_${activeQuiz.id}" }
    var lastReminderSentMs by remember(reminderPrefKey) {
        mutableLongStateOf(reminderPrefs.getLong(reminderPrefKey, 0L))
    }
    val nowMs = System.currentTimeMillis()
    val isReminderCoolingDown = DailyQuizAnalyticsHelper.isReminderOnCooldown(lastReminderSentMs, nowMs)
    val remainingCooldownMin = DailyQuizAnalyticsHelper.remainingReminderCooldownMinutes(lastReminderSentMs, nowMs)
    val reminderPlan = remember(activeQuiz, report.unsolvedStudents) {
        DailyQuizAnalyticsHelper.buildUnsolvedReminderPlan(
            quiz = activeQuiz,
            unsolvedStudents = report.unsolvedStudents
        )
    }

    if (showSmartBoardReviewDialog) {
        com.example.ui.components.DailyQuizSmartBoardReviewDialog(
            classId = classId,
            quiz = activeQuiz,
            submissions = submissions,
            totalStudents = students.size,
            isDarkTheme = isDarkTheme,
            onDismiss = { showSmartBoardReviewDialog = false }
        )
    }

    if (showReminderConfirmDialog && reminderPlan.targetStudentIds.isNotEmpty()) {
        val royalGradient = CommDesignTokens.royalGradient(isDarkTheme)
        Dialog(
            onDismissRequest = { showReminderConfirmDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 460.dp)
                    .padding(vertical = 20.dp),
                shape = RoundedCornerShape(24.dp),
                color = CommDesignTokens.dialogSurface(isDarkTheme),
                shadowElevation = 18.dp,
                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CommGradientDialogHeader(
                        title = "Çözmeyenlere Hatırlatma Gönder",
                        subtitle = "${report.unsolvedStudents.size} Öğrenci Velisine Bildirim",
                        icon = Icons.Default.NotificationsActive,
                        gradient = royalGradient,
                        onDismiss = { showReminderConfirmDialog = false }
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = buildString {
                                append("Henüz çözmeyen ${report.unsolvedStudents.size} öğrencinin velisine nazik bildirim gönderilecektir.")
                                if (reminderPlan.unlinkedCount > 0) {
                                    append(" (${reminderPlan.linkedCount} bağlı veli, ${reminderPlan.unlinkedCount} öğrencide veli henüz bağlı değil.)")
                                }
                            },
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = textPrimary
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = subtleSurfaceBg,
                            border = BorderStroke(1.dp, borderCol)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = reminderPlan.title,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                                Text(
                                    text = reminderPlan.body,
                                    fontSize = 12.sp,
                                    color = textSecondary,
                                    lineHeight = 17.sp
                                )
                            }
                        }
                        Text(
                            text = "⚡ Mevcut anlık bildirim hattını kullanır, veritabanı kotası harcamaz.",
                            fontSize = 11.5.sp,
                            color = Color(0xFF10B981),
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showReminderConfirmDialog = false },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Vazgeç", fontWeight = FontWeight.SemiBold)
                            }
                            CommGradientActionButton(
                                text = "Gönder (${report.unsolvedStudents.size})",
                                icon = Icons.Default.NotificationsActive,
                                gradient = royalGradient,
                                onClick = {
                                    val sendNow = System.currentTimeMillis()
                                    val freshPlan = DailyQuizAnalyticsHelper.buildUnsolvedReminderPlan(
                                        quiz = activeQuiz,
                                        unsolvedStudents = report.unsolvedStudents,
                                        nowMs = sendNow
                                    )
                                    CloudflarePushRelayHelper.notifyPush(
                                        classId = classId,
                                        targetRole = "parent",
                                        targetStudentIds = freshPlan.targetStudentIds,
                                        title = freshPlan.title,
                                        body = freshPlan.body,
                                        type = NotificationType.ANNOUNCEMENT,
                                        notifId = freshPlan.notifId,
                                        targetSubPage = "DAILY_QUIZ",
                                        targetId = activeQuiz.id
                                    )
                                    reminderPrefs.edit().putLong(reminderPrefKey, sendNow).apply()
                                    lastReminderSentMs = sendNow
                                    showReminderConfirmDialog = false
                                    val targetLabel = if (freshPlan.linkedCount > 0) {
                                        "${freshPlan.linkedCount} bağlı veliye"
                                    } else {
                                        "${freshPlan.targetStudentIds.size} öğrenci velisine"
                                    }
                                    Toast.makeText(
                                        context,
                                        "🔔 $targetLabel nazik hatırlatma gönderildi.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                modifier = Modifier
                                    .weight(1.3f)
                                    .heightIn(min = 48.dp)
                                    .testTag("confirm_daily_quiz_remind_button")
                            )
                        }
                    }
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        // Başlangıç Günü Açılır Filtresi (Sorular & Planla sekmesiyle aynı mantık)
        if (startDateOptions.isNotEmpty()) {
            item(key = "report_start_date_filter_bar") {
                DailyQuizStartDateFilterBar(
                    options = startDateOptions,
                    totalQuizCount = quizzes.size,
                    selectedDateKey = selectedStartDateKey,
                    onSelectDateKey = onSelectStartDateKey,
                    isDarkTheme = isDarkTheme,
                    testTagPrefix = "teacher_report_date_filter"
                )
            }
        }

        // Seçili başlangıç günündeki (veya tüm günlerdeki) soru paketleri seçicisi
        item(key = "report_quiz_selector_strip") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                effectiveQuizzes.forEach { q ->
                    val selected = q.id == activeQuiz.id
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectQuizId(q.id) },
                        modifier = Modifier.testTag("report_quiz_chip_${q.id}"),
                        label = {
                            Text(
                                text = if (selectedStartDateKey != null) {
                                    q.title
                                } else {
                                    "${DailyQuizAnalyticsHelper.formatDateRangeForDisplay(q.publishDateKey, q.effectiveEndDateKey)} • ${q.title}"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 12.sp
                            )
                        }
                    )
                }
            }
        }

        // KPI Kartları
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricBox(
                    title = "Katılım",
                    value = "${report.solvedSubmissions.size}/${report.totalStudents}",
                    sub = "%${report.participationPercent}",
                    accent = Color(0xFF0EA5E9),
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    title = "Başarı Ort.",
                    value = "%${report.averageAccuracyPercent}",
                    sub = "${report.fullScoreCount} tam puan",
                    accent = Color(0xFF10B981),
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    title = "Yıldız",
                    value = "${report.totalStarsDistributed} ⭐",
                    sub = "dağıtıldı",
                    accent = Color(0xFFF59E0B),
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Akıllı Tahtada Sınıfla Birlikte İnceleme (KVKK Korumalı, En Zor Sorular Önde)
        item {
            Surface(
                onClick = { showSmartBoardReviewDialog = true },
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF0EA5E9).copy(alpha = if (isDarkTheme) 0.16f else 0.10f),
                border = BorderStroke(1.dp, Color(0xFF0EA5E9).copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("daily_quiz_smartboard_review_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "🖥️ Sınıfla Birlikte İncele (Akıllı Tahta Modu)",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF0369A1)
                        )
                        Text(
                            text = "En çok zorlanılan soruları öne çıkarır • Öğrenci ismi göstermez",
                            fontSize = 11.sp,
                            color = textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Başlat ›",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0EA5E9)
                    )
                }
            }
        }

        // Zorlanılan Konulardan (<%65) Otomatik Pekiştirme Paketi Önerisi
        if (weakCategoryInsights.isNotEmpty()) {
            item(key = "weak_topic_reinforcement_card_${activeQuiz.id}") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF59E0B).copy(alpha = if (isDarkTheme) 0.14f else 0.09f),
                    border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.42f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reinforcement_suggestions_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("🎯", fontSize = 16.sp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pekiştirme Önerisi (Başarı <%65)",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309)
                                )
                                Text(
                                    text = "Sınıfın zorlandığı dersler için Soru Bankanızdan tek dokunuşla pekiştirme görevi hazırlayın",
                                    fontSize = 11.sp,
                                    color = textSecondary
                                )
                            }
                        }

                        weakCategoryInsights.forEach { insight ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = cardBg,
                                border = BorderStroke(1.dp, borderCol),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 11.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${insight.categoryName} • %${insight.accuracyPercent} doğruluk",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = textPrimary
                                        )
                                        val sourceHint = if (insight.bankMatchCount > 0) {
                                            "Soru Bankanızdan ${insight.bankMatchCount} eşleşen soru (${insight.suggestedQuestions.size} soru seçildi)"
                                        } else {
                                            "En çok zorlanılan ${insight.suggestedQuestions.size} soru tekrar pratiğine hazır"
                                        }
                                        Text(
                                            text = sourceHint,
                                            fontSize = 11.sp,
                                            color = textSecondary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = {
                                            val draft = com.example.util.ReinforcementQuizBuilder.buildReinforcementDraftQuiz(
                                                classId = classId,
                                                teacherName = teacherName,
                                                insight = insight
                                            )
                                            onCreateReinforcementQuiz(draft)
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("create_reinforcement_quiz_${insight.categoryId}")
                                    ) {
                                        Text(
                                            text = "Pekiştirme Oluştur",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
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

        // Soru Bazlı Zorlanma Analizi (Her soruya tıklayınca doğru cevap + yanlış cevaplayan öğrenciler görünür)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                border = BorderStroke(1.dp, borderCol)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Soru Bazlı Doğruluk Analizi",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary
                        )
                        Text(
                            text = "Yanlış cevaplayan öğrencileri ve verdikleri yanıtları görmek için bir soruya dokunun",
                            fontSize = 11.sp,
                            color = textSecondary
                        )
                    }

                    report.questionStats.forEach { qs ->
                        val cat = StarCategory.findById(qs.question.categoryId)
                        val barColor = when {
                            qs.totalAnswered == 0 -> Color(0xFF94A3B8)
                            qs.accuracyPercent >= 80 -> Color(0xFF10B981)
                            qs.accuracyPercent >= 55 -> Color(0xFFF59E0B)
                            else -> Color(0xFFEF4444)
                        }
                        val isExpanded = qs.question.id in expandedQuestionIds
                        val rowBorderColor = if (isExpanded) {
                            barColor.copy(alpha = if (isDarkTheme) 0.65f else 0.50f)
                        } else {
                            borderCol.copy(alpha = 0.7f)
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isExpanded) subtleSurfaceBg else Color.Transparent,
                            border = BorderStroke(1.dp, rowBorderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .testTag("report_question_row_${qs.questionIndex}")
                                .clickable {
                                    expandedQuestionIds = if (isExpanded) {
                                        expandedQuestionIds - qs.question.id
                                    } else {
                                        expandedQuestionIds + qs.question.id
                                    }
                                }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${qs.questionIndex + 1}. Soru (${cat.name})",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = if (qs.totalAnswered == 0) "Henüz yanıt yok"
                                            else "${qs.correctCount}D / ${qs.wrongCount}Y (%${qs.accuracyPercent})",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = barColor
                                        )
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (isExpanded) "Detayı kapat" else "Yanlış cevaplayanları göster",
                                            tint = textSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                if (qs.question.prompt.isNotBlank()) {
                                    Text(
                                        text = qs.question.prompt,
                                        fontSize = 11.5.sp,
                                        color = textSecondary,
                                        maxLines = if (isExpanded) 8 else 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                LinearProgressIndicator(
                                    progress = { if (qs.totalAnswered > 0) qs.accuracyPercent / 100f else 0f },
                                    color = barColor,
                                    trackColor = barColor.copy(alpha = 0.15f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )

                                AnimatedVisibility(visible = isExpanded) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        HorizontalDivider(color = borderCol.copy(alpha = 0.7f))

                                        // Doğru Cevap Rozeti
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = Color(0xFF10B981).copy(alpha = if (isDarkTheme) 0.22f else 0.14f),
                                                border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f)),
                                                modifier = Modifier.testTag("report_question_correct_answer_${qs.questionIndex}")
                                            ) {
                                                Text(
                                                    text = "Doğru Cevap: ${qs.correctAnswerLabel}",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857),
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                                )
                                            }
                                            if (qs.question.type == DailyQuestionType.MULTIPLE_CHOICE && qs.correctAnswerDetailText.isNotBlank()) {
                                                Text(
                                                    text = qs.correctAnswerDetailText,
                                                    fontSize = 11.5.sp,
                                                    color = textSecondary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }

                                        // Yanlış Cevaplayan Öğrenciler: Yanıta göre gruplu görünüm — örn. B (17) ve altında/yanında öğrenciler
                                        when {
                                            qs.totalAnswered == 0 -> {
                                                Text(
                                                    text = "Bu soruyu henüz yanıtlayan öğrenci yok.",
                                                    fontSize = 11.5.sp,
                                                    color = textSecondary
                                                )
                                            }
                                            qs.wrongAnswerDetails.isEmpty() -> {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.CheckCircle,
                                                        contentDescription = null,
                                                        tint = Color(0xFF10B981),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = "Harika! Bu soruyu yanıtlayan tüm öğrenciler (${qs.correctCount}) doğru bildi.",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (isDarkTheme) Color(0xFF6EE7B7) else Color(0xFF047857)
                                                    )
                                                }
                                            }
                                            else -> {
                                                val totalWrong = qs.wrongAnswerDetails.size.coerceAtLeast(1)
                                                val wrongGroups = qs.wrongAnswerGroups.ifEmpty {
                                                    DailyQuizAnalyticsHelper.groupWrongAnswers(
                                                        qs.question,
                                                        qs.wrongAnswerDetails
                                                    )
                                                }

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = "Yanlış Cevap Dağılımı ($totalWrong öğrenci)",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                                                    )
                                                    if (wrongGroups.size > 1) {
                                                        Text(
                                                            text = "${wrongGroups.size} farklı yanıt",
                                                            fontSize = 10.5.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = textSecondary
                                                        )
                                                    }
                                                }

                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("report_question_wrong_students_${qs.questionIndex}"),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    wrongGroups.forEachIndexed { groupIndex, group ->
                                                        val groupSharePercent = kotlin.math.round(
                                                            (group.count * 100.0) / totalWrong
                                                        ).toInt().coerceIn(1, 100)
                                                        val groupFraction = (group.count.toFloat() / totalWrong).coerceIn(0.06f, 1f)
                                                        val isTopDistractor = groupIndex == 0 && wrongGroups.size > 1
                                                        val groupAccent = if (isTopDistractor) {
                                                            Color(0xFFDC2626)
                                                        } else {
                                                            Color(0xFFEF4444)
                                                        }

                                                        Surface(
                                                            shape = RoundedCornerShape(12.dp),
                                                            color = cardBg,
                                                            border = BorderStroke(
                                                                width = if (isTopDistractor) 1.2.dp else 1.dp,
                                                                color = groupAccent.copy(
                                                                    alpha = if (isDarkTheme) {
                                                                        if (isTopDistractor) 0.55f else 0.35f
                                                                    } else {
                                                                        if (isTopDistractor) 0.38f else 0.24f
                                                                    }
                                                                )
                                                            ),
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .testTag("report_question_wrong_group_${qs.questionIndex}_$groupIndex")
                                                        ) {
                                                            Column(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                                                verticalArrangement = Arrangement.spacedBy(7.dp)
                                                            ) {
                                                                // Üst Şerit: B (17) rozeti + seçenek metni + yanlış oranı %
                                                                Row(
                                                                    modifier = Modifier.fillMaxWidth(),
                                                                    verticalAlignment = Alignment.CenterVertically,
                                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                                ) {
                                                                    Row(
                                                                        modifier = Modifier.weight(1f),
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                                                    ) {
                                                                        Surface(
                                                                            shape = RoundedCornerShape(8.dp),
                                                                            color = groupAccent,
                                                                            modifier = Modifier.testTag(
                                                                                "report_question_wrong_group_badge_${qs.questionIndex}_$groupIndex"
                                                                            )
                                                                        ) {
                                                                            Row(
                                                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                                                                verticalAlignment = Alignment.CenterVertically,
                                                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                                            ) {
                                                                                Text(
                                                                                    text = group.selectedAnswerLabel,
                                                                                    fontSize = 12.sp,
                                                                                    fontWeight = FontWeight.ExtraBold,
                                                                                    color = Color.White,
                                                                                    maxLines = 1,
                                                                                    overflow = TextOverflow.Ellipsis,
                                                                                    modifier = Modifier.widthIn(max = 150.dp)
                                                                                )
                                                                                Text(
                                                                                    text = "(${group.count})",
                                                                                    fontSize = 12.sp,
                                                                                    fontWeight = FontWeight.ExtraBold,
                                                                                    color = Color.White.copy(alpha = 0.95f)
                                                                                )
                                                                            }
                                                                        }

                                                                        if (group.optionDetailText.isNotBlank()) {
                                                                            Text(
                                                                                text = group.optionDetailText,
                                                                                fontSize = 11.5.sp,
                                                                                fontWeight = FontWeight.Medium,
                                                                                color = textSecondary,
                                                                                maxLines = 1,
                                                                                overflow = TextOverflow.Ellipsis,
                                                                                modifier = Modifier.weight(1f, fill = false)
                                                                            )
                                                                        }
                                                                    }

                                                                    Spacer(modifier = Modifier.width(6.dp))

                                                                    Surface(
                                                                        shape = RoundedCornerShape(999.dp),
                                                                        color = groupAccent.copy(alpha = if (isDarkTheme) 0.20f else 0.10f)
                                                                    ) {
                                                                        Text(
                                                                            text = "%$groupSharePercent",
                                                                            fontSize = 10.5.sp,
                                                                            fontWeight = FontWeight.ExtraBold,
                                                                            color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                                                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                                        )
                                                                    }
                                                                }

                                                                // Oransal Yoğunluk Çubuğu
                                                                LinearProgressIndicator(
                                                                    progress = { groupFraction },
                                                                    color = groupAccent,
                                                                    trackColor = groupAccent.copy(alpha = 0.14f),
                                                                    modifier = Modifier
                                                                        .fillMaxWidth()
                                                                        .height(4.dp)
                                                                        .clip(RoundedCornerShape(999.dp))
                                                                )

                                                                // Bu cevabı veren öğrenciler (İsim etiketleri)
                                                                FlowRow(
                                                                    modifier = Modifier.fillMaxWidth(),
                                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                                                ) {
                                                                    group.students.forEach { detail ->
                                                                        Surface(
                                                                            shape = RoundedCornerShape(8.dp),
                                                                            color = subtleSurfaceBg,
                                                                            border = BorderStroke(1.dp, borderCol.copy(alpha = 0.85f))
                                                                        ) {
                                                                            Row(
                                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                                                verticalAlignment = Alignment.CenterVertically,
                                                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                                            ) {
                                                                                if (detail.studentNumber.isNotBlank()) {
                                                                                    Text(
                                                                                        text = detail.studentNumber,
                                                                                        fontSize = 10.5.sp,
                                                                                        fontWeight = FontWeight.Bold,
                                                                                        color = textSecondary
                                                                                    )
                                                                                }
                                                                                Text(
                                                                                    text = detail.studentName,
                                                                                    fontSize = 11.5.sp,
                                                                                    fontWeight = FontWeight.SemiBold,
                                                                                    color = textPrimary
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
                            }
                        }
                    }
                }
            }
        }

        // Çözen Öğrenciler
        item {
            Text(
                text = "✅ Çözen Öğrenciler (${report.solvedSubmissions.size})",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary
            )
        }
        if (report.solvedSubmissions.isEmpty()) {
            item {
                Text("Henüz çözen öğrenci yok.", fontSize = 12.sp, color = textSecondary)
            }
        } else {
            items(report.solvedSubmissions, key = { it.id }) { sub ->
                val recoveryItem = missedStarItemsBySubmissionId[sub.id]
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                    border = BorderStroke(
                        width = if (recoveryItem != null) 1.2.dp else 1.dp,
                        color = if (recoveryItem != null) Color(0xFFEF4444).copy(alpha = 0.55f) else borderCol
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${sub.studentNumber.takeIf { it.isNotBlank() }?.let { "$it • " } ?: ""}${sub.studentName}",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textPrimary
                                )
                                Text(
                                    text = "${sub.correctCount} Doğru • ${sub.wrongCount} Yanlış (%${sub.accuracyPercent})",
                                    fontSize = 12.sp,
                                    color = textSecondary
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (sub.isLateSubmission) {
                                    Color(0xFF64748B).copy(alpha = 0.14f)
                                } else {
                                    Color(0xFFF59E0B).copy(alpha = 0.15f)
                                }
                            ) {
                                Text(
                                    text = if (sub.isLateSubmission) "Telafi • 0 ⭐" else "+${sub.totalStarsEarned} ⭐",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (sub.isLateSubmission) textSecondary else Color(0xFFD97706),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        if (recoveryItem != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "⚠️ ${recoveryItem.reason}",
                                    fontSize = 11.sp,
                                    color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Button(
                                    onClick = { onRecoverSingleSubmission(recoveryItem) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .heightIn(min = 36.dp)
                                        .testTag("recover_single_submission_${sub.studentId}")
                                ) {
                                    Text(
                                        text = if (recoveryItem.totalMissingStars > 0) {
                                            "⭐ +${recoveryItem.totalMissingStars} Ver"
                                        } else {
                                            "✓ Düzelt"
                                        },
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Henüz Çözmeyenler + Tek Dokunuşla Hatırlatma Butonu
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "⏳ Henüz Çözmeyenler (${report.unsolvedStudents.size})",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = textPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (report.unsolvedStudents.isNotEmpty()) {
                    FilledTonalButton(
                        onClick = {
                            if (isReminderCoolingDown) {
                                Toast.makeText(
                                    context,
                                    "Hatırlatma az önce gönderildi. Tekrar göndermek için $remainingCooldownMin dk bekleyin.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            } else {
                                showReminderConfirmDialog = true
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (isReminderCoolingDown) {
                                Color(0xFF64748B).copy(alpha = 0.14f)
                            } else {
                                Color(0xFF0EA5E9).copy(alpha = 0.16f)
                            },
                            contentColor = if (isReminderCoolingDown) textSecondary else Color(0xFF0284C7)
                        ),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .testTag("daily_quiz_remind_unsolved_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = "Çözmeyen velilere hatırlatma gönder",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isReminderCoolingDown) {
                                "Gönderildi ($remainingCooldownMin dk)"
                            } else {
                                "Velilere Hatırlat"
                            },
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        if (report.unsolvedStudents.isEmpty()) {
            item {
                Text("Harika! Tüm sınıf bu günün sorularını tamamladı.", fontSize = 12.sp, color = Color(0xFF10B981), fontWeight = FontWeight.SemiBold)
            }
        } else {
            items(report.unsolvedStudents, key = { it.id }) { st ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, borderCol)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${st.studentNumber.takeIf { it.isNotBlank() }?.let { "$it • " } ?: ""}${st.fullName}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = textPrimary
                        )
                        Text("Bekliyor", fontSize = 11.sp, color = textSecondary)
                    }
                }
            }
        }
    }
}

/**
 * Öğretmen Tek Sayfada Sınıf Birikimli Kategori Başarı Tablosu.
 * Kategori + Zaman + Sıralama filtreleriyle tüm sınıfın durumunu tek ekranda gösterir.
 */
@Composable
private fun TeacherClassMasterySection(
    quizzes: List<DailyQuiz>,
    students: List<Student>,
    submissions: List<DailyQuizSubmission>,
    isDarkTheme: Boolean,
    onSelectStudent: (DailyQuizAnalyticsHelper.StudentMasterySummary) -> Unit
) {
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    var selectedCategoryId by remember { mutableStateOf<String?>(null) } // null = Tümü
    var selectedPeriod by remember { mutableStateOf(DailyQuizAnalyticsHelper.MasteryPeriod.ALL) }
    var sortMode by remember { mutableStateOf(DailyQuizAnalyticsHelper.ClassMasterySortMode.SUPPORT_FIRST) }

    val availableCategories = remember(quizzes, submissions) {
        DailyQuizAnalyticsHelper.collectAvailableCategories(quizzes, submissions)
    }

    val classRows = remember(students, submissions, selectedPeriod, selectedCategoryId, sortMode) {
        DailyQuizAnalyticsHelper.computeClassMastery(
            students = students,
            allSubmissions = submissions,
            period = selectedPeriod,
            categoryFilterId = selectedCategoryId,
            sortMode = sortMode
        )
    }

    val activeRows = classRows.filter { it.totalQuestions > 0 }
    val classAvgPct = if (activeRows.isNotEmpty()) activeRows.map { it.accuracyPercent }.average().toInt() else 0
    val supportCount = activeRows.count { it.level == DailyQuizAnalyticsHelper.MasteryLevel.NEEDS_SUPPORT }
    val strongCount = activeRows.count { it.level == DailyQuizAnalyticsHelper.MasteryLevel.STRONG }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 84.dp)
    ) {
        // Kategori Filtresi (Tümü + Matematik, Türkçe, ...)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Kategori Filtresi",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = textSecondary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null },
                        label = { Text("Tüm Kategoriler", fontSize = 12.sp) }
                    )
                    availableCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = { selectedCategoryId = cat.id },
                            label = { Text(cat.name, fontSize = 12.sp) }
                        )
                    }
                }

                // Dönem & Sıralama Filtreleri
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DailyQuizAnalyticsHelper.MasteryPeriod.entries.forEach { period ->
                        FilterChip(
                            selected = selectedPeriod == period,
                            onClick = { selectedPeriod = period },
                            label = { Text(period.label, fontSize = 11.sp) }
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DailyQuizAnalyticsHelper.ClassMasterySortMode.entries.forEach { mode ->
                        FilterChip(
                            selected = sortMode == mode,
                            onClick = { sortMode = mode },
                            label = { Text(mode.label, fontSize = 11.sp) }
                        )
                    }
                }
            }
        }

        // Sınıf Özet Kutusu
        item {
            val activeCatLabel = selectedCategoryId?.let { StarCategory.findById(it).name } ?: "Tüm Kategoriler"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MetricBox(
                    title = activeCatLabel,
                    value = if (activeRows.isNotEmpty()) "%$classAvgPct" else "—",
                    sub = "sınıf ort.",
                    accent = Color(0xFF6366F1),
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    title = "Güçlü (≥%85)",
                    value = "$strongCount",
                    sub = "öğrenci",
                    accent = Color(0xFF10B981),
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.weight(1f)
                )
                MetricBox(
                    title = "Destek Gerekli",
                    value = "$supportCount",
                    sub = "öğrenci",
                    accent = Color(0xFFEF4444),
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Öğrenci Birikimli Satırları (Tıklanınca Kişisel Detay Karne Açılır)
        items(classRows, key = { it.student.id }) { row ->
            val levelColor = masteryLevelColor(row.level)
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = cardBg),
                border = BorderStroke(
                    1.dp,
                    if (row.level == DailyQuizAnalyticsHelper.MasteryLevel.NEEDS_SUPPORT) {
                        Color(0xFFEF4444).copy(alpha = 0.45f)
                    } else borderCol
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        // Detayda öğrencinin tüm kategorilerini gösterebilmek için tam özet hesapla
                        val full = DailyQuizAnalyticsHelper.computeStudentMastery(
                            student = row.student,
                            allSubmissions = submissions,
                            period = selectedPeriod
                        )
                        onSelectStudent(full)
                    }
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${row.student.studentNumber.takeIf { it.isNotBlank() }?.let { "$it • " } ?: ""}${row.student.fullName}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Text(
                                text = if (row.totalQuestions == 0) {
                                    "Bu filtrede henüz çözülen soru yok"
                                } else {
                                    "${row.totalQuestions} Soru  •  ${row.correctCount} Doğru  •  ${row.wrongCount} Yanlış"
                                },
                                fontSize = 12.sp,
                                color = textSecondary
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (row.totalQuestions > 0) "%${row.accuracyPercent}" else "—",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = levelColor
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = levelColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = row.level.label,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = levelColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (row.totalQuestions > 0) {
                        LinearProgressIndicator(
                            progress = { row.accuracyPercent / 100f },
                            color = levelColor,
                            trackColor = levelColor.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentMasteryDetailDialog(
    summary: DailyQuizAnalyticsHelper.StudentMasterySummary,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit
) {
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    val dialogBg = if (isDarkTheme) Color(0xFF111827) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF1F2D45) else Color(0xFFE2E8F0)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = dialogBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 460.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = summary.student.fullName,
                    subtitle = "Kategori Başarı Karnesi",
                    icon = Icons.Default.Insights,
                    gradient = CommDesignTokens.royalGradient(isDarkTheme),
                    onDismiss = onDismiss
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF6366F1).copy(alpha = 0.12f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Genel Başarı", fontSize = 11.sp, color = textSecondary)
                                    Text(
                                        text = "${summary.totalQuestions} Soru • ${summary.correctCount}D / ${summary.wrongCount}Y",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                }
                                Text(
                                    text = if (summary.totalQuestions > 0) "%${summary.accuracyPercent}" else "—",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = masteryLevelColor(summary.level)
                                )
                            }
                        }
                    }

                    if (summary.strongestCategory != null || summary.supportNeededCategory != null) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                summary.strongestCategory?.let { st ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFF10B981).copy(alpha = 0.12f)
                                    ) {
                                        Text(
                                            text = "🌟 En Güçlü: ${st.categoryName} (%${st.accuracyPercent} • ${st.correctCount}/${st.totalQuestions})",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFF047857),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp)
                                        )
                                    }
                                }
                                summary.supportNeededCategory?.let { sp ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = Color(0xFFF59E0B).copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = "💡 Destek: ${sp.categoryName} (%${sp.accuracyPercent} • ${sp.wrongCount} yanlış)",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color(0xFFB45309),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (summary.categoryStats.isEmpty()) {
                        item {
                            Text(
                                text = "Henüz soru çözülmedi.",
                                fontSize = 13.sp,
                                color = textSecondary
                            )
                        }
                    } else {
                        items(summary.categoryStats, key = { it.categoryId }) { stat ->
                            val cat = StarCategory.findById(stat.categoryId)
                            val cColor = masteryLevelColor(stat.level)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = cat.name,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                    Text(
                                        text = "${stat.correctCount}D / ${stat.wrongCount}Y • %${stat.accuracyPercent}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = cColor
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { stat.accuracyPercent / 100f },
                                    color = cColor,
                                    trackColor = cColor.copy(alpha = 0.15f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricBox(
    title: String,
    value: String,
    sub: String,
    accent: Color,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = if (isDarkTheme) 0.18f else 0.1f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDarkTheme) Color(0xFFCBD5E1) else Color(0xFF475569),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = sub,
                fontSize = 10.sp,
                color = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
            )
        }
    }
}

@Composable
private fun InfoPill(text: String, color: Color, isDarkTheme: Boolean) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = if (isDarkTheme) 0.2f else 0.11f)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        )
    }
}

internal fun masteryLevelColor(level: DailyQuizAnalyticsHelper.MasteryLevel): Color {
    return when (level) {
        DailyQuizAnalyticsHelper.MasteryLevel.STRONG -> Color(0xFF10B981)
        DailyQuizAnalyticsHelper.MasteryLevel.DEVELOPING -> Color(0xFFF59E0B)
        DailyQuizAnalyticsHelper.MasteryLevel.NEEDS_SUPPORT -> Color(0xFFEF4444)
        DailyQuizAnalyticsHelper.MasteryLevel.NO_DATA -> Color(0xFF94A3B8)
    }
}

/**
 * Mevcut ve kısmen cevaplanmış bir Günün Soruları paketinin başlangıç ve özellikle
 * bitiş (son yıldız) tarihini tek ekranda güvenle uzatmak için hızlı düzenleme diyaloğu.
 * Mevcut sorulara ve öğrenci çözümlerine/yıldızlarına dokunmaz.
 */
@Composable
private fun QuickQuizDateRangeDialog(
    quiz: DailyQuiz,
    solvedCount: Int,
    totalStudents: Int,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSaveRange: (String, String) -> Unit
) {
    val todayKey = DailyQuizAnalyticsHelper.todayDateKey()
    var startDateKey by remember(quiz.id) { mutableStateOf(quiz.publishDateKey) }
    var endDateKey by remember(quiz.id) { mutableStateOf(quiz.effectiveEndDateKey) }

    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    val quickExtendOptions = remember(todayKey, startDateKey) {
        val baseEndToday = if (todayKey < startDateKey) startDateKey else todayKey
        listOf(
            "∞ Süresiz" to DailyQuiz.UNLIMITED_END_DATE_KEY,
            "Bugün Dahil" to baseEndToday,
            "Yarına Uzat" to DailyQuizAnalyticsHelper.addDaysToDateKey(baseEndToday, 1),
            "+2 Gün" to DailyQuizAnalyticsHelper.addDaysToDateKey(baseEndToday, 2),
            "+3 Gün" to DailyQuizAnalyticsHelper.addDaysToDateKey(baseEndToday, 3),
            "+1 Hafta" to DailyQuizAnalyticsHelper.addDaysToDateKey(baseEndToday, 7)
        )
    }

    val dialogBg = if (isDarkTheme) Color(0xFF111827) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF1F2D45) else Color(0xFFE2E8F0)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = dialogBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 480.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Yıldızlı Süre",
                    subtitle = quiz.title,
                    icon = Icons.Default.DateRange,
                    gradient = CommDesignTokens.amberGradient(isDarkTheme),
                    onDismiss = onDismiss
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (solvedCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF10B981).copy(alpha = if (isDarkTheme) 0.18f else 0.10f),
                            border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "🛡️ $solvedCount / $totalStudents öğrenci tamamladı; mevcut çözümler ve yıldızlar korunur.",
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkTheme) Color(0xFFA7F3D0) else Color(0xFF065F46),
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        quickExtendOptions.forEach { (label, targetEnd) ->
                            val isSelected = endDateKey == targetEnd
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isSelected) Color(0xFFF59E0B) else Color(0xFFF59E0B).copy(alpha = 0.13f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) Color(0xFFF59E0B) else Color(0xFFF59E0B).copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("quick_extend_chip_$label")
                                    .clickable {
                                        endDateKey = targetEnd
                                        if (!DailyQuizAnalyticsHelper.isUnlimitedEndDateKey(endDateKey) && endDateKey < startDateKey) {
                                            startDateKey = endDateKey
                                        }
                                    }
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isSelected) Color.White else if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E)
                                    )
                                }
                            }
                        }
                    }

                    DailyQuizDatePickerCard(
                        publishDateKey = startDateKey,
                        endDateKey = endDateKey,
                        isDarkTheme = isDarkTheme,
                        onDateSelected = { pickedStart ->
                            startDateKey = pickedStart
                            if (!DailyQuizAnalyticsHelper.isUnlimitedEndDateKey(endDateKey) && endDateKey < pickedStart) {
                                endDateKey = pickedStart
                            }
                        },
                        onEndDateSelected = { pickedEnd ->
                            endDateKey = DailyQuizAnalyticsHelper.resolveEffectiveEndDateKey(startDateKey, pickedEnd)
                        }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, borderCol),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Vazgeç", fontWeight = FontWeight.Bold)
                        }
                        CommGradientActionButton(
                            text = "Kaydet",
                            icon = Icons.Default.Check,
                            gradient = CommDesignTokens.amberGradient(isDarkTheme),
                            onClick = {
                                val normalizedEnd = DailyQuizAnalyticsHelper.resolveEffectiveEndDateKey(startDateKey, endDateKey)
                                onSaveRange(startDateKey, normalizedEnd)
                            },
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("save_quick_deadline_button")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MissedQuizStarsRecoveryDialog(
    items: List<DailyQuizAnalyticsHelper.MissedQuizStarRecoveryItem>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onRecoverAll: () -> Unit,
    onRecoverSingle: (DailyQuizAnalyticsHelper.MissedQuizStarRecoveryItem) -> Unit
) {
    val cardBg = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
    val totalMissingStars = items.sumOf { it.totalMissingStars }

    val dialogBg = if (isDarkTheme) Color(0xFF111827) else Color.White

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = dialogBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 480.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Eksik Yıldız Kurtarma",
                    subtitle = "${items.size} kayıt • +$totalMissingStars ⭐",
                    icon = Icons.Default.Star,
                    gradient = CommDesignTokens.amberGradient(isDarkTheme),
                    onDismiss = onDismiss
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items.forEach { item ->
                        val sub = item.repairedSubmission
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, borderCol),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${sub.studentNumber.takeIf { it.isNotBlank() }?.let { "$it • " } ?: ""}${sub.studentName}",
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xFFF59E0B).copy(alpha = 0.18f)
                                    ) {
                                        Text(
                                            text = if (item.totalMissingStars > 0) "+${item.totalMissingStars} ⭐" else "Düzelt",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFFD97706),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${item.quiz.title} • ${sub.correctCount}D / ${sub.wrongCount}Y (%${sub.accuracyPercent})",
                                    fontSize = 11.5.sp,
                                    color = textSecondary
                                )
                                if (items.size > 1) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(
                                            onClick = { onRecoverSingle(item) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text(
                                                text = "Sadece Bu Öğrenciye Ver",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFFD97706)
                                            )
                                        }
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
                            onClick = onDismiss,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, borderCol),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Kapat", fontWeight = FontWeight.Bold)
                        }
                        CommGradientActionButton(
                            text = if (totalMissingStars > 0) "Tümünü Ver (+$totalMissingStars ⭐)" else "Tümünü Düzelt (${items.size})",
                            icon = Icons.Default.Star,
                            gradient = CommDesignTokens.amberGradient(isDarkTheme),
                            onClick = onRecoverAll,
                            modifier = Modifier
                                .weight(1.5f)
                                .testTag("confirm_recover_all_missed_quiz_stars_button")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MissedQuizStarsAwardedSummaryDialog(
    result: DailyQuizPersistenceHelper.MissedQuizStarRecoveryResult,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit
) {
    val dialogBg = if (isDarkTheme) Color(0xFF111827) else Color.White
    val cardBg = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = dialogBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 460.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Yıldızlar Verildi",
                    subtitle = "${result.repairedSubmissionCount} kayıt • +${result.totalStarsAwarded} ⭐",
                    icon = Icons.Default.CheckCircle,
                    gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                    onDismiss = onDismiss
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    result.repairedItems.forEach { item ->
                        val sub = item.repairedSubmission
                        val categorySummary = item.missingStarRecords.joinToString(" • ") { rec ->
                            "${rec.categoryName}: +${rec.starCount} ⭐"
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, borderCol),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${sub.studentNumber.takeIf { it.isNotBlank() }?.let { "$it • " } ?: ""}${sub.studentName}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (item.totalMissingStars > 0) "+${item.totalMissingStars} ⭐" else "Düzeltildi",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF10B981)
                                    )
                                }
                                Text(
                                    text = item.quiz.title,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textSecondary
                                )
                                if (categorySummary.isNotBlank()) {
                                    Text(
                                        text = categorySummary,
                                        fontSize = 11.sp,
                                        color = Color(0xFFD97706),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    CommGradientActionButton(
                        text = "Tamam",
                        icon = Icons.Default.Check,
                        gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                        onClick = onDismiss,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("close_recovered_quiz_stars_summary_button")
                    )
                }
            }
        }
    }
}


