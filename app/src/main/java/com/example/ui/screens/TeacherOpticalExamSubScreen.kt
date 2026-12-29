package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt
import com.example.data.model.Announcement
import com.example.data.model.ClassRoom
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.DailyQuiz
import com.example.data.model.OpticalExamPreset
import com.example.data.model.OpticalFormPrintMode
import com.example.data.model.OpticalLongitudinalAnalyticsEngine
import com.example.data.model.OpticalStudentScanResult
import com.example.data.model.Student
import com.example.data.repository.OpticalExamPersistenceHelper
import com.example.util.OpticalOmrScannerEngine
import com.example.util.OpticalSheetPdfGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun TeacherOpticalExamSubScreen(
    classRoom: ClassRoom,
    students: List<Student>,
    isDarkTheme: Boolean,
    onBackToHome: () -> Unit,
    onPublishAnnouncement: (Announcement) -> Unit = {},
    onSendToDailyQuiz: (DailyQuiz) -> Unit = {},
    onUpdateParentPhone: (String, String?, String, String?) -> Unit = { _, _, _, _ -> }
) {
    BackHandler { onBackToHome() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val surfaceColor = OpticalDesignTokens.cardSurface(isDarkTheme)
    val borderColor = OpticalDesignTokens.cardBorder(isDarkTheme)
    val navy = OpticalDesignTokens.Navy
    val turquoise = OpticalDesignTokens.Turquoise
    val emerald = OpticalDesignTokens.Emerald
    val amber = OpticalDesignTokens.Amber
    val rose = OpticalDesignTokens.Rose
    val blue = OpticalDesignTokens.Blue
    val slate = OpticalDesignTokens.Slate

    val sortedStudents = remember(students) {
        students.sortedWith(
            compareBy<Student> { it.studentNumber.toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.fullName.lowercase(Locale("tr", "TR")) }
        )
    }

    var exams by remember(classRoom.id) {
        mutableStateOf(OpticalExamPersistenceHelper.loadExamsLocal(context, classRoom.id))
    }
    var selectedExamId by remember(classRoom.id) {
        mutableStateOf(exams.firstOrNull()?.id.orEmpty())
    }
    val activeExam = remember(exams, selectedExamId) {
        exams.firstOrNull { it.id == selectedExamId } ?: exams.firstOrNull()
    }

    val defaultSectionLabel = remember(classRoom.gradeLevel, classRoom.section) {
        "${classRoom.gradeLevel}/${classRoom.section}"
    }

    fun enrichListWithRoster(raw: List<OpticalStudentScanResult>): List<OpticalStudentScanResult> {
        if (sortedStudents.isEmpty() || raw.isEmpty()) return raw
        val byId = LinkedHashMap<String, OpticalStudentScanResult>()
        raw.forEach { item ->
            val enriched = OpticalOmrScannerEngine.enrichResultWithRoster(item, sortedStudents, defaultSectionLabel)
            val prev = byId[enriched.id]
            if (prev == null || enriched.scannedAt >= prev.scannedAt) {
                byId[enriched.id] = enriched
            }
        }
        return byId.values.sortedByDescending { it.scannedAt }
    }

    var results by remember(classRoom.id, activeExam?.id) {
        mutableStateOf(
            activeExam?.let {
                enrichListWithRoster(OpticalExamPersistenceHelper.loadResultsLocal(context, classRoom.id, it.id))
            }.orEmpty()
        )
    }

    // 0 = Sınavlar (mevcut 4 aşamalı iş akışı + Analiz), 1 = Genel Gelişim (sınıf & öğrenci uzunlamasına takip)
    var teacherViewMode by remember(classRoom.id) { mutableIntStateOf(0) }
    var showExamArchiveDialog by remember(classRoom.id) { mutableStateOf(false) }
    var isSyncingAllLongitudinal by remember(classRoom.id) { mutableStateOf(false) }
    var allResultsByExamId by remember(classRoom.id) {
        mutableStateOf(
            OpticalExamPersistenceHelper.loadAllResultsLocalByExamId(context, classRoom.id, exams)
                .mapValues { (_, list) -> enrichListWithRoster(list) }
        )
    }

    var activeTab by remember { mutableIntStateOf(0) } // 0=Form, 1=Anahtar, 2=Oku, 3=Analiz
    var printMode by remember { mutableStateOf(OpticalFormPrintMode.PREFILLED_BUBBLED) }
    var isExportingPdf by remember { mutableStateOf(false) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showFullPreview by remember { mutableStateOf(false) }

    // Diyalog durumları
    var showCreateExamDialog by remember { mutableStateOf(false) }
    var examToEdit by remember { mutableStateOf<OpticalExamDefinition?>(null) }
    var showDeleteExamConfirm by remember { mutableStateOf(false) }
    var showCameraScanner by remember { mutableStateOf(false) }
    var scannerPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var scannerIsAnswerKey by remember { mutableStateOf(false) }
    var manualEntryTarget by remember { mutableStateOf<OpticalStudentScanResult?>(null) }
    var studentResultPendingDelete by remember { mutableStateOf<OpticalStudentScanResult?>(null) }
    var showPasteKeyDialog by remember { mutableStateOf(false) }
    var showClearSubjectKeyConfirm by remember { mutableStateOf(false) }
    var showShareKeyDialog by remember { mutableStateOf(false) }

    // Cevap anahtarı düzenleme durumu
    var keyBooklet by remember(activeExam?.id) { mutableStateOf("A") }
    var keySubjectIdx by remember(activeExam?.id, activeExam?.isContinuousMiniExam) {
        mutableIntStateOf(
            if (activeExam?.isContinuousMiniExam == true && activeExam.subjects.size > 1) -1 else 0
        )
    }

    // Okuma sekmesi filtre & arama
    var scanFilterMode by remember(activeExam?.id) { mutableIntStateOf(0) } // 0=Tümü, 1=Okunan, 2=Bekleyen
    var scanSearchQuery by remember(activeExam?.id) { mutableStateOf("") }
    var showScanSearch by remember(activeExam?.id) { mutableStateOf(false) }

    // İlk açılışta buluttan sınavları çek
    LaunchedEffect(classRoom.id) {
        val remote = OpticalExamPersistenceHelper.fetchExamsIfStale(context, classRoom.id, force = false)
        if (remote.isNotEmpty()) {
            exams = remote
            if (selectedExamId.isBlank() || remote.none { it.id == selectedExamId }) {
                selectedExamId = remote.first().id
            }
        } else if (exams.isEmpty() && !OpticalExamPersistenceHelper.hasSeededDefaultExam(context, classRoom.id)) {
            val defaultPreset = when (classRoom.gradeLevel) {
                1 -> OpticalExamPreset.GRADE_1_FULL
                2 -> OpticalExamPreset.GRADE_2_FULL
                3 -> OpticalExamPreset.GRADE_3_FULL
                else -> OpticalExamPreset.GRADE_4_FULL
            }
            val initial = OpticalExamDefinition.fromPreset(classRoom.id, classRoom, defaultPreset)
            exams = listOf(initial)
            selectedExamId = initial.id
            OpticalExamPersistenceHelper.saveExam(context, classRoom.id, initial)
        }
    }

    LaunchedEffect(classRoom.id, activeExam?.id) {
        val eid = activeExam?.id ?: return@LaunchedEffect
        val fetched = OpticalExamPersistenceHelper.fetchResultsForExamIfStale(context, classRoom.id, eid, force = false)
        val enriched = enrichListWithRoster(fetched)
        results = enriched
        allResultsByExamId = allResultsByExamId + (eid to enriched)
    }

    // Aktif sınavda okuma/düzenleme yapıldıkça uzunlamasına haritayı da canlı tut (0 ek okuma)
    LaunchedEffect(activeExam?.id, results) {
        val eid = activeExam?.id ?: return@LaunchedEffect
        allResultsByExamId = allResultsByExamId + (eid to results)
    }

    // Genel Gelişim sekmesine girildiğinde yerel önbelleği anında yükle, gerekirse tek sorguyla buluttan tamamla
    LaunchedEffect(teacherViewMode, classRoom.id, exams.size) {
        if (teacherViewMode == 1 && exams.isNotEmpty()) {
            val localAll = OpticalExamPersistenceHelper.loadAllResultsLocalByExamId(context, classRoom.id, exams)
                .mapValues { (_, list) -> enrichListWithRoster(list) }
            if (localAll.isNotEmpty()) {
                allResultsByExamId = localAll
            }
            isSyncingAllLongitudinal = true
            val synced = OpticalExamPersistenceHelper.fetchAllClassResultsIfStale(context, classRoom.id, exams, force = false)
                .mapValues { (_, list) -> enrichListWithRoster(list) }
            if (synced.isNotEmpty()) {
                allResultsByExamId = synced
            }
            isSyncingAllLongitudinal = false
        }
    }

    // Sınıf listesi yüklendiğinde okul numarası kayıtlı kağıtların bilgilerini otomatik tamamla
    LaunchedEffect(sortedStudents, activeExam?.id) {
        activeExam?.id ?: return@LaunchedEffect
        if (sortedStudents.isEmpty() || results.isEmpty()) return@LaunchedEffect
        var anyChanged = false
        val enriched = results.map { orig ->
            val next = OpticalOmrScannerEngine.enrichResultWithRoster(orig, sortedStudents, defaultSectionLabel)
            if (next != orig) {
                anyChanged = true
                OpticalExamPersistenceHelper.saveScanResultLocalOnly(
                    context = context,
                    classId = classRoom.id,
                    result = next,
                    replacedOldId = if (next.id != orig.id) orig.id else null
                )
            } else {
                orig
            }
        }
        if (anyChanged) {
            results = enriched.distinctBy { it.id }.sortedByDescending { it.scannedAt }
        }
    }

    // Canlı Optik Form Önizleme Bitmap'i
    LaunchedEffect(
        activeExam?.id,
        activeExam?.updatedAt,
        printMode,
        sortedStudents.firstOrNull()?.id,
        sortedStudents.getOrNull(1)?.id
    ) {
        val ex = activeExam ?: return@LaunchedEffect
        previewBitmap = withContext(Dispatchers.Default) {
            runCatching {
                OpticalSheetPdfGenerator.renderPreviewBitmap(
                    exam = ex,
                    classRoom = classRoom,
                    sampleStudent = sortedStudents.firstOrNull(),
                    printMode = printMode,
                    widthPx = 760,
                    secondSampleStudent = sortedStudents.getOrNull(1)
                )
            }.getOrNull()
        }
    }

    val photoPickerForScan = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scannerPhotoUri = uri
            scannerIsAnswerKey = false
            showCameraScanner = true
        }
    }

    val photoPickerForAnswerKey = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scannerPhotoUri = uri
            scannerIsAnswerKey = true
            showCameraScanner = true
        }
    }

    var pendingExamCloudSaveJob by remember(classRoom.id) { mutableStateOf<Job?>(null) }
    var pendingExamToFlush by remember(classRoom.id) { mutableStateOf<OpticalExamDefinition?>(null) }

    DisposableEffect(classRoom.id) {
        val appCtx = context.applicationContext ?: context
        val cid = classRoom.id
        onDispose {
            pendingExamCloudSaveJob?.cancel()
            val toFlush = pendingExamToFlush
            pendingExamToFlush = null
            if (toFlush != null) {
                CoroutineScope(Dispatchers.IO).launch {
                    OpticalExamPersistenceHelper.saveExam(appCtx, cid, toFlush)
                }
            }
        }
    }

    fun persistExamChange(
        updated: OpticalExamDefinition,
        toastMsg: String? = null,
        debounceCloud: Boolean = false
    ) {
        val stamped = OpticalExamPersistenceHelper.saveExamLocalOnly(context, classRoom.id, updated)
        exams = OpticalLongitudinalAnalyticsEngine.sortExamsNewestFirst(
            listOf(stamped) + exams.filterNot { it.id == stamped.id }
        )
        selectedExamId = stamped.id
        if (!toastMsg.isNullOrBlank()) {
            Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
        }
        pendingExamCloudSaveJob?.cancel()
        if (debounceCloud) {
            pendingExamToFlush = stamped
            pendingExamCloudSaveJob = scope.launch {
                delay(1_500L)
                pendingExamToFlush = null
                OpticalExamPersistenceHelper.saveExam(context, classRoom.id, stamped)
            }
        } else {
            pendingExamToFlush = null
            scope.launch {
                OpticalExamPersistenceHelper.saveExam(context, classRoom.id, stamped)
            }
        }
    }

    fun exportFormPdf(shareOnly: Boolean) {
        val ex = activeExam ?: return
        if (isExportingPdf) return
        isExportingPdf = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    OpticalSheetPdfGenerator.exportOpticalSheetsPdf(
                        context = context,
                        exam = ex,
                        classRoom = classRoom,
                        students = sortedStudents,
                        printMode = printMode,
                        forShareOnly = shareOnly
                    )
                }.getOrNull()
            }
            isExportingPdf = false
            if (res == null) {
                Toast.makeText(context, "Optik form PDF'i oluşturulamadı.", Toast.LENGTH_SHORT).show()
            } else if (shareOnly || !res.savedToDownloads) {
                OpticalSheetPdfGenerator.openSharePdfIntent(context, res.uri, "Optik Form PDF'ini Paylaş / Yazdır")
            } else {
                Toast.makeText(
                    context,
                    "İndirilenler/BIRIZ klasörüne kaydedildi (${res.pageCount} sayfa): ${res.fileName}",
                    Toast.LENGTH_LONG
                ).show()
                OpticalSheetPdfGenerator.openViewPdfIntent(context, res.uri)
            }
        }
    }

    // Aktif sınav hazırlık durumları (kafa karışıklığını ve gözden kaçmayı önleyen canlı özet)
    val allBookletsComplete = activeExam != null && activeExam.bookletLetters.all { activeExam.hasCompleteAnswerKey(it) }
    val primaryBookletFilled = activeExam?.answeredKeyCount(activeExam.bookletLetters.firstOrNull() ?: "A") ?: 0
    val quickReportAvg = remember(activeExam, results) {
        if (activeExam == null || results.isEmpty()) null
        else OpticalExamAnalyticsEngine.evaluateClass(activeExam, results).avgScore100
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        // 0. Üst Mod Seçici: Sınavlar (Tek-sınav 4 aşamalı akış) | Genel Gelişim (Sınıf & Öğrenci Uzunlamasına Takip)
        Surface(
            shape = RoundedCornerShape(13.dp),
            color = OpticalDesignTokens.subtleFill(isDarkTheme),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val activeAccent = if (isDarkTheme) turquoise else navy
                listOf(
                    Triple(0, "Sınavlar (${exams.size})", Icons.Default.FactCheck),
                    Triple(1, "Genel Gelişim", Icons.Default.AutoGraph)
                ).forEach { (idx, label, icon) ->
                    val selected = teacherViewMode == idx
                    Surface(
                        onClick = { teacherViewMode = idx },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) activeAccent else Color.Transparent,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("teacher_optical_mode_$idx")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = label,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        if (teacherViewMode == 1) {
            TeacherOpticalLongitudinalTab(
                classRoom = classRoom,
                examsNewestFirst = exams,
                allResultsByExamId = allResultsByExamId,
                rosterStudents = sortedStudents,
                isSyncingAll = isSyncingAllLongitudinal,
                isDarkTheme = isDarkTheme,
                onRefreshAll = {
                    scope.launch {
                        isSyncingAllLongitudinal = true
                        val remoteExams = OpticalExamPersistenceHelper.fetchExamsIfStale(context, classRoom.id, force = true)
                        if (remoteExams.isNotEmpty()) {
                            exams = remoteExams
                        }
                        val synced = OpticalExamPersistenceHelper.fetchAllClassResultsIfStale(
                            context = context,
                            classId = classRoom.id,
                            exams = exams,
                            force = true
                        ).mapValues { (_, list) -> enrichListWithRoster(list) }
                        allResultsByExamId = synced
                        isSyncingAllLongitudinal = false
                    }
                },
                onOpenExamAnalysis = { clickedExam ->
                    selectedExamId = clickedExam.id
                    activeTab = 3
                    teacherViewMode = 0
                },
                modifier = Modifier.weight(1f)
            )
            return@Column
        }

        // 1. Minimalist Sınav Seçici Şeridi (+ İkon + Tümü Arşivi + En Güncel En Başta Sınav Hapları)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OpticalCompactIconAction(
                icon = Icons.Default.Add,
                contentDescription = "Yeni Sınav",
                onClick = { showCreateExamDialog = true },
                tint = Color.White,
                containerColor = rose,
                visualSizeDp = 32,
                modifier = Modifier.testTag("optical_new_exam_button")
            )

            if (exams.size >= 4) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { showExamArchiveDialog = true }
                        .testTag("btn_teacher_exam_archive")
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = OpticalDesignTokens.subtleFill(isDarkTheme),
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.History,
                                contentDescription = "Tüm Sınavları Listele",
                                tint = if (isDarkTheme) turquoise else navy,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Tümü (${exams.size})",
                                color = if (isDarkTheme) turquoise else navy,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 11.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            exams.forEach { ex ->
                val sel = ex.id == activeExam?.id
                val keyReady = ex.bookletLetters.all { ex.hasCompleteAnswerKey(it) }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { selectedExamId = ex.id }
                        .testTag("optical_exam_chip_${ex.id}")
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (sel) {
                            if (isDarkTheme) turquoise else navy
                        } else surfaceColor,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (sel) Color.Transparent else borderColor
                        ),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            ex.isPublishedToParents -> Color(0xFF34D399)
                                            ex.isTestPreviewActive -> Color(0xFFFBBF24)
                                            keyReady -> if (sel) Color(0xFF6EE7B7) else emerald
                                            else -> amber
                                        }
                                    )
                            )
                            Text(
                                text = ex.title,
                                color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // 2. Tek Satır Sakin Sınav Meta Şeridi (Koyu hantal kutu yerine nefes alan başlık altı)
        if (activeExam != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = buildString {
                        append("${activeExam.totalQuestions} Soru")
                        append(" • ${results.size}/${sortedStudents.size.coerceAtLeast(results.size)} Okunan")
                        if (quickReportAvg != null) {
                            append(" • Ort. ${OpticalExamAnalyticsEngine.formatDecimalTr(quickReportAvg, 1)}")
                        }
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (activeExam.isPublishedToParents) {
                        Text(
                            text = "Yayında",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = emerald
                        )
                    } else if (activeExam.isTestPreviewActive) {
                        Text(
                            text = "Test (${activeExam.previewStudentIds.size})",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = amber
                        )
                    } else if (!allBookletsComplete) {
                        Text(
                            text = "Anahtar $primaryBookletFilled/${activeExam.totalQuestions}",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = amber
                        )
                    }
                    Text(
                        text = activeExam.gradeBadge,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 3. 4 Aşamalı Rehberli İş Akışı Sekme Çubuğu
        OpticalWorkflowTabBar(
            steps = listOf(
                OpticalWorkflowStepItem(
                    index = 0,
                    label = "Form",
                    icon = Icons.Default.Description,
                    isComplete = activeExam != null
                ),
                OpticalWorkflowStepItem(
                    index = 1,
                    label = "Anahtar",
                    icon = Icons.Default.VpnKey,
                    isComplete = allBookletsComplete,
                    needsAttention = activeExam != null && !allBookletsComplete
                ),
                OpticalWorkflowStepItem(
                    index = 2,
                    label = "Oku",
                    icon = Icons.Default.DocumentScanner,
                    badgeText = if (results.isNotEmpty()) "${results.size}" else null
                ),
                OpticalWorkflowStepItem(
                    index = 3,
                    label = "Analiz",
                    icon = Icons.Default.Analytics,
                    isComplete = results.isNotEmpty()
                )
            ),
            activeIndex = activeTab,
            isDark = isDarkTheme,
            onSelect = { activeTab = it }
        )

        if (activeExam == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                OpticalStudioCard(
                    isDark = isDarkTheme,
                    modifier = Modifier.widthIn(max = 420.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(turquoise.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Description, contentDescription = null, tint = turquoise, modifier = Modifier.size(30.dp))
                        }
                        Text("Henüz Optik Sınav Oluşturulmadı", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        Text(
                            text = "İlk optik sınavınızı oluşturup PDF formları yazdırın, cevap anahtarını girin ve kamerayla saniyeler içinde okuyun.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = { showCreateExamDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = if (isDarkTheme) turquoise else navy),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("İlk Optik Sınavını Oluştur", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
            return@Column
        }

        // 4. Sekme İçerikleri
        when (activeTab) {
            // =================================================================
            // SEKME 0: 1. FORM — SINAV ÖZELLİKLERİ, PDF ÇIKTI & CANLI ÖNİZLEME
            // =================================================================
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Kart 1: Minimalist Sınav Yapısı (İkon-Öncelikli Düzenle/Sil)
                    item(key = "exam_header_card") {
                        Surface(
                            color = surfaceColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, borderColor),
                            shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = activeExam.title,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 14.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${activeExam.totalQuestions} Soru • ${activeExam.choiceCount} Şık • ${activeExam.bookletLetters.joinToString("/")} • ${activeExam.layoutType.shortBadge}",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    OpticalCompactIconAction(
                                        icon = Icons.Default.Edit,
                                        contentDescription = "Sınavı Düzenle",
                                        onClick = { examToEdit = activeExam },
                                        tint = MaterialTheme.colorScheme.primary,
                                        containerColor = OpticalDesignTokens.subtleFill(isDarkTheme),
                                        modifier = Modifier.testTag("optical_edit_exam_button")
                                    )
                                    OpticalCompactIconAction(
                                        icon = Icons.Default.Delete,
                                        contentDescription = "Sınavı Sil",
                                        onClick = { showDeleteExamConfirm = true },
                                        tint = MaterialTheme.colorScheme.error,
                                        containerColor = MaterialTheme.colorScheme.error.copy(alpha = if (isDarkTheme) 0.14f else 0.07f),
                                        modifier = Modifier.testTag("optical_delete_exam_button")
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(end = 8.dp)
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    activeExam.subjects.forEach { subj ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = OpticalDesignTokens.subtleFill(isDarkTheme)
                                        ) {
                                            Text(
                                                text = "${subj.name} ${subj.questionCount}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Kart 2: Optik Form PDF (Gereksiz açıklamasız, tek satır mod seçici + İndir + Paylaş ikonu)
                    item(key = "print_mode_card") {
                        val a4Count = activeExam.requiredA4PageCount(sortedStudents.size, printMode)
                        Surface(
                            color = surfaceColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, borderColor),
                            shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Optik Form PDF",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.5.sp
                                    )
                                    OpticalStatusPill(text = "$a4Count A4", accent = rose, filled = false)
                                }

                                // Tek satır zarif 3'lü segment
                                Surface(
                                    shape = RoundedCornerShape(11.dp),
                                    color = OpticalDesignTokens.subtleFill(isDarkTheme),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        OpticalFormPrintMode.entries.forEach { mode ->
                                            val selected = printMode == mode
                                            val shortLabel = when (mode) {
                                                OpticalFormPrintMode.BLANK -> "Boş"
                                                OpticalFormPrintMode.PREFILLED_BUBBLED -> "Kodlu"
                                                OpticalFormPrintMode.PREFILLED_TEXT_ONLY -> "Yazılı"
                                            }
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(9.dp))
                                                    .clickable { printMode = mode }
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = if (selected) {
                                                        if (isDarkTheme) turquoise else navy
                                                    } else Color.Transparent,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(34.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = shortLabel,
                                                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
                                                            fontSize = 12.sp,
                                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = { exportFormPdf(shareOnly = false) },
                                        enabled = !isExportingPdf,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = if (isDarkTheme) turquoise else navy),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("optical_download_pdf_button")
                                    ) {
                                        if (isExportingPdf) {
                                            CircularProgressIndicator(strokeWidth = 2.dp, color = Color.White, modifier = Modifier.size(17.dp))
                                        } else {
                                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("PDF İndir", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                        }
                                    }
                                    OpticalCompactIconAction(
                                        icon = Icons.Default.Share,
                                        contentDescription = "Paylaş veya Yazdır",
                                        onClick = { exportFormPdf(shareOnly = true) },
                                        enabled = !isExportingPdf,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        containerColor = OpticalDesignTokens.subtleFill(isDarkTheme),
                                        borderColor = borderColor,
                                        visualSizeDp = 42,
                                        modifier = Modifier.testTag("optical_share_pdf_button")
                                    )
                                }
                            }
                        }
                    }

                    // Kart 3: Sade Önizleme (Açıklamasız, sağda büyütme ikonu)
                    item(key = "live_form_preview") {
                        Surface(
                            color = surfaceColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, borderColor),
                            shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Önizleme",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.5.sp
                                    )
                                    OpticalCompactIconAction(
                                        icon = Icons.Default.Fullscreen,
                                        contentDescription = "Tam Ekran Önizleme",
                                        onClick = { if (previewBitmap != null) showFullPreview = true },
                                        enabled = previewBitmap != null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        containerColor = OpticalDesignTokens.subtleFill(isDarkTheme)
                                    )
                                }
                                Surface(
                                    onClick = { if (previewBitmap != null) showFullPreview = true },
                                    shape = RoundedCornerShape(12.dp),
                                    color = OpticalDesignTokens.subtleFill(isDarkTheme),
                                    border = BorderStroke(1.dp, borderColor),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(end = 8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        previewBitmap?.let { bmp ->
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                shadowElevation = 2.dp,
                                                border = BorderStroke(0.5.dp, Color.Black.copy(alpha = 0.12f))
                                            ) {
                                                Image(
                                                    bitmap = bmp.asImageBitmap(),
                                                    contentDescription = "Optik Cevap Formu Önizlemesi",
                                                    contentScale = ContentScale.FillWidth,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(bmp.width.toFloat() / bmp.height.toFloat())
                                                )
                                            }
                                        } ?: Box(
                                            modifier = Modifier.fillMaxWidth().height(180.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            CircularProgressIndicator()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =================================================================
            // SEKME 1: 2. ANAHTAR — KİTAPÇIK SEÇİMİ, KAMERA/FOTOĞRAF & SORU IZGARASI
            // =================================================================
            1 -> {
                val safeBooklet = if (keyBooklet in activeExam.bookletLetters) keyBooklet else activeExam.bookletLetters.first()
                val isContinuousMulti = activeExam.isContinuousMiniExam && activeExam.subjects.size > 1
                val showAllContinuous = isContinuousMulti && keySubjectIdx == -1
                val safeSubjIdx = keySubjectIdx.coerceIn(0, activeExam.subjects.lastIndex)
                val curSubj = activeExam.subjects[safeSubjIdx]
                val curKeyList = activeExam.answerKeyFor(safeBooklet, curSubj.id)
                val answeredCount = activeExam.answeredKeyCount(safeBooklet)
                val totalQ = activeExam.totalQuestions.coerceAtLeast(1)
                val missingTotal = (activeExam.totalQuestions - answeredCount).coerceAtLeast(0)
                val progressFraction = (answeredCount.toFloat() / totalQ.toFloat()).coerceIn(0f, 1f)
                val hasCurSubjectAnswers = if (showAllContinuous) answeredCount > 0 else curKeyList.any { it.isNotBlank() }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item(key = "key_controls") {
                        val hasAnyExamKeyAnswers = activeExam.bookletLetters.any { activeExam.answeredKeyCount(it) > 0 }
                        Surface(
                            color = surfaceColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, borderColor),
                            shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Tek satır: Kitapçıklar (sol) + İkon-only araç çubuğu (sağ)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .weight(1f)
                                            .horizontalScroll(rememberScrollState())
                                    ) {
                                        activeExam.bookletLetters.forEach { b ->
                                            val sel = b == safeBooklet
                                            val bDone = activeExam.answeredKeyCount(b) == activeExam.totalQuestions && activeExam.totalQuestions > 0
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .size(48.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { keyBooklet = b }
                                                    .testTag("optical_key_booklet_$b")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Surface(
                                                        shape = RoundedCornerShape(9.dp),
                                                        color = if (sel) {
                                                            if (isDarkTheme) turquoise else navy
                                                        } else OpticalDesignTokens.subtleFill(isDarkTheme),
                                                        border = BorderStroke(
                                                            1.dp,
                                                            if (sel) Color.Transparent else if (bDone) emerald else borderColor
                                                        ),
                                                        modifier = Modifier.size(34.dp)
                                                    ) {
                                                        Box(contentAlignment = Alignment.Center) {
                                                            Text(
                                                                text = b,
                                                                color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                                                fontWeight = FontWeight.Black,
                                                                fontSize = 13.5.sp
                                                            )
                                                        }
                                                    }
                                                    if (bDone) {
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.TopEnd)
                                                                .size(8.dp)
                                                                .clip(CircleShape)
                                                                .background(emerald)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (activeExam.bookletCount < 4) {
                                            val nextCount = (activeExam.bookletCount + 1).coerceAtMost(4)
                                            val nextLetter = listOf("A", "B", "C", "D")[nextCount - 1]
                                            OpticalCompactIconAction(
                                                icon = Icons.Default.Add,
                                                contentDescription = "$nextLetter Kitapçığı Ekle",
                                                onClick = {
                                                    keyBooklet = nextLetter
                                                    persistExamChange(
                                                        activeExam.copy(bookletCount = nextCount),
                                                        "$nextLetter kitapçığı eklendi!"
                                                    )
                                                },
                                                tint = MaterialTheme.colorScheme.primary,
                                                containerColor = OpticalDesignTokens.subtleFill(isDarkTheme),
                                                borderColor = borderColor,
                                                visualSizeDp = 34,
                                                modifier = Modifier.testTag("optical_add_booklet_b_button")
                                            )
                                        }
                                        if (safeBooklet != "A" && activeExam.answeredKeyCount("A") > 0) {
                                            OpticalCompactIconAction(
                                                icon = Icons.Default.ContentCopy,
                                                contentDescription = "A kitapçığını $safeBooklet kitapçığına kopyala",
                                                onClick = {
                                                    val sourceMap = activeExam.answerKeysByBooklet["A"].orEmpty()
                                                        .mapValues { it.value.toList() }
                                                    val allMap = activeExam.answerKeysByBooklet.toMutableMap()
                                                    allMap[safeBooklet] = sourceMap
                                                    persistExamChange(
                                                        activeExam.copy(answerKeysByBooklet = allMap),
                                                        "A kitapçığı $safeBooklet kitapçığına kopyalandı!"
                                                    )
                                                },
                                                tint = blue,
                                                containerColor = blue.copy(alpha = 0.12f),
                                                visualSizeDp = 34
                                            )
                                        }
                                    }

                                    // İkon-only hızlı aksiyonlar (Kamera • Galeri • Yapıştır • Paylaş • Temizle)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        OpticalCompactIconAction(
                                            icon = Icons.Default.CameraAlt,
                                            contentDescription = "Anahtarı Kamerayla Oku",
                                            onClick = {
                                                scannerPhotoUri = null
                                                scannerIsAnswerKey = true
                                                showCameraScanner = true
                                            },
                                            tint = Color.White,
                                            containerColor = emerald,
                                            visualSizeDp = 34,
                                            modifier = Modifier.testTag("optical_key_camera_scan_button")
                                        )
                                        OpticalCompactIconAction(
                                            icon = Icons.Default.PhotoLibrary,
                                            contentDescription = "Anahtarı Fotoğraftan Oku",
                                            onClick = {
                                                photoPickerForAnswerKey.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            tint = blue,
                                            containerColor = OpticalDesignTokens.subtleFill(isDarkTheme),
                                            visualSizeDp = 34,
                                            modifier = Modifier.testTag("optical_key_photo_scan_button")
                                        )
                                        OpticalCompactIconAction(
                                            icon = Icons.Default.ContentPaste,
                                            contentDescription = "Cevap Anahtarı Yapıştır",
                                            onClick = { showPasteKeyDialog = true },
                                            tint = turquoise,
                                            containerColor = OpticalDesignTokens.subtleFill(isDarkTheme),
                                            visualSizeDp = 34,
                                            modifier = Modifier.testTag("optical_key_paste_button")
                                        )
                                        OpticalCompactIconAction(
                                            icon = Icons.Default.Share,
                                            contentDescription = "Cevap Anahtarını Paylaş",
                                            onClick = {
                                                if (hasAnyExamKeyAnswers) {
                                                    showShareKeyDialog = true
                                                } else {
                                                    Toast.makeText(
                                                        context,
                                                        "Paylaşmak için önce en az 1 cevap işaretleyin.",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            },
                                            tint = if (hasAnyExamKeyAnswers) {
                                                if (isDarkTheme) turquoise else navy
                                            } else MaterialTheme.colorScheme.onSurfaceVariant,
                                            containerColor = OpticalDesignTokens.subtleFill(isDarkTheme),
                                            visualSizeDp = 34,
                                            modifier = Modifier.testTag("optical_key_share_button")
                                        )
                                        OpticalCompactIconAction(
                                            icon = Icons.Default.Delete,
                                            contentDescription = "Bu Dersin Anahtarını Temizle",
                                            onClick = { if (hasCurSubjectAnswers) showClearSubjectKeyConfirm = true },
                                            enabled = hasCurSubjectAnswers,
                                            tint = MaterialTheme.colorScheme.error,
                                            containerColor = MaterialTheme.colorScheme.error.copy(alpha = if (isDarkTheme) 0.14f else 0.07f),
                                            visualSizeDp = 34
                                        )
                                    }
                                }

                                // İnce ilerleme çizgisi
                                LinearProgressIndicator(
                                    progress = { progressFraction },
                                    color = if (missingTotal == 0) emerald else amber,
                                    trackColor = OpticalDesignTokens.subtleFill(isDarkTheme),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                )

                                // Sade ders hapları (sıralı mini sınavda Tümü 1-N seçeneğiyle)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isContinuousMulti) {
                                        val allSel = showAllContinuous
                                        val allDone = missingTotal == 0 && activeExam.totalQuestions > 0
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { keySubjectIdx = -1 }
                                                .testTag("optical_key_subject_all_continuous")
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (allSel) {
                                                    if (isDarkTheme) turquoise else navy
                                                } else OpticalDesignTokens.subtleFill(isDarkTheme),
                                                border = BorderStroke(
                                                    1.dp,
                                                    when {
                                                        allSel -> Color.Transparent
                                                        allDone -> emerald.copy(alpha = 0.45f)
                                                        else -> borderColor
                                                    }
                                                ),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                    modifier = Modifier.padding(horizontal = 10.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (allDone) {
                                                                    if (allSel) Color(0xFF6EE7B7) else emerald
                                                                } else {
                                                                    if (allSel) Color(0xFFFDE68A) else amber
                                                                }
                                                            )
                                                    )
                                                    Text(
                                                        text = "Tümü (1-${activeExam.totalQuestions})",
                                                        color = if (allSel) Color.White else MaterialTheme.colorScheme.onSurface,
                                                        fontWeight = if (allSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                        fontSize = 11.5.sp,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    activeExam.subjects.forEachIndexed { idx, s ->
                                        val sel = !showAllContinuous && idx == safeSubjIdx
                                        val sFilled = activeExam.answerKeyFor(safeBooklet, s.id).count { it.isNotBlank() }
                                        val sDone = sFilled == s.questionCount
                                        val rangeTag = if (isContinuousMulti) " (${activeExam.subjectQuestionRangeLabel(s.id)})" else ""
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { keySubjectIdx = idx }
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(9.dp),
                                                color = when {
                                                    sel -> if (isDarkTheme) turquoise else navy
                                                    else -> OpticalDesignTokens.subtleFill(isDarkTheme)
                                                },
                                                border = BorderStroke(
                                                    1.dp,
                                                    when {
                                                        sel -> Color.Transparent
                                                        sDone -> emerald.copy(alpha = 0.45f)
                                                        else -> borderColor
                                                    }
                                                ),
                                                modifier = Modifier.height(32.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                    modifier = Modifier.padding(horizontal = 10.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (sDone) {
                                                                    if (sel) Color(0xFF6EE7B7) else emerald
                                                                } else {
                                                                    if (sel) Color(0xFFFDE68A) else amber
                                                                }
                                                            )
                                                    )
                                                    Text(
                                                        text = if (sDone) "${s.name}$rangeTag" else "${s.name}$rangeTag $sFilled/${s.questionCount}",
                                                        color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                                        fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                        fontSize = 11.5.sp,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Ferah, yüksek yoğunluklu soru satırları ("1. Soru" / "Cevap: C" tekrarı yok)
                    val targetSubjects = if (showAllContinuous) activeExam.subjects else listOf(curSubj)
                    targetSubjects.forEach { targetSubj ->
                        val subjKeyList = activeExam.answerKeyFor(safeBooklet, targetSubj.id)
                        if (showAllContinuous) {
                            item(key = "k_hdr_${safeBooklet}_${targetSubj.id}") {
                                val sFilled = subjKeyList.count { it.isNotBlank() }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${targetSubj.name} (${activeExam.subjectQuestionRangeLabel(targetSubj.id)})",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp,
                                        color = if (isDarkTheme) turquoise else navy
                                    )
                                    Text(
                                        text = "$sFilled / ${targetSubj.questionCount}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = if (sFilled == targetSubj.questionCount) emerald else amber
                                    )
                                }
                            }
                        }
                        items(targetSubj.questionCount, key = { "k_${safeBooklet}_${targetSubj.id}_$it" }) { qIdx ->
                            val currentAns = subjKeyList.getOrElse(qIdx) { "" }
                            val hasAns = currentAns.isNotBlank()
                            val displayQNo = activeExam.displayQuestionNumber(targetSubj.id, qIdx)
                            Surface(
                                color = surfaceColor,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (hasAns) emerald.copy(alpha = 0.30f) else borderColor
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background((if (hasAns) emerald else amber).copy(alpha = 0.13f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = String.format(Locale.US, "%02d", displayQNo),
                                            fontWeight = FontWeight.Black,
                                            fontSize = 12.sp,
                                            color = if (hasAns) emerald else amber
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        activeExam.choiceLetters.forEach { letter ->
                                            val sel = currentAns == letter
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .size(48.dp)
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        val nextList = subjKeyList.toMutableList()
                                                        while (nextList.size < targetSubj.questionCount) nextList.add("")
                                                        nextList[qIdx] = if (sel) "" else letter
                                                        val bMap = activeExam.answerKeysByBooklet[safeBooklet].orEmpty().toMutableMap()
                                                        bMap[targetSubj.id] = nextList
                                                        val allMap = activeExam.answerKeysByBooklet.toMutableMap()
                                                        allMap[safeBooklet] = bMap
                                                        persistExamChange(
                                                            updated = activeExam.copy(answerKeysByBooklet = allMap),
                                                            debounceCloud = true
                                                        )
                                                    }
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (sel) emerald else OpticalDesignTokens.subtleFill(isDarkTheme),
                                                    border = if (sel) null else BorderStroke(1.dp, borderColor),
                                                    modifier = Modifier.size(38.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = letter,
                                                            color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                                            fontWeight = if (sel) FontWeight.Black else FontWeight.SemiBold,
                                                            fontSize = 13.5.sp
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

            // =================================================================
            // SEKME 2: 3. OKU — KOMUTA KARTI, İLERLEME, ARAMA & SINIF LİSTESİ
            // =================================================================
            2 -> {
                val resultsByStudentId = remember(results) {
                    results.filter { it.studentId.isNotBlank() }.associateBy { it.studentId }
                }
                val externalResults = remember(results, sortedStudents) {
                    val classIds = sortedStudents.map { it.id }.toSet()
                    results.filter { it.studentId.isBlank() || it.studentId !in classIds }
                }
                val scannedClassCount = resultsByStudentId.size
                val pendingClassCount = (sortedStudents.size - scannedClassCount).coerceAtLeast(0)
                val scanProgress = if (sortedStudents.isNotEmpty()) {
                    (scannedClassCount.toFloat() / sortedStudents.size.toFloat()).coerceIn(0f, 1f)
                } else 0f

                val filteredStudents = remember(sortedStudents, resultsByStudentId, scanFilterMode, scanSearchQuery) {
                    val q = scanSearchQuery.trim().lowercase(Locale("tr", "TR"))
                    sortedStudents.filter { st ->
                        val isScanned = resultsByStudentId.containsKey(st.id)
                        val passFilter = when (scanFilterMode) {
                            1 -> isScanned
                            2 -> !isScanned
                            else -> true
                        }
                        val passSearch = q.isEmpty() ||
                            st.fullName.lowercase(Locale("tr", "TR")).contains(q) ||
                            st.studentNumber.lowercase(Locale.US).contains(q)
                        passFilter && passSearch
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Tek satır eksik anahtar uyarısı
                    val missingBooklets = activeExam.bookletLetters.filter { !activeExam.hasCompleteAnswerKey(it) }
                    if (missingBooklets.isNotEmpty()) {
                        item(key = "scan_missing_key_banner") {
                            Surface(
                                onClick = { activeTab = 1 },
                                color = amber.copy(alpha = if (isDarkTheme) 0.14f else 0.09f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, amber.copy(alpha = 0.40f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = amber, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = "${missingBooklets.joinToString(", ")} cevap anahtarı eksik",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "Tamamla →",
                                        color = amber,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                        }
                    }

                    // Sade Okuma Kontrol Kartı: Tara + 3 ikon aksiyonu + ince ilerleme + filtre
                    item(key = "scan_hero") {
                        Surface(
                            color = surfaceColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, borderColor),
                            shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Birincil Aksiyon: Kamera ile Tara
                                    Surface(
                                        onClick = {
                                            scannerPhotoUri = null
                                            scannerIsAnswerKey = false
                                            showCameraScanner = true
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.Transparent,
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("optical_open_camera_button")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(OpticalDesignTokens.scanActionGradient(isDarkTheme))
                                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                        ) {
                                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Form Tara", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, maxLines = 1)
                                        }
                                    }

                                    // İkincil İkon Aksiyonlar: Galeri • Manuel Giriş • Arama
                                    OpticalCompactIconAction(
                                        icon = Icons.Default.PhotoLibrary,
                                        contentDescription = "Fotoğraftan Oku",
                                        onClick = {
                                            photoPickerForScan.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        tint = blue,
                                        containerColor = OpticalDesignTokens.subtleFill(isDarkTheme),
                                        borderColor = borderColor,
                                        visualSizeDp = 40,
                                        modifier = Modifier.testTag("optical_pick_photo_button")
                                    )
                                    OpticalCompactIconAction(
                                        icon = Icons.Default.Edit,
                                        contentDescription = "Manuel Form Girişi",
                                        onClick = {
                                            manualEntryTarget = OpticalStudentScanResult(
                                                id = "${activeExam.id}_ext_${System.currentTimeMillis()}",
                                                examId = activeExam.id,
                                                classId = classRoom.id,
                                                studentId = "",
                                                studentName = "",
                                                studentNumber = "",
                                                gradeSectionLabel = defaultSectionLabel,
                                                booklet = activeExam.bookletLetters.firstOrNull() ?: "A",
                                                answersBySubject = activeExam.subjects.associate { it.id to List(it.questionCount) { "" } },
                                                scanSource = "manual"
                                            )
                                        },
                                        tint = turquoise,
                                        containerColor = OpticalDesignTokens.subtleFill(isDarkTheme),
                                        borderColor = borderColor,
                                        visualSizeDp = 40
                                    )
                                    OpticalCompactIconAction(
                                        icon = if (showScanSearch) Icons.Default.Close else Icons.Default.Search,
                                        contentDescription = if (showScanSearch) "Aramayı Kapat" else "Öğrenci Ara",
                                        onClick = {
                                            if (showScanSearch) {
                                                scanSearchQuery = ""
                                                showScanSearch = false
                                            } else {
                                                showScanSearch = true
                                            }
                                        },
                                        tint = if (showScanSearch || scanSearchQuery.isNotBlank()) {
                                            if (isDarkTheme) turquoise else navy
                                        } else MaterialTheme.colorScheme.onSurfaceVariant,
                                        containerColor = if (showScanSearch || scanSearchQuery.isNotBlank()) {
                                            (if (isDarkTheme) turquoise else navy).copy(alpha = 0.14f)
                                        } else OpticalDesignTokens.subtleFill(isDarkTheme),
                                        borderColor = borderColor,
                                        visualSizeDp = 40
                                    )
                                }

                                // İnce ilerleme şeridi
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "$scannedClassCount / ${sortedStudents.size}" +
                                                if (externalResults.isNotEmpty()) " (+${externalResults.size})" else "",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = emerald
                                        )
                                        Text(
                                            text = "%${(scanProgress * 100).toInt()}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { scanProgress },
                                        color = emerald,
                                        trackColor = OpticalDesignTokens.subtleFill(isDarkTheme),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                    )
                                }

                                // Sade 3'lü segment filtre
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = OpticalDesignTokens.subtleFill(isDarkTheme),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(3.dp),
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        listOf(
                                            0 to "Tümü (${sortedStudents.size})",
                                            1 to "Okunan ($scannedClassCount)",
                                            2 to "Bekleyen ($pendingClassCount)"
                                        ).forEach { (fIdx, fLbl) ->
                                            val sel = scanFilterMode == fIdx
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { scanFilterMode = fIdx }
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = if (sel) {
                                                        if (isDarkTheme) turquoise else navy
                                                    } else Color.Transparent,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(32.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                                        Text(
                                                            text = fLbl,
                                                            color = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.Medium,
                                                            fontSize = 11.sp,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (showScanSearch) {
                                    OutlinedTextField(
                                        value = scanSearchQuery,
                                        onValueChange = { scanSearchQuery = it },
                                        placeholder = { Text("Ad veya okul no...", fontSize = 12.sp) },
                                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        trailingIcon = if (scanSearchQuery.isNotEmpty()) {
                                            {
                                                IconButton(onClick = { scanSearchQuery = "" }) {
                                                    Icon(Icons.Default.Close, contentDescription = "Temizle", modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        } else null,
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }

                    items(filteredStudents, key = { "scan_st_${it.id}" }) { st ->
                        val existing = resultsByStudentId[st.id]
                        val eval = existing?.let { OpticalExamAnalyticsEngine.evaluateStudent(activeExam, it) }
                        Surface(
                            onClick = {
                                manualEntryTarget = existing ?: OpticalStudentScanResult(
                                    id = "${activeExam.id}_${st.id}",
                                    examId = activeExam.id,
                                    classId = classRoom.id,
                                    studentId = st.id,
                                    studentName = st.fullName,
                                    studentNumber = st.studentNumber,
                                    gradeSectionLabel = defaultSectionLabel,
                                    booklet = activeExam.bookletLetters.firstOrNull() ?: "A",
                                    answersBySubject = activeExam.subjects.associate { it.id to List(it.questionCount) { "" } },
                                    scanSource = "manual"
                                )
                            },
                            color = surfaceColor,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (existing != null) emerald.copy(alpha = 0.35f) else borderColor),
                            shadowElevation = if (isDarkTheme) 0.dp else 0.5.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 58.dp)
                                    .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background((if (existing != null) emerald else slate).copy(alpha = 0.13f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (existing != null) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = emerald, modifier = Modifier.size(19.dp))
                                    } else {
                                        Text(
                                            text = st.studentNumber.ifBlank { st.fullName.take(1) },
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = st.fullName,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (eval != null && existing != null) {
                                        Text(
                                            text = "${st.studentNumber.ifBlank { "-" }} • ${existing.booklet} • ${eval.totalCorrect}D ${eval.totalWrong}Y ${eval.totalBlank}B",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (eval != null && existing != null) {
                                    Text(
                                        text = OpticalExamAnalyticsEngine.formatDecimalTr(eval.score100, 1),
                                        color = emerald,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 15.sp,
                                        modifier = Modifier.padding(end = 2.dp)
                                    )
                                    IconButton(
                                        onClick = { studentResultPendingDelete = existing },
                                        modifier = Modifier.testTag("optical_scan_delete_student_${st.id}")
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "${st.fullName} sonucunu sil",
                                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        Icons.Default.Edit,
                                        contentDescription = "Elle gir",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .padding(end = 10.dp)
                                            .size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (externalResults.isNotEmpty()) {
                        item(key = "external_results_header") {
                            Text(
                                text = "Diğer Şube / Harici Okunan Kağıtlar (${externalResults.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                            )
                        }
                        items(externalResults, key = { "scan_ext_${it.id}" }) { ext ->
                            val eval = OpticalExamAnalyticsEngine.evaluateStudent(activeExam, ext)
                            Surface(
                                onClick = { manualEntryTarget = ext },
                                color = surfaceColor,
                                shape = RoundedCornerShape(15.dp),
                                border = BorderStroke(1.dp, blue.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 60.dp)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(blue.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = ext.studentNumber.ifBlank { "?" },
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 11.sp,
                                            color = blue
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ext.studentName, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = "No: ${ext.studentNumber.ifBlank { "-" }} • ${ext.gradeSectionLabel} • ${eval.totalCorrect}D ${eval.totalWrong}Y • ${OpticalExamAnalyticsEngine.formatDecimalTr(eval.score100, 1)} Puan",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = emerald,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    Icon(Icons.Default.Edit, contentDescription = "Düzenle", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    IconButton(
                                        onClick = { studentResultPendingDelete = ext },
                                        modifier = Modifier.testTag("optical_scan_delete_ext_${ext.id}")
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "${ext.studentName} sonucunu sil",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =================================================================
            // SEKME 3: 4. ANALİZ — KAPSAMLI DEĞERLENDİRME & PDF RAPORLAR
            // =================================================================
            else -> {
                OpticalEvaluationTab(
                    classRoom = classRoom,
                    exam = activeExam,
                    results = results,
                    students = sortedStudents,
                    onEditResult = { manualEntryTarget = it },
                    onDeleteResult = { target -> studentResultPendingDelete = target },
                    onExamUpdated = { updatedExam ->
                        exams = OpticalLongitudinalAnalyticsEngine.sortExamsNewestFirst(
                            listOf(updatedExam) + exams.filterNot { it.id == updatedExam.id }
                        )
                    },
                    onPublishAnnouncement = onPublishAnnouncement,
                    onSendToDailyQuiz = onSendToDailyQuiz,
                    onUpdateParentPhone = onUpdateParentPhone,
                    isDarkTheme = isDarkTheme,
                    onGoToScan = { activeTab = 2 },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    // --- DİYALOGLAR ---

    if (showExamArchiveDialog) {
        OpticalExamArchiveDialog(
            title = "Tüm Optik Sınavlar",
            examsNewestFirst = exams,
            selectedExamId = activeExam?.id.orEmpty(),
            isDarkTheme = isDarkTheme,
            showPublishFilter = true,
            badgeProvider = { ex ->
                val localRes = allResultsByExamId[ex.id].orEmpty()
                val participantCnt = localRes.size.takeIf { it > 0 } ?: (ex.publishedClassStats?.participantCount ?: 0)
                val avg = when {
                    localRes.isNotEmpty() -> OpticalExamAnalyticsEngine.evaluateClass(ex, localRes).avgScore100
                    (ex.publishedClassStats?.participantCount ?: 0) > 0 -> ex.publishedClassStats?.avgScore100
                    else -> null
                }
                when {
                    avg != null -> OpticalArchiveExamBadge(
                        primaryText = "Ort. ${OpticalExamAnalyticsEngine.formatDecimalTr(avg, 1)}",
                        secondaryText = "$participantCnt Öğr. • ${if (ex.isPublishedToParents) "Yayında" else "Taslak"}",
                        accentColor = if (ex.isPublishedToParents) emerald else blue
                    )
                    ex.isPublishedToParents -> OpticalArchiveExamBadge(
                        primaryText = "Yayında",
                        secondaryText = ex.gradeBadge,
                        accentColor = emerald
                    )
                    else -> OpticalArchiveExamBadge(
                        primaryText = "Taslak",
                        secondaryText = "0 Okunan",
                        accentColor = amber
                    )
                }
            },
            onSelectExam = { picked ->
                selectedExamId = picked.id
            },
            onDismiss = { showExamArchiveDialog = false }
        )
    }

    if (showCreateExamDialog || examToEdit != null) {
        OpticalExamEditorDialog(
            classRoom = classRoom,
            initialExam = examToEdit,
            isDarkTheme = isDarkTheme,
            onDismiss = {
                showCreateExamDialog = false
                examToEdit = null
            },
            onSave = { saved ->
                showCreateExamDialog = false
                examToEdit = null
                persistExamChange(saved, "Optik sınav kaydedildi!")
            },
            onDeleteExam = { target ->
                showCreateExamDialog = false
                examToEdit = null
                selectedExamId = target.id
                showDeleteExamConfirm = true
            }
        )
    }

    if (showCameraScanner && activeExam != null) {
        OpticalCameraScannerDialog(
            classRoom = classRoom,
            exam = activeExam,
            students = sortedStudents,
            initialPhotoUri = scannerPhotoUri,
            isAnswerKeyMode = scannerIsAnswerKey,
            targetAnswerKeyBooklet = keyBooklet,
            onDismiss = {
                showCameraScanner = false
                scannerPhotoUri = null
            },
            onResultSaved = { rawScanResult, continueScanning ->
                val enriched = OpticalOmrScannerEngine.enrichResultWithRoster(
                    result = rawScanResult,
                    students = sortedStudents,
                    defaultGradeSection = defaultSectionLabel
                )
                val replacedId = if (enriched.id != rawScanResult.id) rawScanResult.id else null
                val stamped = OpticalExamPersistenceHelper.saveScanResultLocalOnly(
                    context = context,
                    classId = classRoom.id,
                    result = enriched,
                    replacedOldId = replacedId
                )
                results = (listOf(stamped) + results.filterNot {
                    it.id == stamped.id ||
                        (replacedId != null && it.id == replacedId) ||
                        (stamped.studentId.isNotBlank() && it.studentId == stamped.studentId)
                }).sortedByDescending { it.scannedAt }
                scope.launch {
                    OpticalExamPersistenceHelper.saveScanResult(context, classRoom.id, stamped, replacedOldId = replacedId)
                }
                Toast.makeText(context, "${stamped.studentName} analize kaydedildi!", Toast.LENGTH_SHORT).show()
                if (!continueScanning) {
                    showCameraScanner = false
                    scannerPhotoUri = null
                }
            },
            onAnswerKeyScanned = { booklet, scannedAnswers ->
                val targetExam = exams.firstOrNull { it.id == activeExam.id } ?: activeExam
                val safeBooklet = booklet.trim().uppercase(Locale.US)
                    .takeIf { it in targetExam.bookletLetters }
                    ?: targetExam.bookletLetters.firstOrNull()
                    ?: "A"
                val validSet = targetExam.choiceLetters.toSet()
                val sanitizedAnswers = targetExam.subjects.associate { subj ->
                    val rawList = scannedAnswers[subj.id].orEmpty()
                    subj.id to List(subj.questionCount) { idx ->
                        val ch = rawList.getOrElse(idx) { "" }.trim().uppercase(Locale.US)
                        if (ch in validSet) ch else ""
                    }
                }
                val savedCount = sanitizedAnswers.values.sumOf { list -> list.count { it.isNotEmpty() } }
                val allMap = targetExam.answerKeysByBooklet.toMutableMap()
                allMap[safeBooklet] = sanitizedAnswers
                keyBooklet = safeBooklet
                persistExamChange(
                    targetExam.copy(answerKeysByBooklet = allMap.toMap()),
                    "$safeBooklet kitapçığı cevap anahtarı ($savedCount/${targetExam.totalQuestions} soru) kaydedildi!"
                )
            }
        )
    }

    // Manuel / Analizden Kağıt Kontrol & Düzenleme Diyaloğu
    manualEntryTarget?.let { target ->
        if (activeExam != null) {
            ManualOpticalEntryDialog(
                classRoom = classRoom,
                exam = activeExam,
                students = sortedStudents,
                initial = target,
                isExistingResult = results.any { it.id == target.id },
                isDarkTheme = isDarkTheme,
                onDeleteExisting = { currentRec ->
                    manualEntryTarget = null
                    studentResultPendingDelete = currentRec
                },
                onLiveUpdate = { updated, replacedOldId ->
                    val enriched = OpticalOmrScannerEngine.enrichResultWithRoster(
                        result = updated,
                        students = sortedStudents,
                        defaultGradeSection = defaultSectionLabel
                    )
                    val oldIdToReplace = replacedOldId ?: if (enriched.id != updated.id) updated.id else null
                    val stamped = OpticalExamPersistenceHelper.saveScanResultLocalOnly(
                        context = context,
                        classId = classRoom.id,
                        result = enriched,
                        replacedOldId = oldIdToReplace
                    )
                    results = (listOf(stamped) + results.filterNot {
                        it.id == stamped.id ||
                            it.id == target.id ||
                            (oldIdToReplace != null && it.id == oldIdToReplace) ||
                            (stamped.studentId.isNotBlank() && it.studentId == stamped.studentId)
                    }).sortedByDescending { it.scannedAt }
                },
                onCloseAndCommit = { finalRecord, replacedOldId, showSavedToast ->
                    manualEntryTarget = null
                    if (finalRecord != null) {
                        val enriched = OpticalOmrScannerEngine.enrichResultWithRoster(
                            result = finalRecord,
                            students = sortedStudents,
                            defaultGradeSection = defaultSectionLabel
                        )
                        val oldIdToReplace = replacedOldId ?: if (enriched.id != finalRecord.id) finalRecord.id else null
                        val stamped = OpticalExamPersistenceHelper.saveScanResultLocalOnly(
                            context = context,
                            classId = classRoom.id,
                            result = enriched,
                            replacedOldId = oldIdToReplace
                        )
                        results = (listOf(stamped) + results.filterNot {
                            it.id == stamped.id ||
                                it.id == target.id ||
                                (oldIdToReplace != null && it.id == oldIdToReplace) ||
                                (stamped.studentId.isNotBlank() && it.studentId == stamped.studentId)
                        }).sortedByDescending { it.scannedAt }
                        scope.launch {
                            OpticalExamPersistenceHelper.saveScanResult(
                                context = context,
                                classId = classRoom.id,
                                result = stamped,
                                replacedOldId = oldIdToReplace
                            )
                        }
                        if (showSavedToast) {
                            Toast.makeText(context, "${stamped.studentName} kaydedildi — analizler güncel!", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            )
        }
    }

    // Hızlı Cevap Anahtarı Yapıştır Diyaloğu
    if (showPasteKeyDialog && activeExam != null) {
        val safeBForTitle = if (keyBooklet in activeExam.bookletLetters) keyBooklet else activeExam.bookletLetters.first()
        val pasteAllContinuous = activeExam.isContinuousMiniExam && activeExam.subjects.size > 1 && keySubjectIdx == -1
        val safeSubj = activeExam.subjects.getOrElse(keySubjectIdx) { activeExam.subjects.first() }
        val subtitleText = if (pasteAllContinuous) {
            "$safeBForTitle Kitapçığı • Tüm Dersler (1-${activeExam.totalQuestions})"
        } else if (activeExam.isContinuousMiniExam && activeExam.subjects.size > 1) {
            "$safeBForTitle Kitapçığı • ${safeSubj.name} (${activeExam.subjectQuestionRangeLabel(safeSubj.id)})"
        } else {
            "$safeBForTitle Kitapçığı • ${safeSubj.name}"
        }
        val msgText = if (pasteAllContinuous) {
            "1'den ${activeExam.totalQuestions}'e kadar tüm cevapları peş peşe yapıştırın (derslere sırasıyla otomatik dağıtılır)."
        } else {
            "${safeSubj.questionCount} sorunun cevaplarını peş peşe yapıştırın (ör. ABCDABCD...)."
        }
        var rawText by remember { mutableStateOf("") }
        OpticalGradientConfirmDialog(
            title = "Hızlı Cevap Anahtarı",
            subtitle = subtitleText,
            message = msgText,
            icon = Icons.Default.ContentPaste,
            gradient = CommDesignTokens.heroGradient(isDarkTheme),
            confirmText = "Uygula",
            isDarkTheme = isDarkTheme,
            extraContent = {
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    placeholder = { Text("ABCDABCD...") },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            onDismiss = { showPasteKeyDialog = false },
            onConfirm = {
                val validSet = activeExam.choiceLetters.toSet()
                val cleaned = rawText.uppercase(Locale.US).map { it.toString() }.filter { it in validSet }
                val safeB = if (keyBooklet in activeExam.bookletLetters) keyBooklet else activeExam.bookletLetters.first()
                val bMap = activeExam.answerKeysByBooklet[safeB].orEmpty().toMutableMap()
                val toastMsg = if (pasteAllContinuous) {
                    var cursor = 0
                    activeExam.subjects.forEach { subj ->
                        val filled = List(subj.questionCount) { idx -> cleaned.getOrElse(cursor + idx) { "" } }
                        bMap[subj.id] = filled
                        cursor += subj.questionCount
                    }
                    "Tüm dersler (${cleaned.take(activeExam.totalQuestions).size}/${activeExam.totalQuestions} soru) işlendi!"
                } else {
                    val filled = List(safeSubj.questionCount) { idx -> cleaned.getOrElse(idx) { "" } }
                    bMap[safeSubj.id] = filled
                    "${safeSubj.name} (${cleaned.take(safeSubj.questionCount).size} soru) işlendi!"
                }
                val allMap = activeExam.answerKeysByBooklet.toMutableMap()
                allMap[safeB] = bMap
                persistExamChange(
                    activeExam.copy(answerKeysByBooklet = allMap),
                    toastMsg
                )
                showPasteKeyDialog = false
            }
        )
    }

    // Dersi Temizle Onay Diyaloğu (Kazara cevap anahtarını sıfırlamayı önler)
    if (showClearSubjectKeyConfirm && activeExam != null) {
        val safeB = if (keyBooklet in activeExam.bookletLetters) keyBooklet else activeExam.bookletLetters.first()
        val clearAllContinuous = activeExam.isContinuousMiniExam && activeExam.subjects.size > 1 && keySubjectIdx == -1
        val safeSubj = activeExam.subjects.getOrElse(keySubjectIdx) { activeExam.subjects.first() }
        OpticalGradientConfirmDialog(
            title = if (clearAllContinuous) "Tüm Anahtarı Temizle" else "Ders Anahtarını Temizle",
            subtitle = if (clearAllContinuous) "$safeB Kitapçığı • Tüm Dersler" else "$safeB Kitapçığı • ${safeSubj.name}",
            message = if (clearAllContinuous) {
                "$safeB kitapçığındaki tüm derslerin cevap anahtarı işaretlemeleri silinecek."
            } else {
                "Bu derse ait tüm cevap anahtarı işaretlemeleri silinecek."
            },
            icon = Icons.Default.Delete,
            gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
            confirmText = "Temizle",
            isDarkTheme = isDarkTheme,
            onDismiss = { showClearSubjectKeyConfirm = false },
            onConfirm = {
                showClearSubjectKeyConfirm = false
                val bMap = activeExam.answerKeysByBooklet[safeB].orEmpty().toMutableMap()
                if (clearAllContinuous) {
                    activeExam.subjects.forEach { subj ->
                        bMap[subj.id] = List(subj.questionCount) { "" }
                    }
                } else {
                    bMap[safeSubj.id] = List(safeSubj.questionCount) { "" }
                }
                val allMap = activeExam.answerKeysByBooklet.toMutableMap()
                allMap[safeB] = bMap
                persistExamChange(
                    activeExam.copy(answerKeysByBooklet = allMap),
                    if (clearAllContinuous) "$safeB kitapçığı cevap anahtarı temizlendi." else "${safeSubj.name} cevap anahtarı temizlendi."
                )
            }
        )
    }

    // Cevap Anahtarı Çok Kanallı Paylaşım Diyaloğu (WhatsApp / PDF / Biriz Duyuruları)
    if (showShareKeyDialog && activeExam != null) {
        val safeB = if (keyBooklet in activeExam.bookletLetters) keyBooklet else activeExam.bookletLetters.first()
        OpticalAnswerKeyShareDialog(
            classRoom = classRoom,
            exam = activeExam,
            students = sortedStudents,
            activeBooklet = safeB,
            isDarkTheme = isDarkTheme,
            onPublishAnnouncement = onPublishAnnouncement,
            onDismiss = { showShareKeyDialog = false }
        )
    }

    // Tam Ekran Yakınlaştırılabilir Form Önizleme Diyaloğu
    if (showFullPreview && previewBitmap != null && activeExam != null) {
        OpticalFullScreenZoomPreviewDialog(
            exam = activeExam,
            classRoom = classRoom,
            printMode = printMode,
            sampleStudent = sortedStudents.firstOrNull(),
            secondSampleStudent = sortedStudents.getOrNull(1),
            fallbackBitmap = previewBitmap!!,
            accentColor = turquoise,
            onDismiss = { showFullPreview = false }
        )
    }

    studentResultPendingDelete?.let { target ->
        if (activeExam != null) {
            OpticalGradientConfirmDialog(
                title = "Öğrenci Sonucunu Sil",
                subtitle = "${target.studentName} • No ${target.studentNumber.ifBlank { "-" }}",
                message = "'${activeExam.title}' sınavındaki bu okuma kaydı silinecek. Diğer öğrenciler etkilenmez.",
                icon = Icons.Default.Delete,
                gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                confirmText = "Öğrenci Kaydını Sil",
                isDarkTheme = isDarkTheme,
                confirmTestTag = "optical_confirm_delete_student_result_button",
                onDismiss = { studentResultPendingDelete = null },
                onConfirm = {
                    studentResultPendingDelete = null
                    results = results.filterNot { it.id == target.id }
                    Toast.makeText(context, "${target.studentName} kaydı silindi.", Toast.LENGTH_SHORT).show()
                    scope.launch {
                        OpticalExamPersistenceHelper.deleteScanResult(context, classRoom.id, activeExam.id, target.id)
                    }
                }
            )
        }
    }

    if (showDeleteExamConfirm && activeExam != null) {
        OpticalGradientConfirmDialog(
            title = "Tüm Sınavı Sil",
            subtitle = "${activeExam.title} • ${results.size} okuma kaydı",
            message = "Sınav, cevap anahtarı ve tüm öğrenci sonuçları kalıcı olarak silinecek.",
            icon = Icons.Default.Delete,
            gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
            confirmText = "Tüm Sınavı Sil",
            isDarkTheme = isDarkTheme,
            confirmTestTag = "optical_confirm_delete_exam_button",
            onDismiss = { showDeleteExamConfirm = false },
            onConfirm = {
                val delId = activeExam.id
                val delTitle = activeExam.title
                showDeleteExamConfirm = false
                val remaining = exams.filterNot { it.id == delId }
                exams = remaining
                selectedExamId = remaining.firstOrNull()?.id.orEmpty()
                results = emptyList()
                Toast.makeText(context, "'$delTitle' sınavı silindi.", Toast.LENGTH_SHORT).show()
                scope.launch {
                    OpticalExamPersistenceHelper.deleteExam(context, classRoom.id, delId)
                }
            }
        )
    }
}

@Composable
private fun OpticalFullScreenZoomPreviewDialog(
    exam: OpticalExamDefinition,
    classRoom: ClassRoom,
    printMode: OpticalFormPrintMode,
    sampleStudent: Student?,
    secondSampleStudent: Student?,
    fallbackBitmap: Bitmap,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    val minScale = 1f
    val maxScale = 5f
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var highResBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Yakınlaştırmada tüm kutucuklar ve yazılar cam gibi net görünsün diye yüksek çözünürlüklü render
    LaunchedEffect(exam.id, exam.updatedAt, printMode, sampleStudent?.id, secondSampleStudent?.id) {
        val rendered = withContext(Dispatchers.Default) {
            runCatching {
                OpticalSheetPdfGenerator.renderPreviewBitmap(
                    exam = exam,
                    classRoom = classRoom,
                    sampleStudent = sampleStudent,
                    printMode = printMode,
                    widthPx = 1800,
                    secondSampleStudent = secondSampleStudent
                )
            }.getOrNull()
        }
        highResBitmap = rendered
    }

    val activeBitmap = highResBitmap ?: fallbackBitmap

    fun clampOffset(raw: Offset, targetScale: Float): Offset {
        if (targetScale <= 1.001f || containerSize.width <= 0 || containerSize.height <= 0) {
            return Offset.Zero
        }
        val cw = containerSize.width.toFloat()
        val ch = containerSize.height.toFloat()
        val bmpAspect = activeBitmap.width.toFloat() / activeBitmap.height.toFloat().coerceAtLeast(1f)
        val fittedW: Float
        val fittedH: Float
        if (cw / ch > bmpAspect) {
            fittedH = ch
            fittedW = ch * bmpAspect
        } else {
            fittedW = cw
            fittedH = cw / bmpAspect
        }
        val maxX = ((fittedW * targetScale - cw) / 2f).coerceAtLeast(0f)
        val maxY = ((fittedH * targetScale - ch) / 2f).coerceAtLeast(0f)
        return Offset(
            x = raw.x.coerceIn(-maxX, maxX),
            y = raw.y.coerceIn(-maxY, maxY)
        )
    }

    fun applyZoom(newScaleRaw: Float) {
        val target = newScaleRaw.coerceIn(minScale, maxScale)
        if (target <= 1.001f) {
            scale = 1f
            offset = Offset.Zero
        } else {
            val ratio = target / scale
            scale = target
            offset = clampOffset(offset * ratio, target)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFF0A192F)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Sade Üst Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "OPTİK FORM ÖNİZLEME",
                                color = accentColor,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.7.sp
                            )
                            Text(
                                text = exam.title,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("optical_preview_close_button")
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Kapat",
                                tint = Color.White
                            )
                        }
                    }

                    // İki Parmakla Yakınlaştırma + Sürükleme + Çift Dokunuş Alanı
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .clipToBounds()
                            .onSizeChanged { containerSize = it }
                            .pointerInput(Unit) {
                                detectTransformGestures { centroid, pan, zoom, _ ->
                                    val oldScale = scale
                                    val newScale = (oldScale * zoom).coerceIn(minScale, maxScale)
                                    val actualZoom = newScale / oldScale
                                    val center = Offset(
                                        containerSize.width / 2f,
                                        containerSize.height / 2f
                                    )
                                    val focusOffset = centroid - center
                                    val candidate = (offset - focusOffset) * actualZoom + focusOffset + pan
                                    scale = newScale
                                    offset = clampOffset(candidate, newScale)
                                }
                            }
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onDoubleTap = { tapPos ->
                                        if (scale > 1.05f) {
                                            scale = 1f
                                            offset = Offset.Zero
                                        } else {
                                            val target = 2.6f
                                            val center = Offset(
                                                containerSize.width / 2f,
                                                containerSize.height / 2f
                                            )
                                            val focusOffset = tapPos - center
                                            val candidate = -focusOffset * target + focusOffset
                                            scale = target
                                            offset = clampOffset(candidate, target)
                                        }
                                    }
                                )
                            }
                            .testTag("optical_preview_zoom_canvas"),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = activeBitmap.asImageBitmap(),
                            contentDescription = "Tam ekran yakınlaştırılabilir optik form",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offset.x
                                    translationY = offset.y
                                }
                                .clip(RoundedCornerShape(6.dp))
                        )
                    }
                }

                // Yüzen Kompakt Yakınlaştırma Kontrol Çubuğu
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xCC0F172A),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        IconButton(
                            onClick = { applyZoom(scale - 0.75f) },
                            enabled = scale > minScale + 0.01f,
                            modifier = Modifier.testTag("optical_preview_zoom_out")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ZoomOut,
                                contentDescription = "Uzaklaştır",
                                tint = if (scale > minScale + 0.01f) Color.White else Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Surface(
                            onClick = { applyZoom(1f) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (scale > 1.02f) accentColor.copy(alpha = 0.22f) else Color.Transparent,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("optical_preview_zoom_reset")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                Text(
                                    text = "%${(scale * 100f).roundToInt()}",
                                    color = if (scale > 1.02f) accentColor else Color.White,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        IconButton(
                            onClick = { applyZoom(scale + 0.75f) },
                            enabled = scale < maxScale - 0.01f,
                            modifier = Modifier.testTag("optical_preview_zoom_in")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ZoomIn,
                                contentDescription = "Yakınlaştır",
                                tint = if (scale < maxScale - 0.01f) Color.White else Color.White.copy(alpha = 0.35f),
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroStatusMiniBadge(
    text: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.18f),
        border = BorderStroke(0.8.dp, accent.copy(alpha = 0.38f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(4.5.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Text(
                text = text,
                color = Color.White,
                fontSize = 8.8.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 1
            )
        }
    }
}
