package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateListOf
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
import com.example.data.model.OpticalPenaltyRule
import com.example.data.model.OpticalSheetLayoutType
import com.example.data.model.OpticalSubjectConfig
import java.util.Calendar
import java.util.Locale

internal data class OpticalExamEditorSnapshot(
    val title: String,
    val gradeBadge: String,
    val examDateYmd: String,
    val choiceCount: Int,
    val bookletCount: Int,
    val penaltyRule: OpticalPenaltyRule,
    val layoutType: OpticalSheetLayoutType,
    val subjects: List<OpticalSubjectConfig>,
    val continuousNumbering: Boolean = false
)

internal fun hasOpticalExamEditorChanges(
    baseline: OpticalExamEditorSnapshot,
    current: OpticalExamEditorSnapshot
): Boolean {
    if (baseline.title.trim() != current.title.trim()) return true
    if (baseline.gradeBadge.trim() != current.gradeBadge.trim()) return true
    if (baseline.examDateYmd.trim() != current.examDateYmd.trim()) return true
    if (baseline.choiceCount != current.choiceCount) return true
    if (baseline.bookletCount != current.bookletCount) return true
    if (baseline.penaltyRule != current.penaltyRule) return true
    if (baseline.layoutType != current.layoutType) return true
    if (baseline.continuousNumbering != current.continuousNumbering) return true
    if (baseline.subjects.size != current.subjects.size) return true
    return baseline.subjects.zip(current.subjects).any { (a, b) ->
        a.id != b.id || a.name.trim() != b.name.trim() || a.questionCount != b.questionCount
    }
}

