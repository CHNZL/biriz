package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.DailyQuestionType
import com.example.data.model.DailyQuiz
import com.example.data.model.DailyQuizOption
import com.example.data.model.DailyQuizQuestion
import com.example.data.model.QuizMediaAsset
import com.example.data.model.StarCategory
import com.example.ui.components.DailyQuizDatePickerCard
import com.example.ui.components.DailyQuizExcelActionDialog
import com.example.ui.components.DailyQuizExcelPreviewDialog
import com.example.ui.components.QuestionBankPickerDialog
import com.example.ui.components.QuizAudioPlayerChip
import com.example.ui.components.QuizMediaPickerActionBar
import com.example.ui.components.QuizPhotoAttachmentView
import com.example.ui.components.SaveToQuestionBankDialog
import com.example.util.DailyQuizAiParser
import com.example.util.DailyQuizAnalyticsHelper
import com.example.util.DailyQuizExcelHelper
import com.example.util.DailyQuizQuestionBankHelper
import com.example.util.DailyQuizScannerViewModel
import com.example.util.QuizMediaHelper
import com.example.util.QuizScanUiState
import com.example.util.ScannedQuizQuestionDraft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private data class MediaAttachTarget(
    val questionId: String,
    val optionId: String? = null
)

private enum class PendingCameraMode {
    ATTACH_MEDIA,
    AI_SCAN_TEST_PAGE
}

/**
 * Öğretmen için Yana Kaydırmalı Kart Destesi (HorizontalPager) şeklinde Günün Soruları Hazırlama Ekranı:
 * - Kart 0: ⚙️ Ayarlar Kartı (Başlık, tarih, toplu kategori/yıldız, bonus)
 * - Kart 1..N: ✏️ Her soru için tekil, ferah soru kartı
 * - Kart N+1: ➕ Yeni Soru Ekle / 📷 Fotoğraftan Soru Tara Kartı
 */
