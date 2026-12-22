package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.example.util.OpticalOmrScannerEngine

@Composable
internal fun ManualOpticalEntryDialog(
    classRoom: ClassRoom,
    exam: OpticalExamDefinition,
    students: List<Student>,
    initial: OpticalStudentScanResult,
    isExistingResult: Boolean,
    isDarkTheme: Boolean = isSystemInDarkTheme(),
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
                // Üst Kurumsal Gradient Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(OpticalDesignTokens.heroGradient(isDarkTheme))
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .align(Alignment.Center),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "OPTİK KAĞIT KONTROLÜ",
                                color = OpticalDesignTokens.Turquoise,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.9.sp
                            )
                            Text(
                                text = name.ifBlank { "Yeni Cevap Kağıdı" },
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (hasUserEdited && canSave) {
                                    "✓ Değişiklikler anında kaydedildi • Analizler güncel"
                                } else {
                                    "${exam.title} • Her dokunuş analizi anında günceller"
                                },
                                color = if (hasUserEdited && canSave) Color(0xFF6EE7B7) else Color.White.copy(alpha = 0.78f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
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
                                    tint = Color(0xFFFCA5A5),
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        IconButton(onClick = { handleClose(showSavedToast = false) }) {
                            Icon(Icons.Default.Close, contentDescription = "Kapat", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }
                }

                // Kaydırılabilir İçerik
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Canlı Puan / Net / Doğru / Yanlış / Boş Özeti
                        OpticalLiveScoreHeader(eval = liveEval)

                        // Öğrenci Kimlik & Kitapçık Kartı
                        OpticalStudioCard(isDark = isDarkTheme) {
                            OpticalSectionHeader(
                                title = "Öğrenci & Kitapçık Bilgisi",
                                subtitle = "Okul numarasını yazdığınızda kayıtlı öğrenci otomatik tamamlanır",
                                icon = Icons.Default.PersonSearch,
                                iconTint = OpticalDesignTokens.Blue
                            )

                            if (autoCompletedStudentName.isNotBlank() && studentId.isNotBlank()) {
                                Surface(
                                    color = OpticalDesignTokens.Emerald.copy(alpha = 0.13f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, OpticalDesignTokens.Emerald.copy(alpha = 0.3f))
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Default.Bolt, contentDescription = null, tint = OpticalDesignTokens.Emerald, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "Sınıf listesiyle eşleşti: $autoCompletedStudentName ($section)",
                                            color = OpticalDesignTokens.Emerald,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                            }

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
                                            "Sınıf Listesinden Seçili: $name (No: $number)"
                                        } else {
                                            "Sınıf Listesinden Öğrenci Seç"
                                        },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp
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
                                        val matched = students.firstOrNull { it.id == studentId }
                                        if (matched != null && matched.fullName != newName) {
                                            studentId = ""
                                            autoCompletedStudentName = ""
                                        }
                                        emitLiveChange(curStudentId = studentId, curName = newName)
                                    },
                                    label = { Text("Adı Soyadı") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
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
                                    shape = RoundedCornerShape(10.dp),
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
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(0.7f)
                                )
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Kitapçık:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                if (exam.bookletLetters.size == 1) {
                                    OpticalStatusPill(
                                        text = "${exam.bookletLetters.first()} Kitapçığı (Tek)",
                                        accent = OpticalDesignTokens.Blue,
                                        icon = Icons.Default.CheckCircle
                                    )
                                } else {
                                    exam.bookletLetters.forEach { b ->
                                        val sel = booklet == b
                                        Surface(
                                            onClick = {
                                                booklet = b
                                                emitLiveChange(curBooklet = b)
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (sel) {
                                                if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy
                                            } else OpticalDesignTokens.subtleFill(isDarkTheme),
                                            border = BorderStroke(1.dp, if (sel) Color.Transparent else OpticalDesignTokens.cardBorder(isDarkTheme)),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 16.dp)
                                            ) {
                                                Text(
                                                    text = b,
                                                    color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.ExtraBold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Yeşil (Doğru) / Kırmızı (Yanlış) Renk Kodlu Cevap Düzenleyici
                        OpticalStudioCard(isDark = isDarkTheme) {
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
                    }
                }

                // Alt Kaydet Çubuğu
                Surface(
                    color = OpticalDesignTokens.cardSurface(isDarkTheme),
                    tonalElevation = 4.dp,
                    border = BorderStroke(1.dp, OpticalDesignTokens.cardBorder(isDarkTheme))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!canSave) {
                            Text(
                                text = "Kaydetmek için listeden öğrenci seçin veya Ad Soyad / Okul No girin.",
                                color = OpticalDesignTokens.Crimson,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Button(
                            onClick = { handleClose(showSavedToast = true) },
                            enabled = canSave,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy
                            ),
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
