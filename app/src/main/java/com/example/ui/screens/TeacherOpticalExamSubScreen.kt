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
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.data.model.ClassRoom
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalExamPreset
import com.example.data.model.OpticalFormPrintMode
import com.example.data.model.OpticalStudentScanResult
import com.example.data.model.Student
import com.example.data.repository.OpticalExamPersistenceHelper
import com.example.util.OpticalOmrScannerEngine
import com.example.util.OpticalSheetPdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun TeacherOpticalExamSubScreen(
    classRoom: ClassRoom,
    students: List<Student>,
    isDarkTheme: Boolean,
    onBackToHome: () -> Unit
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

    // Cevap anahtarı düzenleme durumu
    var keyBooklet by remember(activeExam?.id) { mutableStateOf("A") }
    var keySubjectIdx by remember(activeExam?.id) { mutableIntStateOf(0) }
    var keyOnlyMissingFilter by remember(activeExam?.id) { mutableStateOf(false) }

    // Okuma sekmesi filtre & arama
    var scanFilterMode by remember(activeExam?.id) { mutableIntStateOf(0) } // 0=Tümü, 1=Okunan, 2=Bekleyen
    var scanSearchQuery by remember(activeExam?.id) { mutableStateOf("") }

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
        results = enrichListWithRoster(fetched)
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

    fun persistExamChange(updated: OpticalExamDefinition, toastMsg: String? = null) {
        val stamped = OpticalExamPersistenceHelper.saveExamLocalOnly(context, classRoom.id, updated)
        exams = (listOf(stamped) + exams.filterNot { it.id == stamped.id }).sortedByDescending { it.updatedAt }
        selectedExamId = stamped.id
        if (!toastMsg.isNullOrBlank()) {
            Toast.makeText(context, toastMsg, Toast.LENGTH_SHORT).show()
        }
        scope.launch {
            OpticalExamPersistenceHelper.saveExam(context, classRoom.id, stamped)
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
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Üst Sınav Seçici Şeridi (+ Yeni Sınav + Kayıtlı Sınavlar)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = { showCreateExamDialog = true },
                shape = RoundedCornerShape(12.dp),
                color = rose,
                shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("optical_new_exam_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text("Yeni Sınav", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                }
            }

            exams.forEach { ex ->
                val sel = ex.id == activeExam?.id
                val keyReady = ex.bookletLetters.all { ex.hasCompleteAnswerKey(it) }
                Surface(
                    onClick = { selectedExamId = ex.id },
                    shape = RoundedCornerShape(12.dp),
                    color = if (sel) {
                        if (isDarkTheme) turquoise else navy
                    } else surfaceColor,
                    border = BorderStroke(
                        width = if (sel) 1.5.dp else 1.dp,
                        color = if (sel) Color.Transparent else borderColor
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("optical_exam_chip_${ex.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        keyReady -> Color(0xFF34D399)
                                        sel -> Color(0xFFFDE68A)
                                        else -> amber
                                    }
                                )
                        )
                        Text(
                            text = ex.title,
                            color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 2. Aktif Sınav Durum Şeridi (Hangi sınavdayım? Anahtar tamam mı? Kaç kişi okundu?)
        if (activeExam != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(OpticalDesignTokens.heroGradient(isDarkTheme))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeExam.title,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${OpticalExamAnalyticsEngine.formatYmdTr(activeExam.examDateYmd)} • ${activeExam.layoutType.shortBadge} • ${activeExam.totalQuestions} Soru • ${activeExam.bookletCount} Kitapçık",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = activeExam.gradeBadge,
                                    color = Color(0xFFBAE6FD),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Tıklanabilir Canlı Durum Hapları
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HeroStatusChip(
                                text = if (allBookletsComplete) {
                                    "Anahtar Tam ✓"
                                } else {
                                    "Anahtar: $primaryBookletFilled/${activeExam.totalQuestions} Eksik"
                                },
                                accent = if (allBookletsComplete) Color(0xFF34D399) else Color(0xFFFBBF24),
                                onClick = { activeTab = 1 }
                            )
                            HeroStatusChip(
                                text = "Okunan: ${results.size}/${sortedStudents.size.coerceAtLeast(results.size)}",
                                accent = Color(0xFF38BDF8),
                                onClick = { activeTab = 2 }
                            )
                            if (quickReportAvg != null) {
                                HeroStatusChip(
                                    text = "Ort: ${OpticalExamAnalyticsEngine.formatDecimalTr(quickReportAvg, 1)} Puan",
                                    accent = Color(0xFFA7F3D0),
                                    onClick = { activeTab = 3 }
                                )
                            }
                        }
                    }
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
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Kart 1: Sınav Yapılandırma Özeti & Düzenle/Sil
                    item(key = "exam_header_card") {
                        OpticalStudioCard(isDark = isDarkTheme) {
                            OpticalSectionHeader(
                                title = "Sınav Yapılandırması",
                                subtitle = "${OpticalExamAnalyticsEngine.formatYmdTr(activeExam.examDateYmd)} • ${activeExam.penaltyRule.label}",
                                icon = Icons.Default.Description,
                                iconTint = blue,
                                trailing = {
                                    OpticalStatusPill(
                                        text = activeExam.layoutType.shortBadge,
                                        accent = if (activeExam.isHalfSheetTwoUp) emerald else blue
                                    )
                                }
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OpticalMetricTile("Soru", "${activeExam.totalQuestions}", blue, isDarkTheme, Modifier.weight(1f))
                                OpticalMetricTile("Ders", "${activeExam.subjects.size}", turquoise, isDarkTheme, Modifier.weight(1f))
                                OpticalMetricTile("Şık", "${activeExam.choiceCount}", amber, isDarkTheme, Modifier.weight(1f))
                                OpticalMetricTile("Kitapçık", activeExam.bookletLetters.joinToString("-"), rose, isDarkTheme, Modifier.weight(1f))
                            }

                            // Ders dağılımı hapları
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                activeExam.subjects.forEach { subj ->
                                    OpticalStatusPill(
                                        text = "${subj.name} • ${subj.questionCount}",
                                        accent = slate
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { examToEdit = activeExam },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .heightIn(min = 48.dp)
                                        .testTag("optical_edit_exam_button")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sınavı Düzenle", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                                }
                                OutlinedButton(
                                    onClick = { showDeleteExamConfirm = true },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("optical_delete_exam_button")
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sınavı Sil", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }

                    // Kart 2: Optik Form PDF Çıktı Modu
                    item(key = "print_mode_card") {
                        val a4Count = activeExam.requiredA4PageCount(sortedStudents.size, printMode)
                        val pageInfoBadge = when {
                            printMode == OpticalFormPrintMode.BLANK && activeExam.isHalfSheetTwoUp ->
                                "1 A4 sayfa • 2 özdeş boş yarım form (ortadan kesimli)"
                            printMode == OpticalFormPrintMode.BLANK ->
                                "1 A4 sayfa • Boş tam sayfa optik form"
                            activeExam.isHalfSheetTwoUp ->
                                "$a4Count A4 sayfa • ${sortedStudents.size.coerceAtLeast(1)} öğrenci (sayfada 2 öğrenci)"
                            else ->
                                "$a4Count A4 sayfa • ${sortedStudents.size.coerceAtLeast(1)} öğrenci"
                        }
                        OpticalStudioCard(isDark = isDarkTheme) {
                            OpticalSectionHeader(
                                title = "Optik Form PDF Çıktısı",
                                subtitle = pageInfoBadge,
                                icon = Icons.Default.Print,
                                iconTint = rose,
                                trailing = {
                                    OpticalStatusPill(text = "$a4Count A4", accent = rose, filled = true)
                                }
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OpticalFormPrintMode.entries.forEach { mode ->
                                    val selected = printMode == mode
                                    val subtitleText = if (activeExam.isHalfSheetTwoUp) {
                                        when (mode) {
                                            OpticalFormPrintMode.BLANK ->
                                                "Tek A4'te 2 özdeş boş mini form; ortadan kesip dağıtın"
                                            OpticalFormPrintMode.PREFILLED_BUBBLED ->
                                                "Sayfada 2 öğrenci: Yazılı bilgi + QR + Okul No baloncukları kodlu"
                                            OpticalFormPrintMode.PREFILLED_TEXT_ONLY ->
                                                "Sayfada 2 öğrenci: Ad-Soyad/Okul No yazılı + QR; kodlamayı öğrenci yapar"
                                        }
                                    } else {
                                        mode.subtitle
                                    }
                                    Surface(
                                        onClick = { printMode = mode },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = if (isDarkTheme) 0.18f else 0.08f)
                                        } else OpticalDesignTokens.subtleFill(isDarkTheme),
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else borderColor
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 54.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            RadioButton(selected = selected, onClick = { printMode = mode })
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = mode.label,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 13.sp,
                                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = subtitleText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { exportFormPdf(shareOnly = false) },
                                    enabled = !isExportingPdf,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = if (isDarkTheme) turquoise else navy),
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .heightIn(min = 50.dp)
                                        .testTag("optical_download_pdf_button")
                                ) {
                                    if (isExportingPdf) {
                                        CircularProgressIndicator(strokeWidth = 2.dp, color = Color.White, modifier = Modifier.size(18.dp))
                                    } else {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("PDF İndir ($a4Count A4)", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                    }
                                }
                                OutlinedButton(
                                    onClick = { exportFormPdf(shareOnly = true) },
                                    enabled = !isExportingPdf,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 50.dp)
                                        .testTag("optical_share_pdf_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Paylaş / Yazdır", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    // Kart 3: Canlı Optik Form Önizleme Stüdyosu
                    item(key = "live_form_preview") {
                        OpticalStudioCard(isDark = isDarkTheme) {
                            OpticalSectionHeader(
                                title = "Canlı Optik Form Önizlemesi",
                                subtitle = "Yazdırmadan önce sayfa yerleşimini tam ekran kontrol edin",
                                icon = Icons.Default.Fullscreen,
                                iconTint = turquoise,
                                trailing = {
                                    if (previewBitmap != null) {
                                        Surface(
                                            onClick = { showFullPreview = true },
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 12.dp)
                                            ) {
                                                Text(
                                                    text = "Büyüt",
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            )
                            Surface(
                                onClick = { if (previewBitmap != null) showFullPreview = true },
                                shape = RoundedCornerShape(14.dp),
                                color = OpticalDesignTokens.subtleFill(isDarkTheme),
                                border = BorderStroke(1.dp, borderColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    previewBitmap?.let { bmp ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            shadowElevation = 3.dp,
                                            border = BorderStroke(0.5.dp, Color.Black.copy(alpha = 0.12f))
                                        ) {
                                            Image(
                                                bitmap = bmp.asImageBitmap(),
                                                contentDescription = "Klasik Optik Cevap Formu Önizlemesi",
                                                contentScale = ContentScale.FillWidth,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(bmp.width.toFloat() / bmp.height.toFloat())
                                            )
                                        }
                                    } ?: Box(
                                        modifier = Modifier.fillMaxWidth().height(200.dp),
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

            // =================================================================
            // SEKME 1: 2. ANAHTAR — KİTAPÇIK SEÇİMİ, KAMERA/FOTOĞRAF & SORU IZGARASI
            // =================================================================
            1 -> {
                val safeBooklet = if (keyBooklet in activeExam.bookletLetters) keyBooklet else activeExam.bookletLetters.first()
                val safeSubjIdx = keySubjectIdx.coerceIn(0, activeExam.subjects.lastIndex)
                val curSubj = activeExam.subjects[safeSubjIdx]
                val curKeyList = activeExam.answerKeyFor(safeBooklet, curSubj.id)
                val answeredCount = activeExam.answeredKeyCount(safeBooklet)
                val totalQ = activeExam.totalQuestions.coerceAtLeast(1)
                val missingTotal = (activeExam.totalQuestions - answeredCount).coerceAtLeast(0)
                val progressFraction = (answeredCount.toFloat() / totalQ.toFloat()).coerceIn(0f, 1f)
                val missingInSubjectCount = (0 until curSubj.questionCount).count { curKeyList.getOrElse(it) { "" }.isBlank() }
                val visibleQuestionIndices = remember(curKeyList, curSubj.questionCount, keyOnlyMissingFilter) {
                    (0 until curSubj.questionCount).filter { idx ->
                        !keyOnlyMissingFilter || curKeyList.getOrElse(idx) { "" }.isBlank()
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "key_controls") {
                        OpticalStudioCard(isDark = isDarkTheme) {
                            OpticalSectionHeader(
                                title = "$safeBooklet Kitapçığı Cevap Anahtarı",
                                subtitle = if (missingTotal == 0) {
                                    "Tüm sorular eksiksiz tanımlandı — optik okumaya hazır"
                                } else {
                                    "$answeredCount / ${activeExam.totalQuestions} soru girildi • $missingTotal soru bekliyor"
                                },
                                icon = Icons.Default.VpnKey,
                                iconTint = if (missingTotal == 0) emerald else amber,
                                trailing = {
                                    OpticalStatusPill(
                                        text = if (missingTotal == 0) "Tam ✓" else "$missingTotal Eksik",
                                        accent = if (missingTotal == 0) emerald else amber,
                                        filled = true
                                    )
                                }
                            )

                            LinearProgressIndicator(
                                progress = { progressFraction },
                                color = if (missingTotal == 0) emerald else amber,
                                trackColor = OpticalDesignTokens.subtleFill(isDarkTheme),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )

                            // Kitapçık Seçimi (Her zaman görünür)
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Kitapçık Seçimi",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    activeExam.bookletLetters.forEach { b ->
                                        val sel = b == safeBooklet
                                        val bCount = activeExam.answeredKeyCount(b)
                                        val bDone = bCount == activeExam.totalQuestions && activeExam.totalQuestions > 0
                                        Surface(
                                            onClick = { keyBooklet = b },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (sel) {
                                                if (isDarkTheme) turquoise else navy
                                            } else OpticalDesignTokens.subtleFill(isDarkTheme),
                                            border = BorderStroke(
                                                width = if (sel) 1.5.dp else 1.dp,
                                                color = if (sel) Color.Transparent else if (bDone) emerald.copy(alpha = 0.4f) else borderColor
                                            ),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("optical_key_booklet_$b")
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.padding(horizontal = 14.dp)
                                            ) {
                                                if (bDone) {
                                                    Icon(
                                                        Icons.Default.CheckCircle,
                                                        contentDescription = null,
                                                        tint = if (sel) Color(0xFF6EE7B7) else emerald,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                Text(
                                                    text = if (activeExam.bookletLetters.size == 1) {
                                                        "$b Kitapçığı (Tek • $bCount/${activeExam.totalQuestions})"
                                                    } else {
                                                        "$b Kitapçığı ($bCount/${activeExam.totalQuestions})"
                                                    },
                                                    color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    }
                                    if (activeExam.bookletCount == 1) {
                                        OutlinedButton(
                                            onClick = {
                                                keyBooklet = "B"
                                                persistExamChange(
                                                    activeExam.copy(bookletCount = 2),
                                                    "A - B kitapçık seçeneği eklendi!"
                                                )
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("optical_add_booklet_b_button")
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("B Kitapçığı Ekle", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            // Optik Okuma Butonları (Kamera + Fotoğraf)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        scannerPhotoUri = null
                                        scannerIsAnswerKey = true
                                        showCameraScanner = true
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = emerald),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 50.dp)
                                        .testTag("optical_key_camera_scan_button")
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Kameradan Oku", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        photoPickerForAnswerKey.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 50.dp)
                                        .testTag("optical_key_photo_scan_button")
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Fotoğraftan Oku", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }

                            // Hızlı Araç Şeridi
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showPasteKeyDialog = true },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("optical_key_paste_button")
                                ) {
                                    Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Hızlı Yapıştır", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Surface(
                                    onClick = { keyOnlyMissingFilter = !keyOnlyMissingFilter },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (keyOnlyMissingFilter) amber else OpticalDesignTokens.subtleFill(isDarkTheme),
                                    border = BorderStroke(1.dp, if (keyOnlyMissingFilter) amber else borderColor),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.FilterList,
                                            contentDescription = null,
                                            tint = if (keyOnlyMissingFilter) Color.White else amber,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Sadece Boşlar ($missingInSubjectCount)",
                                            color = if (keyOnlyMissingFilter) Color.White else MaterialTheme.colorScheme.onSurface,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (safeBooklet != "A" && activeExam.answeredKeyCount("A") > 0) {
                                    OutlinedButton(
                                        onClick = {
                                            val sourceMap = activeExam.answerKeysByBooklet["A"].orEmpty()
                                                .mapValues { it.value.toList() }
                                            val allMap = activeExam.answerKeysByBooklet.toMutableMap()
                                            allMap[safeBooklet] = sourceMap
                                            persistExamChange(
                                                activeExam.copy(answerKeysByBooklet = allMap),
                                                "A kitapçığı cevapları $safeBooklet kitapçığına kopyalandı!"
                                            )
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("A'dan Kopyala", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                if (curKeyList.any { it.isNotBlank() }) {
                                    OutlinedButton(
                                        onClick = { showClearSubjectKeyConfirm = true },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Dersi Temizle", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            // Ders sekmeleri (tamamlanma sayaçlı)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                activeExam.subjects.forEachIndexed { idx, s ->
                                    val sel = idx == safeSubjIdx
                                    val sList = activeExam.answerKeyFor(safeBooklet, s.id)
                                    val sFilled = sList.count { it.isNotBlank() }
                                    val sDone = sFilled == s.questionCount
                                    Surface(
                                        onClick = { keySubjectIdx = idx },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (sel) {
                                            if (isDarkTheme) turquoise else navy
                                        } else OpticalDesignTokens.subtleFill(isDarkTheme),
                                        border = BorderStroke(
                                            width = 1.dp,
                                            color = if (sel) Color.Transparent else if (sDone) emerald.copy(alpha = 0.4f) else borderColor
                                        ),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        ) {
                                            if (sDone) {
                                                Icon(
                                                    Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = if (sel) Color(0xFF6EE7B7) else emerald,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                            Text(
                                                text = if (sDone) s.name else "${s.name} ($sFilled/${s.questionCount})",
                                                color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (visibleQuestionIndices.isEmpty()) {
                        item(key = "key_all_filled_empty") {
                            OpticalStudioCard(isDark = isDarkTheme, accentBorder = emerald.copy(alpha = 0.4f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = emerald, modifier = Modifier.size(26.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${curSubj.name} dersinde boş soru kalmadı!", fontWeight = FontWeight.ExtraBold, color = emerald)
                                        Text(
                                            text = "Tüm soruları görmek için 'Sadece Boşlar' filtresini kapatabilirsiniz.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        items(visibleQuestionIndices, key = { "k_${safeBooklet}_${curSubj.id}_$it" }) { qIdx ->
                            val currentAns = curKeyList.getOrElse(qIdx) { "" }
                            val hasAns = currentAns.isNotBlank()
                            Surface(
                                color = if (hasAns) emerald.copy(alpha = if (isDarkTheme) 0.12f else 0.06f) else surfaceColor,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (hasAns) 1.2.dp else 1.dp,
                                    color = if (hasAns) emerald.copy(alpha = 0.45f) else amber.copy(alpha = 0.35f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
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
                                                .clip(RoundedCornerShape(9.dp))
                                                .background((if (hasAns) emerald else amber).copy(alpha = 0.15f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = String.format(Locale.US, "%02d", qIdx + 1),
                                                fontWeight = FontWeight.Black,
                                                fontSize = 12.5.sp,
                                                color = if (hasAns) emerald else amber
                                            )
                                        }
                                        Column(modifier = Modifier.width(52.dp)) {
                                            Text(
                                                text = "${qIdx + 1}. Soru",
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 12.sp
                                            )
                                            Text(
                                                text = if (hasAns) "Cevap: $currentAns" else "Eksik",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (hasAns) emerald else amber
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        activeExam.choiceLetters.forEach { letter ->
                                            val sel = currentAns == letter
                                            Surface(
                                                onClick = {
                                                    val nextList = curKeyList.toMutableList()
                                                    while (nextList.size < curSubj.questionCount) nextList.add("")
                                                    nextList[qIdx] = if (sel) "" else letter
                                                    val bMap = activeExam.answerKeysByBooklet[safeBooklet].orEmpty().toMutableMap()
                                                    bMap[curSubj.id] = nextList
                                                    val allMap = activeExam.answerKeysByBooklet.toMutableMap()
                                                    allMap[safeBooklet] = bMap
                                                    persistExamChange(activeExam.copy(answerKeysByBooklet = allMap))
                                                },
                                                shape = CircleShape,
                                                color = if (sel) emerald else OpticalDesignTokens.subtleFill(isDarkTheme),
                                                border = if (sel) null else BorderStroke(1.dp, borderColor),
                                                modifier = Modifier
                                                    .widthIn(min = 48.dp)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Text(
                                                        text = letter,
                                                        color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                                        fontWeight = FontWeight.ExtraBold,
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
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Eksik Cevap Anahtarı Eylem Uyarısı
                    val missingBooklets = activeExam.bookletLetters.filter { !activeExam.hasCompleteAnswerKey(it) }
                    if (missingBooklets.isNotEmpty()) {
                        item(key = "scan_missing_key_banner") {
                            Surface(
                                color = amber.copy(alpha = if (isDarkTheme) 0.16f else 0.10f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, amber.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = amber, modifier = Modifier.size(22.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${missingBooklets.joinToString(", ")} kitapçığı cevap anahtarı eksik",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.5.sp
                                        )
                                        Text(
                                            text = "Anlık puanları tararken görmek için önce anahtarı tamamlayın (sonradan da ekleyebilirsiniz).",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Surface(
                                        onClick = { activeTab = 1 },
                                        shape = RoundedCornerShape(10.dp),
                                        color = amber,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp)
                                        ) {
                                            Text("Anahtar", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Tarayıcı Komuta Kartı
                    item(key = "scan_hero") {
                        OpticalStudioCard(isDark = isDarkTheme) {
                            // Ana Gradient Kamera Aksiyonu
                            Surface(
                                onClick = {
                                    scannerPhotoUri = null
                                    scannerIsAnswerKey = false
                                    showCameraScanner = true
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("optical_open_camera_button")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(OpticalDesignTokens.scanActionGradient(isDarkTheme))
                                        .padding(horizontal = 16.dp, vertical = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Kamerayla Optik Form Tara",
                                            color = Color.White,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 15.5.sp
                                        )
                                        Text(
                                            text = "Serbest açı • Otomatik köşe yakalama • Seri kayıt",
                                            color = Color.White.copy(alpha = 0.84f),
                                            fontSize = 11.5.sp
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        photoPickerForScan.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("optical_pick_photo_button")
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Fotoğraftan Oku", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                }
                                OutlinedButton(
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
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Manuel Giriş", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }

                            // Sınıf Okuma İlerleme Çubuğu
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Sınıf Okuma İlerlemesi: $scannedClassCount / ${sortedStudents.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = emerald
                                    )
                                    Text(
                                        text = "%${(scanProgress * 100).toInt()}" +
                                            if (externalResults.isNotEmpty()) " (+${externalResults.size} harici)" else "",
                                        style = MaterialTheme.typography.labelSmall,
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
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                )
                            }

                            // Filtre + Arama
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    0 to "Tümü (${sortedStudents.size})",
                                    1 to "Okunan ($scannedClassCount)",
                                    2 to "Bekleyen ($pendingClassCount)"
                                ).forEach { (fIdx, fLbl) ->
                                    val sel = scanFilterMode == fIdx
                                    Surface(
                                        onClick = { scanFilterMode = fIdx },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (sel) {
                                            if (isDarkTheme) turquoise else navy
                                        } else OpticalDesignTokens.subtleFill(isDarkTheme),
                                        border = BorderStroke(1.dp, if (sel) Color.Transparent else borderColor),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                                            Text(
                                                text = fLbl,
                                                color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            if (sortedStudents.size > 6) {
                                OutlinedTextField(
                                    value = scanSearchQuery,
                                    onValueChange = { scanSearchQuery = it },
                                    placeholder = { Text("Öğrenci adı veya okul no ile ara...", fontSize = 12.5.sp) },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                    trailingIcon = if (scanSearchQuery.isNotEmpty()) {
                                        {
                                            IconButton(onClick = { scanSearchQuery = "" }) {
                                                Icon(Icons.Default.Close, contentDescription = "Aramayı Temizle", modifier = Modifier.size(18.dp))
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
                            shape = RoundedCornerShape(15.dp),
                            border = BorderStroke(1.dp, if (existing != null) emerald.copy(alpha = 0.45f) else borderColor),
                            shadowElevation = if (isDarkTheme) 0.dp else 0.8.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 64.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(48.dp)
                                        .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                                        .background(if (existing != null) emerald else borderColor)
                                )
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background((if (existing != null) emerald else slate).copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (existing != null) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = emerald, modifier = Modifier.size(21.dp))
                                        } else {
                                            Text(
                                                text = st.studentNumber.ifBlank { st.fullName.take(1) },
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = st.fullName,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (eval != null && existing != null) {
                                            Text(
                                                text = "No: ${st.studentNumber.ifBlank { "-" }} • Kitapçık ${existing.booklet} • ${eval.totalCorrect}D ${eval.totalWrong}Y ${eval.totalBlank}B",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = emerald,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        } else {
                                            Text(
                                                text = "No: ${st.studentNumber.ifBlank { "-" }} • Bekliyor — elle girmek için dokun",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (eval != null && existing != null) {
                                        OpticalStatusPill(
                                            text = OpticalExamAnalyticsEngine.formatDecimalTr(eval.score100, 1),
                                            accent = emerald
                                        )
                                        IconButton(
                                            onClick = { studentResultPendingDelete = existing },
                                            modifier = Modifier.testTag("optical_scan_delete_student_${st.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "${st.fullName} sonucunu sil",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    } else {
                                        OpticalStatusPill(text = "Gir", accent = slate)
                                    }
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
                    onEditResult = { manualEntryTarget = it },
                    onDeleteResult = { target -> studentResultPendingDelete = target },
                    isDarkTheme = isDarkTheme,
                    onGoToScan = { activeTab = 2 },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    // --- DİYALOGLAR ---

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
        val safeSubj = activeExam.subjects.getOrElse(keySubjectIdx) { activeExam.subjects.first() }
        var rawText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPasteKeyDialog = false },
            title = { Text("Hızlı Anahtar ($safeBForTitle • ${safeSubj.name})", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "${safeSubj.questionCount} sorunun cevaplarını peş peşe yazın veya yapıştırın (ör. ABCDABCD...).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it },
                        placeholder = { Text("ABCDABCD...") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val validSet = activeExam.choiceLetters.toSet()
                        val cleaned = rawText.uppercase(Locale.US).map { it.toString() }.filter { it in validSet }
                        val filled = List(safeSubj.questionCount) { idx -> cleaned.getOrElse(idx) { "" } }
                        val safeB = if (keyBooklet in activeExam.bookletLetters) keyBooklet else activeExam.bookletLetters.first()
                        val bMap = activeExam.answerKeysByBooklet[safeB].orEmpty().toMutableMap()
                        bMap[safeSubj.id] = filled
                        val allMap = activeExam.answerKeysByBooklet.toMutableMap()
                        allMap[safeB] = bMap
                        persistExamChange(
                            activeExam.copy(answerKeysByBooklet = allMap),
                            "${safeSubj.name} (${cleaned.take(safeSubj.questionCount).size} soru) işlendi!"
                        )
                        showPasteKeyDialog = false
                    }
                ) { Text("Uygula") }
            },
            dismissButton = {
                TextButton(onClick = { showPasteKeyDialog = false }) { Text("Vazgeç") }
            }
        )
    }

    // Dersi Temizle Onay Diyaloğu (Kazara cevap anahtarını sıfırlamayı önler)
    if (showClearSubjectKeyConfirm && activeExam != null) {
        val safeB = if (keyBooklet in activeExam.bookletLetters) keyBooklet else activeExam.bookletLetters.first()
        val safeSubj = activeExam.subjects.getOrElse(keySubjectIdx) { activeExam.subjects.first() }
        AlertDialog(
            onDismissRequest = { showClearSubjectKeyConfirm = false },
            title = { Text("Ders Anahtarını Temizle", fontWeight = FontWeight.ExtraBold) },
            text = {
                Text("$safeB kitapçığındaki '${safeSubj.name}' dersine ait tüm cevap anahtarı işaretlemeleri silinecek. Emin misiniz?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearSubjectKeyConfirm = false
                        val bMap = activeExam.answerKeysByBooklet[safeB].orEmpty().toMutableMap()
                        bMap[safeSubj.id] = List(safeSubj.questionCount) { "" }
                        val allMap = activeExam.answerKeysByBooklet.toMutableMap()
                        allMap[safeB] = bMap
                        persistExamChange(
                            activeExam.copy(answerKeysByBooklet = allMap),
                            "${safeSubj.name} cevap anahtarı temizlendi."
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Temizle") }
            },
            dismissButton = {
                TextButton(onClick = { showClearSubjectKeyConfirm = false }) { Text("Vazgeç") }
            }
        )
    }

    // Tam Ekran Form Önizleme Diyaloğu
    if (showFullPreview && previewBitmap != null) {
        Dialog(
            onDismissRequest = { showFullPreview = false },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0A192F)) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("OPTİK FORM ÖNİZLEME", color = turquoise, fontSize = 10.sp, fontWeight = FontWeight.Black)
                            Text(activeExam?.title.orEmpty(), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        }
                        IconButton(onClick = { showFullPreview = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Kapat", tint = Color.White)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp)
                    ) {
                        Image(
                            bitmap = previewBitmap!!.asImageBitmap(),
                            contentDescription = "Tam ekran optik form",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                        )
                    }
                }
            }
        }
    }

    studentResultPendingDelete?.let { target ->
        if (activeExam != null) {
            AlertDialog(
                onDismissRequest = { studentResultPendingDelete = null },
                title = { Text("Öğrenci Sonucunu Sil", fontWeight = FontWeight.ExtraBold) },
                text = {
                    Text(
                        "'${target.studentName}' (No: ${target.studentNumber.ifBlank { "-" }}) adlı öğrencinin '${activeExam.title}' sınavındaki okuma kaydı silinecek.\n\nSınavın kendisi ve diğer öğrenciler korunur."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            studentResultPendingDelete = null
                            results = results.filterNot { it.id == target.id }
                            Toast.makeText(context, "${target.studentName} kaydı silindi.", Toast.LENGTH_SHORT).show()
                            scope.launch {
                                OpticalExamPersistenceHelper.deleteScanResult(context, classRoom.id, activeExam.id, target.id)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("optical_confirm_delete_student_result_button")
                    ) { Text("Öğrenci Kaydını Sil") }
                },
                dismissButton = {
                    TextButton(onClick = { studentResultPendingDelete = null }) { Text("Vazgeç") }
                }
            )
        }
    }

    if (showDeleteExamConfirm && activeExam != null) {
        AlertDialog(
            onDismissRequest = { showDeleteExamConfirm = false },
            title = { Text("Tüm Sınavı Sil", fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.error) },
            text = {
                Text(
                    "'${activeExam.title}' sınavı, cevap anahtarı ve bu sınava ait ${results.size} öğrencinin TÜM sonuçları kalıcı olarak silinecek.\n\nTek bir öğrenciyi silmek için öğrenci satırındaki çöp simgesini kullanın."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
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
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("optical_confirm_delete_exam_button")
                ) { Text("Tüm Sınavı Sil") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteExamConfirm = false }) { Text("Vazgeç") }
            }
        )
    }
}

@Composable
private fun HeroStatusChip(
    text: String,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = accent.copy(alpha = 0.18f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    text = text,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
            }
        }
    }
}