@Composable
fun OpticalExamEditorDialog(
    classRoom: ClassRoom,
    initialExam: OpticalExamDefinition?,
    isDarkTheme: Boolean = isSystemInDarkTheme(),
    onDismiss: () -> Unit,
    onSave: (OpticalExamDefinition) -> Unit,
    onDeleteExam: ((OpticalExamDefinition) -> Unit)? = null
) {
    val context = LocalContext.current
    val isEditing = initialExam != null
    val defaultGradeBadge = "${classRoom.gradeLevel.coerceIn(1, 8)}. SINIF"

    val baseline = remember(initialExam?.id, initialExam?.updatedAt) {
        OpticalExamEditorSnapshot(
            title = initialExam?.title ?: "İLKOKUL $defaultGradeBadge OPTİK CEVAP FORMU",
            gradeBadge = initialExam?.gradeBadge ?: defaultGradeBadge,
            examDateYmd = initialExam?.examDateYmd?.ifBlank { OpticalExamAnalyticsEngine.todayYmd() }
                ?: OpticalExamAnalyticsEngine.todayYmd(),
            choiceCount = initialExam?.choiceCount ?: 4,
            bookletCount = initialExam?.bookletCount ?: 2,
            penaltyRule = initialExam?.penaltyRule ?: OpticalPenaltyRule.NONE,
            layoutType = initialExam?.layoutType ?: OpticalSheetLayoutType.FULL_A4,
            subjects = (initialExam?.subjects ?: OpticalExamPreset.GRADE_4_FULL.subjects).toList(),
            continuousNumbering = initialExam?.isContinuousMiniExam ?: false
        )
    }

    var title by remember(baseline) { mutableStateOf(baseline.title) }
    var gradeBadge by remember(baseline) { mutableStateOf(baseline.gradeBadge) }
    var examDateYmd by remember(baseline) { mutableStateOf(baseline.examDateYmd) }
    var choiceCount by remember(baseline) { mutableIntStateOf(baseline.choiceCount) }
    var bookletCount by remember(baseline) { mutableIntStateOf(baseline.bookletCount) }
    var penaltyRule by remember(baseline) { mutableStateOf(baseline.penaltyRule) }
    var layoutType by remember(baseline) { mutableStateOf(baseline.layoutType) }
    var continuousNumbering by remember(baseline) { mutableStateOf(baseline.continuousNumbering) }
    var selectedPreset by remember(baseline) { mutableStateOf<OpticalExamPreset?>(null) }
    var showUnsavedExitDialog by remember { mutableStateOf(false) }

    val subjects = remember(baseline) {
        mutableStateListOf<OpticalSubjectConfig>().apply {
            addAll(baseline.subjects)
        }
    }

    val effectiveContinuous = layoutType == OpticalSheetLayoutType.HALF_A5_TWO_UP && continuousNumbering

    val currentSnapshot = OpticalExamEditorSnapshot(
        title = title,
        gradeBadge = gradeBadge,
        examDateYmd = examDateYmd,
        choiceCount = choiceCount,
        bookletCount = bookletCount,
        penaltyRule = penaltyRule,
        layoutType = layoutType,
        subjects = subjects.toList(),
        continuousNumbering = effectiveContinuous
    )
    val hasUnsavedChanges = hasOpticalExamEditorChanges(baseline, currentSnapshot)

    val totalQuestions = subjects.sumOf { it.questionCount }
    val bookletSummary = when (bookletCount) {
        1 -> "Tek (A)"
        2 -> "A - B"
        else -> "A - B - C - D"
    }

    fun performSave() {
        val now = System.currentTimeMillis()
        val cleanedSubjects = subjects.mapIndexed { i, s ->
            s.copy(
                id = s.id.ifBlank { "ders_$i" },
                name = s.name.trim().ifBlank { "DERS ${i + 1}" },
                questionCount = s.questionCount.coerceIn(1, 40)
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
            continuousNumbering = effectiveContinuous,
            updatedAt = now
        )
        showUnsavedExitDialog = false
        onSave(result)
    }

    fun attemptDismiss() {
        if (hasUnsavedChanges) {
            showUnsavedExitDialog = true
        } else {
            onDismiss()
        }
    }

    fun applyPreset(preset: OpticalExamPreset) {
        selectedPreset = preset
        gradeBadge = "${classRoom.gradeLevel.coerceIn(1, 8)}. SINIF"
        choiceCount = preset.choiceCount
        bookletCount = preset.bookletCount
        layoutType = preset.layoutType
        continuousNumbering = preset.continuousNumbering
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

    val subjectAccents = listOf(
        OpticalDesignTokens.Blue,
        OpticalDesignTokens.Emerald,
        OpticalDesignTokens.Amber,
        OpticalDesignTokens.Rose,
        OpticalDesignTokens.Turquoise,
        OpticalDesignTokens.NavyMid
    )

    Dialog(
        onDismissRequest = { attemptDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .testTag("optical_exam_editor_dialog"),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Üst Kurumsal Gradient Başlık + Canlı Sınav Özeti
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(OpticalDesignTokens.heroGradient(isDarkTheme))
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 640.dp)
                            .align(Alignment.Center),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isEditing) "OPTİK SINAV AYARLARI" else "YENİ OPTİK SINAV TASARIMI",
                                    color = OpticalDesignTokens.Turquoise,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.sp
                                )
                                Text(
                                    text = if (isEditing) "Optik Sınavı Düzenle" else "Optik Sınav & Form Oluştur",
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (hasUnsavedChanges) {
                                Button(
                                    onClick = { performSave() },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = OpticalDesignTokens.Emerald,
                                        contentColor = Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("optical_exam_top_save_button")
                                ) {
                                    Icon(
                                        Icons.Default.Save,
                                        contentDescription = "Değişiklikleri Kaydet",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Kaydet",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.5.sp
                                    )
                                }
                            }
                            IconButton(
                                onClick = { attemptDismiss() },
                                modifier = Modifier.testTag("optical_exam_editor_close_button")
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Kapat",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        // Canlı yapılandırma özet şeridi
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EditorLiveBadge("${subjects.size} Ders")
                            EditorLiveBadge("$totalQuestions Soru")
                            EditorLiveBadge("$choiceCount Şık")
                            EditorLiveBadge("Kitapçık: $bookletSummary")
                            EditorLiveBadge(layoutType.shortBadge)
                            if (effectiveContinuous && subjects.size > 1) {
                                EditorLiveBadge("1→$totalQuestions Sıralı")
                            }
                        }
                    }
                }

                // 2. Yapılandırılmış 5 Adımlı Form İçeriği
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
                            .padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // BÖLÜM 1: HAZIR ŞABLONLAR
                        OpticalStudioCard(isDark = isDarkTheme) {
                            OpticalSectionHeader(
                                title = "1. Hızlı Şablon Seçimi",
                                subtitle = "Sınıf düzeyinize uygun hazır şablonla tüm ayarları tek dokunuşta doldurun",
                                icon = Icons.Default.AutoAwesome,
                                iconTint = OpticalDesignTokens.Amber
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OpticalExamPreset.entries.forEach { preset ->
                                    val isSel = selectedPreset == preset
                                    val qTotal = preset.subjects.sumOf { it.questionCount }
                                    val isMini = preset.layoutType == OpticalSheetLayoutType.HALF_A5_TWO_UP
                                    Surface(
                                        onClick = { applyPreset(preset) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (isSel) {
                                            if (isDarkTheme) OpticalDesignTokens.Turquoise.copy(alpha = 0.22f)
                                            else OpticalDesignTokens.Navy
                                        } else {
                                            OpticalDesignTokens.subtleFill(isDarkTheme)
                                        },
                                        border = BorderStroke(
                                            width = if (isSel) 1.6.dp else 1.dp,
                                            color = if (isSel) OpticalDesignTokens.Turquoise else OpticalDesignTokens.cardBorder(isDarkTheme)
                                        ),
                                        modifier = Modifier
                                            .width(176.dp)
                                            .heightIn(min = 82.dp)
                                            .testTag("optical_preset_${preset.name.lowercase()}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                val presetBadgeText = when {
                                                    preset.continuousNumbering -> "MİNİ SIRALI"
                                                    isMini -> "MİNİ 2'Lİ"
                                                    else -> "TAM A4"
                                                }
                                                val presetBadgeColor = when {
                                                    preset.continuousNumbering -> OpticalDesignTokens.Amber
                                                    isMini -> OpticalDesignTokens.Emerald
                                                    else -> OpticalDesignTokens.Turquoise
                                                }
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = presetBadgeColor.copy(alpha = 0.2f)
                                                ) {
                                                    Text(
                                                        text = presetBadgeText,
                                                        fontSize = 9.5.sp,
                                                        fontWeight = FontWeight.Black,
                                                        color = if (isSel && !isDarkTheme) Color.White else presetBadgeColor,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                                Text(
                                                    text = "$qTotal soru",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = if (isSel) Color.White else MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            Text(
                                                text = preset.label.substringBefore(" (").replace("✂ ", ""),
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${preset.subjects.size} ders • ${preset.choiceCount} şık • ${preset.bookletCount} kitapçık",
                                                fontSize = 10.5.sp,
                                                color = if (isSel) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // BÖLÜM 2: SINAV KİMLİĞİ & TARİH
                        OpticalStudioCard(isDark = isDarkTheme) {
                            OpticalSectionHeader(
                                title = "2. Sınav Kimliği & Tarih",
                                subtitle = "Optik formun üst başlığında ve raporlarda görünecek bilgiler",
                                icon = Icons.Default.Badge,
                                iconTint = OpticalDesignTokens.Blue
                            )
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("Sınav / Form Başlığı") },
                                placeholder = { Text("Örn: 1. Dönem 1. Deneme Sınavı") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("optical_exam_title_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = gradeBadge,
                                    onValueChange = { gradeBadge = it.take(12) },
                                    label = { Text("Sağ Üst Etiket") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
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
                                    color = OpticalDesignTokens.subtleFill(isDarkTheme),
                                    border = BorderStroke(1.dp, OpticalDesignTokens.cardBorder(isDarkTheme)),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 56.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.CalendarMonth,
                                            contentDescription = "Tarih Seç",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "Sınav Tarihi",
                                                fontSize = 10.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = OpticalExamAnalyticsEngine.formatYmdTr(examDateYmd),
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // BÖLÜM 3: FORM KAĞIT DÜZENİ
                        OpticalStudioCard(isDark = isDarkTheme) {
                            OpticalSectionHeader(
                                title = "3. Kağıt Düzeni (Çıktı Boyutu)",
                                subtitle = "40 soruya kadar Mini 2'li ile %50 kağıt tasarrufu yapabilirsiniz",
                                icon = Icons.Default.Description,
                                iconTint = OpticalDesignTokens.Emerald
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OpticalSheetLayoutType.entries.forEach { lt ->
                                    val sel = layoutType == lt
                                    val isMini = lt == OpticalSheetLayoutType.HALF_A5_TWO_UP
                                    Surface(
                                        onClick = {
                                            layoutType = lt
                                            if (lt != OpticalSheetLayoutType.HALF_A5_TWO_UP) {
                                                continuousNumbering = false
                                            }
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (sel) {
                                            if (isDarkTheme) OpticalDesignTokens.Turquoise.copy(alpha = 0.22f)
                                            else OpticalDesignTokens.Navy
                                        } else {
                                            OpticalDesignTokens.subtleFill(isDarkTheme)
                                        },
                                        border = BorderStroke(
                                            width = if (sel) 1.6.dp else 1.dp,
                                            color = if (sel) OpticalDesignTokens.Turquoise else OpticalDesignTokens.cardBorder(isDarkTheme)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 90.dp)
                                            .testTag("optical_layout_${lt.name.lowercase()}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = if (isMini) Icons.Default.ContentCut else Icons.Default.Description,
                                                    contentDescription = null,
                                                    tint = if (sel) Color.White else MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                if (sel) {
                                                    Icon(
                                                        Icons.Default.CheckCircle,
                                                        contentDescription = "Seçili",
                                                        tint = Color(0xFF6EE7B7),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = if (isMini) "Mini 2'li (A5)" else "Tam Sayfa (A4)",
                                                color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 13.sp
                                            )
                                            Text(
                                                text = if (isMini) {
                                                    "2 öğrenci / A4 • %50 tasarruf"
                                                } else {
                                                    "1 öğrenci / A4 • 80+ soru & Ad-Soyad kodlu"
                                                },
                                                color = if (sel) Color.White.copy(alpha = 0.82f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 10.5.sp,
                                                lineHeight = 14.sp
                                            )
                                        }
                                    }
                                }
                            }

                            // Yalnızca Mini 2'li sınavda: Ders bazlı ayrı sütun vs 1'den sona art arda sıralı mod
                            AnimatedVisibility(
                                visible = layoutType == OpticalSheetLayoutType.HALF_A5_TWO_UP,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.FormatListNumbered,
                                            contentDescription = null,
                                            tint = OpticalDesignTokens.Amber,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Mini Sınav Soru Sıralaması",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val modes = listOf(
                                            Triple(
                                                false,
                                                "Ders Ders Ayrı",
                                                "Her ders 1'den başlar\n(Türkçe 1-5, Mat 1-3)"
                                            ),
                                            Triple(
                                                true,
                                                "Art Arda Sıralı (1→N)",
                                                "Tek sıra ilerler, analiz ders bazlı kalır\n(1-5 Türkçe, 6-8 Mat...)"
                                            )
                                        )
                                        modes.forEach { (isCont, modeTitle, modeSub) ->
                                            val sel = continuousNumbering == isCont
                                            Surface(
                                                onClick = { continuousNumbering = isCont },
                                                shape = RoundedCornerShape(12.dp),
                                                color = if (sel) {
                                                    if (isDarkTheme) OpticalDesignTokens.Amber.copy(alpha = 0.22f)
                                                    else OpticalDesignTokens.Navy
                                                } else {
                                                    OpticalDesignTokens.subtleFill(isDarkTheme)
                                                },
                                                border = BorderStroke(
                                                    width = if (sel) 1.5.dp else 1.dp,
                                                    color = if (sel) OpticalDesignTokens.Amber else OpticalDesignTokens.cardBorder(isDarkTheme)
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 78.dp)
                                                    .testTag(if (isCont) "optical_mini_numbering_continuous" else "optical_mini_numbering_separate")
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = modeTitle,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        if (sel) {
                                                            Icon(
                                                                Icons.Default.CheckCircle,
                                                                contentDescription = "Seçili",
                                                                tint = Color(0xFFFDE68A),
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = modeSub,
                                                        fontSize = 10.sp,
                                                        lineHeight = 13.5.sp,
                                                        color = if (sel) Color.White.copy(alpha = 0.84f) else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (layoutType == OpticalSheetLayoutType.HALF_A5_TWO_UP && totalQuestions > 40) {
                                Surface(
                                    color = OpticalDesignTokens.Warning.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, OpticalDesignTokens.Warning.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Warning,
                                            contentDescription = null,
                                            tint = OpticalDesignTokens.Amber,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Mini 2'li düzen en fazla 40 soruda en ferah görünümü verir (şu an $totalQuestions soru). Daha fazla soru için Tam Sayfa önerilir.",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        // BÖLÜM 4: OPTİK KURALLAR (ŞIK, KİTAPÇIK, YANLIŞ KURALI)
                        OpticalStudioCard(isDark = isDarkTheme) {
                            OpticalSectionHeader(
                                title = "4. Şık, Kitapçık & Değerlendirme Kuralları",
                                subtitle = "Cevap anahtarı ve puanlama bu kurallara göre otomatik hesaplanır",
                                icon = Icons.Default.Tune,
                                iconTint = OpticalDesignTokens.Turquoise
                            )

                            // Şık Sayısı
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Şık Sayısı", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(3 to "3 Şık (A-C)", 4 to "4 Şık (A-D)", 5 to "5 Şık (A-E)").forEach { (cnt, lbl) ->
                                        val sel = choiceCount == cnt
                                        Surface(
                                            onClick = { choiceCount = cnt },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (sel) MaterialTheme.colorScheme.primary else OpticalDesignTokens.subtleFill(isDarkTheme),
                                            border = BorderStroke(1.dp, if (sel) MaterialTheme.colorScheme.primary else OpticalDesignTokens.cardBorder(isDarkTheme)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                                Text(
                                                    text = lbl,
                                                    color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 12.sp,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Kitapçık Türü
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Kitapçık Türü", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(1 to "Tek (A)", 2 to "A - B", 4 to "A - B - C - D").forEach { (cnt, lbl) ->
                                        val sel = bookletCount == cnt
                                        Surface(
                                            onClick = { bookletCount = cnt },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (sel) MaterialTheme.colorScheme.primary else OpticalDesignTokens.subtleFill(isDarkTheme),
                                            border = BorderStroke(1.dp, if (sel) MaterialTheme.colorScheme.primary else OpticalDesignTokens.cardBorder(isDarkTheme)),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                                Text(
                                                    text = lbl,
                                                    color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 12.sp,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Yanlış Kuralı
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Yanlış Kuralı", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold)
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OpticalPenaltyRule.entries.forEach { rule ->
                                        val sel = penaltyRule == rule
                                        Surface(
                                            onClick = { penaltyRule = rule },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else OpticalDesignTokens.subtleFill(isDarkTheme),
                                            border = BorderStroke(
                                                width = if (sel) 1.5.dp else 1.dp,
                                                color = if (sel) MaterialTheme.colorScheme.primary else OpticalDesignTokens.cardBorder(isDarkTheme)
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = rule.label,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                    color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                )
                                                if (sel) {
                                                    Icon(
                                                        Icons.Default.CheckCircle,
                                                        contentDescription = "Seçili",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // BÖLÜM 5: DERSLER & SORU SAYILARI
                        OpticalStudioCard(isDark = isDarkTheme) {
                            OpticalSectionHeader(
                                title = "5. Dersler & Soru Sayıları",
                                subtitle = if (effectiveContinuous && subjects.size > 1) {
                                    "Sıralı mod açık: ders sırası 1'den $totalQuestions'e soru aralıklarını belirler"
                                } else {
                                    "En az 1, en fazla 6 ders ekleyebilirsiniz (toplam $totalQuestions soru)"
                                },
                                icon = Icons.Default.MenuBook,
                                iconTint = OpticalDesignTokens.Rose,
                                trailing = {
                                    OpticalStatusPill(
                                        text = "${subjects.size}/6 Ders",
                                        accent = OpticalDesignTokens.Rose
                                    )
                                }
                            )

                            if (effectiveContinuous && subjects.size > 1) {
                                var previewCursor = 1
                                val previewRanges = subjects.map { s ->
                                    val st = previewCursor
                                    val en = st + s.questionCount.coerceAtLeast(1) - 1
                                    previewCursor = en + 1
                                    val rLbl = if (st == en) "$st" else "$st-$en"
                                    "$rLbl ${s.name.trim().ifBlank { "DERS" }}"
                                }.joinToString("  •  ")

                                Surface(
                                    color = OpticalDesignTokens.Amber.copy(alpha = if (isDarkTheme) 0.16f else 0.10f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, OpticalDesignTokens.Amber.copy(alpha = 0.4f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Form Sırası: $previewRanges",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }

                            var runningStart = 1
                            subjects.forEachIndexed { idx, subj ->
                                val accent = subjectAccents[idx % subjectAccents.size]
                                val subjStart = runningStart
                                val subjEnd = subjStart + subj.questionCount.coerceAtLeast(1) - 1
                                runningStart = subjEnd + 1
                                val rangeBadge = if (subjStart == subjEnd) "$subjStart. Soru" else "$subjStart-$subjEnd. Sorular"

                                Surface(
                                    color = OpticalDesignTokens.subtleFill(isDarkTheme),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, OpticalDesignTokens.cardBorder(isDarkTheme))
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(accent.copy(alpha = 0.16f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "${idx + 1}",
                                                    color = accent,
                                                    fontWeight = FontWeight.Black,
                                                    fontSize = 12.sp
                                                )
                                            }
                                            OutlinedTextField(
                                                value = subj.name,
                                                onValueChange = { newName ->
                                                    subjects[idx] = subj.copy(name = newName.take(22))
                                                },
                                                label = { Text("Ders Adı") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (subjects.size > 1) {
                                                IconButton(
                                                    onClick = {
                                                        if (idx > 0) {
                                                            val moved = subjects.removeAt(idx)
                                                            subjects.add(idx - 1, moved)
                                                        }
                                                    },
                                                    enabled = idx > 0
                                                ) {
                                                    Icon(
                                                        Icons.Default.KeyboardArrowUp,
                                                        contentDescription = "Dersi Yukarı Taşı",
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        if (idx < subjects.lastIndex) {
                                                            val moved = subjects.removeAt(idx)
                                                            subjects.add(idx + 1, moved)
                                                        }
                                                    },
                                                    enabled = idx < subjects.lastIndex
                                                ) {
                                                    Icon(
                                                        Icons.Default.KeyboardArrowDown,
                                                        contentDescription = "Dersi Aşağı Taşı",
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                                IconButton(onClick = { subjects.removeAt(idx) }) {
                                                    Icon(
                                                        Icons.Default.Delete,
                                                        contentDescription = "Dersi Kaldır",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }

                                        // Soru sayısı seçici çubuğu (48dp hedefli) + sıralı aralık rozeti
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "Soru Sayısı",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (effectiveContinuous && subjects.size > 1) {
                                                    OpticalStatusPill(
                                                        text = rangeBadge,
                                                        accent = accent
                                                    )
                                                }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = OpticalDesignTokens.cardSurface(isDarkTheme),
                                                border = BorderStroke(1.dp, OpticalDesignTokens.cardBorder(isDarkTheme))
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(
                                                        onClick = {
                                                            if (subj.questionCount > 1) {
                                                                subjects[idx] = subj.copy(questionCount = subj.questionCount - 1)
                                                            }
                                                        }
                                                    ) {
                                                        Icon(Icons.Default.Remove, contentDescription = "Soru Azalt", modifier = Modifier.size(18.dp))
                                                    }
                                                    Text(
                                                        text = "${subj.questionCount} soru",
                                                        fontWeight = FontWeight.Black,
                                                        fontSize = 14.sp,
                                                        color = accent,
                                                        modifier = Modifier.padding(horizontal = 8.dp)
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
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (subjects.size < 6) {
                                OutlinedButton(
                                    onClick = {
                                        val nextIdx = subjects.size + 1
                                        val defaultQ = if (layoutType == OpticalSheetLayoutType.HALF_A5_TWO_UP) 5 else 15
                                        subjects.add(
                                            OpticalSubjectConfig(
                                                id = "ders_${System.currentTimeMillis()}_$nextIdx",
                                                name = "DERS $nextIdx",
                                                questionCount = defaultQ
                                            )
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("optical_add_subject_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Yeni Ders Ekle", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }

                        // Tehlikeli alan: Sınavı Sil (sadece düzenlemede, net ayrılmış)
                        if (isEditing && initialExam != null && onDeleteExam != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.06f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Sınavı Kalıcı Olarak Sil",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                        Text(
                                            text = "Sınav tanımı, cevap anahtarı ve tüm okunan sonuçlar silinir.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    OutlinedButton(
                                        onClick = { onDeleteExam(initialExam) },
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("optical_exam_delete_in_editor_button")
                                    ) {
                                        Icon(Icons.Default.Delete, contentDescription = "Sınavı Sil", modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Sınavı Sil", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                // 3. Alt Sabit Kaydet Çubuğu (Navigation Bar güvenli alanlı + Kaydedilmedi uyarısı)
                Surface(
                    color = OpticalDesignTokens.cardSurface(isDarkTheme),
                    tonalElevation = 4.dp,
                    border = BorderStroke(
                        width = if (hasUnsavedChanges) 1.5.dp else 1.dp,
                        color = if (hasUnsavedChanges) OpticalDesignTokens.Amber.copy(alpha = 0.6f)
                        else OpticalDesignTokens.cardBorder(isDarkTheme)
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        AnimatedVisibility(
                            visible = hasUnsavedChanges,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(OpticalDesignTokens.Amber.copy(alpha = if (isDarkTheme) 0.16f else 0.12f))
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .testTag("optical_exam_unsaved_banner"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = OpticalDesignTokens.Amber,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Kaydedilmemiş değişiklikler var — çıkmadan önce kaydedin",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { attemptDismiss() },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .heightIn(min = 52.dp)
                                    .testTag("optical_exam_cancel_button")
                            ) {
                                Text("Vazgeç", fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { performSave() },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = when {
                                        hasUnsavedChanges -> OpticalDesignTokens.Emerald
                                        isDarkTheme -> OpticalDesignTokens.Turquoise
                                        else -> OpticalDesignTokens.Navy
                                    },
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                                    .testTag("optical_exam_save_button")
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isEditing) "Değişiklikleri Kaydet" else "Optik Sınavı Oluştur",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showUnsavedExitDialog) {
        Dialog(
            onDismissRequest = { showUnsavedExitDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = if (isDarkTheme) Color(0xFF0F1E36) else Color.White,
                border = BorderStroke(1.dp, OpticalDesignTokens.cardBorder(isDarkTheme)),
                shadowElevation = 20.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .widthIn(max = 440.dp)
                    .testTag("optical_exam_unsaved_dialog")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CommGradientDialogHeader(
                        title = "Kaydedilmemiş Değişiklikler",
                        subtitle = if (isEditing) "Sınav düzenleme" else "Yeni sınav formu",
                        icon = Icons.Default.Save,
                        gradient = CommDesignTokens.amberGradient(isDarkTheme),
                        onDismiss = { showUnsavedExitDialog = false }
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Çıkmadan önce yaptığınız değişiklikleri kaydetmek ister misiniz?",
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        CommGradientActionButton(
                            text = if (isEditing) "Kaydet ve Çık" else "Oluştur ve Çık",
                            icon = Icons.Default.Save,
                            gradient = CommDesignTokens.emeraldGradient(isDarkTheme),
                            onClick = { performSave() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("optical_unsaved_save_button")
                        )

                        OutlinedButton(
                            onClick = {
                                showUnsavedExitDialog = false
                                onDismiss()
                            },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("optical_unsaved_discard_button")
                        ) {
                            Text("Kaydetmeden Çık", fontWeight = FontWeight.Bold)
                        }

                        TextButton(
                            onClick = { showUnsavedExitDialog = false },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("optical_unsaved_stay_button")
                        ) {
                            Text("Düzenlemeye Dön", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorLiveBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
