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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CropFree
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.model.ClassRoom
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalStudentScanResult
import com.example.data.model.Student
import com.example.util.OpticalOmrScannerEngine
import com.example.util.OpticalSheetGeometry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max

/**
 * Tam Ekran Canlı AR Köşe Takipli + Otomatik Yakalamalı Optik Form Tarayıcı ve Doğrulama Diyaloğu.
 *
 * - Serbest açı & mesafe: Kağıdı ekran kenarlarına %100 oturtmak gerekmez! 4 köşe ekranda
 *   görüldüğü anda canlı yeşil çerçeve gerçek kağıda yapışır ve ~0.3 sn sabitlikte otomatik okur.
 * - Hem canlı kamera hem galeriden fotoğraf seçiminde EXIF yönelimini tam uygular (Tam A4 + A5 Mini).
 * - Gölge/parmak gibi zorlu fotoğraflarda sıfır çıkmaz sokak: etkileşimli 4-köşe sürükleme desteği.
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
    var statusText by remember { mutableStateOf("Kağıdın 4 köşesi ekranda görünsün — otomatik okur") }
    var liveDetectedCorners by remember { mutableStateOf<OpticalOmrScannerEngine.DetectedCorners?>(null) }
    var stableLockSteps by remember { mutableIntStateOf(0) } // 0..2
    var flashFeedback by remember { mutableStateOf(false) }
    var focusTapPoint by remember { mutableStateOf<Offset?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

    var lastAnalyzedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var manualAdjustBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var manualAdjustInitialCorners by remember { mutableStateOf<OpticalOmrScannerEngine.DetectedCorners?>(null) }
    var scanAnalysis by remember { mutableStateOf<OpticalOmrScannerEngine.ScanAnalysisResult?>(null) }
    var scanSource by remember { mutableStateOf("camera") }

    // Doğrulama ekranı düzenlenebilir alanları
    var matchedStudentId by remember { mutableStateOf("") }
    var studentNameInput by remember { mutableStateOf("") }
    var studentNumberInput by remember { mutableStateOf("") }
    var sectionInput by remember { mutableStateOf("${classRoom.gradeLevel}/${classRoom.section}") }
    var selectedBooklet by remember { mutableStateOf(if (isAnswerKeyMode) targetAnswerKeyBooklet else "A") }
    var editableAnswers by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var selectedReviewSubjectIdx by remember { mutableIntStateOf(0) }
    var showStudentDropdown by remember { mutableStateOf(false) }

    val autoCaptureBusy = remember { AtomicBoolean(false) }
    val autoCaptureEnabledRef = remember { AtomicBoolean(true) }
    val prevLiveCornersRef = remember { mutableStateOf<OpticalOmrScannerEngine.DetectedCorners?>(null) }
    val consecutiveStableLocks = remember { mutableIntStateOf(0) }

    LaunchedEffect(autoCaptureEnabled) {
        autoCaptureEnabledRef.set(autoCaptureEnabled)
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

    fun resetCameraTracking() {
        scanAnalysis = null
        manualAdjustBitmap = null
        manualAdjustInitialCorners = null
        liveDetectedCorners = null
        prevLiveCornersRef.value = null
        consecutiveStableLocks.intValue = 0
        stableLockSteps = 0
        autoCaptureBusy.set(false)
        statusText = "Kağıdın 4 köşesi ekranda görünsün — otomatik okur"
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
        scanAnalysis = res
        editableAnswers = res.answersBySubject
        selectedBooklet = if (isAnswerKeyMode) {
            targetAnswerKeyBooklet
        } else if (res.decodedBooklet in exam.bookletLetters) {
            res.decodedBooklet
        } else {
            exam.bookletLetters.firstOrNull() ?: "A"
        }

        if (!isAnswerKeyMode) {
            val qrStudentId = res.qrPayload?.studentId.orEmpty()
            val byQr = students.firstOrNull { qrStudentId.isNotBlank() && it.id == qrStudentId }
            val byNo = if (byQr == null && res.decodedSchoolNumber.isNotBlank()) {
                students.firstOrNull {
                    it.studentNumber.trim().trimStart('0') == res.decodedSchoolNumber.trim().trimStart('0')
                }
            } else null
            val matched = byQr ?: byNo
            matchedStudentId = matched?.id.orEmpty()
            studentNameInput = matched?.fullName ?: if (res.decodedSchoolNumber.isNotBlank()) {
                "Öğrenci #${res.decodedSchoolNumber}"
            } else {
                ""
            }
            studentNumberInput = matched?.studentNumber ?: res.decodedSchoolNumber
            val decodedSec = if (res.decodedGrade.isNotBlank() && res.decodedSection.isNotBlank()) {
                "${res.decodedGrade}/${res.decodedSection}"
            } else {
                "${classRoom.gradeLevel}/${classRoom.section}"
            }
            sectionInput = if (matched != null) "${classRoom.gradeLevel}/${classRoom.section}" else decodedSec
        }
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
                    generatePreview = true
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
        val cap = imageCapture ?: return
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

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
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
                // AŞAMA 1: CANLI AR KÖŞE TAKİPLİ & OTOMATİK YAKALAMALI TARAYICI
                // =============================================================
                Column(modifier = Modifier.fillMaxSize()) {
                    // Üst Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0F172A))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isAnswerKeyMode) "🔑 Cevap Anahtarı Tara ($targetAnswerKeyBooklet)" else "📷 Akıllı Optik Tarayıcı",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = exam.title,
                                color = Color(0xFF94A3B8),
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }

                        // Otomatik Yakalama Anahtarı
                        Surface(
                            onClick = {
                                autoCaptureEnabled = !autoCaptureEnabled
                                consecutiveStableLocks.intValue = 0
                                stableLockSteps = 0
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (autoCaptureEnabled) Color(0xFF059669) else Color(0xFF334155),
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
                                    Icons.Default.AutoAwesome,
                                    contentDescription = "Otomatik Yakalama",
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
                            }
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                contentDescription = "Flaş",
                                tint = if (torchEnabled) Color(0xFFFBBF24) else Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Kapat", tint = Color.White, modifier = Modifier.size(22.dp))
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
                                                    AndroidSize(1280, 960),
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
                                            val now = System.currentTimeMillis()
                                            if (now - lastCheckMs > 160L &&
                                                !autoCaptureBusy.get() &&
                                                scanAnalysis == null &&
                                                manualAdjustBitmap == null
                                            ) {
                                                lastCheckMs = now
                                                val yPlane = proxy.planes[0]
                                                val buf = yPlane.buffer
                                                val bytes = ByteArray(buf.remaining())
                                                buf.get(bytes)
                                                val det = OpticalOmrScannerEngine.detectFourFiducialsFromLuma(
                                                    luma = bytes,
                                                    width = proxy.width,
                                                    height = proxy.height,
                                                    rowStride = yPlane.rowStride,
                                                    rotationDegrees = proxy.imageInfo.rotationDegrees,
                                                    expectedAspectRatio = expectedFormAspect
                                                )
                                                val locked = det != null && det.confidence >= 0.36f
                                                ContextCompat.getMainExecutor(ctx).execute {
                                                    liveDetectedCorners = if (locked) det else null
                                                    if (locked && det != null) {
                                                        val prev = prevLiveCornersRef.value
                                                        val isStable = prev != null && OpticalOmrScannerEngine.areCornersStable(
                                                            prev = prev,
                                                            curr = det,
                                                            frameWidth = det.sourceWidth.coerceAtLeast(1),
                                                            frameHeight = det.sourceHeight.coerceAtLeast(1)
                                                        )
                                                        prevLiveCornersRef.value = det
                                                        if (isStable) {
                                                            consecutiveStableLocks.intValue = (consecutiveStableLocks.intValue + 1).coerceAtMost(3)
                                                        } else {
                                                            consecutiveStableLocks.intValue = 1
                                                        }
                                                        stableLockSteps = consecutiveStableLocks.intValue.coerceIn(0, 2)

                                                        if (autoCaptureEnabledRef.get()) {
                                                            if (consecutiveStableLocks.intValue >= 2 && autoCaptureBusy.compareAndSet(false, true)) {
                                                                statusText = "✅ 4 köşe kilitlendi — otomatik okunuyor!"
                                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                triggerShutterCapture()
                                                            } else {
                                                                statusText = "🎯 4 köşe yakalandı! Kısa an sabit tutun..."
                                                            }
                                                        } else {
                                                            statusText = "✅ 4 köşe hazır — çekim butonuna dokunun"
                                                        }
                                                    } else {
                                                        prevLiveCornersRef.value = null
                                                        consecutiveStableLocks.intValue = 0
                                                        stableLockSteps = 0
                                                        statusText = if (exam.isHalfSheetTwoUp) {
                                                            "Yarım formun 4 köşesi ekranda görünsün — serbest açı"
                                                        } else {
                                                            "Kağıdın 4 köşesi ekranda görünsün — serbest açı"
                                                        }
                                                    }
                                                }
                                            }
                                            proxy.close()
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

                            // Canlı AR Köşe Takip Poligonu (köşeler yakalandığında gerçek kağıda yapışır!)
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val det = liveDetectedCorners
                                if (det != null && det.sourceWidth > 0 && det.sourceHeight > 0) {
                                    // PreviewView.ScaleType.FILL_CENTER dönüşümü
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

                                    val quadColor = if (stableLockSteps >= 2) Color(0xFF10B981) else Color(0xFF38BDF8)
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
                                    // Serbest görüş alanı — yalnızca hafif, baskısız köşe ipuçları
                                    val padX = size.width * 0.08f
                                    val padY = size.height * 0.12f
                                    val cornerLen = 22.dp.toPx()
                                    val stroke = 2.5.dp.toPx()
                                    val hintColor = Color.White.copy(alpha = 0.42f)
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

                                // Dokunarak odaklama halkası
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
                                        .background(Color.White.copy(alpha = 0.35f))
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

                        // Akıllı Durum Rozeti + Sabitlik Kilit Çubuğu
                        Surface(
                            color = when {
                                stableLockSteps >= 2 -> Color(0xE6059669)
                                liveDetectedCorners != null -> Color(0xE60284C7)
                                else -> Color(0xCC0F172A)
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp, start = 16.dp, end = 16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = statusText,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    textAlign = TextAlign.Center
                                )
                                if (liveDetectedCorners != null && autoCaptureEnabled) {
                                    LinearProgressIndicator(
                                        progress = { (stableLockSteps / 2f).coerceIn(0.35f, 1f) },
                                        color = Color.White,
                                        trackColor = Color.White.copy(alpha = 0.25f),
                                        modifier = Modifier
                                            .width(150.dp)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                    )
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

                    // Alt Kontrol Çubuğu (Fotoğraf Seç + Manuel Çekim)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0F172A))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .testTag("optical_scanner_gallery_button")
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Galeriden Seç", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }

                        Button(
                            onClick = {
                                autoCaptureBusy.set(true)
                                triggerShutterCapture()
                            },
                            enabled = hasCameraPermission && !isProcessing,
                            shape = CircleShape,
                            modifier = Modifier
                                .size(64.dp)
                                .testTag("optical_scanner_shutter_button")
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Formu Çek ve Oku", modifier = Modifier.size(28.dp))
                        }
                    }
                }
            } else {
                // =============================================================
                // AŞAMA 2: ANLIK GÖRSEL DOĞRULAMA & TEK TIKLA KAYIT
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

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Üst Doğrulama Barı
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isAnswerKeyMode) "🔑 Okunan Cevap Anahtarı ($selectedBooklet)" else "✅ Okuma Doğrulama",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "Güven: %${(activeScan.averageConfidence * 100).toInt()} • ${activeScan.message}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (flaggedTotal == 0) Color(0xFF059669) else Color(0xFFD97706)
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
                            IconButton(onClick = onDismiss) {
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
                                // Anlık Puan Özet Şeridi
                                previewEval?.let { ev ->
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceEvenly
                                        ) {
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("Puan", fontSize = 11.sp)
                                                Text(
                                                    OpticalExamAnalyticsEngine.formatDecimalTr(ev.score100, 1),
                                                    fontWeight = FontWeight.Black,
                                                    fontSize = 18.sp,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("Net", fontSize = 11.sp)
                                                Text(
                                                    OpticalExamAnalyticsEngine.formatDecimalTr(ev.totalNet, 2),
                                                    fontWeight = FontWeight.Black,
                                                    fontSize = 18.sp
                                                )
                                            }
                                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                Text("D / Y / B", fontSize = 11.sp)
                                                Text(
                                                    "${ev.totalCorrect} / ${ev.totalWrong} / ${ev.totalBlank}",
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 16.sp
                                                )
                                            }
                                        }
                                    }
                                }

                                // Öğrenci Eşleştirme + Şube & Kitapçık Seçimi
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { showStudentDropdown = true },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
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
                                                    studentNameInput = st.fullName
                                                    studentNumberInput = st.studentNumber
                                                    sectionInput = "${classRoom.gradeLevel}/${classRoom.section}"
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
                                        },
                                        label = { Text("Öğrenci Adı Soyadı") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1.5f)
                                    )
                                    OutlinedTextField(
                                        value = studentNumberInput,
                                        onValueChange = { studentNumberInput = it.take(6) },
                                        label = { Text("Okul No") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.8f)
                                    )
                                    OutlinedTextField(
                                        value = sectionInput,
                                        onValueChange = { sectionInput = it.take(6) },
                                        label = { Text("Şube") },
                                        singleLine = true,
                                        modifier = Modifier.weight(0.7f)
                                    )
                                }
                            }

                            // Kitapçık Seçici
                            if (exam.bookletLetters.size > 1) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Kitapçık:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    exam.bookletLetters.forEach { b ->
                                        val sel = selectedBooklet == b
                                        Surface(
                                            onClick = { selectedBooklet = b },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text(
                                                text = b,
                                                color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.ExtraBold,
                                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                                            )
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

                            // Ders Bazlı Hızlı Cevap Düzeltme Izgarası
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                exam.subjects.forEachIndexed { idx, s ->
                                    val sel = selectedReviewSubjectIdx == idx
                                    val flagCnt = activeScan.flaggedQuestions[s.id]?.size ?: 0
                                    Surface(
                                        onClick = { selectedReviewSubjectIdx = idx },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(
                                            text = if (flagCnt > 0) "${s.name} (⚠$flagCnt)" else s.name,
                                            color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                                        )
                                    }
                                }
                            }

                            val curSubj = exam.subjects.getOrNull(selectedReviewSubjectIdx) ?: exam.subjects.first()
                            val curAnswers = editableAnswers[curSubj.id] ?: List(curSubj.questionCount) { "" }
                            val curFlags = activeScan.flaggedQuestions[curSubj.id].orEmpty()

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                for (i in 0 until curSubj.questionCount) {
                                    val given = curAnswers.getOrElse(i) { "" }
                                    val isFlagged = i in curFlags
                                    Surface(
                                        color = if (isFlagged) Color(0x22F59E0B) else MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isFlagged) Color(0xFFD97706) else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${i + 1}.",
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 13.sp,
                                                modifier = Modifier.width(28.dp)
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                exam.choiceLetters.forEach { letter ->
                                                    val isSel = given == letter
                                                    Surface(
                                                        onClick = {
                                                            val nextList = curAnswers.toMutableList()
                                                            while (nextList.size < curSubj.questionCount) nextList.add("")
                                                            nextList[i] = if (isSel) "" else letter
                                                            editableAnswers = editableAnswers.toMutableMap().apply {
                                                                put(curSubj.id, nextList)
                                                            }
                                                        },
                                                        shape = CircleShape,
                                                        color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                                        modifier = Modifier.heightIn(min = 48.dp)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier.padding(horizontal = 14.dp),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = letter,
                                                                color = if (isSel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                fontSize = 13.sp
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

                        // Alt Kaydet Butonları
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (isAnswerKeyMode) {
                                Button(
                                    onClick = {
                                        onAnswerKeyScanned?.invoke(selectedBooklet, editableAnswers)
                                        onDismiss()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Cevap Anahtarını Uygula ($selectedBooklet)", fontWeight = FontWeight.ExtraBold)
                                }
                            } else {
                                fun buildResult(): OpticalStudentScanResult {
                                    val cleanName = studentNameInput.trim().ifBlank { "Öğrenci ${studentNumberInput.ifBlank { "Yeni" }}" }
                                    val idKey = matchedStudentId.ifBlank {
                                        "ext_${studentNumberInput.ifBlank { System.currentTimeMillis().toString() }}"
                                    }
                                    return OpticalStudentScanResult(
                                        id = "${exam.id}_$idKey",
                                        examId = exam.id,
                                        classId = classRoom.id,
                                        studentId = matchedStudentId,
                                        studentName = cleanName,
                                        studentNumber = studentNumberInput.trim(),
                                        gradeSectionLabel = sectionInput.trim().ifBlank { "${classRoom.gradeLevel}/${classRoom.section}" },
                                        booklet = selectedBooklet,
                                        answersBySubject = editableAnswers,
                                        flaggedQuestions = activeScan.flaggedQuestions,
                                        scannedAt = System.currentTimeMillis(),
                                        scanSource = scanSource
                                    )
                                }

                                OutlinedButton(
                                    onClick = { onResultSaved(buildResult(), false) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 50.dp)
                                ) {
                                    Text("Kaydet & Bitir", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                                Button(
                                    onClick = {
                                        onResultSaved(buildResult(), true)
                                        resetCameraTracking()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .heightIn(min = 50.dp)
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
        }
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
