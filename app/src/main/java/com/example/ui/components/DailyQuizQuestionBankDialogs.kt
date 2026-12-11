package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DailyQuizQuestion
import com.example.data.model.StarCategory
import com.example.util.DailyQuizExcelHelper
import com.example.util.DailyQuizQuestionBankHelper

/**
 * Tek bir soruyu konu etiketiyle öğretmenin kişisel soru bankasına kaydetme diyaloğu.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SaveToQuestionBankDialog(
    question: DailyQuizQuestion,
    existingTopics: List<String>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirmSave: (topicTag: String) -> Unit
) {
    val category = StarCategory.findById(question.categoryId)
    val suggestedTopics = remember(question.categoryId, existingTopics) {
        (existingTopics + DailyQuizQuestionBankHelper.suggestedTopicsForCategory(question.categoryId))
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(10)
    }
    var topicInput by remember(question.id) {
        mutableStateOf(suggestedTopics.firstOrNull() ?: "Genel Tekrar")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.BookmarkAdd,
                contentDescription = null,
                tint = Color(0xFF0EA5E9)
            )
        },
        title = {
            Text(
                text = "Soru Bankasına Kaydet",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 16.sp
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ders: ${category.name} • +${question.starReward} ⭐",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(category.colorHex)
                )
                if (question.prompt.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0))
                    ) {
                        Text(
                            text = question.prompt.trim(),
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = topicInput,
                    onValueChange = { if (it.length <= 40) topicInput = it },
                    label = { Text("Konu Etiketi", fontSize = 12.sp) },
                    placeholder = { Text("Örn: Kesirler, Yazım Kuralları") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("question_bank_topic_input")
                )
                Text(
                    text = "Hızlı Konu Önerileri:",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    suggestedTopics.forEach { tag ->
                        val selected = topicInput.trim().equals(tag, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { topicInput = tag },
                            label = { Text(tag, fontSize = 11.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirmSave(DailyQuizQuestionBankHelper.normalizeTopicTag(topicInput))
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
                modifier = Modifier.testTag("confirm_save_to_question_bank_button")
            ) {
                Text("Bankaya Kaydet", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Vazgeç")
            }
        }
    )
}

/**
 * Kişisel Soru Bankası seçici penceresi:
 * Ders/kategori ve konu etiketi filtreleriyle arama yapıp seçilen soruları tek dokunuşla pakete ekler.
 */
