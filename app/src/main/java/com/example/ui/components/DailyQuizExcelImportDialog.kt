package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DailyQuestionType
import com.example.data.model.DailyQuizQuestion
import com.example.data.model.StarCategory
import com.example.util.DailyQuizExcelHelper

/**
 * Excel şablonu indirme ve dosya yükleme seçim penceresi.
 */
@Composable
fun DailyQuizExcelActionDialog(
    isDarkTheme: Boolean,
    isParsing: Boolean,
    errorMessage: String?,
    lastExportedTemplate: DailyQuizExcelHelper.ExcelTemplateExportResult?,
    onDownloadTemplate: () -> Unit,
    onOpenTemplate: () -> Unit,
    onShareTemplate: () -> Unit,
    onPickExcelFile: () -> Unit,
    onDismiss: () -> Unit
) {
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val surfaceSoft = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
    val emerald = Color(0xFF059669)

    Dialog(
        onDismissRequest = { if (!isParsing) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = cardBg,
            border = BorderStroke(1.dp, borderCol),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(horizontal = 16.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Başlık
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(emerald.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.TableChart,
                            contentDescription = "Excel ile soru yükle",
                            tint = emerald,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Excel'den Soru Yükle",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary
                        )
                        Text(
                            text = "Şablonu indirip doldurun, soruları tek seferde aktarın",
                            fontSize = 12.sp,
                            color = textSecondary
                        )
                    }
                }

                // Desteklenen 3 Soru Türü Rozetleri
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = surfaceSoft,
                    border = BorderStroke(1.dp, borderCol),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Üç soru türüne de tam uyumludur:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = textPrimary
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            QuestionTypeBadge(DailyQuestionType.MULTIPLE_CHOICE)
                            QuestionTypeBadge(DailyQuestionType.TRUE_FALSE)
                            QuestionTypeBadge(DailyQuestionType.SHORT_ANSWER)
                        }
                        Text(
                            text = "Şablonda her tür için hazır örnek satırlar ve ayrı bir 'Kılavuz' sekmesi yer alır. .xlsx ve .csv dosyaları desteklenir.",
                            fontSize = 11.5.sp,
                            color = textSecondary,
                            lineHeight = 16.sp
                        )
                    }
                }

                // Hata mesajı (varsa)
                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFEF2F2),
                        border = BorderStroke(1.dp, Color(0xFFFCA5A5)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "Uyarı",
                                tint = Color(0xFFDC2626),
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = errorMessage,
                                fontSize = 12.sp,
                                color = Color(0xFF991B1B),
                                lineHeight = 16.sp
                            )
                        }
                    }
                }

                // 1) Şablon İndir
                OutlinedButton(
                    onClick = onDownloadTemplate,
                    enabled = !isParsing,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, emerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("quiz_excel_download_template_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = "Excel şablonunu indir",
                        tint = emerald,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Excel Şablonunu İndir (.xlsx)",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = emerald
                    )
                }

                // Şablon indirildikten sonra hızlı Aç / Paylaş kutusu
                if (lastExportedTemplate != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = emerald.copy(alpha = if (isDarkTheme) 0.16f else 0.08f),
                        border = BorderStroke(1.dp, emerald.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Şablon hazır",
                                    tint = emerald,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (lastExportedTemplate.savedToDownloads) {
                                        "İndirilenler/BIRIZ/${lastExportedTemplate.fileName}"
                                    } else {
                                        "Şablon hazır: ${lastExportedTemplate.fileName}"
                                    },
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = onOpenTemplate,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("quiz_excel_open_template_button")
                                ) {
                                    Icon(Icons.Default.OpenInNew, contentDescription = "Şablonu aç", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Şablonu Aç", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                FilledTonalButton(
                                    onClick = onShareTemplate,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("quiz_excel_share_template_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = "Şablonu paylaş", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Paylaş / Gönder", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                // 2) Dosya Seç ve Yükle
                Button(
                    onClick = onPickExcelFile,
                    enabled = !isParsing,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = emerald),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("quiz_excel_upload_file_button")
                ) {
                    if (isParsing) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Dosya Okunuyor...", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                    } else {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = "Excel dosyası seç",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Excel / CSV Listesi Yükle",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }

                // Kapat
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isParsing,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Kapat", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

/**
 * Excel'den okunan soruların kartlara aktarılmadan önceki önizleme ve seçim penceresi.
 */
@Composable
fun DailyQuizExcelPreviewDialog(
    parseResult: DailyQuizExcelHelper.DailyQuizExcelParseResult,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onPickAnotherFile: () -> Unit,
    onConfirmImport: (List<DailyQuizQuestion>) -> Unit
) {
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val surfaceSoft = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
    val emerald = Color(0xFF059669)

    val selectedIds = remember(parseResult) {
        mutableStateListOf<String>().apply { addAll(parseResult.items.map { it.question.id }) }
    }

    val mcCount = remember(parseResult) {
        parseResult.items.count { it.question.type == DailyQuestionType.MULTIPLE_CHOICE }
    }
    val tfCount = remember(parseResult) {
        parseResult.items.count { it.question.type == DailyQuestionType.TRUE_FALSE }
    }
    val saCount = remember(parseResult) {
        parseResult.items.count { it.question.type == DailyQuestionType.SHORT_ANSWER }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = cardBg,
            border = BorderStroke(1.dp, borderCol),
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .fillMaxHeight(0.88f)
                .padding(horizontal = 14.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Başlık
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(emerald.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.TableChart,
                            contentDescription = "Excel önizleme",
                            tint = emerald,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${parseResult.items.size} Soru Okundu",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = textPrimary
                        )
                        if (parseResult.sourceFileName.isNotBlank()) {
                            Text(
                                text = parseResult.sourceFileName,
                                fontSize = 11.5.sp,
                                color = textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    TextButton(
                        onClick = onPickAnotherFile,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = "Başka dosya seç", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Değiştir", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Tür Dağılımı + Tümünü Seç
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (mcCount > 0) CountTypePill("$mcCount Çoktan Seçmeli", Color(0xFF4F46E5))
                        if (tfCount > 0) CountTypePill("$tfCount Doğru / Yanlış", Color(0xFF059669))
                        if (saCount > 0) CountTypePill("$saCount Kısa Cevap", Color(0xFFD97706))
                    }
                    val allSelected = selectedIds.size == parseResult.items.size
                    TextButton(
                        onClick = {
                            if (allSelected) {
                                selectedIds.clear()
                            } else {
                                selectedIds.clear()
                                selectedIds.addAll(parseResult.items.map { it.question.id })
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (allSelected) "Seçimi Kaldır" else "Tümünü Seç",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Atlanan satır uyarısı (varsa)
                if (parseResult.skippedRows.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFFFFBEB),
                        border = BorderStroke(1.dp, Color(0xFFFCD34D)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "⚠️ ${parseResult.skippedRows.size} satır eksik bilgi nedeniyle atlandı:",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF92400E)
                            )
                            parseResult.skippedRows.take(3).forEach { msg ->
                                Text(
                                    text = "• $msg",
                                    fontSize = 11.sp,
                                    color = Color(0xFF92400E)
                                )
                            }
                        }
                    }
                }

                // Soru Önizleme Listesi
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(parseResult.items, key = { it.question.id }) { item ->
                        val q = item.question
                        val isChecked = q.id in selectedIds
                        val cat = StarCategory.findById(q.categoryId)

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isChecked) surfaceSoft else surfaceSoft.copy(alpha = 0.5f),
                            border = BorderStroke(
                                width = if (isChecked) 1.5.dp else 1.dp,
                                color = if (isChecked) emerald.copy(alpha = 0.5f) else borderCol
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (isChecked) selectedIds.remove(q.id) else selectedIds.add(q.id)
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            if (checked && q.id !in selectedIds) selectedIds.add(q.id)
                                            else if (!checked) selectedIds.remove(q.id)
                                        },
                                        modifier = Modifier.size(22.dp)
                                    )
                                    QuestionTypeBadge(q.type)
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(cat.colorHex).copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            text = cat.name,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(cat.colorHex),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        text = "+${q.starReward} ⭐",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFFD97706)
                                    )
                                }

                                Text(
                                    text = q.prompt,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textPrimary,
                                    lineHeight = 18.sp
                                )

                                // Tür bazlı cevap önizlemesi
                                when (q.type) {
                                    DailyQuestionType.MULTIPLE_CHOICE -> {
                                        val letters = listOf("A", "B", "C", "D")
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            q.options.forEachIndexed { idx, opt ->
                                                val isCorrect = opt.id == q.correctOptionId
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(
                                                            if (isCorrect) emerald.copy(alpha = 0.12f)
                                                            else Color.Transparent
                                                        )
                                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(20.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (isCorrect) emerald else borderCol
                                                            ),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = letters.getOrElse(idx) { "${idx + 1}" },
                                                            fontSize = 10.5.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (isCorrect) Color.White else textPrimary
                                                        )
                                                    }
                                                    Text(
                                                        text = opt.text,
                                                        fontSize = 12.sp,
                                                        fontWeight = if (isCorrect) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (isCorrect) emerald else textPrimary,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    if (isCorrect) {
                                                        Icon(
                                                            imageVector = Icons.Default.CheckCircle,
                                                            contentDescription = "Doğru şık",
                                                            tint = emerald,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    DailyQuestionType.TRUE_FALSE -> {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            q.options.forEach { opt ->
                                                val isCorrect = opt.id == q.correctOptionId
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = if (isCorrect) emerald.copy(alpha = 0.16f) else cardBg,
                                                    border = BorderStroke(
                                                        1.dp,
                                                        if (isCorrect) emerald else borderCol
                                                    )
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        if (isCorrect) {
                                                            Icon(
                                                                imageVector = Icons.Default.CheckCircle,
                                                                contentDescription = "Doğru cevap",
                                                                tint = emerald,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                        }
                                                        Text(
                                                            text = opt.text,
                                                            fontSize = 12.sp,
                                                            fontWeight = if (isCorrect) FontWeight.Bold else FontWeight.Medium,
                                                            color = if (isCorrect) emerald else textSecondary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    DailyQuestionType.SHORT_ANSWER -> {
                                        if (q.correctTextAnswer.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = emerald.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = "Doğru Cevap: ${q.correctTextAnswer}",
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = emerald,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (q.explanation.isNotBlank()) {
                                    Text(
                                        text = "Açıklama: ${q.explanation}",
                                        fontSize = 11.sp,
                                        color = textSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (!item.warningNote.isNullOrBlank()) {
                                    Text(
                                        text = "⚠️ ${item.warningNote}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = Color(0xFFD97706)
                                    )
                                }
                            }
                        }
                    }
                }

                // Alt Onay Butonları
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Vazgeç", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            val chosen = parseResult.items
                                .map { it.question }
                                .filter { it.id in selectedIds }
                            onConfirmImport(chosen)
                        },
                        enabled = selectedIds.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = emerald),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("quiz_excel_import_confirm_button")
                    ) {
                        Text(
                            text = "Kartlara Aktar (${selectedIds.size})",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestionTypeBadge(type: DailyQuestionType) {
    val (bg, fg) = when (type) {
        DailyQuestionType.MULTIPLE_CHOICE -> Color(0xFF4F46E5).copy(alpha = 0.13f) to Color(0xFF4F46E5)
        DailyQuestionType.TRUE_FALSE -> Color(0xFF059669).copy(alpha = 0.13f) to Color(0xFF059669)
        DailyQuestionType.SHORT_ANSWER -> Color(0xFFD97706).copy(alpha = 0.14f) to Color(0xFFB45309)
    }
    Surface(shape = RoundedCornerShape(6.dp), color = bg) {
        Text(
            text = type.displayName,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun CountTypePill(label: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.12f)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
