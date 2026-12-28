package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Size as AndroidSize
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.model.ClassRoom
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalStudentEvaluation
import com.example.data.model.OpticalStudentScanResult
import com.example.data.model.Student
import com.example.util.OpticalFrameDiagnostics
import com.example.util.OpticalLiveFrameSnapshot
import com.example.util.OpticalMultiFrameFuser
import com.example.util.OpticalOmrScannerEngine
import com.example.util.OpticalScanAudioFeedback
import com.example.util.OpticalSheetGeometry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.max
import kotlin.math.roundToInt

private data class ExpressSavedBannerData(
    val savedResult: OpticalStudentScanResult,
    val evaluation: OpticalStudentEvaluation,
    val analysis: OpticalOmrScannerEngine.ScanAnalysisResult,
    val sourceBitmap: Bitmap,
    val matchedByFastPath: Boolean
)

private data class LiveStuckCandidate(
    val outcome: OpticalOmrScannerEngine.LiveFrameAnalysisOutcome,
    val fusedClassification: OpticalOmrScannerEngine.FusedClassificationResult,
    val confidencePercent: Int,
    val isIdentified: Boolean
)

private enum class LowConfidencePendingAction {
    SAVE_STUDENT_FINISH,
    SAVE_STUDENT_NEXT,
    SAVE_ANSWER_KEY
}

/**
 * Tam Ekran Canlı AR Köşe Takipli + Otomatik/Manuel Çekimli + Hızlı Seri Kayıtlı Optik Tarayıcı.
 *
 * - Serbest açı & mesafe: Kağıdı ekran köşelerine %100 oturtma zorunluluğu yoktur.
 * - Hem Otomatik hem Manuel modda alt barda her zaman erişilebilir büyük çekim tuşu bulunur.
 * - Okul No / QR ile kayıtlı öğrenci anında tanımlanır; kayıtlı değilse Sınıf, Şube, Okul No ve
 *   Adı Soyadı baloncukları okunur.
 * - Hızlı Seri Kayıt açıkken kimliği net tanımlanan kağıt anında analize kaydedilir; kime ait
 *   olduğu belli olmayan kağıt ASLA otomatik kaydedilmez, doğrulama ekranına açılır.
 * - Kontrol & Düzenleme ekranında doğru cevaplar YEŞİL, yanlış cevaplar KIRMIZI vurgulanır.
 */
