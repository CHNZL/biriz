package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.data.model.ClassRoom
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalStudentScanResult
import com.example.data.model.Student
import java.util.Locale

data class OpticalPublishStudentCandidate(
    val key: String,
    val canonicalStudentId: String,
    val student: Student,
    val scanResult: OpticalStudentScanResult?,
    val score100: Double?
)

internal fun buildPublishCandidates(
    exam: OpticalExamDefinition,
    results: List<OpticalStudentScanResult>,
    students: List<Student>
): List<OpticalPublishStudentCandidate> {
    val normNum: (String) -> String = { raw ->
        raw.trim().trimStart('0').ifBlank { raw.trim() }
    }
    val usedResultIds = HashSet<String>()
    val list = mutableListOf<OpticalPublishStudentCandidate>()

    students.forEach { st ->
        val cleanStNum = normNum(st.studentNumber)
        val match = results.firstOrNull { r ->
            r.studentId == st.id ||
                (cleanStNum.isNotBlank() && normNum(r.studentNumber) == cleanStNum)
        }
        if (match != null) usedResultIds.add(match.id)
        val score = match?.let { OpticalExamAnalyticsEngine.evaluateStudent(exam, it).score100 }
        list.add(
            OpticalPublishStudentCandidate(
                key = "st_${st.id}",
                canonicalStudentId = st.id,
                student = st,
                scanResult = match,
                score100 = score
            )
        )
    }

    // Sınıf listesi dışında kalmış / harici okunmuş sonuçları da uygulama içi önizleme için ekle
    results.filter { it.id !in usedResultIds }.forEach { res ->
        val synthStudent = Student(
            id = res.studentId.ifBlank { res.id },
            studentNumber = res.studentNumber,
            fullName = res.studentName.ifBlank { "Öğrenci (${res.studentNumber})" },
            gender = ""
        )
        val score = OpticalExamAnalyticsEngine.evaluateStudent(exam, res).score100
        list.add(
            OpticalPublishStudentCandidate(
                key = "ext_${res.id}",
                canonicalStudentId = res.studentId.trim(),
                student = synthStudent,
                scanResult = res,
                score100 = score
            )
        )
    }

    return list.sortedWith(
        compareByDescending<OpticalPublishStudentCandidate> { it.scanResult != null }
            .thenBy { it.student.studentNumber.toIntOrNull() ?: Int.MAX_VALUE }
            .thenBy { it.student.fullName.lowercase(Locale("tr", "TR")) }
    )
}

