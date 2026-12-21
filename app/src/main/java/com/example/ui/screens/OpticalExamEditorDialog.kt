package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ClassRoom
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalExamPreset
import com.example.data.model.OpticalPenaltyRule
import com.example.data.model.OpticalSheetLayoutType
import com.example.data.model.OpticalSubjectConfig
import java.util.Calendar
import java.util.Locale

@Composable
fun OpticalExamEditorDialog(
    classRoom: ClassRoom,
    initialExam: OpticalExamDefinition?,
    onDismiss: () -> Unit,
    onSave: (OpticalExamDefinition) -> Unit,
    onDeleteExam: ((OpticalExamDefinition) -> Unit)? = null
) {
    val context = LocalContext.current
    val isEditing = initialExam != null
    val defaultGradeBadge = "${classRoom.gradeLevel.coerceIn(1, 8)}. SINIF"

    var title by remember {
        mutableStateOf(
            initialExam?.title ?: "İLKOKUL $defaultGradeBadge OPTİK CEVAP FORMU"
        )
    }
    var gradeBadge by remember { mutableStateOf(initialExam?.gradeBadge ?: defaultGradeBadge) }
    var examDateYmd by remember {
        mutableStateOf(initialExam?.examDateYmd?.ifBlank { OpticalExamAnalyticsEngine.todayYmd() } ?: OpticalExamAnalyticsEngine.todayYmd())
    }
    var choiceCount by remember { mutableIntStateOf(initialExam?.choiceCount ?: 4) }
    var bookletCount by remember { mutableIntStateOf(initialExam?.bookletCount ?: 2) }
    var penaltyRule by remember { mutableStateOf(initialExam?.penaltyRule ?: OpticalPenaltyRule.NONE) }
    var layoutType by remember { mutableStateOf(initialExam?.layoutType ?: OpticalSheetLayoutType.FULL_A4) }

    val subjects = remember {
        mutableStateListOf<OpticalSubjectConfig>().apply {
            addAll(initialExam?.subjects ?: OpticalExamPreset.GRADE_4_FULL.subjects)
        }
    }

    val totalQuestions = subjects.sumOf { it.questionCount }

    fun applyPreset(preset: OpticalExamPreset) {
        gradeBadge = "${classRoom.gradeLevel.coerceIn(1, 8)}. SINIF"
        choiceCount = preset.choiceCount
        bookletCount = preset.bookletCount
        layoutType = preset.layoutType
        subjects.clear()
        subjects.addAll(preset.subjects)
        if (!isEditing) {
            title = if (preset.layoutType == OpticalSheetLayoutType.HALF_A5_TWO_UP) {
                "$gradeBadge MİNİ OPTİK SINAV FORMU"
            } else {
                "İLKOKUL $gradeBadge OPTİK CEVAP FORMU"
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 560.dp)
                .testTag("optical_exam_editor_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Başlık
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isEditing) "Optik Sınavı Düzenle" else "Yeni Optik Sınav & Form Oluştur",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Toplam ${subjects.size} ders • $totalQuestions soru • $choiceCount şık",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", modifier = Modifier.size(22.dp))
                    }
                }

                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Hazır Şablonlar
                    Text(
                        text = "⚡ Hızlı Şablon Seç",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OpticalExamPreset.entries.forEach { preset ->
                            Surface(
                                onClick = { applyPreset(preset) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("optical_preset_${preset.name.lowercase()}")
                            ) {
                                Text(
                                    text = preset.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }

                    // Sayfa Düzeni: Tam Sayfa (1 Öğr/A4) veya Mini Yarım Sayfa (2 Öğr/A4)
                    Text(
                        text = "📄 Form Düzeni (Kağıt Boyutu)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OpticalSheetLayoutType.entries.forEach { lt ->
                            val sel = layoutType == lt
                            Surface(
                                onClick = { layoutType = lt },
                                shape = RoundedCornerShape(12.dp),
                                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = BorderStroke(
                                    width = if (sel) 1.5.dp else 1.dp,
                                    color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 60.dp)
                                    .testTag("optical_layout_${lt.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = if (lt == OpticalSheetLayoutType.HALF_A5_TWO_UP) "✂ Mini 2'li (A5)" else "📄 Tam Sayfa (A4)",
                                        color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = if (lt == OpticalSheetLayoutType.HALF_A5_TWO_UP) {
                                            "2 öğrenci / A4 • %50 tasarruf"
                                        } else {
                                            "1 öğrenci / A4 • Ad-Soyad kodlu"
                                        },
                                        color = if (sel) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 10.5.sp
                                    )
                                }
                            }
                        }
                    }

                    if (layoutType == OpticalSheetLayoutType.HALF_A5_TWO_UP && totalQuestions > 40) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "⚠️ Mini Yarım Sayfa düzeni en fazla 40 soru için en ferah sonucu verir (şu an $totalQuestions soru). Daha fazla soru için Tam Sayfa düzenini seçebilirsiniz.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    // Sınav Başlığı
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Sınav / Form Başlığı") },
                        placeholder = { Text("Örn: 1. Dönem 1. Deneme Sınavı") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("optical_exam_title_input")
                    )

                    // Rozet + Tarih
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = gradeBadge,
                            onValueChange = { gradeBadge = it.take(12) },
                            label = { Text("Sağ Üst Etiket") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                val parts = examDateYmd.split("-")
                                val cal = Calendar.getInstance()
                                val y = parts.getOrNull(0)?.toIntOrNull() ?: cal.get(Calendar.YEAR)
                                val m = (parts.getOrNull(1)?.toIntOrNull() ?: (cal.get(Calendar.MONTH) + 1)) - 1
                                val d = parts.getOrNull(2)?.toIntOrNull() ?: cal.get(Calendar.DAY_OF_MONTH)
                                DatePickerDialog(context, { _, py, pm, pd ->
                                    examDateYmd = String.format(Locale.US, "%04d-%02d-%02d", py, pm + 1, pd)
                                }, y, m, d).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 54.dp)
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = OpticalExamAnalyticsEngine.formatYmdTr(examDateYmd),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Şık Sayısı & Kitapçık Sayısı
                    Text("Şık Sayısı", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(3 to "3 Şık (A-C)", 4 to "4 Şık (A-D)", 5 to "5 Şık (A-E)").forEach { (cnt, lbl) ->
                            val sel = choiceCount == cnt
                            Surface(
                                onClick = { choiceCount = cnt },
                                shape = RoundedCornerShape(12.dp),
                                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = lbl,
                                    color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp)
                                )
                            }
                        }
                    }

                    Text("Kitapçık Türü", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(1 to "Tek (A)", 2 to "A - B", 4 to "A - B - C - D").forEach { (cnt, lbl) ->
                            val sel = bookletCount == cnt
                            Surface(
                                onClick = { bookletCount = cnt },
                                shape = RoundedCornerShape(12.dp),
                                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = lbl,
                                    color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp)
                                )
                            }
                        }
                    }

                    // Yanlış Kuralı
                    Text("Değerlendirme / Yanlış Kuralı", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OpticalPenaltyRule.entries.forEach { rule ->
                            val sel = penaltyRule == rule
                            Surface(
                                onClick = { penaltyRule = rule },
                                shape = RoundedCornerShape(12.dp),
                                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = rule.label,
                                    color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                                )
                            }
                        }
                    }

                    // Dersler ve Soru Sayıları
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Dersler & Soru Sayıları (${subjects.size}/6)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (subjects.size < 6) {
                            OutlinedButton(
                                onClick = {
                                    val nextIdx = subjects.size + 1
                                    subjects.add(
                                        OpticalSubjectConfig(
                                            id = "ders_${System.currentTimeMillis()}_$nextIdx",
                                            name = "DERS $nextIdx",
                                            questionCount = 15
                                        )
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("optical_add_subject_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Ders Ekle", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    subjects.forEachIndexed { idx, subj ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = subj.name,
                                    onValueChange = { newName ->
                                        subjects[idx] = subj.copy(name = newName.take(22))
                                    },
                                    label = { Text("Ders ${idx + 1}") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        if (subj.questionCount > 5) {
                                            subjects[idx] = subj.copy(questionCount = subj.questionCount - 1)
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Soru Azalt", modifier = Modifier.size(18.dp))
                                }
                                Text(
                                    text = "${subj.questionCount}",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.sp
                                )
                                IconButton(
                                    onClick = {
                                        if (subj.questionCount < 40) {
                                            subjects[idx] = subj.copy(questionCount = subj.questionCount + 1)
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Soru Artır", modifier = Modifier.size(18.dp))
                                }
                                if (subjects.size > 1) {
                                    IconButton(onClick = { subjects.removeAt(idx) }) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Dersi Kaldır",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isEditing && initialExam != null && onDeleteExam != null) {
                        OutlinedButton(
                            onClick = { onDeleteExam(initialExam) },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .heightIn(min = 50.dp)
                                .testTag("optical_exam_delete_in_editor_button")
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = "Sınavı Sil",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Sil",
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    Button(
                        onClick = {
                            val now = System.currentTimeMillis()
                            val cleanedSubjects = subjects.mapIndexed { i, s ->
                                s.copy(
                                    id = s.id.ifBlank { "ders_$i" },
                                    name = s.name.trim().ifBlank { "DERS ${i + 1}" },
                                    questionCount = s.questionCount.coerceIn(5, 40)
                                )
                            }
                            val result = (initialExam ?: OpticalExamDefinition(
                                id = "opt_${now}_${(100..999).random()}",
                                classId = classRoom.id,
                                title = title.trim().ifBlank { "OPTİK SINAV" },
                                createdAt = now
                            )).copy(
                                title = title.trim().ifBlank { "OPTİK SINAV" },
                                gradeBadge = gradeBadge.trim().ifBlank { defaultGradeBadge },
                                examDateYmd = examDateYmd,
                                subjects = cleanedSubjects,
                                choiceCount = choiceCount,
                                bookletCount = bookletCount,
                                penaltyRule = penaltyRule,
                                layoutType = layoutType,
                                updatedAt = now
                            )
                            onSave(result)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("optical_exam_save_button")
                    ) {
                        Text(
                            text = if (isEditing) "Değişiklikleri Kaydet" else "Optik Sınavı Oluştur",
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}
