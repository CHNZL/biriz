package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.data.model.DailyQuestionAnswerRecord
import com.example.data.model.DailyQuestionType
import com.example.data.model.DailyQuiz
import com.example.data.model.DailyQuizDraftProgress
import com.example.data.model.DailyQuizSubmission
import com.example.data.model.StarCategory
import com.example.data.model.Student
import com.example.ui.components.DailyQuizStartDateFilterBar
import com.example.ui.components.QuizAudioPlayerChip
import com.example.ui.components.QuizPhotoAttachmentView
import com.example.util.CloudSubmissionCheckResult
import com.example.util.DailyQuizAnalyticsHelper
import com.example.util.DailyQuizPersistenceHelper
import com.example.util.DailyQuizSubmitResult
import com.example.util.QuizDeviceLockResult
import com.example.util.QuizMediaHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    onActiveQuizFullscreenChanged: (Boolean) -> Unit = {},
    onSubmissionSaved: (DailyQuizSubmission) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val actionScope = rememberCoroutineScope()
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var activeQuizToRun by remember { mutableStateOf<DailyQuiz?>(null) }
    var reviewPair by remember { mutableStateOf<Pair<DailyQuiz, DailyQuizSubmission>?>(null) }
    var draftRefreshTick by remember { mutableIntStateOf(0) }
    var checkingQuizId by remember(student.id) { mutableStateOf<String?>(null) }
    var alreadySolvedNoticePair by remember(student.id) {
        mutableStateOf<Pair<DailyQuiz, DailyQuizSubmission>?>(null)
    }
    var lockBlockedState by remember(student.id) {
        mutableStateOf<Pair<DailyQuiz, QuizDeviceLockResult>?>(null)
    }
    var lockReleasedForCurrentQuiz by remember(activeQuizToRun?.id, student.id) {
        mutableStateOf(false)
    }

    val isQuizFullscreenActive = activeQuizToRun != null
    LaunchedEffect(isQuizFullscreenActive) {
        onActiveQuizFullscreenChanged(isQuizFullscreenActive)
    }
    DisposableEffect(Unit) {
        onDispose {
            onActiveQuizFullscreenChanged(false)
        }
    }

    BackHandler(enabled = activeQuizToRun == null) {
        if (reviewPair != null) {
            QuizMediaHelper.stopAudioPlayback()
            reviewPair = null
        } else {
            onBack()
        }
    }

    // Aktif Soru Çözme Ekranı (Tam Ekran Odak Modu + Tek Cihaz Kilidi + Kazara Çıkış Koruması)
    val runningQuiz = activeQuizToRun
    if (runningQuiz != null) {
        val latestRunningQuiz = quizzes.firstOrNull { it.id == runningQuiz.id } ?: runningQuiz
        // 2 dakikada bir aktif kilit kiralama süresini yenile (0 okuma, 1 yazma)
        LaunchedEffect(runningQuiz.id, student.id, lockReleasedForCurrentQuiz) {
            while (!lockReleasedForCurrentQuiz) {
                delay(DailyQuizPersistenceHelper.QUIZ_LOCK_HEARTBEAT_MS)
                if (!lockReleasedForCurrentQuiz) {
                    DailyQuizPersistenceHelper.renewQuizDeviceLock(
                        context = context,
                        classId = classId,
                        quizId = runningQuiz.id,
                        studentId = student.id,
                        parentName = parentName
                    )
                }
            }
        }
        // Ekran beklenmedik şekilde kapanırsa diğer cihazlar için 1 dk güvenlik beklemesi bırak
        DisposableEffect(runningQuiz.id, student.id) {
            onDispose {
                if (!lockReleasedForCurrentQuiz) {
                    lockReleasedForCurrentQuiz = true
                    DailyQuizPersistenceHelper.releaseQuizDeviceLockAsync(
                        context = context,
                        classId = classId,
                        quizId = runningQuiz.id,
                        studentId = student.id,
                        parentName = parentName,
                        completed = false
                    )
                }
            }
        }
        ParentQuizRunnerView(
            classId = classId,
            quiz = latestRunningQuiz,
            student = student,
            parentEmail = parentEmail,
            parentName = parentName,
            isDarkTheme = isDarkTheme,
            onCompleted = { result ->
                lockReleasedForCurrentQuiz = true
                DailyQuizPersistenceHelper.releaseQuizDeviceLockAsync(
                    context = context,
                    classId = classId,
                    quizId = latestRunningQuiz.id,
                    studentId = student.id,
                    parentName = parentName,
                    completed = true
                )
                draftRefreshTick += 1
                result.submission?.let { onSubmissionSaved(it) }
            },
            onClose = {
                if (!lockReleasedForCurrentQuiz) {
                    lockReleasedForCurrentQuiz = true
                    DailyQuizPersistenceHelper.releaseQuizDeviceLockAsync(
                        context = context,
                        classId = classId,
                        quizId = latestRunningQuiz.id,
                        studentId = student.id,
                        parentName = parentName,
                        completed = false
                    )
                }
                QuizMediaHelper.stopAudioPlayback()
                draftRefreshTick += 1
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

    fun startQuizAfterCloudCheck(quiz: DailyQuiz) {
        if (checkingQuizId != null) return
        val localExisting = subByQuizId[quiz.id]
        if (localExisting != null) {
            DailyQuizPersistenceHelper.clearQuizDraft(context, classId, quiz.id, student.id)
            draftRefreshTick += 1
            alreadySolvedNoticePair = quiz to localExisting
            return
        }
        actionScope.launch {
            checkingQuizId = quiz.id
            try {
                when (
                    val cloudCheck = DailyQuizPersistenceHelper.checkSubmissionExistsOnCloud(
                        context = context,
                        classId = classId,
                        quizId = quiz.id,
                        studentId = student.id
                    )
                ) {
                    is CloudSubmissionCheckResult.Found -> {
                        draftRefreshTick += 1
                        onSubmissionSaved(cloudCheck.submission)
                        alreadySolvedNoticePair = quiz to cloudCheck.submission
                    }
                    is CloudSubmissionCheckResult.OfflineOrError -> {
                        lockBlockedState = quiz to QuizDeviceLockResult.OfflineOrError(cloudCheck.reason)
                    }
                    is CloudSubmissionCheckResult.NotFound -> {
                        when (
                            val lockRes = DailyQuizPersistenceHelper.acquireQuizDeviceLock(
                                context = context,
                                classId = classId,
                                quizId = quiz.id,
                                studentId = student.id,
                                parentName = parentName
                            )
                        ) {
                            is QuizDeviceLockResult.Acquired -> {
                                lockReleasedForCurrentQuiz = false
                                activeQuizToRun = quiz
                            }
                            else -> {
                                lockBlockedState = quiz to lockRes
                            }
                        }
                    }
                }
            } finally {
                checkingQuizId = null
            }
        }
    }

    val activeAlreadySolvedNotice = alreadySolvedNoticePair
    if (activeAlreadySolvedNotice != null) {
        val (noticeQuiz, noticeSub) = activeAlreadySolvedNotice
        val solverText = noticeSub.submittedByParentName.trim()
            .takeIf { it.isNotBlank() }
            ?.let { " ($it)" }
            .orEmpty()
        Dialog(
            onDismissRequest = { alreadySolvedNoticePair = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CommDesignTokens.cardSurface(isDarkTheme),
                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                shadowElevation = 14.dp,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 440.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CommGradientDialogHeader(
                        title = "Görev Tamamlanmış",
                        subtitle = noticeQuiz.title,
                        icon = Icons.Default.CheckCircle,
                        gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                        onDismiss = { alreadySolvedNoticePair = null }
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "${student.fullName} için daha önce$solverText çözülmüş.\n" +
                                "${noticeSub.correctCount} Doğru • ${noticeSub.wrongCount} Yanlış (%${noticeSub.accuracyPercent})" +
                                if (!noticeSub.isLateSubmission && noticeSub.totalStarsEarned > 0) {
                                    " • +${noticeSub.totalStarsEarned} ★"
                                } else {
                                    ""
                                },
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            color = textSecondary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { alreadySolvedNoticePair = null },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Tamam", fontWeight = FontWeight.Bold)
                            }
                            CommGradientActionButton(
                                text = "İncele",
                                icon = Icons.Default.Visibility,
                                gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                                onClick = {
                                    alreadySolvedNoticePair = null
                                    reviewPair = noticeQuiz to noticeSub
                                },
                                modifier = Modifier.weight(1.1f)
                            )
                        }
                    }
                }
            }
        }
    }

    // Tek Cihaz Kilidi / 1 Dakikalık Güvenlik Beklemesi / Çevrimdışı Engeli Penceresi
    val activeLockBlocked = lockBlockedState
    if (activeLockBlocked != null) {
        val (blockedQuiz, blockedReason) = activeLockBlocked
        var cooldownRemainingSec by remember(activeLockBlocked) {
            mutableIntStateOf(
                when (blockedReason) {
                    is QuizDeviceLockResult.BlockedCooldown -> blockedReason.remainingCooldownSeconds
                    else -> 0
                }
            )
        }
        LaunchedEffect(activeLockBlocked) {
            while (cooldownRemainingSec > 0) {
                delay(1_000L)
                cooldownRemainingSec = (cooldownRemainingSec - 1).coerceAtLeast(0)
            }
        }

        when (blockedReason) {
            is QuizDeviceLockResult.BlockedActiveOnOtherDevice -> {
                val holderText = blockedReason.holderName.trim()
                    .takeIf { it.isNotBlank() }
                    ?.let { " ($it)" }
                    .orEmpty()
                Dialog(
                    onDismissRequest = { lockBlockedState = null },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = CommDesignTokens.cardSurface(isDarkTheme),
                        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                        shadowElevation = 14.dp,
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .widthIn(max = 440.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CommGradientDialogHeader(
                                title = "Başka Cihazda Açık",
                                subtitle = blockedQuiz.title,
                                icon = Icons.Default.Lock,
                                gradient = CommDesignTokens.amberGradient(isDarkTheme),
                                onDismiss = { lockBlockedState = null }
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "${student.fullName} için görev şu anda başka bir cihazda$holderText açık. Diğer oturum bitene kadar giriş yapılamaz.",
                                    fontSize = 13.5.sp,
                                    lineHeight = 19.sp,
                                    color = textSecondary
                                )
                                CommGradientActionButton(
                                    text = "Tamam",
                                    icon = Icons.Default.CheckCircle,
                                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                                    onClick = { lockBlockedState = null },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("quiz_lock_active_ok_button")
                                )
                            }
                        }
                    }
                }
            }
            is QuizDeviceLockResult.BlockedCooldown -> {
                val holderText = blockedReason.holderName.trim()
                    .takeIf { it.isNotBlank() }
                    ?.let { " ($it)" }
                    .orEmpty()
                val titleText = if (blockedReason.completedByOtherDevice) {
                    "Görev Az Önce Tamamlandı"
                } else {
                    "Kısa Güvenlik Beklemesi"
                }
                val bodyText = if (blockedReason.completedByOtherDevice) {
                    "${student.fullName} için görev başka bir cihazda$holderText az önce tamamlandı. Eşitleme için kısa süre bekleyin."
                } else {
                    "${student.fullName} için görev başka bir cihazda$holderText az önce kapatıldı. Çift çözüm koruması için 1 dk beklenir."
                }
                Dialog(
                    onDismissRequest = { lockBlockedState = null },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = CommDesignTokens.cardSurface(isDarkTheme),
                        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                        shadowElevation = 14.dp,
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .widthIn(max = 440.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CommGradientDialogHeader(
                                title = titleText,
                                subtitle = blockedQuiz.title,
                                icon = Icons.Default.Schedule,
                                gradient = CommDesignTokens.royalGradient(isDarkTheme),
                                onDismiss = { lockBlockedState = null }
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = bodyText,
                                    fontSize = 13.5.sp,
                                    lineHeight = 19.sp,
                                    color = textSecondary
                                )
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color(0xFF4F46E5).copy(alpha = if (isDarkTheme) 0.22f else 0.11f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (cooldownRemainingSec > 0) {
                                            "Kalan süre: $cooldownRemainingSec sn"
                                        } else {
                                            "Bekleme süresi doldu. Kontrol edebilirsiniz."
                                        },
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkTheme) Color(0xFFC7D2FE) else Color(0xFF4F46E5),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { lockBlockedState = null },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(0.85f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text("Kapat", fontWeight = FontWeight.Bold)
                                    }
                                    CommGradientActionButton(
                                        text = "Tekrar Kontrol Et",
                                        icon = Icons.Default.Refresh,
                                        gradient = CommDesignTokens.royalGradient(isDarkTheme),
                                        enabled = cooldownRemainingSec == 0,
                                        onClick = {
                                            lockBlockedState = null
                                            startQuizAfterCloudCheck(blockedQuiz)
                                        },
                                        modifier = Modifier
                                            .weight(1.15f)
                                            .testTag("quiz_lock_cooldown_retry_button")
                                    )
                                }
                            }
                        }
                    }
                }
            }
            is QuizDeviceLockResult.OfflineOrError -> {
                Dialog(
                    onDismissRequest = { lockBlockedState = null },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = CommDesignTokens.cardSurface(isDarkTheme),
                        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                        shadowElevation = 14.dp,
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .widthIn(max = 440.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CommGradientDialogHeader(
                                title = "İnternet Gerekli",
                                icon = Icons.Default.WifiOff,
                                gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                                onDismiss = { lockBlockedState = null }
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Göreve başlamadan önce cihazlar arası eşitleme için aktif internet bağlantısı gerekir.",
                                    fontSize = 13.5.sp,
                                    lineHeight = 19.sp,
                                    color = textSecondary
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { lockBlockedState = null },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(0.85f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text("Tamam", fontWeight = FontWeight.Bold)
                                    }
                                    CommGradientActionButton(
                                        text = "Tekrar Dene",
                                        icon = Icons.Default.Refresh,
                                        gradient = CommDesignTokens.heroGradient(isDarkTheme),
                                        onClick = {
                                            lockBlockedState = null
                                            startQuizAfterCloudCheck(blockedQuiz)
                                        },
                                        modifier = Modifier
                                            .weight(1.15f)
                                            .testTag("quiz_lock_offline_retry_button")
                                    )
                                }
                            }
                        }
                    }
                }
            }
            is QuizDeviceLockResult.Acquired -> {
                lockBlockedState = null
            }
        }
    }
    val todayKey = DailyQuizAnalyticsHelper.todayDateKey()
    val statusPartitions = remember(quizzes, todayKey, subByQuizId) {
        DailyQuizAnalyticsHelper.partitionParentQuizzesByStatus(
            quizzes = quizzes,
            solvedQuizIds = subByQuizId.keys,
            todayKey = todayKey
        )
    }
    val parentPublishedQuizzes = statusPartitions.allPublished
    val parentStartDateOptions = remember(parentPublishedQuizzes, todayKey) {
        DailyQuizAnalyticsHelper.collectStartDateOptions(parentPublishedQuizzes, todayKey)
    }
    var selectedStartDateKey by remember(student.id) { mutableStateOf<String?>(null) }
    var quizStatusTab by remember(student.id) { mutableIntStateOf(0) } // 0: Bekleyen, 1: Çözülmüş
    LaunchedEffect(parentStartDateOptions) {
        if (selectedStartDateKey != null && parentStartDateOptions.none { it.dateKey == selectedStartDateKey }) {
            selectedStartDateKey = null
        }
    }
    val filteredPendingTodayQuizzes = remember(statusPartitions.pendingToday, selectedStartDateKey) {
        if (selectedStartDateKey == null) statusPartitions.pendingToday
        else statusPartitions.pendingToday.filter { it.publishDateKey.trim() == selectedStartDateKey }
    }
    val filteredPendingMissedQuizzes = remember(statusPartitions.pendingMissed, selectedStartDateKey) {
        if (selectedStartDateKey == null) statusPartitions.pendingMissed
        else statusPartitions.pendingMissed.filter { it.publishDateKey.trim() == selectedStartDateKey }
    }
    val filteredPendingTotalCount = filteredPendingTodayQuizzes.size + filteredPendingMissedQuizzes.size
    val filteredSolvedQuizzes = remember(statusPartitions.solved, selectedStartDateKey) {
        val raw = if (selectedStartDateKey == null) {
            statusPartitions.solved
        } else {
            statusPartitions.solved.filter { it.publishDateKey.trim() == selectedStartDateKey }
        }
        raw.mapNotNull { q -> subByQuizId[q.id]?.let { q to it } }
    }
    val draftsByQuizId = remember(classId, student.id, quizzes, subByQuizId, draftRefreshTick) {
        val pendingQuizIds = quizzes.map { it.id }.filter { it !in subByQuizId }
        subByQuizId.keys.forEach { solvedQuizId ->
            DailyQuizPersistenceHelper.clearQuizDraft(context, classId, solvedQuizId, student.id)
        }
        DailyQuizPersistenceHelper.loadQuizDraftsForStudent(
            context = context,
            classId = classId,
            studentId = student.id,
            quizIds = pendingQuizIds
        )
    }
    var showAllMissedQuizzes by remember(student.id) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Canlı Ocean-Teal Hero Başlık Kartı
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
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CommIconActionButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Ana sayfaya dön",
                        onClick = onBack,
                        containerColor = Color.White.copy(alpha = 0.16f),
                        tint = Color.White,
                        modifier = Modifier.testTag("parent_daily_quiz_back_button")
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Günün Soruları",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = student.fullName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.80f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (onRefreshFromCloud != null) {
                        Surface(
                            onClick = { if (!isSyncing) onRefreshFromCloud() },
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.16f),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("parent_daily_quiz_refresh_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.2.dp,
                                        color = Color.White
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Soruları sunucudan yenile",
                                        tint = Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2 Sekmeli Modern Seçici: Günün Soruları | Genel Başarı (48.dp)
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
                    Triple(1, "Genel Başarı", Icons.Default.Insights)
                )
                tabs.forEach { (idx, title, icon) ->
                    val active = selectedTab == idx
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) Color(0xFF0E7490) else Color.Transparent,
                        shadowElevation = if (active) 3.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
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
                                fontWeight = if (active) FontWeight.Black else FontWeight.Bold,
                                color = if (active) Color.White else textPrimary
                            )
                        }
                    }
                }
            }
        }

        if (selectedTab == 0) {
            // SEKME 1: GÜNÜN SORULARI (Filtre + Bekleyen / Çözülmüş Alt Sekmeleri)
            val isFilteredToSingleDate = selectedStartDateKey != null

            // Başlangıç Günü Filtresi (2+ farklı başlangıç günü olduğunda görünür)
            if (parentStartDateOptions.size > 1) {
                DailyQuizStartDateFilterBar(
                    options = parentStartDateOptions,
                    totalQuizCount = parentPublishedQuizzes.size,
                    selectedDateKey = selectedStartDateKey,
                    onSelectDateKey = { selectedStartDateKey = it },
                    isDarkTheme = isDarkTheme,
                    testTagPrefix = "parent_daily_quiz_date_filter"
                )
            }

            // Filtrenin Altında 2 Alt Sekme: Bekleyen | Çözülmüş (48.dp)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF1F5F9),
                border = BorderStroke(1.dp, borderCol),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val statusTabs = listOf(
                        Triple(0, "Bekleyen ($filteredPendingTotalCount)", Icons.Default.Schedule),
                        Triple(1, "Çözülmüş (${filteredSolvedQuizzes.size})", Icons.Default.CheckCircle)
                    )
                    statusTabs.forEach { (idx, title, icon) ->
                        val active = quizStatusTab == idx
                        val activeBg = when {
                            !active -> Color.Transparent
                            idx == 0 -> Color(0xFFD97706)
                            else -> Color(0xFF059669)
                        }
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = activeBg,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .testTag(if (idx == 0) "parent_quiz_subtab_pending" else "parent_quiz_subtab_solved")
                                .clickable { quizStatusTab = idx }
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
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = title,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Bold,
                                    color = if (active) Color.White else textPrimary,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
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
                if (quizStatusTab == 0) {
                    // ALT SEKME 1: BEKLEYEN GÖREVLER (Görev tarihine göre en yeniden en eskiye)
                    if (filteredPendingTodayQuizzes.isNotEmpty()) {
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
                                            contentDescription = "Aktif yıldızlı görevler",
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

                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFFD97706).copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, Color(0xFFD97706).copy(alpha = 0.35f)),
                                    modifier = Modifier.testTag("today_quiz_counter_pill")
                                ) {
                                    Text(
                                        text = "⭐ ${filteredPendingTodayQuizzes.size} Bekliyor",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFD97706),
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        items(filteredPendingTodayQuizzes, key = { "pending_today_${it.id}" }) { quiz ->
                            ParentDailyQuizCard(
                                quiz = quiz,
                                submission = null,
                                draftProgress = draftsByQuizId[quiz.id],
                                isToday = true,
                                todayKey = todayKey,
                                isDarkTheme = isDarkTheme,
                                isCheckingStart = checkingQuizId == quiz.id,
                                startEnabled = checkingQuizId == null,
                                onStart = { startQuizAfterCloudCheck(quiz) },
                                onReview = {}
                            )
                        }
                    }

                    if (filteredPendingMissedQuizzes.isNotEmpty()) {
                        val visibleMissed = if (isFilteredToSingleDate || showAllMissedQuizzes) {
                            filteredPendingMissedQuizzes
                        } else {
                            filteredPendingMissedQuizzes.take(5)
                        }
                        item {
                            if (filteredPendingTodayQuizzes.isNotEmpty()) {
                                Spacer(Modifier.height(4.dp))
                            }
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
                                        contentDescription = "Süresi geçen bekleyen görevler",
                                        tint = Color(0xFF64748B),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Süresi Geçen Görevler (${filteredPendingMissedQuizzes.size})",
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
                                draftProgress = draftsByQuizId[quiz.id],
                                isToday = false,
                                todayKey = todayKey,
                                isDarkTheme = isDarkTheme,
                                isCheckingStart = checkingQuizId == quiz.id,
                                startEnabled = checkingQuizId == null,
                                onStart = { startQuizAfterCloudCheck(quiz) },
                                onReview = {}
                            )
                        }
                        if (!isFilteredToSingleDate && filteredPendingMissedQuizzes.size > 5) {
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
                                            "Tüm Süresi Geçen Görevleri Göster (+${filteredPendingMissedQuizzes.size - 5})"
                                        },
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    if (filteredPendingTodayQuizzes.isEmpty() && filteredPendingMissedQuizzes.isEmpty()) {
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
                                    } else if (filteredSolvedQuizzes.isNotEmpty()) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFF10B981),
                                            modifier = Modifier.size(38.dp)
                                        )
                                        Text(
                                            text = "Harika! Bekleyen görev kalmadı 🎉",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = textPrimary,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = "Bu alandaki tüm görevleri çözdün. Cevaplarını incelemek için Çözülmüş sekmesine geçebilirsin.",
                                            fontSize = 12.sp,
                                            color = textSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                        Button(
                                            onClick = { quizStatusTab = 1 },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("go_to_solved_tab_button")
                                        ) {
                                            Text(
                                                text = "Çözülmüş Görevleri Gör (${filteredSolvedQuizzes.size})",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = Color(0xFF0EA5E9),
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Text(
                                            text = "Bekleyen görev bulunmuyor",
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
                                                    .heightIn(min = 48.dp)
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
                    }
                } else {
                    // ALT SEKME 2: ÇÖZÜLMÜŞ GÖREVLER (Görev tarihine göre en yeniden en eskiye)
                    if (filteredSolvedQuizzes.isEmpty()) {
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
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = null,
                                        tint = textSecondary,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = "Henüz çözülmüş görev yok",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "Bekleyen görevleri tamamladığında tüm çözümlerin ve kazandığın yıldızlar burada görev tarihine göre sıralanır.",
                                        fontSize = 12.sp,
                                        color = textSecondary,
                                        textAlign = TextAlign.Center
                                    )
                                    if (filteredPendingTotalCount > 0) {
                                        Button(
                                            onClick = { quizStatusTab = 0 },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("go_to_pending_tab_button")
                                        ) {
                                            Text(
                                                text = "Bekleyen Görevlere Dön ($filteredPendingTotalCount)",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(Color(0xFF10B981).copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Çözülmüş görevler",
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Çözülen Görevler (${filteredSolvedQuizzes.size})",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = textPrimary
                                    )
                                    Text(
                                        text = "Görev tarihine göre en yeniden en eskiye sıralı",
                                        fontSize = 11.sp,
                                        color = textSecondary
                                    )
                                }
                            }
                        }
                        items(filteredSolvedQuizzes, key = { "solved_${it.first.id}" }) { (quiz, sub) ->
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
    draftProgress: DailyQuizDraftProgress? = null,
    isToday: Boolean,
    todayKey: String = DailyQuizAnalyticsHelper.todayDateKey(),
    isDarkTheme: Boolean,
    isCheckingStart: Boolean = false,
    startEnabled: Boolean = true,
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
        isStarEarningToday -> if (isDarkTheme) Color(0xFF231C0E) else Color(0xFFFFFBEB)
        isMissedPast -> CommDesignTokens.subtleSurface(isDarkTheme)
        else -> CommDesignTokens.cardSurface(isDarkTheme)
    }
    val accent = when {
        isSolved -> CommDesignTokens.Emerald
        isStarEarningToday -> CommDesignTokens.AmberGold
        else -> Color(0xFF64748B)
    }
    val borderWidth = if (isStarEarningToday) 1.5.dp else 1.dp
    val borderColor = when {
        isStarEarningToday -> CommDesignTokens.AmberGold.copy(alpha = 0.7f)
        isMissedPast -> CommDesignTokens.cardBorder(isDarkTheme)
        else -> accent.copy(alpha = 0.45f)
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = if (isDarkTheme) 0.dp else if (isStarEarningToday) 3.dp else 1.5.dp,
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
            Box(modifier = Modifier.weight(1f)) {
                if (isStarEarningToday) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = CommDesignTokens.AmberGold.copy(alpha = if (isDarkTheme) 0.09f else 0.11f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 42.dp, end = 12.dp)
                            .size(68.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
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
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                color = if (isStarEarningToday) {
                                    if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                                } else accent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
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
                                    maxLines = 1,
                                    softWrap = false,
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
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                        isSolved -> {
                            Text(
                                text = "+${submission!!.totalStarsEarned} ⭐",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                softWrap = false,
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
                                    maxLines = 1,
                                    softWrap = false,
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
                val dateSubtitleSuffix = when {
                    !isStarEarningToday -> ""
                    quiz.isUnlimited -> " • 📅 ${DailyQuizAnalyticsHelper.formatDateKeyForDisplay(quiz.publishDateKey)}"
                    quiz.isMultiDay -> " • 📅 $dateRangeLabel"
                    else -> ""
                }
                Text(
                    text = "${quiz.questions.size} Soru • $catNames$dateSubtitleSuffix",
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
                            text = if (quiz.isUnlimited) {
                                "🎁 Tüm soruları doğru bilirsen +${quiz.bonusStars} Bonus Yıldız daha kazanırsın!"
                            } else {
                                "🎁 Tüm soruları süre bitmeden doğru bilirsen +${quiz.bonusStars} Bonus Yıldız daha kazanırsın!"
                            },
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

                // Yarıda kalmış yerel taslak bilgilendirmesi
                val validDraft = draftProgress?.takeIf { !isSolved && quiz.questions.isNotEmpty() }
                val restoredPreview = remember(quiz, validDraft) {
                    if (validDraft != null) {
                        DailyQuizPersistenceHelper.resolveRestoredQuizDraftState(quiz, validDraft)
                    } else null
                }
                if (restoredPreview?.wasRestored == true) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF0EA5E9).copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
                        border = BorderStroke(1.dp, Color(0xFF0EA5E9).copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.BookmarkAdded,
                                contentDescription = null,
                                tint = Color(0xFF0EA5E9),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Yarıda kalan çözümün kaydedildi (${restoredPreview.answers.size}/${quiz.questions.size} cevap • ${restoredPreview.currentIndex + 1}. soru)",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) Color(0xFF7DD3FC) else Color(0xFF0369A1)
                            )
                        }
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
                        enabled = startEnabled,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("start_daily_quiz_button_${quiz.id}")
                    ) {
                        if (isCheckingStart) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.2.dp,
                                color = Color.White
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Kontrol ediliyor...",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        } else {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (restoredPreview?.wasRestored == true) {
                                    "Kaldığın Yerden Devam Et (${restoredPreview.currentIndex + 1}/${quiz.questions.size}) ⭐"
                                } else {
                                    "Yıldız Kazanmaya Başla ⭐"
                                },
                                fontSize = 15.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                } else {
                    FilledTonalButton(
                        onClick = onStart,
                        enabled = startEnabled,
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
                        if (isCheckingStart) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Kontrol ediliyor...",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(Icons.Default.School, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (restoredPreview?.wasRestored == true) {
                                    "Telafiye Kaldığın Yerden Devam Et (${restoredPreview.currentIndex + 1}/${quiz.questions.size})"
                                } else {
                                    "Telafi Çözümü Yap"
                                },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

/**
 * Tam Ekran Odaklı & Kazara Çıkış Korumalı Soru Çözme Ekranı:
 * - Android sistem durum/navigasyon çubuklarını geçici olarak gizler (Immersive Sticky)
 * - Telefonun geri tuşu/geri kaydırması ve üst çıkış butonu onay penceresi olmadan çıkış yapmaz
 * - Her adımda ilerleme cihazda otomatik saklanır (uygulama kapansa bile kaldığı yerden devam)
 * - Çocuk şıkkı seçer -> "Cevapla"ya basar -> yanında "Sonraki Soru →" belirir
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
    val view = LocalView.current
    val questions = quiz.questions
    if (questions.isEmpty()) {
        onClose()
        return
    }

    // Tam Ekran Immersive Mod + Ekranı Açık Tutma (Çıkışta otomatik eski haline döner)
    DisposableEffect(view) {
        val window = view.context.findQuizHostActivity()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.let {
            it.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            it.hide(WindowInsetsCompat.Type.systemBars())
        }
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    val initialRestored = remember(classId, quiz.id, student.id) {
        val draft = DailyQuizPersistenceHelper.loadQuizDraft(context, classId, quiz.id, student.id)
        DailyQuizPersistenceHelper.resolveRestoredQuizDraftState(quiz, draft)
    }

    var currentIndex by remember(quiz.id, student.id) { mutableIntStateOf(initialRestored.currentIndex) }
    var selectedOptionId by remember(quiz.id, student.id) { mutableStateOf(initialRestored.selectedOptionId) }
    var typedAnswer by remember(quiz.id, student.id) { mutableStateOf(initialRestored.typedAnswer) }
    var isAnswerChecked by remember(quiz.id, student.id) { mutableStateOf(initialRestored.isAnswerChecked) }
    var currentIsCorrect by remember(quiz.id, student.id) { mutableStateOf(initialRestored.currentIsCorrect) }
    var showRestoredPill by remember(quiz.id, student.id) { mutableStateOf(initialRestored.wasRestored) }
    var showExitConfirmDialog by remember(quiz.id, student.id) { mutableStateOf(false) }

    val collectedAnswers = remember(quiz.id, student.id) {
        mutableStateListOf<DailyQuestionAnswerRecord>().apply {
            addAll(initialRestored.answers)
        }
    }
    val submitScope = rememberCoroutineScope()
    var submitResult by remember(quiz.id, student.id) { mutableStateOf<DailyQuizSubmitResult?>(null) }
    var isSubmittingQuiz by remember(quiz.id, student.id) { mutableStateOf(false) }

    val safeIndex = currentIndex.coerceIn(0, questions.lastIndex)
    val question = questions[safeIndex]

    fun persistCurrentDraft() {
        if (submitResult != null || isSubmittingQuiz) return
        DailyQuizPersistenceHelper.saveQuizDraft(
            context = context,
            draft = DailyQuizDraftProgress(
                classId = classId,
                quizId = quiz.id,
                studentId = student.id,
                currentIndex = safeIndex,
                currentQuestionId = question.id,
                selectedOptionId = selectedOptionId,
                typedAnswer = typedAnswer,
                isAnswerChecked = isAnswerChecked,
                currentIsCorrect = currentIsCorrect,
                answers = collectedAnswers.toList(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    LaunchedEffect(
        safeIndex,
        question.id,
        selectedOptionId,
        typedAnswer,
        isAnswerChecked,
        currentIsCorrect,
        collectedAnswers.size,
        submitResult
    ) {
        if (submitResult == null) {
            persistCurrentDraft()
        }
    }

    DisposableEffect(quiz.id, student.id) {
        onDispose {
            if (submitResult == null) {
                persistCurrentDraft()
            }
        }
    }

    // Sistem geri tuşu / kenardan geri kaydırma hareketini yakala -> doğrudan çıkış YASAK!
    BackHandler {
        if (isSubmittingQuiz) return@BackHandler
        if (submitResult != null) {
            onClose()
        } else if (showExitConfirmDialog) {
            // İkinci geri basışında onay penceresi kapanır, öğrenci sınavda kalır (kazara çift basma koruması)
            showExitConfirmDialog = false
        } else {
            showExitConfirmDialog = true
        }
    }

    // Tamamlama Kutlama Ekranı
    val finished = submitResult
    if (finished != null && finished.submission != null) {
        ParentQuizCelebrationScreen(
            quiz = quiz,
            submission = finished.submission,
            message = finished.message,
            alreadySubmitted = finished.alreadySubmitted,
            isDarkTheme = isDarkTheme,
            onDone = onClose
        )
        return
    }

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
    val focusBackdropBrush = if (isDarkTheme) {
        Brush.verticalGradient(listOf(Color(0xFF070E1B), Color(0xFF0B162B), Color(0xFF070E1B)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFF0F7FF), Color(0xFFF8FAFC), Color(0xFFFFFFFF)))
    }

    val canSubmitAnswer = when (question.type) {
        DailyQuestionType.MULTIPLE_CHOICE, DailyQuestionType.TRUE_FALSE -> !selectedOptionId.isNullOrBlank()
        DailyQuestionType.SHORT_ANSWER -> typedAnswer.isNotBlank()
    }

    val isLastQuestion = safeIndex == questions.lastIndex
    val isLateMode = DailyQuizAnalyticsHelper.isQuizLate(quiz)
    val animatedProgress by animateFloatAsState(
        targetValue = (safeIndex + 1f) / questions.size.toFloat(),
        label = "quizProgress"
    )
    val questionScrollState = rememberScrollState()
    LaunchedEffect(safeIndex) {
        questionScrollState.scrollTo(0)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(focusBackdropBrush)
            .imePadding()
            .testTag("fullscreen_quiz_runner")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 8.dp)
        ) {
            // Tam Ekran Odak Üst Çubuğu (Çıkış Onaylı + İlerleme + Ödül)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, borderCol),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showExitConfirmDialog = true }
                        .testTag("quiz_runner_exit_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Görevden çık",
                            tint = textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Çık",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = quiz.title,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Soru ${safeIndex + 1} / ${questions.size}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { animatedProgress },
                        color = if (isLateMode) Color(0xFF64748B) else Color(0xFF0EA5E9),
                        trackColor = borderCol,
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isLateMode) Color(0xFF64748B).copy(alpha = 0.16f) else Color(0xFFF59E0B).copy(alpha = 0.18f),
                    border = BorderStroke(
                        1.dp,
                        if (isLateMode) Color(0xFF64748B).copy(alpha = 0.35f) else Color(0xFFF59E0B).copy(alpha = 0.45f)
                    )
                ) {
                    Text(
                        text = if (isLateMode) "Telafi\n0 ⭐" else "+${question.starReward} ⭐",
                        fontSize = 12.sp,
                        lineHeight = 14.sp,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isLateMode) textSecondary else Color(0xFFD97706),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            if (showRestoredPill) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF0EA5E9).copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
                    border = BorderStroke(1.dp, Color(0xFF0EA5E9).copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.BookmarkAdded,
                                contentDescription = null,
                                tint = Color(0xFF0EA5E9),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Kaldığın sorudan devam ediyorsun (${collectedAnswers.size}/${questions.size} cevaplandı)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) Color(0xFF7DD3FC) else Color(0xFF0369A1)
                            )
                        }
                        IconButton(
                            onClick = { showRestoredPill = false },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Bilgiyi kapat",
                                tint = textSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            if (isLateMode) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF64748B).copy(alpha = if (isDarkTheme) 0.22f else 0.11f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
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
                    .verticalScroll(questionScrollState)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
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

            // Alt Sabit Aksiyon Paneli: Kazara sistem tuşu dokunuşlarını önleyen yükseltilmiş dock
            Surface(
                color = cardBg,
                tonalElevation = 6.dp,
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, borderCol),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .navigationBarsPadding(),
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
                            .heightIn(min = 54.dp)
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
                                if (isSubmittingQuiz) return@Button
                                QuizMediaHelper.stopAudioPlayback()
                                if (!isLastQuestion) {
                                    selectedOptionId = null
                                    typedAnswer = ""
                                    isAnswerChecked = false
                                    currentIsCorrect = false
                                    showRestoredPill = false
                                    currentIndex = safeIndex + 1
                                } else {
                                    submitScope.launch {
                                        isSubmittingQuiz = true
                                        try {
                                            val res = DailyQuizPersistenceHelper.submitStudentQuizCheckingCloud(
                                                context = context,
                                                quiz = quiz,
                                                student = student,
                                                answers = collectedAnswers.toList(),
                                                parentEmail = parentEmail,
                                                parentName = parentName
                                            )
                                            submitResult = res
                                            onCompleted(res)
                                        } finally {
                                            isSubmittingQuiz = false
                                        }
                                    }
                                }
                            },
                            enabled = !isSubmittingQuiz,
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
                                .heightIn(min = 54.dp)
                                .testTag("quiz_next_or_finish_button")
                        ) {
                            if (isSubmittingQuiz) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.2.dp,
                                    color = Color.White
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Kontrol Ediliyor...",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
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
        }

        // Kazara Çıkışı Önleme Onay Penceresi (Dışarı dokunarak veya geri tuşuyla kapanmaz)
        if (showExitConfirmDialog) {
            val answeredCount = collectedAnswers.size
            Dialog(
                onDismissRequest = { /* Boşluğa dokunarak kapanmaz; açık seçim zorunludur */ },
                properties = DialogProperties(
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false,
                    usePlatformDefaultWidth = false
                )
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = CommDesignTokens.cardSurface(isDarkTheme),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    shadowElevation = 16.dp,
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .widthIn(max = 440.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        CommGradientDialogHeader(
                            title = "Görevden Çıkılsın mı?",
                            subtitle = "$answeredCount / ${questions.size} cevaplandı • Soru ${safeIndex + 1}",
                            icon = Icons.Default.Lock,
                            gradient = CommDesignTokens.amberGradient(isDarkTheme),
                            onDismiss = { showExitConfirmDialog = false }
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "İlerlemeniz bu cihazda güvenle saklanır. İstediğiniz zaman kaldığınız sorudan devam edebilirsiniz.",
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = textSecondary
                            )
                            CommGradientActionButton(
                                text = "Çözüme Devam Et",
                                icon = Icons.Default.PlayArrow,
                                gradient = CommDesignTokens.heroGradient(isDarkTheme),
                                onClick = { showExitConfirmDialog = false },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("quiz_exit_continue_button")
                            )
                            OutlinedButton(
                                onClick = {
                                    persistCurrentDraft()
                                    showExitConfirmDialog = false
                                    onClose()
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("quiz_exit_confirm_save_button")
                            ) {
                                Text("İlerlemeyi Kaydet ve Çık", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findQuizHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findQuizHostActivity()
    else -> null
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
    alreadySubmitted: Boolean = false,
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
                    when {
                        alreadySubmitted -> Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF6366F1)))
                        isLate -> Brush.linearGradient(listOf(Color(0xFF0D9488), Color(0xFF0EA5E9)))
                        else -> Brush.linearGradient(listOf(Color(0xFFF59E0B), Color(0xFFFB923C)))
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = when {
                    alreadySubmitted -> Icons.Default.CheckCircle
                    isLate -> Icons.Default.School
                    else -> Icons.Default.EmojiEvents
                },
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(46.dp)
            )
        }

        Text(
            text = when {
                alreadySubmitted -> "Görev Daha Önce Tamamlanmış"
                isLate -> "Telafi Çözümü Tamamlandı!"
                else -> "Görev Tamamlandı! 🎉"
            },
            fontSize = 22.sp,
            fontWeight = FontWeight.ExtraBold,
            color = textPrimary,
            textAlign = TextAlign.Center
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
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = Color.Transparent,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CommDesignTokens.emeraldGradient(isDarkTheme))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CommIconActionButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Geri",
                        onClick = onClose,
                        containerColor = Color.White.copy(alpha = 0.18f),
                        tint = Color.White
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = quiz.title,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (submission.isLateSubmission) {
                                "${submission.correctCount}D • ${submission.wrongCount}Y • Telafi"
                            } else {
                                "${submission.correctCount}D • ${submission.wrongCount}Y • +${submission.totalStarsEarned} ⭐"
                            },
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.88f),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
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
        // Dönem Filtresi (48.dp Studio CommFilterPill)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DailyQuizAnalyticsHelper.MasteryPeriod.entries.forEach { period ->
                    CommFilterPill(
                        label = period.label,
                        selected = selectedPeriod == period,
                        isDark = isDarkTheme,
                        accentColor = if (isDarkTheme) CommDesignTokens.Turquoise else Color(0xFF4F46E5),
                        onClick = { selectedPeriod = period }
                    )
                }
            }
        }

        // Genel Özet Luminous Royal Hero Kartı
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.Transparent,
                shadowElevation = if (isDarkTheme) 0.dp else 5.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CommDesignTokens.royalGradient(isDarkTheme))
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.09f),
                                radius = size.height * 0.85f,
                                center = Offset(size.width * 0.92f, size.height * 0.1f)
                            )
                        }
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Genel Başarı",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.82f)
                                )
                                Text(
                                    text = if (summary.totalQuestions > 0) "%${summary.accuracyPercent}" else "—",
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                            }
                            if (summary.streakDays > 0) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color.White.copy(alpha = 0.20f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.LocalFireDepartment,
                                            contentDescription = null,
                                            tint = Color(0xFFFDE047),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "${summary.streakDays} Gün Seri",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                Triple("Çözülen", "${summary.totalQuestions}", Color(0xFF7DD3FC)),
                                Triple("Doğru", "${summary.correctCount}", Color(0xFF6EE7B7)),
                                Triple("Yanlış", "${summary.wrongCount}", Color(0xFFFDA4AF)),
                                Triple("Yıldız", "${summary.totalStarsEarned} ★", Color(0xFFFDE047))
                            ).forEach { (lbl, valStr, valCol) ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.14f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(valStr, fontSize = 14.sp, fontWeight = FontWeight.Black, color = valCol, maxLines = 1)
                                        Text(lbl, fontSize = 10.sp, color = Color.White.copy(alpha = 0.80f), maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Yapıcı Veli Rehberlik Kutusu (4.dp sol şeritli)
        if (summary.strongestCategory != null || summary.supportNeededCategory != null) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    summary.strongestCategory?.let { st ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CommDesignTokens.cardSurface(isDarkTheme),
                            border = BorderStroke(1.dp, CommDesignTokens.Emerald.copy(alpha = 0.4f)),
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
                                        .background(CommDesignTokens.Emerald)
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "En Güçlü Alan: ${st.categoryName}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkTheme) Color(0xFF6EE7B7) else CommDesignTokens.Emerald
                                    )
                                    Text(
                                        text = "${st.totalQuestions} soruda ${st.correctCount} doğru (%${st.accuracyPercent})",
                                        fontSize = 12.sp,
                                        color = textSecondary
                                    )
                                }
                            }
                        }
                    }
                    summary.supportNeededCategory?.let { sp ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = CommDesignTokens.cardSurface(isDarkTheme),
                            border = BorderStroke(1.dp, CommDesignTokens.AmberGold.copy(alpha = 0.45f)),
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
                                        .background(CommDesignTokens.AmberGold)
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Destek Alanı: ${sp.categoryName}",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                                    )
                                    Text(
                                        text = "%${sp.accuracyPercent} başarı • ${sp.wrongCount} yanlış",
                                        fontSize = 12.sp,
                                        color = textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Ders / Kategori Bazlı Birikimli İlerleme Kartları
        item {
            Text(
                text = "Kategori Bazlı Gelişim",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Black,
                color = textPrimary
            )
        }

        if (summary.categoryStats.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CommDesignTokens.cardSurface(isDarkTheme),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Henüz çözülmüş soru yok.",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp)
                    )
                }
            }
        } else {
            items(summary.categoryStats, key = { it.categoryId }) { stat ->
                val cat = StarCategory.findById(stat.categoryId)
                val levelCol = masteryLevelColor(stat.level)
                val catColor = Color(cat.colorHex)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = CommDesignTokens.cardSurface(isDarkTheme),
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                    shadowElevation = if (isDarkTheme) 0.dp else 1.5.dp,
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
                                .background(catColor)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(11.dp))
                                            .background(catColor.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(cat.icon, contentDescription = null, tint = catColor, modifier = Modifier.size(19.dp))
                                    }
                                    Column {
                                        Text(cat.name, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = textPrimary)
                                        Text(
                                            text = "${stat.totalQuestions} Soru • ${stat.correctCount}D • ${stat.wrongCount}Y",
                                            fontSize = 11.sp,
                                            color = textSecondary
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "%${stat.accuracyPercent}",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Black,
                                        color = levelCol
                                    )
                                    Text(
                                        text = "+${stat.totalStarsEarned} ★",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = CommDesignTokens.AmberGold
                                    )
                                }
                            }

                            LinearProgressIndicator(
                                progress = { stat.accuracyPercent / 100f },
                                color = levelCol,
                                trackColor = levelCol.copy(alpha = 0.14f),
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

@Composable
private fun StatMiniItem(label: String, value: String, color: Color, labelColor: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = color)
        Text(label, fontSize = 11.sp, color = labelColor)
    }
}
