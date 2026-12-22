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
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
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
    val surfaceColor = MaterialTheme.colorScheme.surface
    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val crimson = Color(0xFFB81D4D)
    val emerald = Color(0xFF059669)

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

    var activeTab by remember { mutableIntStateOf(0) } // 0=Form & PDF, 1=Cevap Anahtarı, 2=Optik Oku, 3=Değerlendirme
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

    // Cevap anahtarı düzenleme durumu
    var keyBooklet by remember(activeExam?.id) { mutableStateOf("A") }
    var keySubjectIdx by remember(activeExam?.id) { mutableIntStateOf(0) }

    // İlk açılışta buluttan sınavları çek (yalnızca daha önce hiç şablon oluşturulmadıysa varsayılan sınavı ekle)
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

    // Sınıf listesi yüklendiğinde/güncellendiğinde okul numarası kayıtlı tüm kağıtların bilgilerini otomatik tamamla
    LaunchedEffect(sortedStudents, activeExam?.id) {
        val eid = activeExam?.id ?: return@LaunchedEffect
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

    // Canlı Optik Form Önizleme Bitmap'i (aktif sınav veya çıktı modu değişince arka planda güncellenir)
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Üst Sınav Seçici Şeridi (+ Yeni Sınav + Kayıtlı Sınavlar + Seçili Sınavı Sil)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { showCreateExamDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    color = crimson,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("optical_new_exam_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text("Yeni Sınav", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }
                }

                exams.forEach { ex ->
                    val sel = ex.id == activeExam?.id
                    Surface(
                        onClick = { selectedExamId = ex.id },
                        shape = RoundedCornerShape(12.dp),
                        color = if (sel) MaterialTheme.colorScheme.primary else surfaceColor,
                        border = BorderStroke(1.dp, if (sel) MaterialTheme.colorScheme.primary else borderColor),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("optical_exam_chip_${ex.id}")
                    ) {
                        Text(
                            text = ex.title,
                            color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                        )
                    }
                }
            }
        }

        // 2. 4 Ana Sekme: Form & PDF | Cevap Anahtarı | Optik Oku | Değerlendirme
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                0 to "📝 Form",
                1 to "🔑 Anahtar",
                2 to "📷 Oku (${results.size})",
                3 to "📊 Analiz"
            ).forEach { (idx, lbl) ->
                val sel = activeTab == idx
                Surface(
                    onClick = { activeTab = idx },
                    shape = RoundedCornerShape(12.dp),
                    color = if (sel) MaterialTheme.colorScheme.primary else surfaceColor,
                    border = BorderStroke(1.dp, if (sel) MaterialTheme.colorScheme.primary else borderColor),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("optical_main_tab_$idx")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                        Text(
                            text = lbl,
                            color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (activeExam == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Button(onClick = { showCreateExamDialog = true }) {
                    Text("İlk Optik Sınavını Oluştur")
                }
            }
            return@Column
        }

        // 3. Sekme İçerikleri
        when (activeTab) {
            // =================================================================
            // SEKME 0: OPTİK FORM TASARIMI, CANLI ÖNİZLEME & PDF ÇIKTI
            // =================================================================
            0 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "exam_header_card") {
                        Surface(
                            color = surfaceColor,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, borderColor)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(activeExam.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                        Text(
                                            text = activeExam.effectiveSubjectsSubtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = crimson,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${activeExam.layoutType.shortBadge} • ${activeExam.totalQuestions} soru • ${activeExam.choiceCount} şık • ${activeExam.bookletCount} kitapçık • ${activeExam.penaltyRule.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { examToEdit = activeExam },
                                        modifier = Modifier.testTag("optical_edit_exam_button")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Sınavı Düzenle", modifier = Modifier.size(20.dp))
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { examToEdit = activeExam },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Sınavı Düzenle", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = { showDeleteExamConfirm = true },
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("optical_delete_exam_button")
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Sınavı Sil", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    // Çıktı Modu Seçimi (Boş / Bilgiler Yazılı+Kodlu / Bilgiler Yazılı)
                    item(key = "print_mode_card") {
                        val a4Count = activeExam.requiredA4PageCount(sortedStudents.size, printMode)
                        val pageInfoBadge = when {
                            printMode == OpticalFormPrintMode.BLANK && activeExam.isHalfSheetTwoUp ->
                                "1 A4 sayfa (2 özdeş boş yarım form • ortadan kesimli)"
                            printMode == OpticalFormPrintMode.BLANK ->
                                "1 A4 sayfa (boş tam form)"
                            activeExam.isHalfSheetTwoUp ->
                                "$a4Count A4 sayfa (${sortedStudents.size.coerceAtLeast(1)} öğrenci • sayfada 2 öğrenci)"
                            else ->
                                "$a4Count A4 sayfa (${sortedStudents.size.coerceAtLeast(1)} öğrenci)"
                        }
                        Surface(
                            color = surfaceColor,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, borderColor)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("🖨️ Optik Form PDF Çıktı Modu", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    text = "📄 $pageInfoBadge",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = crimson,
                                    fontWeight = FontWeight.Bold
                                )
                                OpticalFormPrintMode.entries.forEach { mode ->
                                    val subtitleText = if (activeExam.isHalfSheetTwoUp) {
                                        when (mode) {
                                            OpticalFormPrintMode.BLANK ->
                                                "Tek A4'te 2 özdeş boş mini form; ortadan kesip dağıtın"
                                            OpticalFormPrintMode.PREFILLED_BUBBLED ->
                                                "Sayfada 2 öğrenci: Yazılı bilgi + QR + Okul No baloncukları önceden kodlu"
                                            OpticalFormPrintMode.PREFILLED_TEXT_ONLY ->
                                                "Sayfada 2 öğrenci: Ad-Soyad/Okul No yazılı + QR; Okul No kodlamasını öğrenci yapar"
                                        }
                                    } else {
                                        mode.subtitle
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { printMode = mode }
                                            .padding(horizontal = 4.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(selected = printMode == mode, onClick = { printMode = mode })
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(mode.label, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                            Text(subtitleText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { exportFormPdf(shareOnly = false) },
                                        enabled = !isExportingPdf,
                                        shape = RoundedCornerShape(14.dp),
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
                                        Text("Paylaş / Yazdır", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }

                    // Canlı Klasik Optik Form Önizlemesi
                    item(key = "live_form_preview") {
                        Surface(
                            onClick = { if (previewBitmap != null) showFullPreview = true },
                            color = surfaceColor,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, borderColor)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("👁️ Canlı Optik Form Önizlemesi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                    Text("Büyütmek için dokun", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                previewBitmap?.let { bmp ->
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Klasik Optik Cevap Formu Önizlemesi",
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .aspectRatio(bmp.width.toFloat() / bmp.height.toFloat())
                                    )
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

            // =================================================================
            // SEKME 1: CEVAP ANAHTARI (KİTAPÇIK SEÇİMİ, KAMERA, FOTOĞRAF, ELLE)
            // =================================================================
            1 -> {
                val safeBooklet = if (keyBooklet in activeExam.bookletLetters) keyBooklet else activeExam.bookletLetters.first()
                val safeSubjIdx = keySubjectIdx.coerceIn(0, activeExam.subjects.lastIndex)
                val curSubj = activeExam.subjects[safeSubjIdx]
                val curKeyList = activeExam.answerKeyFor(safeBooklet, curSubj.id)
                val answeredCount = activeExam.answeredKeyCount(safeBooklet)
                val totalQ = activeExam.totalQuestions.coerceAtLeast(1)
                val progressFraction = (answeredCount.toFloat() / totalQ.toFloat()).coerceIn(0f, 1f)

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "key_controls") {
                        Surface(
                            color = surfaceColor,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, borderColor)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "🔑 Cevap Anahtarı ($safeBooklet Kitapçığı)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = "$answeredCount / ${activeExam.totalQuestions} girildi",
                                        color = if (answeredCount == activeExam.totalQuestions) emerald else crimson,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp
                                    )
                                }

                                LinearProgressIndicator(
                                    progress = { progressFraction },
                                    color = if (answeredCount == activeExam.totalQuestions) emerald else crimson,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                )

                                // Kitapçık Seçimi (Tek kitapçıkta bile her zaman görünür!)
                                Text(
                                    text = "Kitapçık Seçimi:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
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
                                        Surface(
                                            onClick = { keyBooklet = b },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (sel) crimson else MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("optical_key_booklet_$b")
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 14.dp)
                                            ) {
                                                Text(
                                                    text = if (activeExam.bookletLetters.size == 1) {
                                                        "$b Kitapçığı (Tek • $bCount/${activeExam.totalQuestions})"
                                                    } else {
                                                        "$b Kitapçığı ($bCount/${activeExam.totalQuestions})"
                                                    },
                                                    color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.Bold,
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
                                            shape = RoundedCornerShape(10.dp),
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

                                // Okuma ve Hızlı Giriş Araçları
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
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("optical_key_camera_scan_button")
                                    ) {
                                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Kameradan Oku", fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                                            .heightIn(min = 48.dp)
                                            .testTag("optical_key_photo_scan_button")
                                    ) {
                                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(17.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Fotoğraftan Oku", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }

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
                                            Text("A'dan Kopyala", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    if (curKeyList.any { it.isNotBlank() }) {
                                        OutlinedButton(
                                            onClick = {
                                                val bMap = activeExam.answerKeysByBooklet[safeBooklet].orEmpty().toMutableMap()
                                                bMap[curSubj.id] = List(curSubj.questionCount) { "" }
                                                val allMap = activeExam.answerKeysByBooklet.toMutableMap()
                                                allMap[safeBooklet] = bMap
                                                persistExamChange(
                                                    activeExam.copy(answerKeysByBooklet = allMap),
                                                    "${curSubj.name} cevap anahtarı temizlendi."
                                                )
                                            },
                                            shape = RoundedCornerShape(10.dp),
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
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    activeExam.subjects.forEachIndexed { idx, s ->
                                        val sel = idx == safeSubjIdx
                                        val sList = activeExam.answerKeyFor(safeBooklet, s.id)
                                        val sFilled = sList.count { it.isNotBlank() }
                                        val sDone = sFilled == s.questionCount
                                        Surface(
                                            onClick = { keySubjectIdx = idx },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 12.dp)
                                            ) {
                                                Text(
                                                    text = if (sDone) "${s.name} ✓" else "${s.name} ($sFilled/${s.questionCount})",
                                                    color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 12.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    items(curSubj.questionCount, key = { "k_${safeBooklet}_${curSubj.id}_$it" }) { qIdx ->
                        val currentAns = curKeyList.getOrElse(qIdx) { "" }
                        val hasAns = currentAns.isNotBlank()
                        Surface(
                            color = if (hasAns) emerald.copy(alpha = 0.08f) else surfaceColor,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (hasAns) emerald.copy(alpha = 0.45f) else borderColor)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.width(66.dp)) {
                                    Text(
                                        text = "${qIdx + 1}. Soru",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.sp,
                                        color = if (hasAns) emerald else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (hasAns) "✓ $currentAns" else "Boş",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (hasAns) emerald else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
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
                                            color = if (sel) emerald else MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier
                                                .widthIn(min = 48.dp)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = letter,
                                                    color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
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

            // =================================================================
            // SEKME 2: OPTİK OKUMA (KAMERA + GALERİ + MANUEL + SINIF LİSTESİ)
            // =================================================================
            2 -> {
                val resultsByStudentId = remember(results) {
                    results.filter { it.studentId.isNotBlank() }.associateBy { it.studentId }
                }
                val externalResults = remember(results, sortedStudents) {
                    val classIds = sortedStudents.map { it.id }.toSet()
                    results.filter { it.studentId.isBlank() || it.studentId !in classIds }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "scan_hero") {
                        Surface(
                            color = surfaceColor,
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, borderColor)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val missingBooklets = activeExam.bookletLetters.filter { !activeExam.hasCompleteAnswerKey(it) }
                                if (missingBooklets.isNotEmpty()) {
                                    Surface(color = Color(0xFFFEF3C7), shape = RoundedCornerShape(10.dp)) {
                                        Text(
                                            text = "💡 İpucu: Anlık puanları görmek için '🔑 Anahtar' sekmesinden ${missingBooklets.joinToString(", ")} kitapçığı cevap anahtarını girmeniz önerilir (sonradan girseniz de puanlar otomatik güncellenir).",
                                            color = Color(0xFF78350F),
                                            fontSize = 11.5.sp,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        scannerPhotoUri = null
                                        scannerIsAnswerKey = false
                                        showCameraScanner = true
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 54.dp)
                                        .testTag("optical_open_camera_button")
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(22.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Kamerayla Optik Form Oku", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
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
                                        Text("Fotoğraftan Oku", fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                                                gradeSectionLabel = "${classRoom.gradeLevel}/${classRoom.section}",
                                                booklet = "A",
                                                answersBySubject = activeExam.subjects.associate { it.id to List(it.questionCount) { "" } },
                                                scanSource = "manual"
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Manuel Giriş", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Text(
                                    text = "Sınıf Okuma Durumu: ${resultsByStudentId.size} / ${sortedStudents.size} öğrenci okundu" +
                                        if (externalResults.isNotEmpty()) " (+${externalResults.size} diğer şube/harici)" else "",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = emerald
                                )
                            }
                        }
                    }

                    items(sortedStudents, key = { "scan_st_${it.id}" }) { st ->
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
                                    gradeSectionLabel = "${classRoom.gradeLevel}/${classRoom.section}",
                                    booklet = "A",
                                    answersBySubject = activeExam.subjects.associate { it.id to List(it.questionCount) { "" } },
                                    scanSource = "manual"
                                )
                            },
                            color = surfaceColor,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, if (existing != null) emerald.copy(alpha = 0.45f) else borderColor)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background((if (existing != null) emerald else Color(0xFF64748B)).copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (existing != null) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = emerald, modifier = Modifier.size(20.dp))
                                    } else {
                                        Text(st.studentNumber.ifBlank { st.fullName.take(1) }, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(st.fullName, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = if (eval != null) {
                                            "Okundu (Kitapçık ${existing.booklet}) • ${eval.totalCorrect}D ${eval.totalWrong}Y ${eval.totalBlank}B • Puan: ${OpticalExamAnalyticsEngine.formatDecimalTr(eval.score100, 1)}"
                                        } else {
                                            "Bekliyor • Elle girmek için dokun veya kamerayla tara"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (eval != null) emerald else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (existing != null) {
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
                                }
                            }
                        }
                    }

                    if (externalResults.isNotEmpty()) {
                        item(key = "external_results_header") {
                            Text(
                                text = "🏫 Diğer Şube / Harici Okunan Kağıtlar (${externalResults.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(externalResults, key = { "scan_ext_${it.id}" }) { ext ->
                            val eval = OpticalExamAnalyticsEngine.evaluateStudent(activeExam, ext)
                            Surface(
                                onClick = { manualEntryTarget = ext },
                                color = surfaceColor,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = ext.studentNumber.ifBlank { "?" },
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(ext.studentName, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = "No: ${ext.studentNumber.ifBlank { "-" }} • ${ext.gradeSectionLabel} • ${eval.totalCorrect}D ${eval.totalWrong}Y • Puan: ${OpticalExamAnalyticsEngine.formatDecimalTr(eval.score100, 1)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = emerald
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
            // SEKME 3: KAPSAMLI DEĞERLENDİRME & PDF RAPORLAR
            // =================================================================
            else -> {
                OpticalEvaluationTab(
                    classRoom = classRoom,
                    exam = activeExam,
                    results = results,
                    onEditResult = { manualEntryTarget = it },
                    onDeleteResult = { target -> studentResultPendingDelete = target },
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
                        val oldIdToReplace = replacedOldId ?: if (enriched.id != target.id) target.id else null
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

    // Tam Ekran Form Önizleme Diyaloğu
    if (showFullPreview && previewBitmap != null) {
        Dialog(
            onDismissRequest = { showFullPreview = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0F172A)) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Optik Form Önizlemesi", color = Color.White, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { showFullPreview = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Kapat", tint = Color.White)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    ) {
                        Image(
                            bitmap = previewBitmap!!.asImageBitmap(),
                            contentDescription = "Tam ekran optik form",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier.fillMaxWidth()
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
            title = { Text("⚠️ Tüm Sınavı Sil", fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.error) },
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
private fun ManualOpticalEntryDialog(
    classRoom: ClassRoom,
    exam: OpticalExamDefinition,
    students: List<Student>,
    initial: OpticalStudentScanResult,
    isExistingResult: Boolean,
    onDeleteExisting: ((OpticalStudentScanResult) -> Unit)? = null,
    onLiveUpdate: (updated: OpticalStudentScanResult, replacedOldId: String?) -> Unit,
    onCloseAndCommit: (finalRecord: OpticalStudentScanResult?, replacedOldId: String?, showSavedToast: Boolean) -> Unit
) {
    val defaultSection = remember(classRoom.gradeLevel, classRoom.section) {
        "${classRoom.gradeLevel}/${classRoom.section}"
    }
    // Açılışta okul numarası sınıf listesinde kayıtlıysa tüm öğrenci bilgilerini otomatik tamamla
    val enrichedInitial = remember(initial.id, initial.scannedAt, students, defaultSection) {
        OpticalOmrScannerEngine.enrichResultWithRoster(initial, students, defaultSection)
    }

    var trackedRecordId by remember(initial.id, initial.scannedAt) { mutableStateOf(enrichedInitial.id) }
    var studentId by remember(initial.id, initial.scannedAt) { mutableStateOf(enrichedInitial.studentId) }
    var name by remember(initial.id, initial.scannedAt) { mutableStateOf(enrichedInitial.studentName) }
    var number by remember(initial.id, initial.scannedAt) { mutableStateOf(enrichedInitial.studentNumber) }
    var section by remember(initial.id, initial.scannedAt) { mutableStateOf(enrichedInitial.gradeSectionLabel.ifBlank { defaultSection }) }
    var booklet by remember(initial.id, initial.scannedAt) { mutableStateOf(enrichedInitial.booklet.ifBlank { exam.bookletLetters.firstOrNull() ?: "A" }) }
    var answers by remember(initial.id, initial.scannedAt) {
        mutableStateOf(enrichedInitial.answersBySubject.mapValues { it.value.toList() })
    }
    var flaggedQuestions by remember(initial.id, initial.scannedAt) {
        mutableStateOf(enrichedInitial.flaggedQuestions.mapValues { it.value.toSet() })
    }
    var hasUserEdited by remember(initial.id, initial.scannedAt) { mutableStateOf(enrichedInitial != initial) }
    var autoCompletedStudentName by remember(initial.id, initial.scannedAt) {
        mutableStateOf(if (enrichedInitial.studentId.isNotBlank()) enrichedInitial.studentName else "")
    }
    var showStudentPicker by remember { mutableStateOf(false) }

    fun buildCurrentRecord(
        curStudentId: String = studentId,
        curName: String = name,
        curNumber: String = number,
        curSection: String = section,
        curBooklet: String = booklet,
        curAnswers: Map<String, List<String>> = answers,
        curFlags: Map<String, Set<Int>> = flaggedQuestions
    ): OpticalStudentScanResult {
        val cleanNo = curNumber.trim()
        val matched = OpticalOmrScannerEngine.findRegisteredStudent(
            students = students,
            studentId = curStudentId,
            studentNumber = cleanNo
        )
        val finalStudentId = matched?.id ?: curStudentId
        val finalName = matched?.fullName?.trim()?.ifBlank { curName.trim() }
            ?: curName.trim().ifBlank { "Öğrenci #$cleanNo" }
        val finalNumber = matched?.studentNumber?.trim()?.ifBlank { cleanNo } ?: cleanNo
        val finalSection = if (matched != null) defaultSection else curSection.trim().ifBlank { defaultSection }
        val resolvedId = if (finalStudentId.isNotBlank()) {
            "${exam.id}_$finalStudentId"
        } else {
            trackedRecordId
        }
        return initial.copy(
            id = resolvedId,
            studentId = finalStudentId,
            studentName = finalName,
            studentNumber = finalNumber,
            gradeSectionLabel = finalSection,
            booklet = curBooklet,
            answersBySubject = curAnswers.mapValues { it.value.toList() },
            flaggedQuestions = curFlags.filterValues { it.isNotEmpty() }.mapValues { it.value.toSet() },
            scannedAt = System.currentTimeMillis()
        )
    }

    fun canCommitWith(curStudentId: String, curName: String, curNumber: String): Boolean {
        return curStudentId.isNotBlank() || curName.trim().isNotBlank() || curNumber.trim().isNotBlank()
    }

    fun emitLiveChange(
        curStudentId: String = studentId,
        curName: String = name,
        curNumber: String = number,
        curSection: String = section,
        curBooklet: String = booklet,
        curAnswers: Map<String, List<String>> = answers,
        curFlags: Map<String, Set<Int>> = flaggedQuestions
    ) {
        hasUserEdited = true
        if (!canCommitWith(curStudentId, curName, curNumber)) return
        val prevId = trackedRecordId
        val record = buildCurrentRecord(
            curStudentId = curStudentId,
            curName = curName,
            curNumber = curNumber,
            curSection = curSection,
            curBooklet = curBooklet,
            curAnswers = curAnswers,
            curFlags = curFlags
        )
        val replacedOldId = when {
            record.id != prevId -> prevId
            record.id != initial.id -> initial.id
            else -> null
        }
        trackedRecordId = record.id
        onLiveUpdate(record, replacedOldId)
    }

    // Açılışta okul numarasından otomatik tamamlandıysa mevcut kaydı anında güncelle
    LaunchedEffect(enrichedInitial.id, enrichedInitial.studentId) {
        if (isExistingResult && enrichedInitial != initial) {
            emitLiveChange()
        }
    }

    val liveEval = remember(exam, answers, booklet, name, number, studentId, section) {
        OpticalExamAnalyticsEngine.evaluateStudent(
            exam = exam,
            result = buildCurrentRecord()
        )
    }
    val canSave = canCommitWith(studentId, name, number)

    fun handleClose(showSavedToast: Boolean) {
        if (canSave && (hasUserEdited || isExistingResult)) {
            val record = buildCurrentRecord()
            val replacedOldId = when {
                record.id != trackedRecordId -> trackedRecordId
                record.id != initial.id -> initial.id
                else -> null
            }
            onCloseAndCommit(record, replacedOldId, showSavedToast)
        } else {
            onCloseAndCommit(null, null, false)
        }
    }

    Dialog(
        onDismissRequest = { handleClose(showSavedToast = false) },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("optical_sheet_edit_dialog"),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Üst Başlık Barı
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kağıt Kontrol & Düzenleme",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = if (hasUserEdited && canSave) {
                                "✓ Değişiklikler anında kaydedildi • Analizler güncel"
                            } else {
                                "${exam.title} • Her dokunuş analizi anında günceller"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hasUserEdited && canSave) Color(0xFF15803D) else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (hasUserEdited && canSave) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isExistingResult && onDeleteExisting != null) {
                        IconButton(
                            onClick = { onDeleteExisting(buildCurrentRecord()) },
                            modifier = Modifier.testTag("optical_edit_delete_student_button")
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Bu Öğrencinin Sonucunu Sil",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    IconButton(onClick = { handleClose(showSavedToast = false) }) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", modifier = Modifier.size(22.dp))
                    }
                }

                // Kaydırılabilir İçerik
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Canlı Puan / Net / Yeşil Doğru / Kırmızı Yanlış / Boş Özeti
                    OpticalLiveScoreHeader(eval = liveEval)

                    // Okul No eşleştiğinde otomatik tamamlama bilgisi
                    if (autoCompletedStudentName.isNotBlank() && studentId.isNotBlank()) {
                        Surface(
                            color = Color(0xFFDCFCE7),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "⚡ Okul no sınıf listesinde kayıtlı — $autoCompletedStudentName ($section) bilgileri otomatik tamamlandı.",
                                color = Color(0xFF166534),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }

                    // Sınıf Listesinden Öğrenci Eşleştirme
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showStudentPicker = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (studentId.isNotBlank()) {
                                    "🎓 Kayıtlı Öğrenci: $name (No: $number)"
                                } else {
                                    "Sınıf Listesinden Öğrenci Seç (veya Aşağıya Yaz)"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                        DropdownMenu(
                            expanded = showStudentPicker,
                            onDismissRequest = { showStudentPicker = false }
                        ) {
                            students.forEach { st ->
                                DropdownMenuItem(
                                    text = { Text("${st.studentNumber} - ${st.fullName}") },
                                    onClick = {
                                        studentId = st.id
                                        name = st.fullName
                                        number = st.studentNumber
                                        section = defaultSection
                                        autoCompletedStudentName = st.fullName
                                        showStudentPicker = false
                                        emitLiveChange(
                                            curStudentId = st.id,
                                            curName = st.fullName,
                                            curNumber = st.studentNumber,
                                            curSection = defaultSection
                                        )
                                    }
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { newName ->
                                name = newName
                                // İsim elle değiştirilirse ve kayıtlı öğrenciyle uyuşmuyorsa bağlantıyı gevşet
                                val matched = students.firstOrNull { it.id == studentId }
                                if (matched != null && matched.fullName != newName) {
                                    studentId = ""
                                    autoCompletedStudentName = ""
                                }
                                emitLiveChange(curStudentId = studentId, curName = newName)
                            },
                            label = { Text("Adı Soyadı") },
                            singleLine = true,
                            modifier = Modifier.weight(1.5f)
                        )
                        OutlinedTextField(
                            value = number,
                            onValueChange = { rawNo ->
                                val trimmedNo = rawNo.take(6)
                                number = trimmedNo
                                val hit = OpticalOmrScannerEngine.findRegisteredStudent(
                                    students = students,
                                    studentNumber = trimmedNo
                                )
                                if (hit != null) {
                                    studentId = hit.id
                                    name = hit.fullName
                                    number = hit.studentNumber.ifBlank { trimmedNo }
                                    section = defaultSection
                                    autoCompletedStudentName = hit.fullName
                                    emitLiveChange(
                                        curStudentId = hit.id,
                                        curName = hit.fullName,
                                        curNumber = hit.studentNumber.ifBlank { trimmedNo },
                                        curSection = defaultSection
                                    )
                                } else {
                                    if (studentId.isNotBlank()) {
                                        studentId = ""
                                        autoCompletedStudentName = ""
                                    }
                                    emitLiveChange(curStudentId = "", curNumber = trimmedNo)
                                }
                            },
                            label = { Text("Okul No") },
                            singleLine = true,
                            modifier = Modifier.weight(0.75f)
                        )
                        OutlinedTextField(
                            value = section,
                            onValueChange = { newSec ->
                                val cleanSec = newSec.take(8)
                                section = cleanSec
                                emitLiveChange(curSection = cleanSec)
                            },
                            label = { Text("Şube") },
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                                Surface(
                                    onClick = {
                                        booklet = b
                                        emitLiveChange(curBooklet = b)
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (booklet == b) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    ) {
                                        Text(
                                            text = b,
                                            color = if (booklet == b) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Yeşil (Doğru) / Kırmızı (Yanlış) Renk Kodlu Cevap Düzenleyici
                    OpticalColorCodedAnswerEditor(
                        exam = exam,
                        booklet = booklet,
                        answersBySubject = answers,
                        flaggedQuestions = flaggedQuestions,
                        isAnswerKeyMode = false,
                        onQuestionEdited = { subjId, qIdx ->
                            val curSet = flaggedQuestions[subjId]
                            if (curSet != null && qIdx in curSet) {
                                val nextFlags = flaggedQuestions.toMutableMap()
                                val remaining = curSet - qIdx
                                if (remaining.isEmpty()) nextFlags.remove(subjId) else nextFlags[subjId] = remaining
                                flaggedQuestions = nextFlags.toMap()
                            }
                        },
                        onAnswersChanged = { nextAnswers ->
                            answers = nextAnswers
                            emitLiveChange(curAnswers = nextAnswers, curFlags = flaggedQuestions)
                        }
                    )
                }

                // Alt Kaydet Çubuğu (Navigation Bar güvenli alanlı)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!canSave) {
                            Text(
                                text = "⚠️ Kaydetmek için listeden öğrenci seçin veya Ad Soyad / Okul No girin.",
                                color = Color(0xFFDC2626),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Button(
                            onClick = { handleClose(showSavedToast = true) },
                            enabled = canSave,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("optical_edit_save_update_analysis_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tamamlandı & Kapat", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}