@Composable
fun OpticalPreviewAndPublishDialog(
    exam: OpticalExamDefinition,
    results: List<OpticalStudentScanResult>,
    students: List<Student>,
    isDarkTheme: Boolean,
    isPublishing: Boolean,
    onDismiss: () -> Unit,
    onOpenInAppPreview: (OpticalPublishStudentCandidate) -> Unit,
    onPublishSelectedTestStudents: (selectedStudentIds: List<String>, resolvedResults: List<OpticalStudentScanResult>) -> Unit,
    onPublishFullClass: (notifyParents: Boolean) -> Unit,
    onUnpublish: () -> Unit
) {
    val candidates = remember(exam, results, students) {
        buildPublishCandidates(exam, results, students)
    }
    var searchQuery by remember { mutableStateOf("") }
    var selectedTestStudentIds by remember(exam.id, exam.previewStudentIds) {
        val initial = exam.previewStudentIds.filter { id ->
            candidates.any { it.canonicalStudentId == id }
        }.ifEmpty {
            listOfNotNull(candidates.firstOrNull { it.canonicalStudentId.isNotBlank() && it.scanResult != null }?.canonicalStudentId)
        }
        mutableStateOf(initial.toSet())
    }
    var focusedCandidateKey by remember(exam.id) {
        mutableStateOf(
            candidates.firstOrNull { it.canonicalStudentId in exam.previewStudentIds }?.key
                ?: candidates.firstOrNull { it.scanResult != null }?.key
                ?: candidates.firstOrNull()?.key.orEmpty()
        )
    }
    val isFullUpdate = exam.isPublishedToParents
    var notifyParentsOnFullPublish by remember(exam.id, isFullUpdate) {
        mutableStateOf(!isFullUpdate)
    }

    val filteredCandidates = remember(candidates, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale("tr", "TR"))
        if (q.isBlank()) candidates
        else candidates.filter {
            it.student.fullName.lowercase(Locale("tr", "TR")).contains(q) ||
                it.student.studentNumber.lowercase(Locale("tr", "TR")).contains(q)
        }
    }

    val focusedCandidate = candidates.firstOrNull { it.key == focusedCandidateKey }
        ?: candidates.firstOrNull { it.canonicalStudentId in selectedTestStudentIds }
        ?: candidates.firstOrNull()

    val previousPublishedCount = exam.publishedClassStats?.participantCount ?: 0
    val deltaSincePublish = results.size - previousPublishedCount
    val missingRosterCount = if (students.isNotEmpty()) {
        candidates.count { it.canonicalStudentId.isNotBlank() && it.scanResult == null }
    } else 0

    val emerald = OpticalDesignTokens.Emerald
    val amber = OpticalDesignTokens.Amber
    val blue = OpticalDesignTokens.Blue
    val rose = OpticalDesignTokens.Rose
    val surfaceColor = OpticalDesignTokens.cardSurface(isDarkTheme)
    val borderColor = OpticalDesignTokens.cardBorder(isDarkTheme)

    Dialog(
        onDismissRequest = { if (!isPublishing) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 540.dp)
                .testTag("optical_preview_publish_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = surfaceColor,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = 8.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // 1. BAŞLIK ŞERİDİ
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            when {
                                isFullUpdate -> CommDesignTokens.emeraldGradient(isDarkTheme)
                                exam.isTestPreviewActive -> CommDesignTokens.amberGradient(isDarkTheme)
                                else -> OpticalDesignTokens.heroGradient(isDarkTheme)
                            }
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    isFullUpdate -> "YAYINLI SINAV • GÜNCELLE & ÖNİZLE"
                                    exam.isTestPreviewActive -> "TEST ÖNİZLEME YAYINI AKTİF"
                                    else -> "VELİ ÖNİZLEME VE YAYINLAMA"
                                },
                                color = Color.White.copy(alpha = 0.88f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = exam.title,
                                color = Color.White,
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append("${results.size} okunan kağıt")
                                    if (students.isNotEmpty()) {
                                        append(" • ${students.size} kayıtlı öğrenci")
                                        if (missingRosterCount > 0) append(" ($missingRosterCount eksik)")
                                    }
                                },
                                color = Color.White.copy(alpha = 0.84f),
                                fontSize = 11.5.sp
                            )
                        }
                        IconButton(
                            onClick = { if (!isPublishing) onDismiss() },
                            enabled = !isPublishing
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Kapat", tint = Color.White)
                        }
                    }
                }

                // 2. KAYDIRILABİLİR İÇERİK
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Durum & Eksik Öğrenci Bilgi Kartı
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = when {
                            isFullUpdate && deltaSincePublish > 0 -> emerald.copy(alpha = if (isDarkTheme) 0.16f else 0.10f)
                            exam.isTestPreviewActive -> amber.copy(alpha = if (isDarkTheme) 0.16f else 0.10f)
                            else -> blue.copy(alpha = if (isDarkTheme) 0.14f else 0.08f)
                        },
                        border = BorderStroke(
                            1.dp,
                            when {
                                isFullUpdate && deltaSincePublish > 0 -> emerald.copy(alpha = 0.4f)
                                exam.isTestPreviewActive -> amber.copy(alpha = 0.45f)
                                else -> blue.copy(alpha = 0.3f)
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = when {
                                    isFullUpdate && deltaSincePublish > 0 -> emerald
                                    exam.isTestPreviewActive -> amber
                                    else -> blue
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = when {
                                        isFullUpdate && deltaSincePublish > 0 ->
                                            "Son yayından sonra +$deltaSincePublish yeni öğrenci eklendi ($previousPublishedCount → ${results.size})"
                                        isFullUpdate ->
                                            "Sınav şu an tüm sınıfa yayında ($previousPublishedCount katılımcı)"
                                        exam.isTestPreviewActive ->
                                            "Şu an yalnızca ${exam.previewStudentIds.size} seçili öğrencinin veli hesabında görünür"
                                        else ->
                                            "Önce tek öğrenci seçerek test edin, hazır olunca tüm sınıfa yayınlayın"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (isFullUpdate) {
                                        "\"Tüm Sınıfa Güncelle\" tuşuna bastığınızda yeni eklenen eksik öğrencilerin karneleri kendi velilerine gider; diğer velilerde katılımcı sayısı (${results.size}) ve sınıf ortalaması otomatik güncellenir."
                                    } else {
                                        "Test yayını sessiz çalışır; bildirim göndermez ve seçmedikçe diğer sınıf velilerine kesinlikle görünmez."
                                    },
                                    fontSize = 11.sp,
                                    lineHeight = 15.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Bölüm A: Öğrenci Seçici (Uygulama İçi Önizleme veya Sessiz Test Hesabı İçin)
                    Text(
                        text = "Önizleme / Test Öğrencisi Seç",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (candidates.size > 6) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Öğrenci adı veya numarası ara...", fontSize = 12.5.sp) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("optical_preview_student_search")
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = OpticalDesignTokens.subtleFill(isDarkTheme),
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 200.dp)
                                .verticalScroll(rememberScrollState())
                                .padding(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (filteredCandidates.isEmpty()) {
                                Text(
                                    text = "Eşleşen öğrenci bulunamadı.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            } else {
                                filteredCandidates.forEach { cand ->
                                    val canCloudTest = cand.canonicalStudentId.isNotBlank()
                                    val isChecked = canCloudTest && cand.canonicalStudentId in selectedTestStudentIds
                                    val isFocused = cand.key == focusedCandidate?.key
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = when {
                                            isChecked -> amber.copy(alpha = if (isDarkTheme) 0.18f else 0.12f)
                                            isFocused -> blue.copy(alpha = if (isDarkTheme) 0.16f else 0.08f)
                                            else -> Color.Transparent
                                        },
                                        border = if (isChecked || isFocused) {
                                            BorderStroke(1.dp, (if (isChecked) amber else blue).copy(alpha = 0.45f))
                                        } else null,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                focusedCandidateKey = cand.key
                                                if (canCloudTest) {
                                                    selectedTestStudentIds = if (isChecked) {
                                                        selectedTestStudentIds - cand.canonicalStudentId
                                                    } else {
                                                        selectedTestStudentIds + cand.canonicalStudentId
                                                    }
                                                }
                                            }
                                            .testTag("optical_preview_candidate_${cand.key}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (isChecked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                                contentDescription = null,
                                                tint = when {
                                                    !canCloudTest -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                                    isChecked -> amber
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = cand.student.fullName,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = buildString {
                                                        if (cand.student.studentNumber.isNotBlank()) {
                                                            append("No: ${cand.student.studentNumber} • ")
                                                        }
                                                        if (cand.score100 != null) {
                                                            append("Okundu (${OpticalExamAnalyticsEngine.formatDecimalTr(cand.score100, 1)} Puan)")
                                                        } else {
                                                            append("Kağıdı henüz okutulmadı")
                                                        }
                                                    },
                                                    fontSize = 10.5.sp,
                                                    color = if (cand.score100 != null) emerald else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            if (!canCloudTest) {
                                                Text(
                                                    text = "Sınıf dışı",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // İkili Önizleme Aksiyonları
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                focusedCandidate?.let(onOpenInAppPreview)
                            },
                            enabled = !isPublishing && focusedCandidate != null,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, blue.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_optical_open_in_app_preview")
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, tint = blue, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = focusedCandidate?.let {
                                    "Veli Ekranını Aç (${it.student.fullName.substringBefore(" ")})"
                                } ?: "Veli Ekranını Önizle",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = blue,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!isFullUpdate) {
                            Button(
                                onClick = {
                                    val ids = selectedTestStudentIds.toList()
                                    if (ids.isNotEmpty()) {
                                        // Numarası eşleşen ancak studentId alanı boş kalmış sonuçları da test öğrencisine bağla
                                        val normNum: (String) -> String = { raw ->
                                            raw.trim().trimStart('0').ifBlank { raw.trim() }
                                        }
                                        val numToId = candidates
                                            .filter { it.canonicalStudentId in ids && it.student.studentNumber.isNotBlank() }
                                            .associate { normNum(it.student.studentNumber) to it.canonicalStudentId }
                                        val resolvedResults = results.map { r ->
                                            if (r.studentId.isBlank()) {
                                                val mappedId = numToId[normNum(r.studentNumber)]
                                                if (!mappedId.isNullOrBlank()) r.copy(studentId = mappedId) else r
                                            } else r
                                        }
                                        onPublishSelectedTestStudents(ids, resolvedResults)
                                    }
                                },
                                enabled = !isPublishing && selectedTestStudentIds.isNotEmpty(),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = amber,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_optical_publish_test_students")
                            ) {
                                Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (selectedTestStudentIds.isEmpty()) {
                                        "Test Yayını İçin Öğrenci İşaretleyin"
                                    } else {
                                        "Seçili ${selectedTestStudentIds.size} Öğrenciye Test Yayını (Sessiz)"
                                    },
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = borderColor)

                    if (missingRosterCount > 0) {
                        val missingNames = remember(candidates) {
                            candidates
                                .filter { it.canonicalStudentId.isNotBlank() && it.scanResult == null }
                                .map { it.student.fullName.trim().ifBlank { "No: ${it.student.studentNumber}" } }
                        }
                        val previewNamesText = remember(missingNames) {
                            val shown = missingNames.take(4)
                            val extra = (missingNames.size - shown.size).coerceAtLeast(0)
                            if (extra > 0) "${shown.joinToString(", ")} +$extra kişi" else shown.joinToString(", ")
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = amber.copy(alpha = if (isDarkTheme) 0.16f else 0.11f),
                            border = BorderStroke(1.dp, amber.copy(alpha = 0.42f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("optical_missing_roster_reminder")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Warning,
                                    contentDescription = "Eksik kâğıt hatırlatması",
                                    tint = amber,
                                    modifier = Modifier
                                        .padding(top = 1.dp)
                                        .size(18.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Text(
                                        text = "$missingRosterCount öğrencinin kâğıdı henüz okunmadı (${results.size}/${students.size})",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFF92400E)
                                    )
                                    if (previewNamesText.isNotBlank()) {
                                        Text(
                                            text = "Eksik: $previewNamesText",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = "Kısmi yayın yapabilirsiniz; kalan kâğıtları sonradan okutup güncellediğinizde istatistikler otomatik yenilenir.",
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Bölüm B: Tüm Sınıfa Yayınla / Güncelle
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = OpticalDesignTokens.subtleFill(isDarkTheme),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !isPublishing) {
                                notifyParentsOnFullPublish = !notifyParentsOnFullPublish
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = notifyParentsOnFullPublish,
                                onCheckedChange = { if (!isPublishing) notifyParentsOnFullPublish = it }
                            )
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = if (notifyParentsOnFullPublish) emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isFullUpdate) {
                                    "Tüm velilere güncelleme bildirimi gönder"
                                } else {
                                    "Tüm sınıf velilerine yayın bildirimi gönder"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Button(
                        onClick = { onPublishFullClass(notifyParentsOnFullPublish) },
                        enabled = !isPublishing && results.isNotEmpty(),
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = emerald,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_optical_publish_full_class")
                    ) {
                        if (isPublishing) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(
                                imageVector = if (isFullUpdate) Icons.Default.CloudDone else Icons.Default.CloudUpload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = when {
                                isFullUpdate && deltaSincePublish > 0 ->
                                    "Tüm Sınıfa Güncelle (+$deltaSincePublish Yeni Öğrenci)"
                                isFullUpdate ->
                                    "Tüm Sınıfa Güncelle (${results.size} Öğrenci)"
                                else ->
                                    "Tüm Sınıfa Yayınla (${results.size} Öğrenci)"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (exam.isPublishedToParents || exam.isTestPreviewActive) {
                        TextButton(
                            onClick = onUnpublish,
                            enabled = !isPublishing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("btn_optical_unpublish_from_dialog")
                        ) {
                            Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = rose, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (exam.isTestPreviewActive) "Test Önizleme Yayınını Kapat" else "Sınavı Yayından Kaldır",
                                color = rose,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OpticalParentPreviewDialog(
    classRoom: ClassRoom,
    exam: OpticalExamDefinition,
    results: List<OpticalStudentScanResult>,
    candidates: List<OpticalPublishStudentCandidate>,
    initialCandidateKey: String,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }

    val context = LocalContext.current
    val initialIndex = remember(candidates, initialCandidateKey) {
        candidates.indexOfFirst { it.key == initialCandidateKey }.coerceAtLeast(0)
    }
    var currentIndex by remember(initialIndex) { mutableIntStateOf(initialIndex) }
    val activeCandidate = candidates.getOrNull(currentIndex) ?: candidates.firstOrNull()

    val syntheticStats = remember(exam, results) {
        OpticalExamAnalyticsEngine.buildPublishedClassStats(exam, results)
    }
    val previewExam = remember(exam, syntheticStats) {
        exam.copy(
            isPublishedToParents = true,
            previewStudentIds = emptyList(),
            publishedAt = if (exam.publishedAt > 0L) exam.publishedAt else System.currentTimeMillis(),
            publishedClassStats = syntheticStats
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("optical_in_app_parent_preview_dialog"),
            color = CommDesignTokens.chatCanvasBackground(isDarkTheme)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Önizleme Üst Çubuğu
                Surface(
                    color = Color(0xFF92400E),
                    shadowElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ÖNİZLEME MODU • VELİ GÖRÜNÜMÜ",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFFDE68A),
                                    letterSpacing = 0.7.sp
                                )
                                Text(
                                    text = activeCandidate?.let { "${it.student.fullName} Velisi" } ?: "Veli Ekranı",
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (candidates.size > 1) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            currentIndex = if (currentIndex <= 0) candidates.lastIndex else currentIndex - 1
                                        }
                                    ) {
                                        Icon(Icons.Default.ChevronLeft, contentDescription = "Önceki Öğrenci", tint = Color.White)
                                    }
                                    Text(
                                        text = "${currentIndex + 1}/${candidates.size}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFEF3C7)
                                    )
                                    IconButton(
                                        onClick = {
                                            currentIndex = if (currentIndex >= candidates.lastIndex) 0 else currentIndex + 1
                                        }
                                    ) {
                                        Icon(Icons.Default.ChevronRight, contentDescription = "Sonraki Öğrenci", tint = Color.White)
                                    }
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("btn_close_optical_parent_preview")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Önizlemeyi Kapat", tint = Color.White)
                            }
                        }
                    }
                }

                // Gerçek Veli Sınav Ekranı (Birebir Aynı Kompozisyon)
                if (activeCandidate != null) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        ParentOpticalExamsSubScreen(
                            student = activeCandidate.student,
                            classRoom = classRoom,
                            publishedExams = listOf(previewExam),
                            studentResultsByExamId = activeCandidate.scanResult?.let { mapOf(previewExam.id to it) }
                                ?: emptyMap(),
                            isSyncing = false,
                            isDarkTheme = isDarkTheme,
                            onRefresh = {
                                Toast.makeText(
                                    context,
                                    "Canlı önizleme modunda güncel yerel sonuçlar gösteriliyor.",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}