@Composable
fun TeacherDailyQuizEditorScreen(
    classId: String,
    teacherName: String,
    initialQuiz: DailyQuiz?,
    isDarkTheme: Boolean,
    existingSubmissionCount: Int = 0,
    onDismiss: () -> Unit,
    onSave: (DailyQuiz, Map<String, QuizMediaAsset>) -> Unit,
    scannerViewModel: DailyQuizScannerViewModel = viewModel()
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val scanState by scannerViewModel.scanState.collectAsStateWithLifecycle()

    fun createNewOption(index: Int, label: String = ""): DailyQuizOption {
        return DailyQuizOption(id = "opt_${UUID.randomUUID().toString().take(8)}_$index", text = label)
    }

    fun createNewQuestion(catId: String, stars: Int): DailyQuizQuestion {
        val opts = listOf(createNewOption(0), createNewOption(1), createNewOption(2))
        return DailyQuizQuestion(
            id = "q_${UUID.randomUUID().toString().take(8)}",
            type = DailyQuestionType.MULTIPLE_CHOICE,
            prompt = "",
            options = opts,
            correctOptionId = opts.first().id,
            categoryId = catId,
            starReward = stars.coerceAtLeast(1)
        )
    }

    var title by remember(initialQuiz?.id) {
        mutableStateOf(initialQuiz?.title ?: "Günün Yıldızlı Soruları")
    }
    var publishDateKey by remember(initialQuiz?.id) {
        mutableStateOf(initialQuiz?.publishDateKey ?: DailyQuizAnalyticsHelper.todayDateKey())
    }
    var endDateKey by remember(initialQuiz?.id) {
        mutableStateOf(initialQuiz?.effectiveEndDateKey ?: DailyQuiz.UNLIMITED_END_DATE_KEY)
    }
    var defaultCategoryId by remember(initialQuiz?.id) {
        mutableStateOf(initialQuiz?.defaultCategoryId ?: "matematik")
    }
    var defaultStarReward by remember(initialQuiz?.id) {
        mutableIntStateOf((initialQuiz?.defaultStarReward ?: 1).coerceAtLeast(1))
    }
    var bonusEnabled by remember(initialQuiz?.id) {
        mutableStateOf(initialQuiz?.bonusEnabled ?: true)
    }
    var bonusStars by remember(initialQuiz?.id) {
        mutableIntStateOf((initialQuiz?.bonusStars ?: 2).coerceAtLeast(1))
    }
    var bonusCategoryId by remember(initialQuiz?.id) {
        mutableStateOf(initialQuiz?.bonusCategoryId ?: "ogretmen_ozel")
    }
    var shuffleOptions by remember(initialQuiz?.id) {
        mutableStateOf(initialQuiz?.shuffleOptions ?: false)
    }
    var questions by remember(initialQuiz?.id) {
        mutableStateOf(
            if (initialQuiz != null && initialQuiz.questions.isNotEmpty()) {
                initialQuiz.questions
            } else {
                listOf(createNewQuestion(initialQuiz?.defaultCategoryId ?: "matematik", initialQuiz?.defaultStarReward ?: 1))
            }
        )
    }

    var localMediaAssets by remember { mutableStateOf<Map<String, QuizMediaAsset>>(emptyMap()) }
    var pendingMediaTarget by remember { mutableStateOf<MediaAttachTarget?>(null) }
    var pendingCameraMode by remember { mutableStateOf(PendingCameraMode.ATTACH_MEDIA) }
    // Fotoğraftan soru taraması hangi soru kartından başlatıldı? null ise yeni kart(lar) olarak eklenir.
    var scanTargetQuestionId by remember { mutableStateOf<String?>(null) }
    var showScanSourceDialog by remember { mutableStateOf(false) }
    var pendingScanCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingScanCameraFile by remember { mutableStateOf<File?>(null) }

    // Excel şablon indirme & toplu soru içe aktarma durumları
    var showExcelActionDialog by remember { mutableStateOf(false) }
    var isParsingExcel by remember { mutableStateOf(false) }
    var excelErrorMessage by remember { mutableStateOf<String?>(null) }
    var lastExportedExcelTemplate by remember { mutableStateOf<DailyQuizExcelHelper.ExcelTemplateExportResult?>(null) }
    var excelPreviewResult by remember { mutableStateOf<DailyQuizExcelHelper.DailyQuizExcelParseResult?>(null) }

    var recordingTarget by remember { mutableStateOf<MediaAttachTarget?>(null) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var categoryPickerMode by remember { mutableStateOf<String?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    // Kişisel Soru Bankası durumları (cihaz içi, 0 bulut kotası)
    var questionBankItems by remember {
        mutableStateOf(DailyQuizQuestionBankHelper.loadBank(context))
    }
    var showQuestionBankPicker by remember { mutableStateOf(false) }
    var questionToSaveInBank by remember { mutableStateOf<DailyQuizQuestion?>(null) }

    // Sayfa sayısı = 1 (Ayarlar) + questions.size + 1 (Yeni Soru Ekle Kartı)
    val totalPages = questions.size + 2
    val initialPagerPage = if (initialQuiz != null && initialQuiz.id.startsWith("opt_quiz_") && questions.isNotEmpty()) 1 else 0
    val pagerState = rememberPagerState(initialPage = initialPagerPage, pageCount = { totalPages })

    fun isQuestionReady(q: DailyQuizQuestion): Boolean {
        val hasPrompt = q.prompt.isNotBlank() || q.imageMediaId != null || q.audioMediaId != null
        if (!hasPrompt) return false
        return when (q.type) {
            DailyQuestionType.MULTIPLE_CHOICE, DailyQuestionType.TRUE_FALSE -> {
                val validOpts = q.options.filter { it.text.isNotBlank() || it.imageMediaId != null || it.audioMediaId != null }
                validOpts.size >= 2 && !q.correctOptionId.isNullOrBlank() && validOpts.any { it.id == q.correctOptionId }
            }
            DailyQuestionType.SHORT_ANSWER -> q.correctTextAnswer.isNotBlank()
        }
    }

    fun attachMediaToTarget(target: MediaAttachTarget, asset: QuizMediaAsset, isImage: Boolean) {
        localMediaAssets = localMediaAssets + (asset.id to asset)
        questions = questions.map { q ->
            if (q.id != target.questionId) q
            else if (target.optionId == null) {
                if (isImage) q.copy(imageMediaId = asset.id) else q.copy(audioMediaId = asset.id)
            } else {
                q.copy(
                    options = q.options.map { opt ->
                        if (opt.id != target.optionId) opt
                        else if (isImage) opt.copy(imageMediaId = asset.id) else opt.copy(audioMediaId = asset.id)
                    }
                )
            }
        }
    }

    LaunchedEffect(recordingTarget) {
        if (recordingTarget != null) {
            recordingSeconds = 0
            val maxSec = (QuizMediaHelper.MAX_AUDIO_DURATION_MS / 1000L).toInt()
            while (recordingTarget != null && recordingSeconds < maxSec) {
                delay(1000L)
                recordingSeconds += 1
            }
            val stillTarget = recordingTarget
            if (stillTarget != null) {
                val asset = QuizMediaHelper.stopAudioRecording(context, classId)
                recordingTarget = null
                if (asset != null) {
                    attachMediaToTarget(stillTarget, asset, isImage = false)
                    Toast.makeText(context, "Ses kaydı eklendi.", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            recordingSeconds = 0
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            QuizMediaHelper.cancelAudioRecording()
            QuizMediaHelper.stopAudioPlayback()
            scannerViewModel.resetState()
        }
    }

    BackHandler {
        QuizMediaHelper.cancelAudioRecording()
        QuizMediaHelper.stopAudioPlayback()
        scannerViewModel.resetState()
        onDismiss()
    }

    // 1) Galeri (Görsel Ekleme — sıfır depolama izni)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = pendingMediaTarget
        pendingMediaTarget = null
        if (uri != null && target != null) {
            val asset = QuizMediaHelper.createCompressedImageAssetFromUri(context, classId, uri)
            if (asset != null) attachMediaToTarget(target, asset, isImage = true)
            else Toast.makeText(context, "Görsel okunamadı.", Toast.LENGTH_SHORT).show()
        }
    }

    // 2) Galeri (Fotoğraftan Soru Tarama — sıfır depolama izni)
    val scanGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scannerViewModel.scanFromUri(
                context = context,
                uri = uri,
                defaultCategoryId = defaultCategoryId,
                singleQuestionHint = scanTargetQuestionId != null
            )
        }
    }

    // 3a) Kamera (Soru/şık görseli ekleme)
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        val target = pendingMediaTarget
        pendingMediaTarget = null
        if (bitmap == null || target == null) return@rememberLauncherForActivityResult
        val asset = QuizMediaHelper.createCompressedImageAssetFromBitmap(context, classId, bitmap)
        if (asset != null) attachMediaToTarget(target, asset, isImage = true)
        else Toast.makeText(context, "Fotoğraf işlenemedi.", Toast.LENGTH_SHORT).show()
    }

    // 3b) Kamera (Tam çözünürlüklü test sayfası fotoğrafı çekerek cihaz içi OCR tarama)
    val scanCameraFullResLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedUri = pendingScanCameraUri
        val capturedFile = pendingScanCameraFile
        pendingScanCameraUri = null
        pendingScanCameraFile = null
        if (success && capturedUri != null) {
            scannerViewModel.scanFromUri(
                context = context,
                uri = capturedUri,
                defaultCategoryId = defaultCategoryId,
                singleQuestionHint = scanTargetQuestionId != null
            )
        } else {
            try { capturedFile?.delete() } catch (_: Exception) {}
        }
    }

    fun launchFullResScanCamera() {
        try {
            val scanFile = File(context.cacheDir, "quiz_scan_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", scanFile)
            pendingScanCameraFile = scanFile
            pendingScanCameraUri = uri
            scanCameraFullResLauncher.launch(uri)
        } catch (e: Exception) {
            pendingScanCameraFile = null
            pendingScanCameraUri = null
            Toast.makeText(context, "Kamera başlatılamadı: ${e.localizedMessage ?: "Bilinmeyen hata"}", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (pendingCameraMode == PendingCameraMode.AI_SCAN_TEST_PAGE) {
                launchFullResScanCamera()
            } else {
                cameraLauncher.launch(null)
            }
        } else {
            pendingMediaTarget = null
            Toast.makeText(context, "Kamera kullanmak için kamera izni gereklidir.", Toast.LENGTH_SHORT).show()
        }
    }

    // 4) Mikrofon — Ses kaydı
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val target = pendingMediaTarget
        pendingMediaTarget = null
        if (granted && target != null) {
            if (QuizMediaHelper.startAudioRecording(context)) recordingTarget = target
            else Toast.makeText(context, "Ses kaydı başlatılamadı.", Toast.LENGTH_SHORT).show()
        } else if (!granted) {
            Toast.makeText(context, "Sesli soru eklemek için mikrofon izni gereklidir.", Toast.LENGTH_SHORT).show()
        }
    }

    // 5) Excel / CSV soru listesi seçici (sıfır depolama izni)
    val excelDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isParsingExcel = true
        excelErrorMessage = null
        coroutineScope.launch {
            val result = withContext(Dispatchers.IO) {
                DailyQuizExcelHelper.parseExcelFile(
                    context = context,
                    uri = uri,
                    defaultCategoryId = defaultCategoryId,
                    defaultStarReward = defaultStarReward
                )
            }
            isParsingExcel = false
            result.onSuccess { parsed ->
                showExcelActionDialog = false
                excelErrorMessage = null
                excelPreviewResult = parsed
            }.onFailure { err ->
                excelErrorMessage = err.localizedMessage ?: "Excel dosyası okunamadı."
                showExcelActionDialog = true
            }
        }
    }

    fun launchExcelFilePicker() {
        excelErrorMessage = null
        excelDocumentLauncher.launch(
            arrayOf(
                DailyQuizExcelHelper.XLSX_MIME,
                "application/vnd.ms-excel",
                "text/csv",
                "text/comma-separated-values",
                "text/plain",
                "application/octet-stream"
            )
        )
    }

    fun handleDownloadExcelTemplate() {
        excelErrorMessage = null
        coroutineScope.launch {
            val exportRes = withContext(Dispatchers.IO) {
                runCatching { DailyQuizExcelHelper.downloadTemplateExcel(context) }
            }
            exportRes.onSuccess { res ->
                lastExportedExcelTemplate = res
                val msg = if (res.savedToDownloads) {
                    "Şablon İndirilenler/BIRIZ klasörüne kaydedildi."
                } else {
                    "Excel şablonu hazırlandı; açabilir veya paylaşabilirsiniz."
                }
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }.onFailure { err ->
                excelErrorMessage = "Şablon indirilemedi: ${err.localizedMessage ?: "Bilinmeyen hata"}"
            }
        }
    }

    fun launchGalleryFor(target: MediaAttachTarget) {
        pendingMediaTarget = target
        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun launchCameraFor(target: MediaAttachTarget) {
        pendingCameraMode = PendingCameraMode.ATTACH_MEDIA
        pendingMediaTarget = target
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (granted) cameraLauncher.launch(null)
        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    fun startAiScanFromCamera() {
        pendingCameraMode = PendingCameraMode.AI_SCAN_TEST_PAGE
        pendingMediaTarget = null
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (granted) launchFullResScanCamera()
        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
    }

    fun startAiScanFromGallery() {
        scanGalleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun openScanDialogFor(targetQuestionId: String?) {
        scanTargetQuestionId = targetQuestionId
        showScanSourceDialog = true
    }

    fun toggleRecordAudioFor(target: MediaAttachTarget) {
        if (recordingTarget == target) {
            val asset = QuizMediaHelper.stopAudioRecording(context, classId)
            recordingTarget = null
            if (asset != null) {
                attachMediaToTarget(target, asset, isImage = false)
                Toast.makeText(context, "Ses kaydı eklendi.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Ses kaydı çok kısa olduğu için kaydedilemedi.", Toast.LENGTH_SHORT).show()
            }
            return
        }
        if (recordingTarget != null) {
            QuizMediaHelper.cancelAudioRecording()
            recordingTarget = null
        }
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            if (QuizMediaHelper.startAudioRecording(context)) recordingTarget = target
            else Toast.makeText(context, "Ses kaydı başlatılamadı.", Toast.LENGTH_SHORT).show()
        } else {
            pendingMediaTarget = target
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    fun addEmptyQuestionAndScroll() {
        val newQ = createNewQuestion(defaultCategoryId, defaultStarReward)
        val newIndex = questions.size // Pager index will be newIndex + 1
        questions = questions + newQ
        coroutineScope.launch {
            delay(40L)
            pagerState.animateScrollToPage(newIndex + 1)
        }
    }

    fun validateAndSave() {
        if (recordingTarget != null) {
            validationError = "Kaydetmeden önce devam eden ses kaydını bitirin."
            return
        }
        if (questions.isEmpty()) {
            validationError = "En az 1 soru eklemelisiniz."
            return
        }
        questions.forEachIndexed { idx, q ->
            val qNo = idx + 1
            val hasPromptContent = q.prompt.isNotBlank() || q.imageMediaId != null || q.audioMediaId != null
            if (!hasPromptContent) {
                validationError = "$qNo. soruda metin, görsel veya ses kaydı bulunmalıdır."
                coroutineScope.launch { pagerState.animateScrollToPage(idx + 1) }
                return
            }
            when (q.type) {
                DailyQuestionType.MULTIPLE_CHOICE, DailyQuestionType.TRUE_FALSE -> {
                    val validOpts = q.options.filter { it.text.isNotBlank() || it.imageMediaId != null || it.audioMediaId != null }
                    if (validOpts.size < 2) {
                        validationError = "$qNo. soruda en az 2 dolu şık bulunmalıdır."
                        coroutineScope.launch { pagerState.animateScrollToPage(idx + 1) }
                        return
                    }
                    if (q.correctOptionId.isNullOrBlank() || validOpts.none { it.id == q.correctOptionId }) {
                        validationError = "$qNo. soru için doğru cevabı işaretleyin."
                        coroutineScope.launch { pagerState.animateScrollToPage(idx + 1) }
                        return
                    }
                }
                DailyQuestionType.SHORT_ANSWER -> {
                    if (q.correctTextAnswer.isBlank()) {
                        validationError = "$qNo. kısa cevap sorusu için beklenen doğru cevabı yazın."
                        coroutineScope.launch { pagerState.animateScrollToPage(idx + 1) }
                        return
                    }
                }
            }
        }

        val cleanedQuestions = questions.map { q ->
            when (q.type) {
                DailyQuestionType.MULTIPLE_CHOICE, DailyQuestionType.TRUE_FALSE -> {
                    val cleanOpts = q.options.filter { it.text.isNotBlank() || it.imageMediaId != null || it.audioMediaId != null }
                    q.copy(options = cleanOpts)
                }
                DailyQuestionType.SHORT_ANSWER -> q.copy(options = emptyList(), correctOptionId = null)
            }
        }

        val normalizedEnd = DailyQuizAnalyticsHelper.resolveEffectiveEndDateKey(publishDateKey, endDateKey)
        val quiz = DailyQuiz(
            id = initialQuiz?.id ?: "dq_${UUID.randomUUID().toString().replace("-", "").take(14)}",
            classId = classId,
            title = title.trim().ifBlank { "Günün Yıldızlı Soruları" },
            publishDateKey = publishDateKey,
            endDateKey = normalizedEnd,
            questions = cleanedQuestions,
            bonusEnabled = bonusEnabled,
            bonusStars = if (bonusEnabled) bonusStars.coerceAtLeast(1) else 0,
            bonusCategoryId = bonusCategoryId,
            defaultCategoryId = defaultCategoryId,
            defaultStarReward = defaultStarReward.coerceAtLeast(1),
            shuffleOptions = shuffleOptions,
            teacherName = teacherName,
            createdAt = initialQuiz?.createdAt ?: System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        validationError = null
        onSave(quiz, localMediaAssets)
    }

    val bgColor = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF1F5F9)
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    val totalQuestionStars = questions.sumOf { it.starReward.coerceAtLeast(1) }
    val maxStars = totalQuestionStars + if (bonusEnabled) bonusStars else 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        // 1. CANLI OCEAN-TEAL STÜDYO ÜST ÇUBUĞU
        Surface(color = cardBg, shadowElevation = 4.dp) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CommDesignTokens.heroGradient(isDarkTheme))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            CommIconActionButton(
                                icon = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Geri dön",
                                onClick = {
                                    QuizMediaHelper.cancelAudioRecording()
                                    QuizMediaHelper.stopAudioPlayback()
                                    scannerViewModel.resetState()
                                    onDismiss()
                                },
                                containerColor = Color.White.copy(alpha = 0.16f),
                                tint = Color.White,
                                modifier = Modifier.testTag("quiz_editor_back_button")
                            )
                            Column {
                                Text(
                                    text = if (initialQuiz == null) "Soru Stüdyosu" else "Paketi Düzenle",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                                Text(
                                    text = "${questions.size} Soru • Maks. $maxStars ⭐",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.80f)
                                )
                            }
                        }

                        Surface(
                            onClick = { validateAndSave() },
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("quiz_editor_save_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Save,
                                    contentDescription = null,
                                    tint = Color(0xFF0E7490),
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = "Kaydet",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFF0E7490)
                                )
                            }
                        }
                    }
                }

                // 2. YATAY KART GEZİNME ŞERİDİ (Ayarlar | 1. Soru | 2. Soru | + Ekle)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Ayarlar sekmesi
                    DeckStepPill(
                        label = "Ayarlar",
                        selected = pagerState.currentPage == 0,
                        accent = Color(0xFF6366F1),
                        isCompleted = title.isNotBlank(),
                        isDarkTheme = isDarkTheme,
                        icon = Icons.Default.Settings,
                        onClick = { coroutineScope.launch { pagerState.animateScrollToPage(0) } },
                        modifier = Modifier.testTag("deck_pill_settings")
                    )

                    // Soru kartı sekmeleri
                    questions.forEachIndexed { idx, q ->
                        val pageIdx = idx + 1
                        val ready = isQuestionReady(q)
                        DeckStepPill(
                            label = "${idx + 1}. Soru",
                            selected = pagerState.currentPage == pageIdx,
                            accent = Color(StarCategory.findById(q.categoryId).colorHex),
                            isCompleted = ready,
                            isDarkTheme = isDarkTheme,
                            icon = null,
                            onClick = { coroutineScope.launch { pagerState.animateScrollToPage(pageIdx) } },
                            modifier = Modifier.testTag("deck_pill_q_${idx + 1}")
                        )
                    }

                    // Son Kart: + Ekle / Tara
                    val addPageIdx = questions.size + 1
                    DeckStepPill(
                        label = "+ Ekle / Tara",
                        selected = pagerState.currentPage == addPageIdx,
                        accent = Color(0xFF0EA5E9),
                        isCompleted = false,
                        isDarkTheme = isDarkTheme,
                        icon = Icons.Default.Add,
                        onClick = { coroutineScope.launch { pagerState.animateScrollToPage(addPageIdx) } },
                        modifier = Modifier.testTag("deck_pill_add")
                    )
                }
            }
        }

        // Hata bandı (varsa)
        if (!validationError.isNullOrBlank()) {
            Surface(
                color = Color(0xFFFEF2F2),
                border = BorderStroke(1.dp, Color(0xFFEF4444)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    text = "⚠️ $validationError",
                    color = Color(0xFFB91C1C),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // 3. YANA KAYDIRMALI KART DESTESİ (HorizontalPager)
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            pageSpacing = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("daily_quiz_editor_pager")
        ) { page ->
            when {
                page == 0 -> {
                    SettingsDeckCard(
                        title = title,
                        onTitleChange = { title = it },
                        publishDateKey = publishDateKey,
                        endDateKey = endDateKey,
                        existingSubmissionCount = existingSubmissionCount,
                        onDateSelected = { pickedStart ->
                            publishDateKey = pickedStart
                            if (!DailyQuizAnalyticsHelper.isUnlimitedEndDateKey(endDateKey) && endDateKey < pickedStart) {
                                endDateKey = pickedStart
                            }
                        },
                        onEndDateSelected = { pickedEnd ->
                            endDateKey = DailyQuizAnalyticsHelper.resolveEffectiveEndDateKey(publishDateKey, pickedEnd)
                        },
                        defaultCategoryId = defaultCategoryId,
                        defaultStarReward = defaultStarReward,
                        onDefaultStarsChange = { defaultStarReward = it },
                        onPickDefaultCategory = { categoryPickerMode = "DEFAULT" },
                        onApplyBulkToAll = {
                            val cat = StarCategory.findById(defaultCategoryId)
                            questions = questions.map {
                                it.copy(categoryId = defaultCategoryId, starReward = defaultStarReward)
                            }
                            Toast.makeText(
                                context,
                                "Tüm sorulara ${cat.name} (+$defaultStarReward ⭐) uygulandı.",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        bonusEnabled = bonusEnabled,
                        onBonusEnabledChange = { bonusEnabled = it },
                        bonusStars = bonusStars,
                        onBonusStarsChange = { bonusStars = it },
                        bonusCategoryId = bonusCategoryId,
                        onPickBonusCategory = { categoryPickerMode = "BONUS" },
                        shuffleOptions = shuffleOptions,
                        onShuffleChange = { shuffleOptions = it },
                        isDarkTheme = isDarkTheme,
                        questionBankCount = questionBankItems.size,
                        onOpenAiScanner = { openScanDialogFor(null) },
                        onOpenExcelImport = {
                            excelErrorMessage = null
                            showExcelActionDialog = true
                        },
                        onOpenQuestionBank = {
                            questionBankItems = DailyQuizQuestionBankHelper.loadBank(context)
                            showQuestionBankPicker = true
                        },
                        onContinueToQuestions = {
                            coroutineScope.launch { pagerState.animateScrollToPage(1) }
                        }
                    )
                }

                page in 1..questions.size -> {
                    val qIndex = page - 1
                    val question = questions[qIndex]
                    QuestionDeckCard(
                        questionNumber = qIndex + 1,
                        totalQuestions = questions.size,
                        canDelete = questions.size > 1,
                        classId = classId,
                        question = question,
                        localMediaAssets = localMediaAssets,
                        recordingTarget = recordingTarget,
                        recordingSeconds = recordingSeconds,
                        isDarkTheme = isDarkTheme,
                        onUpdateQuestion = { updated ->
                            validationError = null
                            questions = questions.map { if (it.id == updated.id) updated else it }
                        },
                        onDeleteQuestion = {
                            val nextList = questions.filterNot { it.id == question.id }
                            questions = nextList
                            val safeTarget = page.coerceAtMost(nextList.size)
                            coroutineScope.launch { pagerState.animateScrollToPage(safeTarget) }
                        },
                        onPickCategory = { categoryPickerMode = "Q:${question.id}" },
                        onScanThisQuestion = { openScanDialogFor(question.id) },
                        onSaveToQuestionBank = {
                            if (question.prompt.isBlank() && question.imageMediaId == null && question.audioMediaId == null) {
                                Toast.makeText(context, "Bankaya kaydetmek için önce soru metnini yazın.", Toast.LENGTH_SHORT).show()
                            } else {
                                questionBankItems = DailyQuizQuestionBankHelper.loadBank(context)
                                questionToSaveInBank = question
                            }
                        },
                        onPickGallery = { optId -> launchGalleryFor(MediaAttachTarget(question.id, optId)) },
                        onTakeCamera = { optId -> launchCameraFor(MediaAttachTarget(question.id, optId)) },
                        onToggleRecord = { optId -> toggleRecordAudioFor(MediaAttachTarget(question.id, optId)) }
                    )
                }

                else -> {
                    AddOrScanFinalDeckCard(
                        questionCount = questions.size,
                        readyCount = questions.count { isQuestionReady(it) },
                        maxStars = maxStars,
                        publishDateKey = publishDateKey,
                        endDateKey = endDateKey,
                        questionBankCount = questionBankItems.size,
                        isDarkTheme = isDarkTheme,
                        onAddEmptyQuestion = { addEmptyQuestionAndScroll() },
                        onOpenAiScanner = { openScanDialogFor(null) },
                        onOpenExcelImport = {
                            excelErrorMessage = null
                            showExcelActionDialog = true
                        },
                        onOpenQuestionBank = {
                            questionBankItems = DailyQuizQuestionBankHelper.loadBank(context)
                            showQuestionBankPicker = true
                        },
                        onSaveQuiz = { validateAndSave() }
                    )
                }
            }
        }

        // 4. ALT KART GEÇİŞ ÇUBUĞU (← Önceki | Sayfa Göstergesi | Sonraki →)
        Surface(color = cardBg, shadowElevation = 4.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                OutlinedButton(
                    onClick = {
                        if (pagerState.currentPage > 0) {
                            coroutineScope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                        }
                    },
                    enabled = pagerState.currentPage > 0,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Önceki", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }

                val currentLabel = when (val p = pagerState.currentPage) {
                    0 -> "Ayarlar"
                    in 1..questions.size -> "$p / ${questions.size}"
                    else -> "+ Ekle"
                }
                Text(
                    text = currentLabel,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    color = textPrimary
                )

                val isLastPage = pagerState.currentPage >= totalPages - 1
                if (isLastPage) {
                    Button(
                        onClick = { validateAndSave() },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Yayınla", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = {
                            coroutineScope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0E7490)),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (pagerState.currentPage == questions.size) "+ Ekle" else "Sonraki",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }

    // --- TEST SAYFASI TARAMA KAYNAK SEÇİCİ DİYALOĞU ---
    if (showScanSourceDialog) {
        val royalGradient = CommDesignTokens.royalGradient(isDarkTheme)
        Dialog(
            onDismissRequest = { showScanSourceDialog = false },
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
                        title = "Test Sayfasından Soru Tara",
                        subtitle = "Fotoğraftan Otomatik Soru Aktarımı",
                        icon = Icons.Default.DocumentScanner,
                        gradient = royalGradient,
                        onDismiss = { showScanSourceDialog = false }
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Bir test sayfasının veya sorunun fotoğrafını çekin ya da galeriden seçin. Soru metni ve şıklar cihaz üzerinden hızla okunup kartlara aktarılır; size sadece kontrol edip doğru cevabı ve yıldızı işaretlemek kalır.",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = textSecondary
                        )
                        CommGradientActionButton(
                            text = "Kamera ile Test Sayfası Çek",
                            icon = Icons.Default.CameraAlt,
                            gradient = royalGradient,
                            onClick = {
                                showScanSourceDialog = false
                                startAiScanFromCamera()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("ai_scan_camera_button")
                        )
                        OutlinedButton(
                            onClick = {
                                showScanSourceDialog = false
                                startAiScanFromGallery()
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("ai_scan_gallery_button")
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Galeriden Fotoğraf Seç", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { showScanSourceDialog = false },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text("Vazgeç", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    // --- FOTOĞRAFTAN SORU TARAMA DURUM DİYALOGLARI (Yükleniyor / Önizleme / Hata) ---
    when (val st = scanState) {
        is QuizScanUiState.Scanning -> {
            val royalGradient = CommDesignTokens.royalGradient(isDarkTheme)
            Dialog(
                onDismissRequest = { scannerViewModel.resetState() },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.90f)
                        .widthIn(max = 420.dp)
                        .padding(vertical = 20.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = CommDesignTokens.dialogSurface(isDarkTheme),
                    shadowElevation = 18.dp,
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        CommGradientDialogHeader(
                            title = "Hızlı Soru Tarama",
                            subtitle = "Görsel Metne Çevriliyor",
                            icon = Icons.Default.DocumentScanner,
                            gradient = royalGradient,
                            onDismiss = { scannerViewModel.resetState() }
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.padding(vertical = 6.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = Color(0xFF6366F1),
                                    modifier = Modifier.size(34.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = st.statusText,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                    Text(
                                        text = "Yalnızca soru ve şıklar aktarılır; doğru cevabı kartta siz işaretlersiniz.",
                                        fontSize = 11.5.sp,
                                        lineHeight = 16.sp,
                                        color = textSecondary
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { scannerViewModel.resetState() },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("İptal", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        is QuizScanUiState.Error -> {
            val crimsonGradient = CommDesignTokens.crimsonGradient(isDarkTheme)
            val royalGradient = CommDesignTokens.royalGradient(isDarkTheme)
            Dialog(
                onDismissRequest = { scannerViewModel.resetState() },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.90f)
                        .widthIn(max = 420.dp)
                        .padding(vertical = 20.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = CommDesignTokens.dialogSurface(isDarkTheme),
                    shadowElevation = 18.dp,
                    border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        CommGradientDialogHeader(
                            title = "Tarama Tamamlanamadı",
                            subtitle = "Lütfen Görseli Kontrol Edin",
                            icon = Icons.Default.Warning,
                            gradient = crimsonGradient,
                            onDismiss = { scannerViewModel.resetState() }
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = st.message,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = textPrimary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { scannerViewModel.resetState() },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("Kapat", fontWeight = FontWeight.SemiBold)
                                }
                                CommGradientActionButton(
                                    text = "Tekrar Dene",
                                    icon = Icons.Default.Refresh,
                                    gradient = royalGradient,
                                    onClick = {
                                        scannerViewModel.resetState()
                                        showScanSourceDialog = true
                                    },
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        is QuizScanUiState.Preview -> {
            ScannedQuestionsPreviewDialog(
                state = st,
                isDarkTheme = isDarkTheme,
                onDismiss = { scannerViewModel.resetState() },
                onImport = { selectedDrafts, attachSourceImage ->
                    val attachedAsset = if (attachSourceImage) {
                        QuizMediaHelper.createCompressedImageAssetFromBitmap(context, classId, st.sourceBitmap)?.also {
                            localMediaAssets = localMediaAssets + (it.id to it)
                        }
                    } else null

                    val targetId = scanTargetQuestionId
                    var jumpToPage = 1

                    if (targetId != null && selectedDrafts.size == 1) {
                        val draft = selectedDrafts.first()
                        val idx = questions.indexOfFirst { it.id == targetId }
                        val mapped = DailyQuizAiParser.toDailyQuizQuestion(
                            draft = draft,
                            starReward = defaultStarReward,
                            attachedImageMediaId = attachedAsset?.id,
                            existingQuestionId = targetId
                        )
                        questions = questions.map { if (it.id == targetId) mapped else it }
                        if (idx >= 0) jumpToPage = idx + 1
                    } else {
                        // Mevcut tek kart tamamen boşsa onu değiştirelim ki gereksiz boş kart kalmasın
                        val isSingleEmptyBlank = questions.size == 1 &&
                            questions.first().prompt.isBlank() &&
                            questions.first().imageMediaId == null &&
                            questions.first().audioMediaId == null &&
                            questions.first().options.all { it.text.isBlank() }

                        val imported = selectedDrafts.map { draft ->
                            val shouldAttachImg = attachSourceImage && (selectedDrafts.size == 1 || draft.hasVisualDiagram)
                            DailyQuizAiParser.toDailyQuizQuestion(
                                draft = draft,
                                starReward = defaultStarReward,
                                attachedImageMediaId = if (shouldAttachImg) attachedAsset?.id else null
                            )
                        }
                        if (isSingleEmptyBlank) {
                            questions = imported
                            jumpToPage = 1
                        } else {
                            val startIndex = questions.size
                            questions = questions + imported
                            jumpToPage = startIndex + 1
                        }
                    }

                    scannerViewModel.resetState()
                    scanTargetQuestionId = null
                    Toast.makeText(
                        context,
                        "✨ ${selectedDrafts.size} soru aktarıldı! Şimdi doğru cevabı, kategoriyi ve yıldızı işaretleyin.",
                        Toast.LENGTH_LONG
                    ).show()
                    coroutineScope.launch {
                        delay(50L)
                        pagerState.animateScrollToPage(jumpToPage.coerceAtMost(questions.size))
                    }
                }
            )
        }

        QuizScanUiState.Idle -> Unit
    }

    // --- EXCEL ŞABLON İNDİRME & DOSYA SEÇME DİYALOĞU ---
    if (showExcelActionDialog) {
        DailyQuizExcelActionDialog(
            isDarkTheme = isDarkTheme,
            isParsing = isParsingExcel,
            errorMessage = excelErrorMessage,
            lastExportedTemplate = lastExportedExcelTemplate,
            onDownloadTemplate = { handleDownloadExcelTemplate() },
            onOpenTemplate = {
                val uri = lastExportedExcelTemplate?.uri
                if (uri != null) {
                    DailyQuizExcelHelper.openExcelUri(context, uri)
                }
            },
            onShareTemplate = {
                coroutineScope.launch {
                    val sharePair = withContext(Dispatchers.IO) {
                        runCatching { DailyQuizExcelHelper.generateShareableTemplateExcel(context) }.getOrNull()
                    }
                    if (sharePair != null) {
                        DailyQuizExcelHelper.shareExcelUri(context, sharePair.first)
                    } else {
                        Toast.makeText(context, "Şablon paylaşılamadı.", Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onPickExcelFile = { launchExcelFilePicker() },
            onDismiss = { showExcelActionDialog = false }
        )
    }

    // --- EXCEL SORU LİSTESİ ÖNİZLEME & AKTARMA DİYALOĞU ---
    val previewExcel = excelPreviewResult
    if (previewExcel != null) {
        DailyQuizExcelPreviewDialog(
            parseResult = previewExcel,
            isDarkTheme = isDarkTheme,
            onDismiss = { excelPreviewResult = null },
            onPickAnotherFile = {
                excelPreviewResult = null
                launchExcelFilePicker()
            },
            onConfirmImport = { importedQuestions ->
                if (importedQuestions.isNotEmpty()) {
                    val isSingleEmptyBlank = questions.size == 1 &&
                        questions.first().prompt.isBlank() &&
                        questions.first().imageMediaId == null &&
                        questions.first().audioMediaId == null &&
                        questions.first().options.all { it.text.isBlank() }

                    val jumpToPage = if (isSingleEmptyBlank) {
                        questions = importedQuestions
                        1
                    } else {
                        val startIndex = questions.size
                        questions = questions + importedQuestions
                        startIndex + 1
                    }
                    validationError = null
                    excelPreviewResult = null
                    Toast.makeText(
                        context,
                        "${importedQuestions.size} soru Excel'den aktarıldı!",
                        Toast.LENGTH_LONG
                    ).show()
                    coroutineScope.launch {
                        delay(50L)
                        pagerState.animateScrollToPage(jumpToPage.coerceAtMost(questions.size))
                    }
                }
            }
        )
    }

    // --- KATEGORİ SEÇİCİ DİYALOĞU ---
    val pickerMode = categoryPickerMode
    if (pickerMode != null) {
        val currentSelectedId = when {
            pickerMode == "DEFAULT" -> defaultCategoryId
            pickerMode == "BONUS" -> bonusCategoryId
            pickerMode.startsWith("Q:") -> {
                val qId = pickerMode.removePrefix("Q:")
                questions.firstOrNull { it.id == qId }?.categoryId ?: defaultCategoryId
            }
            else -> defaultCategoryId
        }
        StarCategoryPickerDialog(
            selectedCategoryId = currentSelectedId,
            isDarkTheme = isDarkTheme,
            onDismiss = { categoryPickerMode = null },
            onSelect = { chosen ->
                when {
                    pickerMode == "DEFAULT" -> defaultCategoryId = chosen.id
                    pickerMode == "BONUS" -> bonusCategoryId = chosen.id
                    pickerMode.startsWith("Q:") -> {
                        val qId = pickerMode.removePrefix("Q:")
                        questions = questions.map {
                            if (it.id == qId) it.copy(categoryId = chosen.id) else it
                        }
                    }
                }
                categoryPickerMode = null
            }
        )
    }

    // --- KİŞİSEL SORU BANKASINA KAYDETME DİYALOĞU ---
    val saveCandidate = questionToSaveInBank
    if (saveCandidate != null) {
        val existingTopicsForCat = remember(questionBankItems, saveCandidate.categoryId) {
            DailyQuizQuestionBankHelper.collectDistinctTopics(questionBankItems, saveCandidate.categoryId)
        }
        SaveToQuestionBankDialog(
            question = saveCandidate,
            existingTopics = existingTopicsForCat,
            isDarkTheme = isDarkTheme,
            onDismiss = { questionToSaveInBank = null },
            onConfirmSave = { topicTag ->
                questionBankItems = DailyQuizQuestionBankHelper.saveQuestionToBank(
                    context = context,
                    question = saveCandidate,
                    topicTag = topicTag
                )
                questionToSaveInBank = null
                Toast.makeText(
                    context,
                    "📚 Soru \"#$topicTag\" etiketiyle kişisel bankaya kaydedildi.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
    }

    // --- KİŞİSEL SORU BANKASINDAN SEÇİP EKLEME DİYALOĞU ---
    if (showQuestionBankPicker) {
        QuestionBankPickerDialog(
            items = questionBankItems,
            isDarkTheme = isDarkTheme,
            onDismiss = { showQuestionBankPicker = false },
            onDeleteItem = { itemId ->
                questionBankItems = DailyQuizQuestionBankHelper.deleteFromBank(context, itemId)
                Toast.makeText(context, "Soru bankadan silindi.", Toast.LENGTH_SHORT).show()
            },
            onBankUpdated = { updatedBank ->
                questionBankItems = updatedBank
            },
            onImportSelected = { selectedBankItems ->
                val freshQuestions = selectedBankItems.map { DailyQuizQuestionBankHelper.toFreshQuizQuestion(it) }
                questionBankItems = DailyQuizQuestionBankHelper.incrementUsageCounts(
                    context,
                    selectedBankItems.map { it.id }
                )
                val isSingleEmptyBlank = questions.size == 1 &&
                    questions.first().prompt.isBlank() &&
                    questions.first().imageMediaId == null &&
                    questions.first().audioMediaId == null &&
                    questions.first().options.all { it.text.isBlank() }

                val jumpToPage = if (isSingleEmptyBlank) {
                    questions = freshQuestions
                    1
                } else {
                    val startIndex = questions.size
                    questions = questions + freshQuestions
                    startIndex + 1
                }
                validationError = null
                showQuestionBankPicker = false
                Toast.makeText(
                    context,
                    "📚 ${freshQuestions.size} soru bankadan pakete eklendi!",
                    Toast.LENGTH_SHORT
                ).show()
                coroutineScope.launch {
                    delay(50L)
                    pagerState.animateScrollToPage(jumpToPage.coerceAtMost(questions.size))
                }
            }
        )
    }
}

@Composable
private fun DeckStepPill(
    label: String,
    selected: Boolean,
    accent: Color,
    isCompleted: Boolean,
    isDarkTheme: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg = when {
        selected -> accent
        isDarkTheme -> Color(0xFF0F172A)
        else -> Color(0xFFF1F5F9)
    }
    val fg = when {
        selected -> Color.White
        isDarkTheme -> Color(0xFFCBD5E1)
        else -> Color(0xFF334155)
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) accent else if (isCompleted) Color(0xFF10B981).copy(alpha = 0.55f) else Color(0xFF94A3B8).copy(alpha = 0.35f)
        ),
        modifier = modifier
            .heightIn(min = 34.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
            } else if (isCompleted) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Hazır",
                    tint = if (selected) Color.White else Color(0xFF10B981),
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                color = fg,
                maxLines = 1
            )
        }
    }
}

/**
 * KART 0: Modernize Edilmiş Tek Ekran Genel Ayarlar Kokpiti
 * (Kaydırma gerektirmeden tüm ayarları tek bakışta görerek güvenle yönetme + yan yana Fotoğraf Tara / Excel tuşları)
 */
@Composable
private fun SettingsDeckCard(
    title: String,
    onTitleChange: (String) -> Unit,
    publishDateKey: String,
    endDateKey: String,
    existingSubmissionCount: Int,
    onDateSelected: (String) -> Unit,
    onEndDateSelected: (String) -> Unit,
    defaultCategoryId: String,
    defaultStarReward: Int,
    onDefaultStarsChange: (Int) -> Unit,
    onPickDefaultCategory: () -> Unit,
    onApplyBulkToAll: () -> Unit,
    bonusEnabled: Boolean,
    onBonusEnabledChange: (Boolean) -> Unit,
    bonusStars: Int,
    onBonusStarsChange: (Int) -> Unit,
    bonusCategoryId: String,
    onPickBonusCategory: () -> Unit,
    shuffleOptions: Boolean,
    onShuffleChange: (Boolean) -> Unit,
    isDarkTheme: Boolean,
    questionBankCount: Int = 0,
    onOpenAiScanner: () -> Unit,
    onOpenExcelImport: () -> Unit,
    onOpenQuestionBank: () -> Unit = {},
    onContinueToQuestions: () -> Unit
) {
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val sectionBg = if (isDarkTheme) Color(0xFF0F172A).copy(alpha = 0.72f) else Color(0xFFF8FAFC)
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
    val defaultCat = StarCategory.findById(defaultCategoryId)
    val bonusCat = StarCategory.findById(bonusCategoryId)
    var showBonusSettingsDialog by remember { mutableStateOf(false) }
    val bonusShortName = remember(bonusCat.name) {
        com.example.util.WeeklyClassroomSummaryHelper.shortCategoryLabel(bonusCat.name)
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, borderCol),
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // İçerik alanı (standart ekranlarda kaydırmasız tek bakışta sığar; küçük ekranlarda güvenli kaydırma)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                // 1) Kompakt Başlık + Canlı Özet Rozeti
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
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF6366F1).copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = null,
                                tint = Color(0xFF6366F1),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = "Genel Ayarlar",
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(defaultCat.colorHex).copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
                        border = BorderStroke(1.dp, Color(defaultCat.colorHex).copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = "${defaultCat.name} • +$defaultStarReward ⭐",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) Color.White else Color(defaultCat.colorHex),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }

                // 2) Tek Satırda Yan Yana İki Hızlı Soru Ekleme Tuşu (Fotoğraftan Tara | Excel / Şablon)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.horizontalGradient(listOf(Color(0xFF4F46E5), Color(0xFF0EA5E9)))
                            )
                            .clickable(onClick = onOpenAiScanner)
                            .testTag("settings_ai_scan_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.DocumentScanner,
                                contentDescription = "Fotoğraftan Soru Tara",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Fotoğraftan Tara",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                Brush.horizontalGradient(listOf(Color(0xFF047857), Color(0xFF10B981)))
                            )
                            .clickable(onClick = onOpenExcelImport)
                            .testTag("settings_excel_import_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.TableChart,
                                contentDescription = "Excel ile soru yükle",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Excel / Şablon",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // 3) Görev Başlığı
                OutlinedTextField(
                    value = title,
                    onValueChange = onTitleChange,
                    label = { Text("Görev Başlığı", fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quiz_title_input")
                )

                if (existingSubmissionCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF0EA5E9).copy(alpha = if (isDarkTheme) 0.18f else 0.10f),
                        border = BorderStroke(1.dp, Color(0xFF0EA5E9).copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "ℹ️ $existingSubmissionCount öğrenci çözdü; mevcut yanıtlar ve yıldızlar korunur.",
                            fontSize = 11.sp,
                            color = if (isDarkTheme) Color(0xFFBAE6FD) else Color(0xFF0369A1),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // 4) Kompakt Tarih & Süre Kartı
                DailyQuizDatePickerCard(
                    publishDateKey = publishDateKey,
                    endDateKey = endDateKey,
                    isDarkTheme = isDarkTheme,
                    onDateSelected = onDateSelected,
                    onEndDateSelected = onEndDateSelected,
                    compact = true
                )

                // 5) Gruplu Varsayılan Ders & Yıldız + Satır İçi "Tümüne Uygula" Tuşu
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = sectionBg,
                    border = BorderStroke(1.dp, borderCol),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Varsayılan Ders & Yıldız",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFF0EA5E9).copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
                                border = BorderStroke(1.dp, Color(0xFF0EA5E9).copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .clickable(onClick = onApplyBulkToAll)
                                    .testTag("apply_bulk_category_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DoneAll,
                                        contentDescription = "Tüm sorulara uygula",
                                        tint = Color(0xFF0284C7),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Tümüne Uygula",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF0284C7)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategorySelectorChip(
                                category = defaultCat,
                                isDarkTheme = isDarkTheme,
                                onClick = onPickDefaultCategory,
                                modifier = Modifier.weight(1f)
                            )
                            StarStepperControl(
                                value = defaultStarReward,
                                minValue = 1,
                                maxValue = 10,
                                isDarkTheme = isDarkTheme,
                                onValueChange = onDefaultStarsChange
                            )
                        }
                    }
                }

                // 6) Yan Yana Birleşik Seçenek Kartları (Tek Tuşta Tam Puan Bonusu | Şıkları Karıştır)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Tek Birleşik Tam Puan Bonusu Tuşu (Açık/Kapalı + Kategori + Yıldız Sayısı)
                    val bonusAccent = Color(0xFFF59E0B)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (bonusEnabled) {
                            bonusAccent.copy(alpha = if (isDarkTheme) 0.20f else 0.11f)
                        } else {
                            sectionBg
                        },
                        border = BorderStroke(
                            width = if (bonusEnabled) 1.4.dp else 1.dp,
                            color = if (bonusEnabled) bonusAccent else borderCol
                        ),
                        modifier = Modifier
                            .weight(1.22f)
                            .heightIn(min = 54.dp)
                            .clickable { showBonusSettingsDialog = true }
                            .testTag("bonus_stars_switch")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(
                                        if (bonusEnabled) bonusAccent.copy(alpha = 0.22f)
                                        else textSecondary.copy(alpha = 0.12f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "Tam Puan Bonusu Ayarları",
                                    tint = if (bonusEnabled) bonusAccent else textSecondary,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Tam Puan Bonusu",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (bonusEnabled) {
                                        "+$bonusStars ⭐ • $bonusShortName"
                                    } else {
                                        "Kapalı • Ayarla"
                                    },
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (bonusEnabled) {
                                        if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                                    } else textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Tam Puan Bonusu Düzenle",
                                tint = if (bonusEnabled) bonusAccent else textSecondary.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // Şıkları Karıştır Kartı
                    val shuffleAccent = Color(0xFF6366F1)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (shuffleOptions) {
                            shuffleAccent.copy(alpha = if (isDarkTheme) 0.20f else 0.11f)
                        } else {
                            sectionBg
                        },
                        border = BorderStroke(
                            width = if (shuffleOptions) 1.4.dp else 1.dp,
                            color = if (shuffleOptions) shuffleAccent else borderCol
                        ),
                        modifier = Modifier
                            .weight(0.88f)
                            .heightIn(min = 54.dp)
                            .clickable { onShuffleChange(!shuffleOptions) }
                            .testTag("shuffle_options_switch")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shuffle,
                                contentDescription = "Şıkları Karıştır",
                                tint = if (shuffleOptions) shuffleAccent else textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Şıkları Karıştır",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (shuffleOptions) "Açık" else "Kapalı",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (shuffleOptions) {
                                        if (isDarkTheme) Color(0xFFC7D2FE) else Color(0xFF4338CA)
                                    } else textSecondary,
                                    maxLines = 1
                                )
                            }
                            Icon(
                                imageVector = if (shuffleOptions) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (shuffleOptions) shuffleAccent else textSecondary.copy(alpha = 0.6f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // 7) Her Zaman Sabit Alt Aksiyon Satırı (Soru Bankam | Sorulara Geç)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onOpenQuestionBank,
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.2.dp, Color(0xFF0EA5E9).copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("settings_open_question_bank_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.LibraryBooks,
                        contentDescription = "Kişisel Soru Bankam",
                        tint = Color(0xFF0EA5E9),
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (questionBankCount > 0) "Bankam ($questionBankCount)" else "Soru Bankam",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0EA5E9),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onContinueToQuestions,
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1.35f)
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        text = "Sorulara Geç",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                    Spacer(Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }

    if (showBonusSettingsDialog) {
        FullScoreBonusConfigDialog(
            bonusEnabled = bonusEnabled,
            bonusCategory = bonusCat,
            bonusStars = bonusStars,
            isDarkTheme = isDarkTheme,
            onBonusEnabledChange = onBonusEnabledChange,
            onPickBonusCategory = onPickBonusCategory,
            onBonusStarsChange = onBonusStarsChange,
            onDismiss = { showBonusSettingsDialog = false }
        )
    }
}

/**
 * Tam Puan Bonusu Ayarları Diyaloğu:
 * Açık/Kapalı durumu, bonusun ekleneceği yıldız kategorisi (örn. Öğretmen Özel Ödülü)
 * ve ekstra yıldız sayısını tek bir anlaşılır pencerede birleştirir.
 */
@Composable
private fun FullScoreBonusConfigDialog(
    bonusEnabled: Boolean,
    bonusCategory: StarCategory,
    bonusStars: Int,
    isDarkTheme: Boolean,
    onBonusEnabledChange: (Boolean) -> Unit,
    onPickBonusCategory: () -> Unit,
    onBonusStarsChange: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val cardBg = if (isDarkTheme) Color(0xFF0F172A) else Color.White
    val sectionBg = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFF8FAFC)
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
    val bonusAccent = Color(0xFFF59E0B)

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = cardBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("full_score_bonus_config_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Tam Puan Bonusu",
                    subtitle = "Tümünü doğru bilene ekstra yıldız",
                    icon = Icons.Default.Star,
                    gradient = CommDesignTokens.amberGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                // 1) Açık / Kapalı Durumu
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (bonusEnabled) {
                        bonusAccent.copy(alpha = if (isDarkTheme) 0.16f else 0.10f)
                    } else {
                        sectionBg
                    },
                    border = BorderStroke(
                        width = if (bonusEnabled) 1.2.dp else 1.dp,
                        color = if (bonusEnabled) bonusAccent.copy(alpha = 0.6f) else borderCol
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onBonusEnabledChange(!bonusEnabled) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (bonusEnabled) "Bonus Ödülü Açık" else "Bonus Ödülü Kapalı",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary
                            )
                            Text(
                                text = if (bonusEnabled) {
                                    "Tam puan alanlara +$bonusStars ekstra yıldız verilecek"
                                } else {
                                    "Sadece doğru soru yıldızları verilecek"
                                },
                                fontSize = 11.sp,
                                color = textSecondary
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = bonusEnabled,
                            onCheckedChange = onBonusEnabledChange,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = bonusAccent
                            ),
                            modifier = Modifier.testTag("bonus_config_dialog_switch")
                        )
                    }
                }

                // 2) Bonus Kategorisi ve Yıldız Miktarı (Açıkken Görünür)
                AnimatedVisibility(visible = bonusEnabled) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Bonus Yıldız Kategorisi
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = sectionBg,
                            border = BorderStroke(1.dp, borderCol),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Text(
                                    text = "BONUSUN EKLENECEĞİ YILDIZ ALANI",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp,
                                    color = textSecondary
                                )
                                CategorySelectorChip(
                                    category = bonusCategory,
                                    isDarkTheme = isDarkTheme,
                                    onClick = onPickBonusCategory,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = "Tam puan bonusu öğrencinin \"${bonusCategory.name}\" alanına eklenir.",
                                    fontSize = 10.5.sp,
                                    color = textSecondary
                                )
                            }
                        }

                        // Bonus Yıldız Sayısı
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = sectionBg,
                            border = BorderStroke(1.dp, borderCol),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "EKSTRA YILDIZ MİKTARI",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        letterSpacing = 0.5.sp,
                                        color = textSecondary
                                    )
                                    StarStepperControl(
                                        value = bonusStars,
                                        minValue = 1,
                                        maxValue = 15,
                                        isDarkTheme = isDarkTheme,
                                        onValueChange = onBonusStarsChange
                                    )
                                }

                                // Hızlı Tek Dokunuşlu Yıldız Seçenekleri
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(1, 2, 3, 5).forEach { preset ->
                                        val isSelected = bonusStars == preset
                                        Surface(
                                            onClick = { onBonusStarsChange(preset) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (isSelected) {
                                                bonusAccent
                                            } else {
                                                if (isDarkTheme) Color(0xFF0F172A) else Color.White
                                            },
                                            border = BorderStroke(
                                                1.dp,
                                                if (isSelected) bonusAccent else borderCol
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 36.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "+$preset ⭐",
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isSelected) Color.White else textPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                CommGradientActionButton(
                    text = "Tamam",
                    icon = Icons.Default.Check,
                    gradient = CommDesignTokens.amberGradient(isDarkTheme),
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bonus_config_dialog_done_button")
                )
            }
            }
        }
    }
}

/**
 * KART 1..N: Tekil Soru Kartı — tek soruya odaklanan, ferah ve yormayan tasarım.
 */
@Composable
private fun QuestionDeckCard(
    questionNumber: Int,
    totalQuestions: Int,
    canDelete: Boolean,
    classId: String,
    question: DailyQuizQuestion,
    localMediaAssets: Map<String, QuizMediaAsset>,
    recordingTarget: MediaAttachTarget?,
    recordingSeconds: Int,
    isDarkTheme: Boolean,
    onUpdateQuestion: (DailyQuizQuestion) -> Unit,
    onDeleteQuestion: () -> Unit,
    onPickCategory: () -> Unit,
    onScanThisQuestion: () -> Unit,
    onSaveToQuestionBank: () -> Unit = {},
    onPickGallery: (optionId: String?) -> Unit,
    onTakeCamera: (optionId: String?) -> Unit,
    onToggleRecord: (optionId: String?) -> Unit
) {
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
    val cat = StarCategory.findById(question.categoryId)
    val catColor = Color(cat.colorHex)

    // Şıklardaki medya çubuğunu yalnızca açıldığında göstererek kartı ferah tut
    var expandedOptionMediaId by remember(question.id) { mutableStateOf<String?>(null) }
    var showExplanationField by remember(question.id) { mutableStateOf(question.explanation.isNotBlank()) }
    LaunchedEffect(question.explanation) {
        if (question.explanation.isNotBlank()) showExplanationField = true
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.2.dp, catColor.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Üst Satır: Soru Numarası + AI Tara Butonu + Sil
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
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(catColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("$questionNumber", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    }
                    Column {
                        Text("$questionNumber. Soru", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = textPrimary)
                        Text("Toplam $totalQuestions soru", fontSize = 11.sp, color = textSecondary)
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onSaveToQuestionBank,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("question_card_save_to_bank_$questionNumber")
                    ) {
                        Icon(
                            imageVector = Icons.Default.BookmarkAdd,
                            contentDescription = "Soru bankasına kaydet",
                            tint = Color(0xFF0EA5E9),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    FilledTonalButton(
                        onClick = onScanThisQuestion,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = Color(0xFF6366F1).copy(alpha = 0.14f),
                            contentColor = Color(0xFF4F46E5)
                        ),
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .testTag("question_card_ai_scan_$questionNumber")
                    ) {
                        Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Tara", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                    if (canDelete) {
                        IconButton(
                            onClick = onDeleteQuestion,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = "Soruyu sil", tint = Color(0xFFEF4444), modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            // Kategori & Yıldız Ödülü (En üstte hemen erişilebilir!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CategorySelectorChip(
                    category = cat,
                    isDarkTheme = isDarkTheme,
                    onClick = onPickCategory,
                    modifier = Modifier.weight(1f)
                )
                StarStepperControl(
                    value = question.starReward,
                    minValue = 1,
                    maxValue = 10,
                    isDarkTheme = isDarkTheme,
                    onValueChange = { onUpdateQuestion(question.copy(starReward = it)) }
                )
            }

            // Soru Türü Seçici
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DailyQuestionType.entries.forEach { qType ->
                    FilterChip(
                        selected = question.type == qType,
                        onClick = {
                            if (qType != question.type) {
                                val next = when (qType) {
                                    DailyQuestionType.TRUE_FALSE -> {
                                        val optT = DailyQuizOption("tf_true_${question.id}", "Doğru")
                                        val optF = DailyQuizOption("tf_false_${question.id}", "Yanlış")
                                        question.copy(type = qType, options = listOf(optT, optF), correctOptionId = optT.id)
                                    }
                                    DailyQuestionType.MULTIPLE_CHOICE -> {
                                        val opts = listOf(
                                            DailyQuizOption("opt_a_${question.id}", ""),
                                            DailyQuizOption("opt_b_${question.id}", ""),
                                            DailyQuizOption("opt_c_${question.id}", "")
                                        )
                                        question.copy(type = qType, options = opts, correctOptionId = opts.first().id)
                                    }
                                    DailyQuestionType.SHORT_ANSWER -> {
                                        question.copy(type = qType, options = emptyList(), correctOptionId = null)
                                    }
                                }
                                onUpdateQuestion(next)
                            }
                        },
                        label = { Text(qType.displayName, fontSize = 12.sp) }
                    )
                }
            }

            // Soru Metni
            OutlinedTextField(
                value = question.prompt,
                onValueChange = { onUpdateQuestion(question.copy(prompt = it)) },
                label = { Text("Soru Metni") },
                placeholder = { Text("Soruyu yazın veya üstten 'Fotoğraftan Tara' ile okutun...") },
                minLines = 2,
                maxLines = 5,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("question_prompt_input_$questionNumber")
            )

            // Soru Fotoğraf / Kamera / Ses Çubuğu
            QuizMediaPickerActionBar(
                isRecordingThisTarget = recordingTarget == MediaAttachTarget(question.id, null),
                recordingSeconds = recordingSeconds,
                hasImage = question.imageMediaId != null,
                hasAudio = question.audioMediaId != null,
                isDarkTheme = isDarkTheme,
                onPickFromGallery = { onPickGallery(null) },
                onTakePhoto = { onTakeCamera(null) },
                onToggleRecordAudio = { onToggleRecord(null) }
            )

            if (!question.imageMediaId.isNullOrBlank()) {
                QuizPhotoAttachmentView(
                    classId = classId,
                    mediaId = question.imageMediaId,
                    localAssets = localMediaAssets,
                    isDarkTheme = isDarkTheme,
                    compact = true,
                    removable = true,
                    onRemove = { onUpdateQuestion(question.copy(imageMediaId = null)) }
                )
            }

            if (!question.audioMediaId.isNullOrBlank()) {
                QuizAudioPlayerChip(
                    classId = classId,
                    mediaId = question.audioMediaId,
                    localAssets = localMediaAssets,
                    label = "Soru Sesini Dinle",
                    isDarkTheme = isDarkTheme,
                    removable = true,
                    onRemove = { onUpdateQuestion(question.copy(audioMediaId = null)) }
                )
            }

            HorizontalDivider(color = borderCol)

            // Şıklar veya Kısa Cevap
            when (question.type) {
                DailyQuestionType.MULTIPLE_CHOICE, DailyQuestionType.TRUE_FALSE -> {
                    val needsCorrectMark = question.correctOptionId.isNullOrBlank()
                    if (needsCorrectMark) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFF59E0B).copy(alpha = if (isDarkTheme) 0.18f else 0.12f),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "👇 Doğru cevabı işaretlemek için ilgili şıkkın başındaki daireye dokunun",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "Şıklar (Doğru şıkkın başındaki daireyi seçin)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textSecondary
                        )
                    }
                    val letters = listOf("A", "B", "C", "D")
                    question.options.forEachIndexed { optIdx, opt ->
                        val isCorrect = question.correctOptionId == opt.id
                        val optBg = if (isCorrect) {
                            Color(0xFF10B981).copy(alpha = if (isDarkTheme) 0.16f else 0.08f)
                        } else {
                            if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC)
                        }
                        val optBorder = if (isCorrect) Color(0xFF10B981) else borderCol
                        val hasOptMedia = opt.imageMediaId != null || opt.audioMediaId != null
                        val isMediaExpanded = expandedOptionMediaId == opt.id ||
                            recordingTarget == MediaAttachTarget(question.id, opt.id)

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = optBg,
                            border = BorderStroke(if (isCorrect) 1.5.dp else 1.dp, optBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    IconButton(
                                        onClick = { onUpdateQuestion(question.copy(correctOptionId = opt.id)) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isCorrect) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            contentDescription = "Doğru cevap olarak seç",
                                            tint = if (isCorrect) Color(0xFF10B981) else textSecondary
                                        )
                                    }

                                    OutlinedTextField(
                                        value = opt.text,
                                        onValueChange = { newText ->
                                            val updatedOpts = question.options.map {
                                                if (it.id == opt.id) it.copy(text = newText) else it
                                            }
                                            onUpdateQuestion(question.copy(options = updatedOpts))
                                        },
                                        enabled = question.type == DailyQuestionType.MULTIPLE_CHOICE,
                                        placeholder = { Text("${letters.getOrElse(optIdx) { "${optIdx + 1}" }} şıkkı...") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    )

                                    // Şık medya (fotoğraf/ses) açma ikonu — kartı yormaz, 1 dokunuşla açılır
                                    if (question.type == DailyQuestionType.MULTIPLE_CHOICE) {
                                        IconButton(
                                            onClick = {
                                                expandedOptionMediaId = if (expandedOptionMediaId == opt.id) null else opt.id
                                            },
                                            modifier = Modifier.size(34.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AttachFile,
                                                contentDescription = "Şıkka fotoğraf veya ses ekle",
                                                tint = if (hasOptMedia || isMediaExpanded) Color(0xFF0EA5E9) else textSecondary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    if (question.type == DailyQuestionType.MULTIPLE_CHOICE && question.options.size > 2) {
                                        IconButton(
                                            onClick = {
                                                val remaining = question.options.filterNot { it.id == opt.id }
                                                val nextCorrect = if (question.correctOptionId == opt.id) {
                                                    remaining.firstOrNull()?.id
                                                } else question.correctOptionId
                                                onUpdateQuestion(question.copy(options = remaining, correctOptionId = nextCorrect))
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(Icons.Default.Delete, contentDescription = "Şıkkı sil", tint = Color(0xFFEF4444), modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }

                                if (isMediaExpanded && question.type == DailyQuestionType.MULTIPLE_CHOICE) {
                                    QuizMediaPickerActionBar(
                                        isRecordingThisTarget = recordingTarget == MediaAttachTarget(question.id, opt.id),
                                        recordingSeconds = recordingSeconds,
                                        hasImage = opt.imageMediaId != null,
                                        hasAudio = opt.audioMediaId != null,
                                        isDarkTheme = isDarkTheme,
                                        compact = true,
                                        onPickFromGallery = { onPickGallery(opt.id) },
                                        onTakePhoto = { onTakeCamera(opt.id) },
                                        onToggleRecordAudio = { onToggleRecord(opt.id) }
                                    )
                                }

                                if (!opt.imageMediaId.isNullOrBlank()) {
                                    QuizPhotoAttachmentView(
                                        classId = classId,
                                        mediaId = opt.imageMediaId,
                                        localAssets = localMediaAssets,
                                        isDarkTheme = isDarkTheme,
                                        compact = true,
                                        removable = true,
                                        onRemove = {
                                            val updatedOpts = question.options.map {
                                                if (it.id == opt.id) it.copy(imageMediaId = null) else it
                                            }
                                            onUpdateQuestion(question.copy(options = updatedOpts))
                                        }
                                    )
                                }

                                if (!opt.audioMediaId.isNullOrBlank()) {
                                    QuizAudioPlayerChip(
                                        classId = classId,
                                        mediaId = opt.audioMediaId,
                                        localAssets = localMediaAssets,
                                        label = "${letters.getOrElse(optIdx) { "" }} Şıkkı Sesi",
                                        isDarkTheme = isDarkTheme,
                                        removable = true,
                                        onRemove = {
                                            val updatedOpts = question.options.map {
                                                if (it.id == opt.id) it.copy(audioMediaId = null) else it
                                            }
                                            onUpdateQuestion(question.copy(options = updatedOpts))
                                        }
                                    )
                                }
                            }
                        }
                    }

                    if (question.type == DailyQuestionType.MULTIPLE_CHOICE && question.options.size < 4) {
                        TextButton(
                            onClick = {
                                val nextOpt = DailyQuizOption(id = "opt_${UUID.randomUUID().toString().take(8)}", text = "")
                                onUpdateQuestion(question.copy(options = question.options + nextOpt))
                            }
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Şık Ekle (Maks. 4)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                DailyQuestionType.SHORT_ANSWER -> {
                    OutlinedTextField(
                        value = question.correctTextAnswer,
                        onValueChange = { onUpdateQuestion(question.copy(correctTextAnswer = it)) },
                        label = { Text("Beklenen Doğru Cevap") },
                        placeholder = { Text("Örn: 56 (Alternatif yanıtlar için virgül kullanın)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Katlanabilir Öğretmen Açıklaması / İpucu (Sadelik için varsayılan kapalı, doluysa açık)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, borderCol),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showExplanationField = !showExplanationField }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (question.explanation.isNotBlank()) "💡 Cevap Açıklaması (Dolu)" else "💡 Cevap Açıklaması / İpucu Ekle (İsteğe Bağlı)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = textSecondary
                    )
                    Icon(
                        imageVector = if (showExplanationField) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (showExplanationField) {
                OutlinedTextField(
                    value = question.explanation,
                    onValueChange = { onUpdateQuestion(question.copy(explanation = it)) },
                    label = { Text("Cevap Sonrası Açıklama") },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * SON KART: Yeni Soru Ekleme, Test Sayfası Tarama ve Yayınlama Kartı.
 */
@Composable
private fun AddOrScanFinalDeckCard(
    questionCount: Int,
    readyCount: Int,
    maxStars: Int,
    publishDateKey: String,
    endDateKey: String,
    questionBankCount: Int = 0,
    isDarkTheme: Boolean,
    onAddEmptyQuestion: () -> Unit,
    onOpenAiScanner: () -> Unit,
    onOpenExcelImport: () -> Unit,
    onOpenQuestionBank: () -> Unit = {},
    onSaveQuiz: () -> Unit
) {
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(1.dp, borderCol),
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Spacer(Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0EA5E9).copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFF0EA5E9), modifier = Modifier.size(30.dp))
            }

            Text(
                text = "Soru Ekle veya Yayınla",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = textPrimary
            )
            Text(
                text = "$readyCount / $questionCount soru hazır • Maks. $maxStars ⭐ • ${DailyQuizAnalyticsHelper.formatDateRangeForDisplay(publishDateKey, endDateKey)}",
                fontSize = 12.5.sp,
                color = textSecondary,
                textAlign = TextAlign.Center
            )

            // 1) Fotoğraftan Test Sayfası Tara
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF4F46E5), Color(0xFF0EA5E9))))
                    .clickable(onClick = onOpenAiScanner)
                    .testTag("final_card_ai_scan_button")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.DocumentScanner, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Fotoğraftan Soru Tara",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "Fotoğraftan 1 veya birden fazla soruyu ve şıklarını otomatik çıkar",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }

            // 1b) Excel'den Toplu Soru Yükle / Şablon İndir
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF047857), Color(0xFF10B981))))
                    .clickable(onClick = onOpenExcelImport)
                    .testTag("final_card_excel_import_button")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.TableChart,
                        contentDescription = "Excel ile soru yükle",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Excel'den Soru Yükle / Şablon",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "Şablonu indirip üç soru türünde toplu soru yükleyin",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }
            }

            // 1c) Kişisel Soru Bankasından Ekle
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.horizontalGradient(listOf(Color(0xFF0284C7), Color(0xFF0EA5E9))))
                    .clickable(onClick = onOpenQuestionBank)
                    .testTag("final_card_question_bank_button")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LibraryBooks,
                        contentDescription = "Kişisel soru bankasından ekle",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (questionBankCount > 0) {
                                "Kişisel Soru Bankasından Ekle ($questionBankCount)"
                            } else {
                                "Kişisel Soru Bankam"
                            },
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "Daha önce konu etiketiyle sakladığınız soruları tek dokunuşla ekleyin",
                            fontSize = 12.sp,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }
            }

            // 2) Boş Soru Kartı Ekle
            OutlinedButton(
                onClick = onAddEmptyQuestion,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, Color(0xFF0EA5E9)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag("add_daily_question_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, tint = Color(0xFF0EA5E9))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Yeni Boş Soru Kartı Ekle (${questionCount + 1}. Soru)",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0EA5E9)
                )
            }

            HorizontalDivider(color = borderCol)

            // 3) Paketi Kaydet & Yayınla
            Button(
                onClick = onSaveQuiz,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("final_card_save_quiz_button")
            ) {
                Icon(Icons.Default.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Paketi Kaydet ve Yayınla ⭐",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

/**
 * Test Sayfası Tarama Önizleme & Kartlara Aktarma Penceresi.
 */
@Composable
private fun ScannedQuestionsPreviewDialog(
    state: QuizScanUiState.Preview,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onImport: (selectedDrafts: List<ScannedQuizQuestionDraft>, attachSourceImage: Boolean) -> Unit
) {
    val selectedIds = remember(state.drafts) {
        mutableStateListOf<String>().apply { addAll(state.drafts.map { it.tempId }) }
    }
    var attachSourceImage by remember(state.drafts) {
        mutableStateOf(state.drafts.any { it.hasVisualDiagram })
    }
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
    val letters = listOf("A", "B", "C", "D")

    val dialogBg = if (isDarkTheme) Color(0xFF111827) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF1F2D45) else Color(0xFFE2E8F0)

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = dialogBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 500.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "${state.drafts.size} Soru Algılandı",
                    subtitle = "Aktarılacak soruları seçin",
                    icon = Icons.Default.AutoAwesome,
                    gradient = CommDesignTokens.violetGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 440.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Image(
                                    bitmap = state.sourceBitmap.asImageBitmap(),
                                    contentDescription = "Taranan test sayfası",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(110.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Fotoğrafı soru görseli olarak ekle",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Switch(
                                        checked = attachSourceImage,
                                        onCheckedChange = { attachSourceImage = it }
                                    )
                                }
                            }
                        }

                        itemsIndexed(state.drafts, key = { _, d -> d.tempId }) { idx, draft ->
                            val checked = draft.tempId in selectedIds
                            val cat = StarCategory.findById(draft.suggestedCategoryId)
                            val catColor = Color(cat.colorHex)

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (checked) catColor.copy(alpha = 0.08f) else Color.Transparent,
                                border = BorderStroke(1.dp, if (checked) catColor else borderCol),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (checked) selectedIds.remove(draft.tempId) else selectedIds.add(draft.tempId)
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { isChecked ->
                                                if (isChecked && draft.tempId !in selectedIds) selectedIds.add(draft.tempId)
                                                else if (!isChecked) selectedIds.remove(draft.tempId)
                                            }
                                        )
                                        Text(
                                            text = "${idx + 1}. Soru",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = textPrimary
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = catColor.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = cat.name,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = catColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Text(
                                        text = draft.prompt,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = textPrimary,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    if (draft.options.isNotEmpty()) {
                                        draft.options.forEachIndexed { oIdx, optText ->
                                            Text(
                                                text = "${letters.getOrElse(oIdx) { "${oIdx + 1}" }}) $optText",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Normal,
                                                color = textSecondary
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
                            Text("İptal", fontWeight = FontWeight.Bold)
                        }
                        CommGradientActionButton(
                            text = "Aktar (${selectedIds.size})",
                            icon = Icons.Default.Check,
                            gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                            enabled = selectedIds.isNotEmpty(),
                            onClick = {
                                val chosen = state.drafts.filter { it.tempId in selectedIds }
                                if (chosen.isNotEmpty()) onImport(chosen, attachSourceImage)
                            },
                            modifier = Modifier
                                .weight(1.4f)
                                .testTag("ai_scan_import_confirm_button")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategorySelectorChip(
    category: StarCategory,
    isDarkTheme: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val catColor = Color(category.colorHex)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = catColor.copy(alpha = if (isDarkTheme) 0.2f else 0.12f),
        border = BorderStroke(1.dp, catColor.copy(alpha = 0.5f)),
        modifier = modifier
            .heightIn(min = 42.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(category.icon, contentDescription = null, tint = catColor, modifier = Modifier.size(18.dp))
            Text(
                text = category.name,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDarkTheme) Color.White else Color(0xFF0F172A),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StarStepperControl(
    value: Int,
    minValue: Int,
    maxValue: Int,
    isDarkTheme: Boolean,
    onValueChange: (Int) -> Unit
) {
    val bg = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFFFFBEB)
    val border = Color(0xFFF59E0B).copy(alpha = 0.55f)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            IconButton(
                onClick = { if (value > minValue) onValueChange(value - 1) },
                enabled = value > minValue
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Yıldız azalt", modifier = Modifier.size(18.dp))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(horizontal = 2.dp)
            ) {
                Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(16.dp))
                Text(
                    text = "+$value",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFFB45309)
                )
            }
            IconButton(
                onClick = { if (value < maxValue) onValueChange(value + 1) },
                enabled = value < maxValue
            ) {
                Icon(Icons.Default.Add, contentDescription = "Yıldız artır", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun StarCategoryPickerDialog(
    selectedCategoryId: String,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSelect: (StarCategory) -> Unit
) {
    val dialogBg = if (isDarkTheme) Color(0xFF111827) else Color.White
    val borderCol = if (isDarkTheme) Color(0xFF1F2D45) else Color(0xFFE2E8F0)

    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = dialogBg,
            border = BorderStroke(1.dp, borderCol),
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 440.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Yıldız Kategorisi",
                    subtitle = "Ders veya davranış seçin",
                    icon = Icons.Default.Star,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismiss
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 440.dp)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        Text(
                            text = "Dersler",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
                        )
                    }
                    val academic = StarCategory.ALL_CATEGORIES.filter { it.isAcademic }
                    val values = StarCategory.ALL_CATEGORIES.filterNot { it.isAcademic }
                    items(academic.size) { idx ->
                        val cat = academic[idx]
                        CategoryDialogRow(cat, cat.id == selectedCategoryId, isDarkTheme) { onSelect(cat) }
                    }
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Değerler ve Davranışlar",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
                        )
                    }
                    items(values.size) { idx ->
                        val cat = values[idx]
                        CategoryDialogRow(cat, cat.id == selectedCategoryId, isDarkTheme) { onSelect(cat) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryDialogRow(
    category: StarCategory,
    selected: Boolean,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    val catColor = Color(category.colorHex)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) catColor.copy(alpha = 0.16f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, catColor) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(catColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(category.icon, contentDescription = null, tint = catColor, modifier = Modifier.size(16.dp))
            }
            Text(
                text = category.name,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (isDarkTheme) Color.White else Color(0xFF0F172A),
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(Icons.Default.Check, contentDescription = "Seçili", tint = catColor, modifier = Modifier.size(18.dp))
            }
        }
    }
}