@Composable
fun OpticalCameraScannerDialog(
    classRoom: ClassRoom,
    exam: OpticalExamDefinition,
    students: List<Student>,
    initialPhotoUri: Uri? = null,
    isAnswerKeyMode: Boolean = false,
    targetAnswerKeyBooklet: String = "A",
    onDismiss: () -> Unit,
    onResultSaved: (OpticalStudentScanResult, continueScanning: Boolean) -> Unit,
    onAnswerKeyScanned: ((booklet: String, answers: Map<String, List<String>>) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val defaultGradeSection = remember(classRoom.gradeLevel, classRoom.section) {
        "${classRoom.gradeLevel}/${classRoom.section}"
    }

    val expectedFormAspect = remember(exam.layoutType) {
        if (exam.isHalfSheetTwoUp) {
            OpticalSheetGeometry.HALF_FRAME_W / OpticalSheetGeometry.HALF_FRAME_H
        } else {
            OpticalSheetGeometry.FRAME_W / OpticalSheetGeometry.FRAME_H
        }
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    var isProcessing by remember { mutableStateOf(false) }
    var autoCaptureEnabled by remember { mutableStateOf(true) }
    var expressAutoSaveEnabled by remember { mutableStateOf(!isAnswerKeyMode) }
    var soundEnabled by remember { mutableStateOf(true) }
    var antiGlareExposureEnabled by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf("Kağıdı tutun — %95+ doğruluğa ulaşınca otomatik okur") }
    var liveDetectedCorners by remember { mutableStateOf<OpticalOmrScannerEngine.DetectedCorners?>(null) }
    var stableLockSteps by remember { mutableIntStateOf(0) } // 0..2
    var liveConfidencePct by remember { mutableStateOf<Int?>(null) }
    var liveFusedFrames by remember { mutableIntStateOf(0) }
    var liveDiagnostics by remember { mutableStateOf<OpticalFrameDiagnostics?>(null) }
    var liveIdentifiedLabel by remember { mutableStateOf<String?>(null) }
    var liveDuplicateBlocked by remember { mutableStateOf(false) }
    var liveStuckCandidate by remember { mutableStateOf<LiveStuckCandidate?>(null) }
    var flashFeedback by remember { mutableStateOf(false) }
    var focusTapPoint by remember { mutableStateOf<Offset?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

    // Hızlı Seri Kayıt sonrası son kaydedilen kağıt şeridi & çift tarama önleme beklemesi
    var expressSavedBanner by remember { mutableStateOf<ExpressSavedBannerData?>(null) }
    var expressCooldownUntilMs by remember { mutableLongStateOf(0L) }
    var expressSavedCount by remember { mutableIntStateOf(0) }

    var lastAnalyzedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var manualAdjustBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var manualAdjustInitialCorners by remember { mutableStateOf<OpticalOmrScannerEngine.DetectedCorners?>(null) }
    var scanAnalysis by remember { mutableStateOf<OpticalOmrScannerEngine.ScanAnalysisResult?>(null) }
    var scanSource by remember { mutableStateOf("camera") }

    // Doğrulama ekranı düzenlenebilir alanları
    var matchedStudentId by remember { mutableStateOf("") }
    var matchedByFastPath by remember { mutableStateOf(false) }
    var studentNameInput by remember { mutableStateOf("") }
    var studentNumberInput by remember { mutableStateOf("") }
    var sectionInput by remember { mutableStateOf(defaultGradeSection) }
    var activeTargetBooklet by remember(exam.id, targetAnswerKeyBooklet) {
        mutableStateOf(
            targetAnswerKeyBooklet.takeIf { it in exam.bookletLetters }
                ?: exam.bookletLetters.firstOrNull()
                ?: "A"
        )
    }
    var selectedBooklet by remember(exam.id, isAnswerKeyMode) {
        mutableStateOf(if (isAnswerKeyMode) activeTargetBooklet else (exam.bookletLetters.firstOrNull() ?: "A"))
    }
    var editableAnswers by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var editableFlagged by remember { mutableStateOf<Map<String, Set<Int>>>(emptyMap()) }
    var editingAlreadySavedBanner by remember { mutableStateOf(false) }
    var autoSaveBlockedForLowConfidence by remember { mutableStateOf(false) }
    var pendingLowConfidenceSaveAction by remember { mutableStateOf<LowConfidencePendingAction?>(null) }
    var showAnswerKeyDismissPrompt by remember { mutableStateOf(false) }
    var showStudentDropdown by remember { mutableStateOf(false) }

    val autoCaptureBusy = remember { AtomicBoolean(false) }
    val autoCaptureEnabledRef = remember { AtomicBoolean(true) }
    val expressAutoSaveRef = remember { AtomicBoolean(!isAnswerKeyMode) }
    val torchEnabledRef = remember { AtomicBoolean(false) }
    val antiGlareRef = remember { AtomicBoolean(false) }
    val soundEnabledRef = remember { AtomicBoolean(true) }
    val activeBookletRef = remember { AtomicReference(activeTargetBooklet) }
    val latestStudentsRef = remember { AtomicReference(students) }
    val latestExamRef = remember { AtomicReference(exam) }
    val liveFuser = remember { OpticalMultiFrameFuser() }
    val audioFeedback = remember { OpticalScanAudioFeedback() }
    val prevLiveCornersRef = remember { mutableStateOf<OpticalOmrScannerEngine.DetectedCorners?>(null) }
    val consecutiveStableLocks = remember { mutableIntStateOf(0) }
    val expressCooldownRef = remember { mutableLongStateOf(0L) }
    val huntingStartedAtRef = remember { mutableLongStateOf(0L) }
    val bestHuntingCandidateRef = remember { AtomicReference<LiveStuckCandidate?>(null) }

    DisposableEffect(Unit) {
        onDispose { audioFeedback.release() }
    }

    LaunchedEffect(students) { latestStudentsRef.set(students) }
    LaunchedEffect(exam) { latestExamRef.set(exam) }
    LaunchedEffect(activeTargetBooklet) { activeBookletRef.set(activeTargetBooklet) }
    LaunchedEffect(expressAutoSaveEnabled) { expressAutoSaveRef.set(expressAutoSaveEnabled) }
    LaunchedEffect(torchEnabled) { torchEnabledRef.set(torchEnabled) }
    LaunchedEffect(soundEnabled) { soundEnabledRef.set(soundEnabled) }

    LaunchedEffect(antiGlareExposureEnabled, boundCamera) {
        antiGlareRef.set(antiGlareExposureEnabled)
        val cam = boundCamera ?: return@LaunchedEffect
        runCatching {
            val expState = cam.cameraInfo.exposureState
            if (expState.isExposureCompensationSupported) {
                val range = expState.exposureCompensationRange
                val step = expState.exposureCompensationStep.toFloat().coerceAtLeast(0.1f)
                val targetIndex = if (antiGlareExposureEnabled) {
                    (-1.0f / step).roundToInt().coerceIn(range.lower, range.upper)
                } else {
                    0.coerceIn(range.lower, range.upper)
                }
                cam.cameraControl.setExposureCompensationIndex(targetIndex)
            }
        }
    }

    LaunchedEffect(autoCaptureEnabled) {
        autoCaptureEnabledRef.set(autoCaptureEnabled)
        liveFuser.resetWindow()
        liveConfidencePct = null
        liveFusedFrames = 0
        liveDiagnostics = null
        liveIdentifiedLabel = null
        liveDuplicateBlocked = false
        liveStuckCandidate = null
        huntingStartedAtRef.longValue = 0L
        bestHuntingCandidateRef.set(null)
        if (!autoCaptureEnabled) {
            statusText = "Manuel mod — alttaki büyük çekim tuşuna dokunarak okuyun"
        } else {
            statusText = "Kağıdı tutun — %95+ doğruluğa ulaşınca otomatik okur"
        }
    }

    LaunchedEffect(expressCooldownUntilMs) {
        expressCooldownRef.longValue = expressCooldownUntilMs
    }

    LaunchedEffect(focusTapPoint) {
        if (focusTapPoint != null) {
            delay(850L)
            focusTapPoint = null
        }
    }

    LaunchedEffect(flashFeedback) {
        if (flashFeedback) {
            delay(180L)
            flashFeedback = false
        }
    }

    fun resetCameraTracking(keepExpressBanner: Boolean = false) {
        scanAnalysis = null
        manualAdjustBitmap = null
        manualAdjustInitialCorners = null
        liveDetectedCorners = null
        prevLiveCornersRef.value = null
        consecutiveStableLocks.intValue = 0
        stableLockSteps = 0
        liveConfidencePct = null
        liveFusedFrames = 0
        liveDiagnostics = null
        liveIdentifiedLabel = null
        liveDuplicateBlocked = false
        liveStuckCandidate = null
        huntingStartedAtRef.longValue = 0L
        bestHuntingCandidateRef.set(null)
        liveFuser.resetWindow()
        autoSaveBlockedForLowConfidence = false
        pendingLowConfidenceSaveAction = null
        autoCaptureBusy.set(false)
        if (!keepExpressBanner) {
            expressSavedBanner = null
            liveFuser.resetAll()
        }
        statusText = if (autoCaptureEnabled) {
            "Sıradaki kağıdı tutun — %95+ doğruluğa ulaşınca otomatik okur"
        } else {
            "Manuel mod — alttaki çekim tuşuna dokunarak okuyun"
        }
    }

    fun populateReviewFieldsFromAnalysis(
        res: OpticalOmrScannerEngine.ScanAnalysisResult,
        identity: OpticalOmrScannerEngine.ResolvedStudentIdentity,
        fromSavedBanner: Boolean = false
    ) {
        editableAnswers = res.answersBySubject.mapValues { it.value.toList() }
        editableFlagged = res.flaggedQuestions.mapValues { it.value.toSet() }
        editingAlreadySavedBanner = fromSavedBanner
        pendingLowConfidenceSaveAction = null
        selectedBooklet = if (isAnswerKeyMode) {
            if (exam.bookletLetters.size > 1 && res.hasExplicitBookletMark && res.decodedBooklet in exam.bookletLetters) {
                res.decodedBooklet
            } else {
                activeTargetBooklet
            }
        } else if (res.decodedBooklet in exam.bookletLetters) {
            res.decodedBooklet
        } else {
            exam.bookletLetters.firstOrNull() ?: "A"
        }
        if (!isAnswerKeyMode) {
            matchedStudentId = identity.studentId
            matchedByFastPath = identity.matchedByFastPath
            studentNameInput = identity.studentName
            studentNumberInput = identity.studentNumber
            sectionInput = identity.gradeSectionLabel
        }
    }

    fun buildScanResultRecord(
        resolvedStudentId: String,
        resolvedName: String,
        resolvedNumber: String,
        resolvedSection: String,
        resolvedBooklet: String,
        resolvedAnswers: Map<String, List<String>>,
        resolvedFlagged: Map<String, Set<Int>>,
        source: String
    ): OpticalStudentScanResult {
        val cleanNo = resolvedNumber.trim()
        val cleanName = resolvedName.trim().ifBlank { "Öğrenci #$cleanNo" }
        val idKey = resolvedStudentId.ifBlank {
            val normNo = OpticalOmrScannerEngine.normalizeSchoolNumber(cleanNo)
            if (normNo.isNotBlank()) "ext_$normNo" else "ext_${System.currentTimeMillis()}"
        }
        val rawRecord = OpticalStudentScanResult(
            id = "${exam.id}_$idKey",
            examId = exam.id,
            classId = classRoom.id,
            studentId = resolvedStudentId,
            studentName = cleanName,
            studentNumber = cleanNo,
            gradeSectionLabel = resolvedSection.trim().ifBlank { defaultGradeSection },
            booklet = resolvedBooklet,
            answersBySubject = resolvedAnswers.mapValues { it.value.toList() },
            flaggedQuestions = resolvedFlagged.filterValues { it.isNotEmpty() }.mapValues { it.value.toSet() },
            scannedAt = System.currentTimeMillis(),
            scanSource = source
        )
        return OpticalOmrScannerEngine.enrichResultWithRoster(
            result = rawRecord,
            students = students,
            defaultGradeSection = defaultGradeSection
        )
    }

    fun applyScanAnalysis(
        res: OpticalOmrScannerEngine.ScanAnalysisResult,
        source: String,
        sourceBitmap: Bitmap
    ) {
        scanSource = source
        lastAnalyzedBitmap = sourceBitmap
        if (!res.success) {
            // Çıkmaz sokak yok! Fotoğrafı doğrudan 4-köşe elle hizalama ekranına aç
            Toast.makeText(
                context,
                "Köşeler otomatik yakalanamadı — 4 halkayı köşelere sürükleyip okuyabilirsiniz.",
                Toast.LENGTH_LONG
            ).show()
            manualAdjustBitmap = sourceBitmap
            manualAdjustInitialCorners = res.corners
            autoCaptureBusy.set(false)
            consecutiveStableLocks.intValue = 0
            stableLockSteps = 0
            return
        }
        manualAdjustBitmap = null
        manualAdjustInitialCorners = null

        val identity = OpticalOmrScannerEngine.resolveStudentIdentityFromScan(
            scan = res,
            students = students,
            defaultGradeSection = defaultGradeSection
        )
        val resolvedBooklet = if (isAnswerKeyMode) {
            activeTargetBooklet
        } else if (res.decodedBooklet in exam.bookletLetters) {
            res.decodedBooklet
        } else {
            exam.bookletLetters.firstOrNull() ?: "A"
        }

        val autoSaveDecision = OpticalOmrScannerEngine.evaluateExpressAutoSave(
            isAnswerKeyMode = isAnswerKeyMode,
            expressAutoSaveEnabled = expressAutoSaveEnabled,
            averageConfidence = res.averageConfidence,
            isStudentClearlyIdentified = identity.isClearlyIdentified
        )

        // HIZLI SERİ KAYIT: Öğrenci net tanımlıysa VE okuma doğruluğu en az %95 ise
        // vakit kaybetmeden ANINDA analize kaydet; %95 altında ise ASLA otomatik kaydetme!
        if (autoSaveDecision.shouldAutoSave) {
            val savedRecord = buildScanResultRecord(
                resolvedStudentId = identity.studentId,
                resolvedName = identity.studentName,
                resolvedNumber = identity.studentNumber,
                resolvedSection = identity.gradeSectionLabel,
                resolvedBooklet = resolvedBooklet,
                resolvedAnswers = res.answersBySubject,
                resolvedFlagged = res.flaggedQuestions,
                source = source
            )
            val evaluation = OpticalExamAnalyticsEngine.evaluateStudent(exam, savedRecord)
            onResultSaved(savedRecord, true)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            if (soundEnabledRef.get()) {
                audioFeedback.playSuccessChime()
            }
            flashFeedback = true
            expressSavedCount += 1
            expressSavedBanner = ExpressSavedBannerData(
                savedResult = savedRecord,
                evaluation = evaluation,
                analysis = res,
                sourceBitmap = sourceBitmap,
                matchedByFastPath = identity.matchedByFastPath
            )
            val savedIdentityKey = when {
                identity.studentId.isNotBlank() -> "id_${identity.studentId}"
                identity.studentNumber.isNotBlank() ->
                    "no_${OpticalOmrScannerEngine.normalizeSchoolNumber(identity.studentNumber)}"
                identity.studentName.isNotBlank() -> "nm_${identity.studentName.uppercase()}"
                else -> ""
            }
            val nowSave = System.currentTimeMillis()
            liveFuser.recordSavedSheet(savedIdentityKey, nowSave)
            val cooldownTarget = nowSave + 700L
            expressCooldownUntilMs = cooldownTarget
            expressCooldownRef.longValue = cooldownTarget
            resetCameraTracking(keepExpressBanner = true)
            statusText = "✅ ${savedRecord.studentName} (%${autoSaveDecision.confidencePercent}) kaydedildi! Sıradaki kağıdı koyun"
            return
        }

        // Doğruluk %95'in altında olduğu için otomatik kayıt engellendiyse kullanıcıyı uyar
        val blockedByLowConfidence = autoSaveDecision.blockReason ==
            OpticalOmrScannerEngine.AutoSaveBlockReason.LOW_CONFIDENCE
        autoSaveBlockedForLowConfidence = blockedByLowConfidence
        if (blockedByLowConfidence) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            Toast.makeText(
                context,
                "⚠️ Okuma doğruluğu %${autoSaveDecision.confidencePercent} (%${OpticalOmrScannerEngine.MIN_AUTO_SAVE_CONFIDENCE_PERCENT} altında). Otomatik kaydedilmedi — lütfen kontrol edin!",
                Toast.LENGTH_LONG
            ).show()
        }

        // Öğrenci tanınamadıysa, doğruluk %95 altındaysa veya Seri Kayıt kapalıysa
        // yeşil/kırmızı renkli Kontrol & Düzenleme ekranını aç
        populateReviewFieldsFromAnalysis(res, identity)
        scanAnalysis = res
    }

    fun analyzeBitmapAsync(
        bmp: Bitmap,
        source: String,
        manualCorners: OpticalOmrScannerEngine.DetectedCorners? = null
    ) {
        isProcessing = true
        scope.launch {
            val (prepared, result) = withContext(Dispatchers.Default) {
                val scaled = scaleBitmapForOmr(bmp, maxDim = 1800)
                val res = OpticalOmrScannerEngine.analyzeBitmap(
                    bitmap = scaled,
                    exam = exam,
                    manualCorners = manualCorners,
                    generatePreview = true,
                    registeredStudents = students
                )
                scaled to res
            }
            isProcessing = false
            applyScanAnalysis(result, source, prepared)
        }
    }

    fun analyzeUri(uri: Uri) {
        isProcessing = true
        scope.launch {
            val bmp = withContext(Dispatchers.IO) {
                decodeBitmapWithExif(context, uri)
            }
            if (bmp == null) {
                isProcessing = false
                Toast.makeText(context, "Fotoğraf açılamadı.", Toast.LENGTH_SHORT).show()
            } else {
                analyzeBitmapAsync(bmp, "photo")
            }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) analyzeUri(uri)
    }

    LaunchedEffect(initialPhotoUri) {
        if (initialPhotoUri != null) {
            analyzeUri(initialPhotoUri)
        } else if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    fun triggerShutterCapture() {
        val cap = imageCapture
        if (cap == null) {
            autoCaptureBusy.set(false)
            Toast.makeText(context, "Kamera henüz hazırlanıyor, bir saniye sonra tekrar deneyin.", Toast.LENGTH_SHORT).show()
            return
        }
        if (isProcessing || scanAnalysis != null || manualAdjustBitmap != null) return
        isProcessing = true
        flashFeedback = true
        val tmpFile = File(context.cacheDir, "omr_cap_${System.currentTimeMillis()}.jpg")
        val opts = ImageCapture.OutputFileOptions.Builder(tmpFile).build()
        cap.takePicture(
            opts,
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                    scope.launch {
                        val bmp = withContext(Dispatchers.IO) {
                            val decoded = decodeFileWithExif(tmpFile)
                            runCatching { tmpFile.delete() }
                            decoded
                        }
                        if (bmp != null) {
                            analyzeBitmapAsync(bmp, "camera")
                        } else {
                            isProcessing = false
                            autoCaptureBusy.set(false)
                            Toast.makeText(context, "Kare yakalanamadı, tekrar deneyin.", Toast.LENGTH_SHORT).show()
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    isProcessing = false
                    autoCaptureBusy.set(false)
                    Toast.makeText(context, "Kamera çekim hatası: ${exception.message}", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    fun handleDialogDismissAttempt() {
        val activeScanNow = scanAnalysis
        if (isAnswerKeyMode && activeScanNow != null) {
            val hasAnyScannedAnswer = editableAnswers.values.any { list ->
                list.any { it.trim().uppercase() in exam.choiceLetters }
            }
            if (hasAnyScannedAnswer) {
                showAnswerKeyDismissPrompt = true
                return
            }
        }
        onDismiss()
    }

    Dialog(
        onDismissRequest = { handleDialogDismissAttempt() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("optical_camera_scanner_dialog"),
            color = Color(0xFF090F1E)
        ) {
            val activeManualBmp = manualAdjustBitmap
            val activeScan = scanAnalysis

            if (activeManualBmp != null) {
                // =============================================================
                // AŞAMA 1B: ETKİLEŞİMLİ 4-KÖŞE İNCE AYAR / KURTARMA EKRANI
                // =============================================================
                Box(modifier = Modifier.fillMaxSize()) {
                    OpticalManualCornerOverlay(
                        bitmap = activeManualBmp,
                        initialCorners = manualAdjustInitialCorners,
                        onConfirmCorners = { manualCorners ->
                            analyzeBitmapAsync(activeManualBmp, scanSource, manualCorners = manualCorners)
                        },
                        onRetryScan = { resetCameraTracking() },
                        onDismiss = onDismiss
                    )
                    if (isProcessing) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0x99000000)),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator(color = Color(0xFF38BDF8))
                                Spacer(modifier = Modifier.height(10.dp))
                                Text("Seçilen köşelerle okunuyor...", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else if (activeScan == null) {
                // =============================================================
                // AŞAMA 1: CANLI AR KÖŞE TAKİPLİ & OTOMATİK/MANUEL TARAYICI
                // =============================================================
                Column(modifier = Modifier.fillMaxSize()) {
                    // Üst Bar (Status Bar güvenli alanlı)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0F172A))
                            .statusBarsPadding()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isAnswerKeyMode) "🔑 Cevap Anahtarı ($activeTargetBooklet)" else "📷 Akıllı Optik Tarayıcı",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 14.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (expressSavedCount > 0) {
                                    "${exam.title} • $expressSavedCount kağıt kaydedildi"
                                } else {
                                    exam.title
                                },
                                color = Color(0xFF94A3B8),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Parlama Önle (-1 EV pozlama telafisi — kurşun kalem yansımasını keser)
                        IconButton(
                            onClick = {
                                antiGlareExposureEnabled = !antiGlareExposureEnabled
                                Toast.makeText(
                                    context,
                                    if (antiGlareExposureEnabled) {
                                        "✨ Parlama Önleme AÇIK (-1 EV): Kurşun kalem yansımaları azaltılır."
                                    } else {
                                        "Parlama Önleme kapalı (Standart pozlama)."
                                    },
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier.testTag("optical_antiglare_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Brightness6,
                                contentDescription = "Parlama Önle",
                                tint = when {
                                    antiGlareExposureEnabled -> Color(0xFF38BDF8)
                                    liveDiagnostics?.hasGlareWarning == true -> Color(0xFFFBBF24)
                                    else -> Color.White
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        // Sesli Onay (Bip) Anahtarı
                        IconButton(
                            onClick = { soundEnabled = !soundEnabled },
                            modifier = Modifier.testTag("optical_sound_toggle")
                        ) {
                            Icon(
                                imageVector = if (soundEnabled) Icons.Default.VolumeUp else Icons.Default.VolumeOff,
                                contentDescription = if (soundEnabled) "Sesli Onay Açık" else "Sesli Onay Kapalı",
                                tint = if (soundEnabled) Color(0xFF34D399) else Color(0xFF94A3B8),
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        // Otomatik / Manuel Yakalama Anahtarı
                        Surface(
                            onClick = {
                                autoCaptureEnabled = !autoCaptureEnabled
                                consecutiveStableLocks.intValue = 0
                                stableLockSteps = 0
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (autoCaptureEnabled) Color(0xFF059669) else Color(0xFFD97706),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("optical_auto_capture_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (autoCaptureEnabled) Icons.Default.AutoAwesome else Icons.Default.CameraAlt,
                                    contentDescription = "Çekim Modu",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (autoCaptureEnabled) "Oto" else "Manuel",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.5.sp
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                torchEnabled = !torchEnabled
                                boundCamera?.cameraControl?.enableTorch(torchEnabled)
                            },
                            modifier = Modifier.testTag("optical_torch_toggle")
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                contentDescription = "Flaş",
                                tint = when {
                                    torchEnabled -> Color(0xFFFBBF24)
                                    liveDiagnostics?.suggestTorch == true -> Color(0xFFF59E0B)
                                    else -> Color.White
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Kapat", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }

                    if (isAnswerKeyMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF111C33))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Kitapçık Seçimi:",
                                color = Color(0xFFCBD5E1),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                exam.bookletLetters.forEach { b ->
                                    val sel = activeTargetBooklet == b
                                    Surface(
                                        onClick = {
                                            activeTargetBooklet = b
                                            selectedBooklet = b
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (sel) Color(0xFF059669) else Color(0xFF1E293B),
                                        border = BorderStroke(1.dp, if (sel) Color(0xFF34D399) else Color(0xFF475569)),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("optical_scanner_stage1_booklet_$b")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        ) {
                                            Text(
                                                text = if (exam.bookletLetters.size == 1) "$b Kitapçığı (Tek)" else "$b Kitapçığı",
                                                color = Color.White,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Kamera Önizleme + Canlı AR 4-Köşe Poligonu + Dokunarak Odaklama
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .pointerInput(boundCamera, previewViewRef) {
                                detectTapGestures { offset ->
                                    val pv = previewViewRef ?: return@detectTapGestures
                                    val cam = boundCamera ?: return@detectTapGestures
                                    focusTapPoint = offset
                                    runCatching {
                                        val point = pv.meteringPointFactory.createPoint(offset.x, offset.y)
                                        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
                                            .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                            .build()
                                        cam.cameraControl.startFocusAndMetering(action)
                                    }
                                }
                            }
                    ) {
                        if (hasCameraPermission) {
                            val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
                            DisposableEffect(Unit) {
                                onDispose { analysisExecutor.shutdown() }
                            }

                            AndroidView(
                                factory = { ctx ->
                                    val previewView = PreviewView(ctx).apply {
                                        scaleType = PreviewView.ScaleType.FILL_CENTER
                                    }
                                    previewViewRef = previewView
                                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                    cameraProviderFuture.addListener({
                                        val provider = cameraProviderFuture.get()
                                        val preview = Preview.Builder().build().also {
                                            it.setSurfaceProvider(previewView.surfaceProvider)
                                        }
                                        val capture = ImageCapture.Builder()
                                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                            .build()
                                        imageCapture = capture

                                        val analysisResSelector = ResolutionSelector.Builder()
                                            .setResolutionStrategy(
                                                ResolutionStrategy(
                                                    AndroidSize(1600, 1200),
                                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                                )
                                            )
                                            .build()
                                        val analysis = ImageAnalysis.Builder()
                                            .setResolutionSelector(analysisResSelector)
                                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                            .build()

                                        var lastCheckMs = 0L
                                        analysis.setAnalyzer(analysisExecutor) { proxy: ImageProxy ->
                                            try {
                                                val now = System.currentTimeMillis()
                                                if (now - lastCheckMs > 180L &&
                                                    !autoCaptureBusy.get() &&
                                                    scanAnalysis == null &&
                                                    manualAdjustBitmap == null
                                                ) {
                                                    lastCheckMs = now
                                                    val yPlane = proxy.planes[0]
                                                    val yBuf = yPlane.buffer
                                                    val yBytes = ByteArray(yBuf.remaining())
                                                    yBuf.get(yBytes)

                                                    val rotDeg = proxy.imageInfo.rotationDegrees
                                                    val frameW = proxy.width
                                                    val frameH = proxy.height
                                                    val det = OpticalOmrScannerEngine.detectFourFiducialsFromLuma(
                                                        luma = yBytes,
                                                        width = frameW,
                                                        height = frameH,
                                                        rowStride = yPlane.rowStride,
                                                        rotationDegrees = rotDeg,
                                                        expectedAspectRatio = expectedFormAspect
                                                    )
                                                    val locked = det != null && det.confidence >= 0.36f
                                                    val inCooldown = now < expressCooldownRef.longValue

                                                    if (!locked || det == null) {
                                                        liveFuser.notifyCornersLost(now)
                                                        huntingStartedAtRef.longValue = 0L
                                                        bestHuntingCandidateRef.set(null)
                                                        ContextCompat.getMainExecutor(ctx).execute {
                                                            liveDetectedCorners = null
                                                            prevLiveCornersRef.value = null
                                                            consecutiveStableLocks.intValue = 0
                                                            stableLockSteps = 0
                                                            liveConfidencePct = null
                                                            liveFusedFrames = 0
                                                            liveDiagnostics = null
                                                            liveIdentifiedLabel = null
                                                            liveDuplicateBlocked = false
                                                            liveStuckCandidate = null
                                                            if (!inCooldown) {
                                                                statusText = if (!autoCaptureEnabledRef.get()) {
                                                                    "Manuel mod — kağıdı gösterip alttaki Çek tuşuna dokunun"
                                                                } else if (exam.isHalfSheetTwoUp) {
                                                                    "Yarım formu tutun — %95+ doğruluğa ulaşınca otomatik okur"
                                                                } else {
                                                                    "Kağıdı tutun — %95+ doğruluğa ulaşınca otomatik okur"
                                                                }
                                                            }
                                                        }
                                                    } else if (!autoCaptureEnabledRef.get()) {
                                                        ContextCompat.getMainExecutor(ctx).execute {
                                                            liveDetectedCorners = det
                                                            stableLockSteps = 2
                                                            liveConfidencePct = null
                                                            liveDiagnostics = null
                                                            statusText = "✅ 4 köşe hazır — alttaki Çek tuşuna dokunun"
                                                        }
                                                    } else if (inCooldown) {
                                                        ContextCompat.getMainExecutor(ctx).execute {
                                                            liveDetectedCorners = det
                                                            stableLockSteps = 0
                                                            liveConfidencePct = null
                                                            statusText = "✅ Kaydedildi! Sıradaki kağıdı yerleştirin..."
                                                        }
                                                    } else {
                                                        // ELLER-SERBEST CANLI ÇOKLU-KARE ANALİZİ (Yüksek doğruluğa ulaşana kadar tuşa basmadan sürer!)
                                                        val uPlane = proxy.planes.getOrNull(1)
                                                        val vPlane = proxy.planes.getOrNull(2)
                                                        val uBytes = uPlane?.let { p ->
                                                            val b = p.buffer
                                                            ByteArray(b.remaining()).also { b.get(it) }
                                                        }
                                                        val vBytes = vPlane?.let { p ->
                                                            val b = p.buffer
                                                            ByteArray(b.remaining()).also { b.get(it) }
                                                        }
                                                        val currentExam = latestExamRef.get()
                                                        val currentStudents = latestStudentsRef.get()
                                                        val liveOutcome = OpticalOmrScannerEngine.analyzeLiveYuvFrame(
                                                            yBytes = yBytes,
                                                            uBytes = uBytes,
                                                            vBytes = vBytes,
                                                            width = frameW,
                                                            height = frameH,
                                                            yRowStride = yPlane.rowStride,
                                                            uvRowStride = vPlane?.rowStride ?: uPlane?.rowStride ?: 1,
                                                            uvPixelStride = vPlane?.pixelStride ?: uPlane?.pixelStride ?: 1,
                                                            rotationDegrees = rotDeg,
                                                            detectedCorners = det,
                                                            exam = currentExam,
                                                            registeredStudents = currentStudents,
                                                            torchAlreadyEnabled = torchEnabledRef.get(),
                                                            antiGlareExposureActive = antiGlareRef.get()
                                                        )

                                                        if (liveOutcome != null && liveOutcome.result.success) {
                                                            val identity = OpticalOmrScannerEngine.resolveStudentIdentityFromScan(
                                                                scan = liveOutcome.result,
                                                                students = currentStudents,
                                                                defaultGradeSection = defaultGradeSection
                                                            )
                                                            val sheetIdentityKey = when {
                                                                isAnswerKeyMode -> "ak_${activeBookletRef.get()}"
                                                                identity.studentId.isNotBlank() -> "id_${identity.studentId}"
                                                                identity.studentNumber.isNotBlank() ->
                                                                    "no_${OpticalOmrScannerEngine.normalizeSchoolNumber(identity.studentNumber)}"
                                                                identity.studentName.isNotBlank() ->
                                                                    "nm_${identity.studentName.uppercase()}"
                                                                else -> ""
                                                            }

                                                            // Aynı kağıt masada dururken tekrar kaydetmeyi engelle
                                                            if (!isAnswerKeyMode && liveFuser.isDuplicateOfLastSaved(sheetIdentityKey, now)) {
                                                                ContextCompat.getMainExecutor(ctx).execute {
                                                                    liveDetectedCorners = det
                                                                    stableLockSteps = 2
                                                                    liveDuplicateBlocked = true
                                                                    liveConfidencePct = null
                                                                    liveDiagnostics = null
                                                                    liveStuckCandidate = null
                                                                    val who = identity.studentName.ifBlank { "Bu kağıt" }
                                                                    statusText = "✅ $who zaten kaydedildi — sıradaki kağıdı koyun"
                                                                }
                                                            } else {
                                                                val fused = liveFuser.addFrameAndFuse(
                                                                    OpticalLiveFrameSnapshot(
                                                                        timestampMs = now,
                                                                        identityKey = sheetIdentityKey,
                                                                        booklet = liveOutcome.result.decodedBooklet,
                                                                        questionScoresBySubject = liveOutcome.rawQuestionScoresBySubject,
                                                                        singleFrameConfidence = liveOutcome.result.averageConfidence
                                                                    )
                                                                )
                                                                val fusedClass = OpticalOmrScannerEngine.classifyFusedBubbleScores(
                                                                    exam = currentExam,
                                                                    layout = liveOutcome.layout,
                                                                    fusedScoresBySubject = fused.fusedScoresBySubject
                                                                )
                                                                val fusedConfPct = OpticalOmrScannerEngine.confidencePercent(
                                                                    fusedClass.averageConfidence
                                                                )
                                                                val isHighAccuracy = fusedConfPct >= OpticalOmrScannerEngine.MIN_AUTO_SAVE_CONFIDENCE_PERCENT
                                                                val readyForExpressAutoSave = !isAnswerKeyMode &&
                                                                    expressAutoSaveRef.get() &&
                                                                    isHighAccuracy &&
                                                                    identity.isClearlyIdentified &&
                                                                    (fused.frameCount >= 2 || fusedConfPct >= 98)
                                                                val readyForReviewAutoOpen = (isAnswerKeyMode || !expressAutoSaveRef.get()) &&
                                                                    isHighAccuracy &&
                                                                    fused.frameCount >= 2

                                                                if (huntingStartedAtRef.longValue == 0L) {
                                                                    huntingStartedAtRef.longValue = now
                                                                }
                                                                val prevBest = bestHuntingCandidateRef.get()
                                                                if (fusedConfPct >= 75 &&
                                                                    (prevBest == null ||
                                                                        fusedConfPct > prevBest.confidencePercent ||
                                                                        (identity.isClearlyIdentified && !prevBest.isIdentified))
                                                                ) {
                                                                    bestHuntingCandidateRef.set(
                                                                        LiveStuckCandidate(
                                                                            outcome = liveOutcome,
                                                                            fusedClassification = fusedClass,
                                                                            confidencePercent = fusedConfPct,
                                                                            isIdentified = identity.isClearlyIdentified
                                                                        )
                                                                    )
                                                                }

                                                                if ((readyForExpressAutoSave || readyForReviewAutoOpen) &&
                                                                    autoCaptureBusy.compareAndSet(false, true)
                                                                ) {
                                                                    val resolvedBooklet = if (isAnswerKeyMode) {
                                                                        activeBookletRef.get()
                                                                    } else if (liveOutcome.result.decodedBooklet in currentExam.bookletLetters) {
                                                                        liveOutcome.result.decodedBooklet
                                                                    } else {
                                                                        currentExam.bookletLetters.firstOrNull() ?: "A"
                                                                    }
                                                                    val (previewBmp, sourceBmp) = liveOutcome.renderWinningVisuals(
                                                                        exam = currentExam,
                                                                        booklet = resolvedBooklet,
                                                                        answersBySubject = fusedClass.answersBySubject,
                                                                        flaggedQuestions = fusedClass.flaggedQuestions
                                                                    )
                                                                    val finalResult = liveOutcome.result.copy(
                                                                        answersBySubject = fusedClass.answersBySubject,
                                                                        flaggedQuestions = fusedClass.flaggedQuestions,
                                                                        averageConfidence = fusedClass.averageConfidence,
                                                                        annotatedPreview = previewBmp
                                                                    )
                                                                    ContextCompat.getMainExecutor(ctx).execute {
                                                                        liveDetectedCorners = det
                                                                        stableLockSteps = 2
                                                                        liveConfidencePct = fusedConfPct
                                                                        liveFusedFrames = fused.frameCount
                                                                        liveStuckCandidate = null
                                                                        if (readyForReviewAutoOpen && soundEnabledRef.get()) {
                                                                            audioFeedback.playSuccessChime()
                                                                        }
                                                                        applyScanAnalysis(finalResult, "camera", sourceBmp)
                                                                    }
                                                                } else {
                                                                    val huntingElapsed = now - huntingStartedAtRef.longValue
                                                                    val stuckToShow = if (huntingElapsed >= 3200L) {
                                                                        bestHuntingCandidateRef.get()
                                                                    } else {
                                                                        null
                                                                    }
                                                                    val diag = liveOutcome.result.diagnostics
                                                                    ContextCompat.getMainExecutor(ctx).execute {
                                                                        liveDetectedCorners = det
                                                                        stableLockSteps = if (isHighAccuracy) 2 else 1
                                                                        liveDuplicateBlocked = false
                                                                        liveConfidencePct = fusedConfPct
                                                                        liveFusedFrames = fused.frameCount
                                                                        liveDiagnostics = diag
                                                                        liveIdentifiedLabel = if (!isAnswerKeyMode && identity.isClearlyIdentified) {
                                                                            identity.studentName
                                                                        } else {
                                                                            null
                                                                        }
                                                                        liveStuckCandidate = stuckToShow
                                                                        statusText = when {
                                                                            isHighAccuracy && !isAnswerKeyMode && expressAutoSaveRef.get() && !identity.isClearlyIdentified ->
                                                                                "✨ Cevaplar %$fusedConfPct — Öğrenci No/QR okunuyor..."
                                                                            isHighAccuracy ->
                                                                                "🎯 %$fusedConfPct doğruluk — netleştiriliyor (${fused.frameCount}/2)..."
                                                                            else ->
                                                                                "🔍 Doğruluk: %$fusedConfPct → %${OpticalOmrScannerEngine.MIN_AUTO_SAVE_CONFIDENCE_PERCENT} hedefi (${fused.frameCount}/4 kare)"
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                        } else {
                                                            ContextCompat.getMainExecutor(ctx).execute {
                                                                liveDetectedCorners = det
                                                                stableLockSteps = 1
                                                                statusText = "🎯 4 köşe kilitlendi — netleştiriliyor..."
                                                            }
                                                        }
                                                    }
                                                }
                                            } finally {
                                                proxy.close()
                                            }
                                        }

                                        try {
                                            provider.unbindAll()
                                            boundCamera = provider.bindToLifecycle(
                                                lifecycleOwner,
                                                CameraSelector.DEFAULT_BACK_CAMERA,
                                                preview,
                                                capture,
                                                analysis
                                            )
                                        } catch (_: Exception) {
                                        }
                                    }, ContextCompat.getMainExecutor(ctx))
                                    previewView
                                },
                                modifier = Modifier.fillMaxSize()
                            )

                            // Canlı AR Köşe Takip Poligonu
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val det = liveDetectedCorners
                                if (det != null && det.sourceWidth > 0 && det.sourceHeight > 0) {
                                    val srcW = det.sourceWidth.toFloat()
                                    val srcH = det.sourceHeight.toFloat()
                                    val scale = max(size.width / srcW, size.height / srcH)
                                    val offsetX = (size.width - srcW * scale) * 0.5f
                                    val offsetY = (size.height - srcH * scale) * 0.5f

                                    fun mapPt(p: OpticalOmrScannerEngine.Point2F): Offset =
                                        Offset(p.x * scale + offsetX, p.y * scale + offsetY)

                                    val pTl = mapPt(det.topLeft)
                                    val pTr = mapPt(det.topRight)
                                    val pBl = mapPt(det.bottomLeft)
                                    val pBr = mapPt(det.bottomRight)

                                    val quadColor = when {
                                        liveDuplicateBlocked -> Color(0xFF10B981)
                                        (liveConfidencePct ?: 0) >= OpticalOmrScannerEngine.MIN_AUTO_SAVE_CONFIDENCE_PERCENT || !autoCaptureEnabled ->
                                            Color(0xFF10B981)
                                        liveConfidencePct != null -> Color(0xFFF59E0B)
                                        else -> Color(0xFF38BDF8)
                                    }
                                    val poly = Path().apply {
                                        moveTo(pTl.x, pTl.y)
                                        lineTo(pTr.x, pTr.y)
                                        lineTo(pBr.x, pBr.y)
                                        lineTo(pBl.x, pBl.y)
                                        close()
                                    }
                                    drawPath(poly, color = quadColor.copy(alpha = 0.20f))
                                    drawPath(poly, color = quadColor, style = Stroke(width = 3.5.dp.toPx()))

                                    listOf(pTl, pTr, pBl, pBr).forEach { pt ->
                                        drawCircle(color = quadColor.copy(alpha = 0.30f), radius = 15.dp.toPx(), center = pt)
                                        drawCircle(color = quadColor, radius = 10.dp.toPx(), center = pt, style = Stroke(width = 2.8.dp.toPx()))
                                        drawCircle(color = Color.White, radius = 3.5.dp.toPx(), center = pt)
                                    }
                                } else {
                                    val padX = size.width * 0.08f
                                    val padY = size.height * 0.12f
                                    val cornerLen = 22.dp.toPx()
                                    val stroke = 2.5.dp.toPx()
                                    val hintColor = Color.White.copy(alpha = 0.40f)
                                    val left = padX
                                    val right = size.width - padX
                                    val top = padY
                                    val bottom = size.height - padY
                                    listOf(
                                        Triple(left, top, 1f to 1f),
                                        Triple(right, top, -1f to 1f),
                                        Triple(left, bottom, 1f to -1f),
                                        Triple(right, bottom, -1f to -1f)
                                    ).forEach { (cx, cy, dir) ->
                                        drawLine(hintColor, Offset(cx, cy), Offset(cx + cornerLen * dir.first, cy), stroke)
                                        drawLine(hintColor, Offset(cx, cy), Offset(cx, cy + cornerLen * dir.second), stroke)
                                    }
                                }

                                focusTapPoint?.let { tap ->
                                    drawCircle(
                                        color = Color(0xFFFBBF24),
                                        radius = 28.dp.toPx(),
                                        center = tap,
                                        style = Stroke(width = 2.dp.toPx())
                                    )
                                }
                            }

                            if (flashFeedback) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(Color(0xFF10B981).copy(alpha = 0.28f))
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "Kamera izni gerekli — ya da galeriden optik form fotoğrafı seçebilirsiniz.",
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                Button(
                                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Kamera İznini Ver")
                                }
                            }
                        }

                        // Üst Akıllı Durum Rozeti + Canlı Doğruluk Çubuğu + Işık/Parlama Koçu
                        Column(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp, start = 14.dp, end = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                color = when {
                                    liveDuplicateBlocked -> Color(0xE6059669)
                                    (liveConfidencePct ?: 0) >= OpticalOmrScannerEngine.MIN_AUTO_SAVE_CONFIDENCE_PERCENT ->
                                        Color(0xE6059669)
                                    liveConfidencePct != null -> Color(0xE6B45309)
                                    liveDetectedCorners != null -> Color(0xE60284C7)
                                    !autoCaptureEnabled -> Color(0xE6B45309)
                                    else -> Color(0xCC0F172A)
                                },
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = statusText,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        textAlign = TextAlign.Center
                                    )
                                    liveIdentifiedLabel?.let { label ->
                                        Text(
                                            text = "👤 $label",
                                            color = Color(0xFFD1FAE5),
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (liveDetectedCorners != null && autoCaptureEnabled && !liveDuplicateBlocked) {
                                        val progressVal = liveConfidencePct?.let { pct ->
                                            (pct.toFloat() / OpticalOmrScannerEngine.MIN_AUTO_SAVE_CONFIDENCE_PERCENT.toFloat())
                                                .coerceIn(0.15f, 1f)
                                        } ?: 0.25f
                                        LinearProgressIndicator(
                                            progress = { progressVal },
                                            color = Color.White,
                                            trackColor = Color.White.copy(alpha = 0.25f),
                                            modifier = Modifier
                                                .width(170.dp)
                                                .height(5.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                        )
                                    }
                                }
                            }

                            // Gerçek zamanlı Işık / Parlama / Gölge Koçu
                            val coachingHint = liveDiagnostics?.coachingHint
                            if (coachingHint != null && autoCaptureEnabled && !liveDuplicateBlocked) {
                                Surface(
                                    color = Color(0xE61E293B),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, Color(0xFFF59E0B))
                                ) {
                                    Text(
                                        text = coachingHint,
                                        color = Color(0xFFFEF3C7),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        // Alt bindirmeler: Zor/hasarlı kağıt hızlı kontrol şeridi + Son kaydedilen öğrenci şeridi
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Zor/hasarlı kağıt 3+ sn boyunca %95'e ulaşamadıysa öğretmene isteğe bağlı hızlı inceleme şeridi sun
                            // (Kamera arka planda %95+ aramaya devam eder; kimseyi zorla kameradan atmaz!)
                            val stuckCand = liveStuckCandidate
                            if (stuckCand != null && autoCaptureEnabled && !liveDuplicateBlocked) {
                                Surface(
                                    onClick = {
                                        if (autoCaptureBusy.compareAndSet(false, true)) {
                                            isProcessing = true
                                            scope.launch {
                                                val (previewBmp, sourceBmp) = withContext(Dispatchers.Default) {
                                                    val resolvedBooklet = if (isAnswerKeyMode) {
                                                        activeTargetBooklet
                                                    } else if (stuckCand.outcome.result.decodedBooklet in exam.bookletLetters) {
                                                        stuckCand.outcome.result.decodedBooklet
                                                    } else {
                                                        exam.bookletLetters.firstOrNull() ?: "A"
                                                    }
                                                    stuckCand.outcome.renderWinningVisuals(
                                                        exam = exam,
                                                        booklet = resolvedBooklet,
                                                        answersBySubject = stuckCand.fusedClassification.answersBySubject,
                                                        flaggedQuestions = stuckCand.fusedClassification.flaggedQuestions
                                                    )
                                                }
                                                isProcessing = false
                                                val finalResult = stuckCand.outcome.result.copy(
                                                    answersBySubject = stuckCand.fusedClassification.answersBySubject,
                                                    flaggedQuestions = stuckCand.fusedClassification.flaggedQuestions,
                                                    averageConfidence = stuckCand.fusedClassification.averageConfidence,
                                                    annotatedPreview = previewBmp
                                                )
                                                applyScanAnalysis(finalResult, "camera", sourceBmp)
                                            }
                                        }
                                    },
                                    color = Color(0xEE78350F),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.5.dp, Color(0xFFF59E0B)),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("optical_live_inspect_stuck_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = Color(0xFFFDE68A),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = if (!stuckCand.isIdentified && !isAnswerKeyMode) {
                                                "Öğrenci tanınamadı (%${stuckCand.confidencePercent}) — Dokunup elle seçin"
                                            } else {
                                                "Doğruluk %${stuckCand.confidencePercent} — Dokunup hemen kontrol edin"
                                            },
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }

                            // Hızlı Seri Kayıt Sonuç Şeridi (1 tıkla Kontrol / Düzenleme ekranına açılır!)
                            expressSavedBanner?.let { banner ->
                                Surface(
                                    color = Color(0xF0064E3B),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.5.dp, Color(0xFF10B981)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("optical_express_saved_banner")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.CheckCircle,
                                            contentDescription = null,
                                            tint = Color(0xFF34D399),
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${banner.savedResult.studentName} (No: ${banner.savedResult.studentNumber.ifBlank { "-" }})",
                                                color = Color.White,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 13.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val bannerConfPct = OpticalOmrScannerEngine.confidencePercent(banner.analysis.averageConfidence)
                                            Text(
                                                text = "Analize Kaydedildi • %$bannerConfPct Doğruluk • ${banner.evaluation.totalCorrect}D ${banner.evaluation.totalWrong}Y ${banner.evaluation.totalBlank}B • ${OpticalExamAnalyticsEngine.formatDecimalTr(banner.evaluation.score100, 1)} Puan",
                                                color = Color(0xFFA7F3D0),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Surface(
                                            onClick = {
                                                val identity = OpticalOmrScannerEngine.resolveStudentIdentityFromScan(
                                                    scan = banner.analysis,
                                                    students = students,
                                                    defaultGradeSection = defaultGradeSection
                                                )
                                                lastAnalyzedBitmap = banner.sourceBitmap
                                                populateReviewFieldsFromAnalysis(banner.analysis, identity, fromSavedBanner = true)
                                                editableAnswers = banner.savedResult.answersBySubject.mapValues { it.value.toList() }
                                                editableFlagged = banner.savedResult.flaggedQuestions.mapValues { it.value.toSet() }
                                                scanAnalysis = banner.analysis
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color(0xFF10B981),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("optical_express_edit_last_button")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "Kontrol Et", tint = Color.White, modifier = Modifier.size(15.dp))
                                                Text("Kontrol", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 11.5.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (isProcessing) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0x99000000)),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(color = Color(0xFF38BDF8))
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text("Optik form yüksek hassasiyetle analiz ediliyor...", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Alt Kontrol Çubuğu (Navigation Bar güvenli alanlı + HER ZAMAN GÖRÜNÜR BÜYÜK ÇEKİM TUŞU!)
                    Surface(color = Color(0xFF0F172A)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Sol: Galeriden Seç
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, Color(0xFF475569)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .heightIn(min = 50.dp)
                                    .testTag("optical_scanner_gallery_button")
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Galeri", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }

                            // Orta: BÜYÜK, BELİRGİN ÇEKİM TUŞU (Hem Manuel hem Oto modda anında çeker!)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                val shutterReady = hasCameraPermission && !isProcessing
                                val ringAccent = when {
                                    liveDetectedCorners != null -> Color(0xFF10B981)
                                    !autoCaptureEnabled -> Color(0xFFF59E0B)
                                    else -> Color.White
                                }
                                Surface(
                                    onClick = {
                                        if (shutterReady) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            autoCaptureBusy.set(true)
                                            triggerShutterCapture()
                                        }
                                    },
                                    enabled = shutterReady,
                                    shape = CircleShape,
                                    color = Color.Transparent,
                                    border = BorderStroke(3.5.dp, if (shutterReady) ringAccent else Color(0xFF475569)),
                                    modifier = Modifier
                                        .size(72.dp)
                                        .testTag("optical_scanner_shutter_button")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (shutterReady) {
                                                    if (liveDetectedCorners != null) Color(0xFF10B981) else Color.White
                                                } else {
                                                    Color(0xFF334155)
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CameraAlt,
                                            contentDescription = "Formu Çek ve Oku",
                                            tint = if (liveDetectedCorners != null) Color.White else Color(0xFF0F172A),
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = if (!autoCaptureEnabled) "ÇEK VE OKU" else "ANINDA ÇEK",
                                    color = ringAccent,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp
                                )
                            }

                            // Sağ: Hızlı Seri Kayıt Anahtarı (Cevap Anahtarı modunda yer tutucu)
                            if (!isAnswerKeyMode) {
                                Surface(
                                    onClick = {
                                        expressAutoSaveEnabled = !expressAutoSaveEnabled
                                        Toast.makeText(
                                            context,
                                            if (expressAutoSaveEnabled) {
                                                "⚡ Hızlı Seri Kayıt AÇIK: %95+ doğrulukta tanımlı kağıtlar anında analize kaydedilir."
                                            } else {
                                                "🔍 Kontrollü Mod: Her kağıtta önce Yeşil/Kırmızı doğrulama açılır."
                                            },
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (expressAutoSaveEnabled) Color(0xFF059669) else Color(0xFF1E293B),
                                    border = BorderStroke(1.dp, if (expressAutoSaveEnabled) Color(0xFF34D399) else Color(0xFF475569)),
                                    modifier = Modifier
                                        .heightIn(min = 50.dp)
                                        .testTag("optical_express_save_toggle")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Bolt,
                                            contentDescription = "Hızlı Seri Kayıt",
                                            tint = if (expressAutoSaveEnabled) Color(0xFFFEF08A) else Color(0xFF94A3B8),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = if (expressAutoSaveEnabled) "Seri" else "Kontrol",
                                            color = Color.White,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.width(84.dp))
                            }
                        }
                    }
                }
            } else {
                // =============================================================
                // AŞAMA 2: YEŞİL / KIRMIZI RENKLİ GÖRSEL DOĞRULAMA & DÜZENLEME
                // =============================================================
                val previewEval = remember(exam, editableAnswers, selectedBooklet, studentNameInput, studentNumberInput) {
                    if (isAnswerKeyMode) null else {
                        OpticalExamAnalyticsEngine.evaluateStudent(
                            exam = exam,
                            result = OpticalStudentScanResult(
                                id = "preview",
                                examId = exam.id,
                                classId = classRoom.id,
                                studentId = matchedStudentId,
                                studentName = studentNameInput.ifBlank { "Öğrenci" },
                                studentNumber = studentNumberInput,
                                gradeSectionLabel = sectionInput,
                                booklet = selectedBooklet,
                                answersBySubject = editableAnswers
                            )
                        )
                    }
                }
                val flaggedTotal = activeScan.flaggedQuestions.values.sumOf { it.size }
                val scanConfidencePercent = OpticalOmrScannerEngine.confidencePercent(activeScan.averageConfidence)
                val isBelowConfidenceThreshold = !OpticalOmrScannerEngine.meetsAutoSaveConfidenceThreshold(
                    activeScan.averageConfidence
                )
                val canSaveIdentifiedStudent = isAnswerKeyMode ||
                    matchedStudentId.isNotBlank() ||
                    studentNameInput.trim().isNotBlank() ||
                    studentNumberInput.trim().isNotBlank()

                fun buildCurrentRecord(): OpticalStudentScanResult = buildScanResultRecord(
                    resolvedStudentId = matchedStudentId,
                    resolvedName = studentNameInput,
                    resolvedNumber = studentNumberInput,
                    resolvedSection = sectionInput,
                    resolvedBooklet = selectedBooklet,
                    resolvedAnswers = editableAnswers,
                    resolvedFlagged = editableFlagged,
                    source = scanSource
                )

                fun executeConfirmedStudentSave(continueScanning: Boolean) {
                    onResultSaved(buildCurrentRecord(), continueScanning)
                    if (continueScanning) {
                        resetCameraTracking()
                    }
                }

                fun executeConfirmedAnswerKeySave() {
                    onAnswerKeyScanned?.invoke(selectedBooklet, editableAnswers)
                    onDismiss()
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Üst Doğrulama Barı (Status Bar güvenli alanlı)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .statusBarsPadding()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isAnswerKeyMode) "🔑 Okunan Cevap Anahtarı ($selectedBooklet)" else "✅ Okuma Kontrol & Düzenleme",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = if (isBelowConfidenceThreshold) {
                                        "Doğruluk: %$scanConfidencePercent (Alt sınır %${OpticalOmrScannerEngine.MIN_AUTO_SAVE_CONFIDENCE_PERCENT}) • ${activeScan.message}"
                                    } else {
                                        "Doğruluk: %$scanConfidencePercent • ${activeScan.message}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isBelowConfidenceThreshold) FontWeight.Bold else FontWeight.Normal,
                                    color = when {
                                        isBelowConfidenceThreshold -> Color(0xFFDC2626)
                                        flaggedTotal == 0 -> Color(0xFF15803D)
                                        else -> Color(0xFFD97706)
                                    }
                                )
                            }
                            if (lastAnalyzedBitmap != null) {
                                IconButton(
                                    onClick = {
                                        manualAdjustBitmap = lastAnalyzedBitmap
                                        manualAdjustInitialCorners = activeScan.corners
                                    },
                                    modifier = Modifier.testTag("optical_review_adjust_corners_button")
                                ) {
                                    Icon(Icons.Default.CropFree, contentDescription = "Köşeleri Ayarla", modifier = Modifier.size(21.dp))
                                }
                            }
                            IconButton(onClick = { resetCameraTracking() }) {
                                Icon(Icons.Default.Refresh, contentDescription = "Yeniden Tara", modifier = Modifier.size(22.dp))
                            }
                            IconButton(onClick = {
                                if (!isAnswerKeyMode && editingAlreadySavedBanner && canSaveIdentifiedStudent) {
                                    onResultSaved(buildCurrentRecord(), false)
                                } else {
                                    handleDialogDismissAttempt()
                                }
                            }) {
                                Icon(Icons.Default.Close, contentDescription = "Kapat", modifier = Modifier.size(22.dp))
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // %95 Altında Düşük Doğruluk Uyarı Kartı
                            if (isBelowConfidenceThreshold) {
                                Surface(
                                    color = Color(0xFFFEE2E2),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.5.dp, Color(0xFFDC2626)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("optical_low_confidence_warning_banner")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Warning,
                                                contentDescription = null,
                                                tint = Color(0xFFDC2626),
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text(
                                                    text = "Düşük Okuma Doğruluğu (%$scanConfidencePercent — %${OpticalOmrScannerEngine.MIN_AUTO_SAVE_CONFIDENCE_PERCENT} Altında)",
                                                    color = Color(0xFF991B1B),
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                                Text(
                                                    text = if (autoSaveBlockedForLowConfidence) {
                                                        "Doğruluk oranı %${OpticalOmrScannerEngine.MIN_AUTO_SAVE_CONFIDENCE_PERCENT} şartının altında olduğu için otomatik kayıt yapılmadı. Hatalı veya eksik okuma olabileceğinden aşağıdaki işaretleri kontrol edin."
                                                    } else {
                                                        "Doğruluk oranı %${OpticalOmrScannerEngine.MIN_AUTO_SAVE_CONFIDENCE_PERCENT} sınırının altında. Hatalı okuma olabileceği için kaydetmeden önce aşağıdaki işaretleri kontrol etmeniz önerilir."
                                                    },
                                                    color = Color(0xFF7F1D1D),
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    lineHeight = 16.sp
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (lastAnalyzedBitmap != null) {
                                                OutlinedButton(
                                                    onClick = {
                                                        manualAdjustBitmap = lastAnalyzedBitmap
                                                        manualAdjustInitialCorners = activeScan.corners
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.55f)),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .heightIn(min = 48.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.CropFree,
                                                        contentDescription = null,
                                                        tint = Color(0xFF991B1B),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(5.dp))
                                                    Text(
                                                        text = "Köşeleri Düzelt",
                                                        color = Color(0xFF991B1B),
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 11.5.sp,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                            OutlinedButton(
                                                onClick = { resetCameraTracking() },
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, Color(0xFFDC2626).copy(alpha = 0.55f)),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Refresh,
                                                    contentDescription = null,
                                                    tint = Color(0xFF991B1B),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Text(
                                                    text = "Yeniden Tara",
                                                    color = Color(0xFF991B1B),
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.5.sp,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Düzleştirilmiş & İşaretlenmiş Optik Kağıt Önizlemesi
                            activeScan.annotatedPreview?.let { bmp ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Okunan optik form görsel doğrulama",
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(bmp.width.toFloat() / bmp.height.toFloat())
                                    )
                                }
                            }

                            if (!isAnswerKeyMode) {
                                // Anlık Puan / Net / Yeşil Doğru / Kırmızı Yanlış / Boş Özeti
                                previewEval?.let { ev ->
                                    OpticalLiveScoreHeader(eval = ev)
                                }

                                // Kime ait olduğu belli olmayan kağıt uyarısı
                                if (!canSaveIdentifiedStudent) {
                                    Surface(
                                        color = Color(0xFFFEE2E2),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, Color(0xFFDC2626))
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(20.dp))
                                            Text(
                                                text = "Öğrenci kimliği tespit edilemedi! Kime ait olduğu belli olmayan kağıt analize kaydedilemez. Aşağıdan sınıf listesinden öğrenci seçin veya bilgilerini girin.",
                                                color = Color(0xFF991B1B),
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                } else if (matchedByFastPath) {
                                    Surface(
                                        color = Color(0xFFDCFCE7),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = "⚡ Okul No / QR ile kayıtlı öğrenci anında tanımlandı.",
                                            color = Color(0xFF166534),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp)
                                        )
                                    }
                                } else if (matchedStudentId.isBlank()) {
                                    Surface(
                                        color = Color(0xFFFEF3C7),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = "📝 Okul no sınıfta kayıtlı değil — kağıttaki Ad Soyad / Okul No / Şube okundu. Dilerseniz listeden eşleştirin.",
                                            color = Color(0xFF92400E),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp)
                                        )
                                    }
                                }

                                // Öğrenci Eşleştirme Dropdown + Düzenlenebilir Ad/No/Şube
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { showStudentDropdown = true },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("optical_review_student_picker")
                                    ) {
                                        Text(
                                            text = if (matchedStudentId.isNotBlank()) {
                                                "🎓 Sınıf Listesinden Eşleşti: $studentNameInput (No: $studentNumberInput)"
                                            } else {
                                                "Sınıf Listesinden Öğrenci Seç (veya Aşağıya Yaz)"
                                            },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showStudentDropdown,
                                        onDismissRequest = { showStudentDropdown = false }
                                    ) {
                                        students.forEach { st ->
                                            DropdownMenuItem(
                                                text = { Text("${st.studentNumber} - ${st.fullName}") },
                                                onClick = {
                                                    matchedStudentId = st.id
                                                    matchedByFastPath = true
                                                    studentNameInput = st.fullName
                                                    studentNumberInput = st.studentNumber
                                                    sectionInput = defaultGradeSection
                                                    showStudentDropdown = false
                                                }
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = studentNameInput,
                                        onValueChange = {
                                            studentNameInput = it
                                            matchedStudentId = ""
                                            matchedByFastPath = false
                                        },
                                        label = { Text("Öğrenci Adı Soyadı") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.5f)
                                    )
                                    OutlinedTextField(
                                        value = studentNumberInput,
                                        onValueChange = { newNo ->
                                            val cleanNo = newNo.take(6)
                                            studentNumberInput = cleanNo
                                            val hit = OpticalOmrScannerEngine.findRegisteredStudent(
                                                students = students,
                                                studentNumber = cleanNo
                                            )
                                            if (hit != null) {
                                                matchedStudentId = hit.id
                                                matchedByFastPath = true
                                                studentNameInput = hit.fullName
                                                studentNumberInput = hit.studentNumber.ifBlank { cleanNo }
                                                sectionInput = defaultGradeSection
                                            } else if (matchedStudentId.isNotBlank()) {
                                                matchedStudentId = ""
                                                matchedByFastPath = false
                                            }
                                        },
                                        label = { Text("Okul No") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.8f)
                                    )
                                    OutlinedTextField(
                                        value = sectionInput,
                                        onValueChange = { sectionInput = it.take(8) },
                                        label = { Text("Şube") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.7f)
                                    )
                                }
                            }

                            if (isAnswerKeyMode) {
                                val readCount = editableAnswers.values.sumOf { list ->
                                    list.count { it.trim().uppercase() in exam.choiceLetters }
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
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
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "🔑 Kaydedilecek Kitapçık Seçimi",
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 13.5.sp
                                            )
                                            Text(
                                                text = "$readCount / ${exam.totalQuestions} soru",
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 12.5.sp,
                                                color = if (readCount == exam.totalQuestions) Color(0xFF15803D) else Color(0xFFD97706)
                                            )
                                        }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            exam.bookletLetters.forEach { b ->
                                                val sel = selectedBooklet == b
                                                Surface(
                                                    onClick = {
                                                        selectedBooklet = b
                                                        activeTargetBooklet = b
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (sel) Color(0xFF059669) else MaterialTheme.colorScheme.surface,
                                                    border = BorderStroke(
                                                        width = if (sel) 1.5.dp else 1.dp,
                                                        color = if (sel) Color(0xFF059669) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                                    ),
                                                    modifier = Modifier
                                                        .heightIn(min = 48.dp)
                                                        .testTag("optical_review_key_booklet_$b")
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier.padding(horizontal = 14.dp)
                                                    ) {
                                                        Text(
                                                            text = if (exam.bookletLetters.size == 1) "$b Kitapçığı (Tek)" else "$b Kitapçığı",
                                                            color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            fontSize = 12.5.sp
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        if (exam.bookletLetters.size > 1 && activeScan.hasExplicitBookletMark) {
                                            Text(
                                                text = "📄 Kağıtta ${activeScan.decodedBooklet} kitapçığı kodlanmış olarak okundu — isterseniz yukarıdan değiştirebilirsiniz.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else if (exam.bookletLetters.size == 1) {
                                            Text(
                                                text = "Bu sınav tek kitapçık (A) tanımlıdır; kaydedince A kitapçığı cevap anahtarı güncellenir.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            } else {
                                // Öğrenci kağıdı doğrulamasında kitapçık seçici (her zaman görünür)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Kitapçık:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    if (exam.bookletLetters.size == 1) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = "${exam.bookletLetters.first()} Kitapçığı (Tek)",
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 12.sp,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            )
                                        }
                                    } else {
                                        exam.bookletLetters.forEach { b ->
                                            val sel = selectedBooklet == b
                                            Surface(
                                                onClick = { selectedBooklet = b },
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier.padding(horizontal = 16.dp)
                                                ) {
                                                    Text(
                                                        text = b,
                                                        color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (flaggedTotal > 0) {
                                Surface(
                                    color = Color(0xFFFEF3C7),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFB45309), modifier = Modifier.size(18.dp))
                                        Text(
                                            text = "$flaggedTotal soruda çift/silik işaretleme algılandı. Aşağıdan dokunarak anında düzeltebilirsiniz.",
                                            color = Color(0xFF78350F),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            // Yeşil (Doğru) / Kırmızı (Yanlış) Renk Kodlu Cevap Düzeltme Izgarası
                            OpticalColorCodedAnswerEditor(
                                exam = exam,
                                booklet = selectedBooklet,
                                answersBySubject = editableAnswers,
                                flaggedQuestions = editableFlagged,
                                isAnswerKeyMode = isAnswerKeyMode,
                                onQuestionEdited = { subjId, qIdx ->
                                    val curSet = editableFlagged[subjId]
                                    if (curSet != null && qIdx in curSet) {
                                        val nextFlags = editableFlagged.toMutableMap()
                                        val remaining = curSet - qIdx
                                        if (remaining.isEmpty()) nextFlags.remove(subjId) else nextFlags[subjId] = remaining
                                        editableFlagged = nextFlags.toMap()
                                    }
                                },
                                onAnswersChanged = { editableAnswers = it }
                            )
                        }

                        // Alt Kaydet Butonları (Navigation Bar güvenli alanlı!)
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isAnswerKeyMode) {
                                    val readCount = editableAnswers.values.sumOf { list ->
                                        list.count { it.trim().uppercase() in exam.choiceLetters }
                                    }
                                    Button(
                                        onClick = {
                                            if (isBelowConfidenceThreshold && !editingAlreadySavedBanner) {
                                                pendingLowConfidenceSaveAction = LowConfidencePendingAction.SAVE_ANSWER_KEY
                                            } else {
                                                executeConfirmedAnswerKeySave()
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = if (isBelowConfidenceThreshold) Color(0xFFD97706) else Color(0xFF059669)
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 52.dp)
                                            .testTag("optical_save_scanned_answer_key_button")
                                    ) {
                                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Cevap Anahtarını Kaydet ($selectedBooklet • $readCount Soru)",
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = {
                                            if (isBelowConfidenceThreshold && !editingAlreadySavedBanner) {
                                                pendingLowConfidenceSaveAction = LowConfidencePendingAction.SAVE_STUDENT_FINISH
                                            } else {
                                                executeConfirmedStudentSave(continueScanning = false)
                                            }
                                        },
                                        enabled = canSaveIdentifiedStudent,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 50.dp)
                                            .testTag("optical_review_save_finish_button")
                                    ) {
                                        Text("Analize Kaydet", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    }
                                    Button(
                                        onClick = {
                                            if (isBelowConfidenceThreshold && !editingAlreadySavedBanner) {
                                                pendingLowConfidenceSaveAction = LowConfidencePendingAction.SAVE_STUDENT_NEXT
                                            } else {
                                                executeConfirmedStudentSave(continueScanning = true)
                                            }
                                        },
                                        enabled = canSaveIdentifiedStudent,
                                        shape = RoundedCornerShape(14.dp),
                                        colors = if (isBelowConfidenceThreshold) {
                                            ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706))
                                        } else {
                                            ButtonDefaults.buttonColors()
                                        },
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .heightIn(min = 50.dp)
                                            .testTag("optical_review_save_next_button")
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Kaydet & Sıradaki", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                // %95 Altında Kayıt Onay Uyarısı Diyaloğu
                val pendingActionNow = pendingLowConfidenceSaveAction
                if (pendingActionNow != null) {
                    OpticalGradientConfirmDialog(
                        title = "Düşük Okuma Doğruluğu",
                        subtitle = "Okuma doğruluğu: %$scanConfidencePercent (hedef %${OpticalOmrScannerEngine.MIN_AUTO_SAVE_CONFIDENCE_PERCENT}+)",
                        message = "Bazı şıklarda eksik veya hatalı okuma olabilir. Yukarıdaki tabloyu kontrol ettiyseniz kaydedebilirsiniz.",
                        icon = Icons.Default.Warning,
                        gradient = CommDesignTokens.amberGradient(true),
                        confirmText = "Kontrol Ettim, Kaydet",
                        cancelText = "Kontrol Et",
                        isDarkTheme = true,
                        dialogTestTag = "optical_low_confidence_confirm_dialog",
                        confirmTestTag = "optical_low_confidence_confirm_save_button",
                        cancelTestTag = "optical_low_confidence_cancel_save_button",
                        onDismiss = { pendingLowConfidenceSaveAction = null },
                        onConfirm = {
                            val chosen = pendingActionNow
                            pendingLowConfidenceSaveAction = null
                            when (chosen) {
                                LowConfidencePendingAction.SAVE_STUDENT_FINISH ->
                                    executeConfirmedStudentSave(continueScanning = false)
                                LowConfidencePendingAction.SAVE_STUDENT_NEXT ->
                                    executeConfirmedStudentSave(continueScanning = true)
                                LowConfidencePendingAction.SAVE_ANSWER_KEY ->
                                    executeConfirmedAnswerKeySave()
                            }
                        }
                    )
                }
            }
        }
    }

    if (showAnswerKeyDismissPrompt) {
        val readCount = editableAnswers.values.sumOf { list ->
            list.count { it.trim().uppercase() in exam.choiceLetters }
        }
        val activeScanConfPct = scanAnalysis?.let {
            OpticalOmrScannerEngine.confidencePercent(it.averageConfidence)
        } ?: 100
        val belowThresholdOnDismiss = scanAnalysis != null &&
            !OpticalOmrScannerEngine.meetsAutoSaveConfidenceThreshold(scanAnalysis!!.averageConfidence)
        OpticalGradientConfirmDialog(
            title = "Cevap Anahtarı Kaydedilsin mi?",
            subtitle = "$selectedBooklet Kitapçığı • $readCount soru okundu",
            message = if (belowThresholdOnDismiss) {
                "Okuma doğruluğu %$activeScanConfPct (%${OpticalOmrScannerEngine.MIN_AUTO_SAVE_CONFIDENCE_PERCENT} altında). Yine de kaydetmek ister misiniz?"
            } else {
                "Çıkmadan önce okunan cevapları anahtar olarak kaydetmek ister misiniz?"
            },
            icon = if (belowThresholdOnDismiss) Icons.Default.Warning else Icons.Default.Save,
            gradient = if (belowThresholdOnDismiss) CommDesignTokens.amberGradient(true) else CommDesignTokens.emeraldGradient(true),
            confirmText = if (belowThresholdOnDismiss) "Yine de Kaydet" else "Kaydet",
            cancelText = "Kaydetmeden Çık",
            isDarkTheme = true,
            onDismiss = { showAnswerKeyDismissPrompt = false },
            onCancel = {
                showAnswerKeyDismissPrompt = false
                onDismiss()
            },
            onConfirm = {
                showAnswerKeyDismissPrompt = false
                onAnswerKeyScanned?.invoke(selectedBooklet, editableAnswers)
                onDismiss()
            }
        )
    }
}

private fun scaleBitmapForOmr(bmp: Bitmap, maxDim: Int): Bitmap {
    val largest = maxOf(bmp.width, bmp.height)
    if (largest <= maxDim) return bmp
    val ratio = maxDim.toFloat() / largest.toFloat()
    return Bitmap.createScaledBitmap(
        bmp,
        (bmp.width * ratio).toInt().coerceAtLeast(100),
        (bmp.height * ratio).toInt().coerceAtLeast(100),
        true
    )
}

private fun decodeFileWithExif(file: File): Bitmap? {
    return runCatching {
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val raw = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        applyExifOrientation(raw, orientation)
    }.getOrNull()
}

private fun decodeBitmapWithExif(context: Context, uri: Uri): Bitmap? {
    return runCatching {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            ?: return null
        applyExifOrientation(raw, orientation)
    }.getOrNull()
}

private fun applyExifOrientation(bmp: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.postRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.postRotate(270f)
            matrix.postScale(-1f, 1f)
        }
        else -> return bmp
    }
    return runCatching {
        Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
    }.getOrDefault(bmp)
}