@Composable
fun QuestionBankPickerDialog(
    items: List<DailyQuizQuestionBankHelper.QuestionBankItem>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onDeleteItem: (String) -> Unit,
    onBankUpdated: (List<DailyQuizQuestionBankHelper.QuestionBankItem>) -> Unit = {},
    onImportSelected: (List<DailyQuizQuestionBankHelper.QuestionBankItem>) -> Unit
) {
    val context = LocalContext.current
    val surfaceBg = if (isDarkTheme) Color(0xFF0F172A) else Color.White
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFF8FAFC)
    val borderCol = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    val textPrimary = if (isDarkTheme) Color.White else Color(0xFF0F172A)
    val textSecondary = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val res = DailyQuizQuestionBankHelper.importBankFromUri(context, uri)
            if (res.isSuccess) {
                onBankUpdated(res.mergedList)
                val summaryMsg = buildString {
                    append("📥 ${res.newlyAdded} yeni soru eklendi")
                    if (res.updatedExisting > 0) append(", ${res.updatedExisting} mevcut soru güncellendi")
                }
                Toast.makeText(context, summaryMsg, Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(
                    context,
                    res.errorMessage ?: "Soru bankası içe aktarılamadı.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var selectedTopic by remember { mutableStateOf<String?>(null) }
    val selectedIds = remember { mutableStateListOf<String>() }

    val availableCategories = remember(items) {
        items.map { StarCategory.findById(it.categoryId) }.distinctBy { it.id }
    }
    val availableTopics = remember(items, selectedCategoryId) {
        DailyQuizQuestionBankHelper.collectDistinctTopics(items, selectedCategoryId)
    }
    val filteredItems = remember(items, selectedCategoryId, selectedTopic, searchQuery) {
        DailyQuizQuestionBankHelper.filterItems(
            items = items,
            categoryIdFilter = selectedCategoryId,
            topicFilter = selectedTopic,
            query = searchQuery
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, borderCol),
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 680.dp)
                .testTag("question_bank_picker_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Başlık
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LibraryBooks,
                            contentDescription = null,
                            tint = Color(0xFF0EA5E9),
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "Kişisel Soru Bankam",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = textPrimary
                            )
                            Text(
                                text = "${items.size} kayıtlı soru • Seçip pakete ekleyin",
                                fontSize = 11.5.sp,
                                color = textSecondary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", tint = textSecondary)
                    }
                }

                // Excel İndirme & Yükleme Çubuğu (Günün Soruları Excel şablonuyla birebir uyumlu)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val exportItems = if (selectedIds.isNotEmpty()) {
                                    items.filter { it.id in selectedIds }
                                } else {
                                    items
                                }
                                val res = DailyQuizQuestionBankHelper.exportBankToExcel(
                                    context = context,
                                    items = exportItems
                                )
                                res.onSuccess { exported ->
                                    if (exported.savedToDownloads) {
                                        Toast.makeText(
                                            context,
                                            "📥 ${exported.questionCount} soru İndirilenler/BIRIZ/${exported.fileName} olarak kaydedildi.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = DailyQuizExcelHelper.XLSX_MIME
                                        putExtra(Intent.EXTRA_STREAM, exported.shareUri)
                                        putExtra(Intent.EXTRA_SUBJECT, "Biriz Soru Bankası (${exported.fileName})")
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Biriz Soru Bankası Excel dosyası (${exported.questionCount} soru). Günün Soruları ve Soru Bankam ekranlarıyla birebir uyumludur."
                                        )
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, "Soru Bankası Excel'ini Paylaş / Aç")
                                    )
                                }.onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        err.message ?: "Excel dosyası oluşturulamadı.",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            enabled = items.isNotEmpty(),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("question_bank_export_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileUpload,
                                contentDescription = "Excel olarak indir ve paylaş",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (selectedIds.isNotEmpty()) "Excel İndir (${selectedIds.size})" else "Excel İndir / Paylaş",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                try {
                                    importLauncher.launch(
                                        arrayOf(
                                            DailyQuizExcelHelper.XLSX_MIME,
                                            "text/csv",
                                            "text/comma-separated-values",
                                            "application/csv",
                                            "application/json",
                                            "text/plain",
                                            "*/*"
                                        )
                                    )
                                } catch (_: Exception) {
                                    Toast.makeText(context, "Dosya seçici açılamadı.", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("question_bank_import_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.FileDownload,
                                contentDescription = "Excel dosyasından yükle",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Excel'den Yükle",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = "📊 Günün Soruları Excel şablonu (.xlsx / .csv) ile birebir uyumludur.",
                        fontSize = 10.5.sp,
                        color = textSecondary
                    )
                }

                // Arama kutusu
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Konu etiketi veya soru metni ara...", fontSize = 12.5.sp) },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("question_bank_search_input")
                )

                // Ders filtresi
                if (availableCategories.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategoryId == null,
                            onClick = {
                                selectedCategoryId = null
                                selectedTopic = null
                            },
                            label = { Text("Tümü (${items.size})", fontSize = 11.5.sp) }
                        )
                        availableCategories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategoryId == cat.id,
                                onClick = {
                                    selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id
                                    selectedTopic = null
                                },
                                label = { Text(cat.name, fontSize = 11.5.sp) }
                            )
                        }
                    }
                }

                // Konu etiketi filtresi
                if (availableTopics.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedTopic == null,
                            onClick = { selectedTopic = null },
                            label = { Text("Tüm Konular", fontSize = 11.sp) }
                        )
                        availableTopics.forEach { tag ->
                            FilterChip(
                                selected = selectedTopic == tag,
                                onClick = { selectedTopic = if (selectedTopic == tag) null else tag },
                                label = { Text("#$tag", fontSize = 11.sp) }
                            )
                        }
                    }
                }

                HorizontalDivider(color = borderCol)

                // Liste
                if (items.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("📚", fontSize = 32.sp)
                            Text(
                                text = "Henüz kayıtlı soru yok",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )
                            Text(
                                text = "Hazırladığınız herhangi bir soru kartındaki \"Bankaya Kaydet\" düğmesiyle beğendiğiniz soruları konu etiketiyle burada biriktirebilirsiniz.",
                                fontSize = 12.sp,
                                color = textSecondary
                            )
                        }
                    }
                } else if (filteredItems.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Bu filtreye uygun soru bulunamadı.",
                            fontSize = 13.sp,
                            color = textSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredItems, key = { it.id }) { bankItem ->
                            val isSelected = bankItem.id in selectedIds
                            val cat = StarCategory.findById(bankItem.categoryId)
                            val catColor = Color(cat.colorHex)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) catColor.copy(alpha = 0.12f) else cardBg,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) catColor else borderCol
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (isSelected) selectedIds.remove(bankItem.id)
                                        else selectedIds.add(bankItem.id)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = if (isSelected) "Seçildi" else "Seç",
                                        tint = if (isSelected) catColor else textSecondary,
                                        modifier = Modifier
                                            .padding(top = 2.dp)
                                            .size(20.dp)
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = catColor.copy(alpha = 0.15f)
                                            ) {
                                                Text(
                                                    text = cat.name,
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = catColor,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color(0xFF0EA5E9).copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = "#${bankItem.topicTag}",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color(0xFF0284C7),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            if (bankItem.usageCount > 0) {
                                                Text(
                                                    text = "${bankItem.usageCount}x kullanıldı",
                                                    fontSize = 10.sp,
                                                    color = textSecondary
                                                )
                                            }
                                        }
                                        Text(
                                            text = bankItem.question.prompt.ifBlank { "(Görsel / Sesli Soru)" },
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = textPrimary,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${bankItem.question.type.displayName} • +${bankItem.question.starReward} ⭐",
                                            fontSize = 11.sp,
                                            color = textSecondary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            selectedIds.remove(bankItem.id)
                                            onDeleteItem(bankItem.id)
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "Bankadan sil",
                                            tint = Color(0xFFEF4444).copy(alpha = 0.85f),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Alt aksiyon satırı
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Kapat")
                    }
                    Button(
                        onClick = {
                            val chosen = items.filter { it.id in selectedIds }
                            if (chosen.isNotEmpty()) {
                                onImportSelected(chosen)
                            }
                        },
                        enabled = selectedIds.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
                        modifier = Modifier
                            .weight(1.6f)
                            .heightIn(min = 46.dp)
                            .testTag("confirm_import_from_question_bank_button")
                    ) {
                        Text(
                            text = if (selectedIds.isEmpty()) "Soru Seçin" else "Seçilenleri Ekle (${selectedIds.size})",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }
    }
}
