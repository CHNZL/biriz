package com.example.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ClassRoom
import com.example.data.model.OpticalClassEvaluationReport
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalQuestionDifficulty
import com.example.data.model.OpticalStudentEvaluation
import com.example.data.model.OpticalStudentScanResult
import com.example.data.repository.OpticalExamPersistenceHelper
import com.example.util.OpticalReportPdfGenerator
import com.example.util.OpticalSheetPdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OpticalEvaluationTab(
    classRoom: ClassRoom,
    exam: OpticalExamDefinition,
    results: List<OpticalStudentScanResult>,
    onEditResult: (OpticalStudentScanResult) -> Unit,
    onDeleteResult: (OpticalStudentScanResult) -> Unit,
    onExamUpdated: (OpticalExamDefinition) -> Unit = {},
    isDarkTheme: Boolean = isSystemInDarkTheme(),
    onGoToScan: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val surfaceColor = OpticalDesignTokens.cardSurface(isDarkTheme)
    val borderColor = OpticalDesignTokens.cardBorder(isDarkTheme)

    val emerald = OpticalDesignTokens.Emerald
    val amber = OpticalDesignTokens.Amber
    val blue = OpticalDesignTokens.Blue
    val crimson = OpticalDesignTokens.Crimson
    val rose = OpticalDesignTokens.Rose
    val slate = OpticalDesignTokens.Slate

    var selectedSection by remember(exam.id) { mutableStateOf("TÜMÜ") }
    var viewMode by remember { mutableIntStateOf(0) } // 0=Sıralama, 1=Dersler, 2=Sorular, 3=Şubeler
    var selectedRankingSubjectId by remember(exam.id) { mutableStateOf("ALL") }
    var selectedItemSubjectId by remember(exam.id) { mutableStateOf("ALL") }
    var sortItemsHardestFirst by remember(exam.id) { mutableStateOf(true) }
    var detailResultId by remember { mutableStateOf<String?>(null) }
    var isExportingPdf by remember { mutableStateOf(false) }
    var isPublishing by remember { mutableStateOf(false) }
    var showPublishConfirmDialog by remember { mutableStateOf(false) }
    var showUnpublishConfirmDialog by remember { mutableStateOf(false) }

    val availableSections = remember(results) {
        val secs = results.map { it.gradeSectionLabel.trim().ifBlank { "Sınıf" } }.distinct().sorted()
        if (secs.size > 1) listOf("TÜMÜ") + secs else emptyList()
    }
    val report = remember(exam, results, selectedSection) {
        OpticalExamAnalyticsEngine.evaluateClass(exam, results, selectedSection)
    }

    fun exportClassPdf(shareOnly: Boolean) {
        if (isExportingPdf || report.participantCount == 0) return
        isExportingPdf = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    OpticalReportPdfGenerator.exportClassEvaluationReportPdf(context, classRoom, report, shareOnly)
                }.getOrNull()
            }
            isExportingPdf = false
            if (res == null) {
                Toast.makeText(context, "PDF raporu oluşturulamadı.", Toast.LENGTH_SHORT).show()
            } else if (shareOnly || !res.savedToDownloads) {
                OpticalSheetPdfGenerator.openSharePdfIntent(context, res.uri, "Genel Değerlendirme Raporunu Paylaş")
            } else {
                Toast.makeText(context, "İndirilenler/BIRIZ klasörüne kaydedildi: ${res.fileName}", Toast.LENGTH_LONG).show()
                OpticalSheetPdfGenerator.openViewPdfIntent(context, res.uri)
            }
        }
    }

    fun exportIndividualPdf(targets: List<OpticalStudentEvaluation>, shareOnly: Boolean) {
        if (isExportingPdf || targets.isEmpty()) return
        isExportingPdf = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    OpticalReportPdfGenerator.exportIndividualReportCardsPdf(context, classRoom, report, targets, shareOnly)
                }.getOrNull()
            }
            isExportingPdf = false
            if (res == null) {
                Toast.makeText(context, "Karne PDF'i oluşturulamadı.", Toast.LENGTH_SHORT).show()
            } else if (shareOnly || !res.savedToDownloads) {
                OpticalSheetPdfGenerator.openSharePdfIntent(context, res.uri, "Sınav Sonuç Karnesini Paylaş")
            } else {
                Toast.makeText(context, "İndirilenler/BIRIZ klasörüne kaydedildi (${res.pageCount} sayfa)", Toast.LENGTH_LONG).show()
                OpticalSheetPdfGenerator.openViewPdfIntent(context, res.uri)
            }
        }
    }

    // Boş Durum — Rehberli & Aksiyonlu
    if (results.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            OpticalStudioCard(
                isDark = isDarkTheme,
                modifier = Modifier.widthIn(max = 460.dp)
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
                            .size(64.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(OpticalDesignTokens.Turquoise.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Analytics,
                            contentDescription = null,
                            tint = OpticalDesignTokens.Turquoise,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Text(
                        text = "Henüz Okunan Optik Form Yok",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "3. Oku sekmesinden ilk öğrenci formunu kamerayla taradığınız veya elle girdiğiniz anda; sınıf sıralaması, ders başarı oranları, soru madde analizi ve PDF karneler burada otomatik hazırlanır.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (onGoToScan != null) {
                        Button(
                            onClick = onGoToScan,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Optik Okuma Ekranına Geç", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Şube Filtresi (birden fazla şube okutulduysa)
        if (availableSections.isNotEmpty()) {
            item(key = "eval_section_filter") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableSections.forEach { sec ->
                        val sel = selectedSection == sec
                        Surface(
                            onClick = { selectedSection = sec },
                            shape = RoundedCornerShape(12.dp),
                            color = if (sel) {
                                if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy
                            } else surfaceColor,
                            border = BorderStroke(1.dp, if (sel) Color.Transparent else borderColor),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                Text(
                                    text = if (sec == "TÜMÜ") "Tüm Şubeler (${results.size})" else "Şube $sec",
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

        // 1. Yönetici Özeti + Görsel Başarı Dağılımı + PDF Rapor Stüdyosu
        item(key = "eval_summary_card") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = surfaceColor,
                border = BorderStroke(1.dp, borderColor),
                shadowElevation = if (isDarkTheme) 0.dp else 2.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Üst Gradient Özet Başlığı
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(OpticalDesignTokens.heroGradient(isDarkTheme))
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (selectedSection == "TÜMÜ") "GENEL SINAV ANALİZİ" else "ŞUBE $selectedSection ANALİZİ",
                                    color = OpticalDesignTokens.Turquoise,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 0.9.sp
                                )
                                Text(
                                    text = exam.title,
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${report.participantCount} öğrenci değerlendirildi • ${exam.totalQuestions} soru",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 11.5.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "ORT. PUAN",
                                        color = Color(0xFFBAE6FD),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = OpticalExamAnalyticsEngine.formatDecimalTr(report.avgScore100, 1),
                                        color = Color.White,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 4 KPI Kartı
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OpticalMetricTile("Katılım", "${report.participantCount}", blue, isDarkTheme, Modifier.weight(1f))
                            OpticalMetricTile("Ort. Net", OpticalExamAnalyticsEngine.formatDecimalTr(report.avgNet, 1), emerald, isDarkTheme, Modifier.weight(1f))
                            OpticalMetricTile("En Yüksek", OpticalExamAnalyticsEngine.formatDecimalTr(report.highestScore100, 1), amber, isDarkTheme, Modifier.weight(1f))
                            OpticalMetricTile("En Düşük", OpticalExamAnalyticsEngine.formatDecimalTr(report.lowestScore100, 1), rose, isDarkTheme, Modifier.weight(1f))
                        }

                        // Görsel Yatay Yığılmış Başarı Dağılımı
                        OpticalScoreDistributionBar(
                            scoreBuckets = report.scoreBuckets,
                            totalParticipants = report.participantCount,
                            isDark = isDarkTheme
                        )

                        // PDF Çıktı Butonları
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { exportClassPdf(shareOnly = false) },
                                enabled = !isExportingPdf,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("optical_export_class_pdf_button")
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Genel Rapor PDF", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            OutlinedButton(
                                onClick = { exportIndividualPdf(report.evaluations, shareOnly = false) },
                                enabled = !isExportingPdf,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("optical_export_all_cards_pdf_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Tüm Karneler PDF", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }

                        HorizontalDivider(color = borderColor.copy(alpha = 0.7f))

                        // Veli Portalı Yayın Kontrolü Kartı
                        val publishedTimeText = remember(exam.publishedAt) {
                            if (exam.publishedAt > 0L) {
                                SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr", "TR")).format(Date(exam.publishedAt))
                            } else ""
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (exam.isPublishedToParents) {
                                emerald.copy(alpha = if (isDarkTheme) 0.16f else 0.09f)
                            } else {
                                blue.copy(alpha = if (isDarkTheme) 0.14f else 0.07f)
                            },
                            border = BorderStroke(
                                1.2.dp,
                                if (exam.isPublishedToParents) emerald.copy(alpha = 0.55f) else blue.copy(alpha = 0.4f)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (exam.isPublishedToParents) Icons.Default.CloudDone else Icons.Default.CloudUpload,
                                            contentDescription = null,
                                            tint = if (exam.isPublishedToParents) emerald else blue,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column {
                                            Text(
                                                text = if (exam.isPublishedToParents) "Veli Portalında Yayında" else "Veli Sınavlar Bölümüne Yayınla",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (exam.isPublishedToParents) emerald else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = if (exam.isPublishedToParents) {
                                                    val cnt = exam.publishedClassStats?.participantCount ?: results.size
                                                    "Son yayın: $publishedTimeText • $cnt öğrenci (Her veli yalnızca kendi çocuğunu görür)"
                                                } else {
                                                    "Her veli yalnızca kendi öğrencisinin kişisel sonuç belgesini ve sınıf ortalamasını görür."
                                                },
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                if (exam.isPublishedToParents) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { showPublishConfirmDialog = true },
                                            enabled = !isPublishing && results.isNotEmpty(),
                                            shape = RoundedCornerShape(11.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = emerald,
                                                contentColor = Color.White
                                            ),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1.2f)
                                                .heightIn(min = 48.dp)
                                                .testTag("optical_republish_parents_button")
                                        ) {
                                            if (isPublishing) {
                                                CircularProgressIndicator(
                                                    color = Color.White,
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            } else {
                                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Sonuçları Güncelle", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = { showUnpublishConfirmDialog = true },
                                            enabled = !isPublishing,
                                            shape = RoundedCornerShape(11.dp),
                                            border = BorderStroke(1.dp, rose.copy(alpha = 0.6f)),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = rose),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("optical_unpublish_parents_button")
                                        ) {
                                            Icon(Icons.Default.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("Yayından Kaldır", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                } else {
                                    Button(
                                        onClick = { showPublishConfirmDialog = true },
                                        enabled = !isPublishing && results.isNotEmpty(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = emerald,
                                            contentColor = Color.White
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("optical_publish_parents_button")
                                    ) {
                                        if (isPublishing) {
                                            CircularProgressIndicator(
                                                color = Color.White,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Velilere Yayınla (${results.size} Öğrenci)", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. 4 Analiz Görünüm Sekmesi (Segmented İkonlu Dock)
        item(key = "eval_view_tabs") {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = surfaceColor,
                border = BorderStroke(1.dp, borderColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        Triple(0, "Sıralama", Icons.Default.EmojiEvents),
                        Triple(1, "Dersler", Icons.Default.MenuBook),
                        Triple(2, "Sorular", Icons.Default.FactCheck),
                        Triple(3, "Şubeler", Icons.Default.Groups)
                    ).forEach { (idx, lbl, icon) ->
                        val sel = viewMode == idx
                        Surface(
                            onClick = { viewMode = idx },
                            shape = RoundedCornerShape(10.dp),
                            color = if (sel) {
                                if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy
                            } else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("optical_eval_tab_$idx")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = lbl,
                                    tint = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = lbl,
                                    color = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.Bold,
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        when (viewMode) {
            // 0: BİREYSEL ÖĞRENCİ SIRALAMASI (GENEL & DERS BAZLI)
            0 -> {
                val activeRankingSubject = exam.subjects.firstOrNull { it.id == selectedRankingSubjectId }
                val effectiveRankingSubjectId = activeRankingSubject?.id ?: "ALL"

                // Genel / Ders Bazlı Sıralama Filtre Çipleri
                if (exam.subjects.size > 1) {
                    item(key = "eval_ranking_subject_filter") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val allSelected = effectiveRankingSubjectId == "ALL"
                            Surface(
                                onClick = { selectedRankingSubjectId = "ALL" },
                                shape = RoundedCornerShape(12.dp),
                                color = if (allSelected) {
                                    if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy
                                } else surfaceColor,
                                border = BorderStroke(1.dp, if (allSelected) Color.Transparent else borderColor),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("optical_ranking_subject_filter_all")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                ) {
                                    Text(
                                        text = "Genel Sıralama",
                                        color = if (allSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                            exam.subjects.forEach { subj ->
                                val isSel = effectiveRankingSubjectId == subj.id
                                Surface(
                                    onClick = { selectedRankingSubjectId = subj.id },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSel) {
                                        if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy
                                    } else surfaceColor,
                                    border = BorderStroke(1.dp, if (isSel) Color.Transparent else borderColor),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("optical_ranking_subject_filter_${subj.id}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    ) {
                                        Text(
                                            text = subj.name,
                                            color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (effectiveRankingSubjectId == "ALL" || activeRankingSubject == null) {
                    items(report.evaluations, key = { "ev_st_${it.result.id}" }) { ev ->
                        val scoreColor = when {
                            ev.score100 >= 85.0 -> emerald
                            ev.score100 >= 70.0 -> blue
                            ev.score100 >= 50.0 -> amber
                            else -> crimson
                        }
                        val rankBg = when (ev.classRank) {
                            1 -> OpticalDesignTokens.GoldMedal
                            2 -> OpticalDesignTokens.SilverMedal
                            3 -> OpticalDesignTokens.BronzeMedal
                            else -> scoreColor
                        }
                        Surface(
                            onClick = { detailResultId = ev.result.id },
                            color = surfaceColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, borderColor),
                            shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
                            modifier = Modifier.testTag("optical_eval_student_${ev.result.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 68.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Sol renkli performans şeridi
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(52.dp)
                                        .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                                        .background(scoreColor)
                                )
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(rankBg.copy(alpha = if (ev.classRank <= 3) 0.22f else 0.13f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${ev.classRank}",
                                            color = rankBg,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 14.sp
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = ev.result.studentName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "No: ${ev.result.studentNumber.ifBlank { "-" }} • ${ev.result.gradeSectionLabel} • Kitapçık ${ev.result.booklet}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            MiniStatBadge("${ev.totalCorrect}D", emerald)
                                            MiniStatBadge("${ev.totalWrong}Y", crimson)
                                            MiniStatBadge("${ev.totalBlank}B", slate)
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = OpticalExamAnalyticsEngine.formatDecimalTr(ev.score100, 1),
                                            color = scoreColor,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 17.sp
                                        )
                                        Text(
                                            text = "${OpticalExamAnalyticsEngine.formatDecimalTr(ev.totalNet, 1)} net",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { onEditResult(ev.result) },
                                            modifier = Modifier.testTag("optical_eval_edit_${ev.result.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.Edit,
                                                contentDescription = "Kağıdı Kontrol Et ve Düzenle",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteResult(ev.result) },
                                            modifier = Modifier.testTag("optical_eval_delete_${ev.result.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "Öğrenci Sonucunu Sil",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        Icon(
                                            Icons.Default.ChevronRight,
                                            contentDescription = "Karne Detayı",
                                            tint = slate,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val subjectRankingEntries = OpticalExamAnalyticsEngine.rankStudentsForSubject(
                        report = report,
                        subjectId = activeRankingSubject.id
                    )
                    val subjSummary = report.subjectSummaries.firstOrNull { it.subjectId == activeRankingSubject.id }
                    val aboveOrAtAvgCount = subjectRankingEntries.count { it.diffFromClassAvgPercent >= -0.05 }
                    val belowAvgCount = subjectRankingEntries.size - aboveOrAtAvgCount
                    val highestSubjNet = subjectRankingEntries.maxOfOrNull { it.subjectScore.net } ?: 0.0

                    item(key = "eval_subj_ranking_header_${activeRankingSubject.id}") {
                        Surface(
                            color = surfaceColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, borderColor),
                            shadowElevation = if (isDarkTheme) 0.dp else 1.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${activeRankingSubject.name} — Öğrenci Başarı Sıralaması",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = "${activeRankingSubject.questionCount} soru • En yüksek: ${OpticalExamAnalyticsEngine.formatDecimalTr(highestSubjNet, 1)} net",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (subjSummary != null) {
                                        OpticalStatusPill(
                                            text = "Ort. %${OpticalExamAnalyticsEngine.formatDecimalTr(subjSummary.successPercent, 1)}",
                                            accent = if (subjSummary.successPercent >= 70.0) emerald else if (subjSummary.successPercent >= 50.0) amber else crimson,
                                            filled = true
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (subjSummary != null) {
                                        MiniStatBadge(
                                            "Ort. Net: ${OpticalExamAnalyticsEngine.formatDecimalTr(subjSummary.avgNet, 2)}",
                                            blue
                                        )
                                    }
                                    MiniStatBadge("Ort. Üstü: $aboveOrAtAvgCount", emerald)
                                    if (belowAvgCount > 0) {
                                        MiniStatBadge("Destek: $belowAvgCount", crimson)
                                    }
                                }
                            }
                        }
                    }

                    items(
                        items = subjectRankingEntries,
                        key = { "ev_sub_rank_${activeRankingSubject.id}_${it.evaluation.result.id}" }
                    ) { entry ->
                        val ev = entry.evaluation
                        val ss = entry.subjectScore
                        val pctColor = when {
                            ss.scorePercent >= 85.0 -> emerald
                            ss.scorePercent >= 70.0 -> blue
                            ss.scorePercent >= 50.0 -> amber
                            else -> crimson
                        }
                        val rankBg = when (entry.subjectRank) {
                            1 -> OpticalDesignTokens.GoldMedal
                            2 -> OpticalDesignTokens.SilverMedal
                            3 -> OpticalDesignTokens.BronzeMedal
                            else -> pctColor
                        }
                        val diffLabel = when {
                            entry.diffFromClassAvgPercent >= 0.1 -> "+${OpticalExamAnalyticsEngine.formatDecimalTr(entry.diffFromClassAvgPercent, 1)}%"
                            entry.diffFromClassAvgPercent <= -0.1 -> "${OpticalExamAnalyticsEngine.formatDecimalTr(entry.diffFromClassAvgPercent, 1)}%"
                            else -> "Ortalamada"
                        }
                        val diffColor = when {
                            entry.diffFromClassAvgPercent >= 0.1 -> emerald
                            entry.diffFromClassAvgPercent <= -0.1 -> crimson
                            else -> slate
                        }

                        Surface(
                            onClick = { detailResultId = ev.result.id },
                            color = surfaceColor,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, borderColor),
                            shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
                            modifier = Modifier.testTag("optical_eval_subject_student_${activeRankingSubject.id}_${ev.result.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 68.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(52.dp)
                                        .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                                        .background(pctColor)
                                )
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(rankBg.copy(alpha = if (entry.subjectRank <= 3) 0.22f else 0.13f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${entry.subjectRank}",
                                            color = rankBg,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 14.sp
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = ev.result.studentName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "No: ${ev.result.studentNumber.ifBlank { "-" }} • ${ev.result.gradeSectionLabel} • Genel #${ev.classRank}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            MiniStatBadge("${ss.correct}D", emerald)
                                            MiniStatBadge("${ss.wrong}Y", crimson)
                                            MiniStatBadge("${ss.blank}B", slate)
                                            MiniStatBadge(diffLabel, diffColor)
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "%${OpticalExamAnalyticsEngine.formatDecimalTr(ss.scorePercent, 1)}",
                                            color = pctColor,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 16.sp
                                        )
                                        Text(
                                            text = "${OpticalExamAnalyticsEngine.formatDecimalTr(ss.net, 1)} / ${ss.questionCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { onEditResult(ev.result) },
                                            modifier = Modifier.testTag("optical_eval_edit_${ev.result.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.Edit,
                                                contentDescription = "Kağıdı Kontrol Et ve Düzenle",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteResult(ev.result) },
                                            modifier = Modifier.testTag("optical_eval_delete_${ev.result.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.Delete,
                                                contentDescription = "Öğrenci Sonucunu Sil",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                        Icon(
                                            Icons.Default.ChevronRight,
                                            contentDescription = "Karne Detayı",
                                            tint = slate,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 1: DERS BAZLI BAŞARI ANALİZİ
            1 -> {
                items(report.subjectSummaries, key = { "ev_subj_${it.subjectId}" }) { ss ->
                    val pctColor = when {
                        ss.successPercent >= 80.0 -> emerald
                        ss.successPercent >= 60.0 -> blue
                        ss.successPercent >= 45.0 -> amber
                        else -> crimson
                    }
                    OpticalStudioCard(isDark = isDarkTheme) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ss.subjectName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "${ss.questionCount} soru • Sınıf başarı ortalaması",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OpticalStatusPill(
                                text = "%${OpticalExamAnalyticsEngine.formatDecimalTr(ss.successPercent, 1)}",
                                accent = pctColor,
                                filled = true
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (ss.successPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                            color = pctColor,
                            trackColor = pctColor.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(9.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OpticalMetricTile("Ort. Doğru", OpticalExamAnalyticsEngine.formatDecimalTr(ss.avgCorrect, 1), emerald, isDarkTheme, Modifier.weight(1f))
                            OpticalMetricTile("Ort. Yanlış", OpticalExamAnalyticsEngine.formatDecimalTr(ss.avgWrong, 1), crimson, isDarkTheme, Modifier.weight(1f))
                            OpticalMetricTile("Ort. Boş", OpticalExamAnalyticsEngine.formatDecimalTr(ss.avgBlank, 1), slate, isDarkTheme, Modifier.weight(1f))
                            OpticalMetricTile("Ort. Net", OpticalExamAnalyticsEngine.formatDecimalTr(ss.avgNet, 2), blue, isDarkTheme, Modifier.weight(1f))
                        }
                    }
                }
            }

            // 2: DERS DERS TÜM SORULARIN ZORLUK DERECESİ VE MADDE ANALİZİ (EN ZORDAN EN KOLAYA)
            2 -> {
                val groupedHardestFirst = OpticalExamAnalyticsEngine.groupItemsBySubjectHardestFirst(
                    exam = exam,
                    itemAnalyses = report.itemAnalyses
                )
                val summaryBySubjectId = report.subjectSummaries.associateBy { it.subjectId }
                val visibleSubjectGroups = if (selectedItemSubjectId == "ALL") {
                    groupedHardestFirst
                } else {
                    groupedHardestFirst.filter { it.first.id == selectedItemSubjectId }
                }

                // Ders filtresi (Tüm Dersler + Dersler) ve Sıralama Anahtarı
                item(key = "item_subj_filter_and_sort") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val allSel = selectedItemSubjectId == "ALL"
                            Surface(
                                onClick = { selectedItemSubjectId = "ALL" },
                                shape = RoundedCornerShape(10.dp),
                                color = if (allSel) {
                                    if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy
                                } else surfaceColor,
                                border = BorderStroke(1.dp, if (allSel) Color.Transparent else borderColor),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("optical_item_subject_filter_all")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                ) {
                                    Text(
                                        text = "Tüm Dersler (${exam.totalQuestions})",
                                        color = if (allSel) Color.White else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                            exam.subjects.forEach { s ->
                                val sel = selectedItemSubjectId == s.id
                                Surface(
                                    onClick = { selectedItemSubjectId = s.id },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (sel) {
                                        if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy
                                    } else surfaceColor,
                                    border = BorderStroke(1.dp, if (sel) Color.Transparent else borderColor),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("optical_item_subject_filter_${s.id}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(horizontal = 12.dp)
                                    ) {
                                        Text(
                                            text = "${s.name} (${s.questionCount})",
                                            color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp
                                        )
                                    }
                                }
                            }
                        }

                        // Sıralama Seçici (Varsayılan: En Zordan En Kolaya)
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = surfaceColor,
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    onClick = { sortItemsHardestFirst = true },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (sortItemsHardestFirst) {
                                        if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy
                                    } else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("optical_item_sort_hardest_first")
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                        Text(
                                            text = "En Zordan En Kolaya",
                                            color = if (sortItemsHardestFirst) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Surface(
                                    onClick = { sortItemsHardestFirst = false },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (!sortItemsHardestFirst) {
                                        if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy
                                    } else Color.Transparent,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("optical_item_sort_question_order")
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                        Text(
                                            text = "Soru Sırası (1→N)",
                                            color = if (!sortItemsHardestFirst) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                val denom = report.participantCount.coerceAtLeast(1).toFloat()
                visibleSubjectGroups.forEach { (subj, hardestSorted) ->
                    val displayList = if (sortItemsHardestFirst) {
                        hardestSorted
                    } else {
                        hardestSorted.sortedBy { it.questionNumber }
                    }
                    val subjAvgPct = summaryBySubjectId[subj.id]?.successPercent
                    val veryHardCnt = hardestSorted.count { it.difficulty == OpticalQuestionDifficulty.VERY_HARD }
                    val hardCnt = hardestSorted.count { it.difficulty == OpticalQuestionDifficulty.HARD }
                    val mediumCnt = hardestSorted.count { it.difficulty == OpticalQuestionDifficulty.MEDIUM }
                    val easyCnt = hardestSorted.count {
                        it.difficulty == OpticalQuestionDifficulty.EASY || it.difficulty == OpticalQuestionDifficulty.VERY_EASY
                    }

                    // Ders Kategori Başlık Kartı
                    item(key = "subj_diff_header_${subj.id}") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = surfaceColor,
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = subj.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (sortItemsHardestFirst) {
                                                "${hardestSorted.size} soru • En az doğru cevaplanandan en çok doğruya"
                                            } else {
                                                "${hardestSorted.size} soru • Soru numarasına göre sıralı"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (subjAvgPct != null) {
                                        OpticalStatusPill(
                                            text = "Ort %${OpticalExamAnalyticsEngine.formatDecimalTr(subjAvgPct, 1)}",
                                            accent = if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    MiniStatBadge("Çok Zor: $veryHardCnt", crimson)
                                    MiniStatBadge("Zor: $hardCnt", Color(0xFFC2410C))
                                    MiniStatBadge("Orta: $mediumCnt", amber)
                                    MiniStatBadge("Kolay+: $easyCnt", emerald)
                                }
                            }
                        }
                    }

                    items(
                        items = displayList.mapIndexed { idx, q -> (idx + 1) to q },
                        key = { (_, q) -> "q_${q.subjectId}_${q.questionNumber}" }
                    ) { (rankIdx, q) ->
                        val diffColor = when (q.difficulty) {
                            OpticalQuestionDifficulty.VERY_HARD -> crimson
                            OpticalQuestionDifficulty.HARD -> Color(0xFFC2410C)
                            OpticalQuestionDifficulty.MEDIUM -> amber
                            OpticalQuestionDifficulty.EASY -> blue
                            OpticalQuestionDifficulty.VERY_EASY -> emerald
                        }
                        OpticalStudioCard(isDark = isDarkTheme) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(diffColor.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${q.questionNumber}",
                                            color = diffColor,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        val rankPrefix = if (sortItemsHardestFirst) "#$rankIdx • " else ""
                                        Text(
                                            text = "$rankPrefix${q.questionNumber}. Soru",
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Cevap: ${q.correctChoice.ifBlank { "-" }} • Doğru: ${q.correctCount}/${q.totalResponses} (%${OpticalExamAnalyticsEngine.formatDecimalTr(q.successPercent, 1)})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                OpticalStatusPill(
                                    text = q.difficulty.label,
                                    accent = diffColor,
                                    filled = true
                                )
                            }

                            // Görsel Şık Dağılım Çubukları (Çeldirici Analizi)
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                q.choiceDistribution.forEach { (ch, cnt) ->
                                    val isRight = ch == q.correctChoice && q.correctChoice.isNotBlank()
                                    val barColor = when {
                                        isRight -> emerald
                                        cnt > 0 -> rose.copy(alpha = 0.78f)
                                        else -> slate.copy(alpha = 0.35f)
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = if (isRight) "$ch ✓" else ch,
                                            fontWeight = if (isRight) FontWeight.Black else FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            color = if (isRight) emerald else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.width(26.dp)
                                        )
                                        LinearProgressIndicator(
                                            progress = { (cnt / denom).coerceIn(0f, 1f) },
                                            color = barColor,
                                            trackColor = OpticalDesignTokens.subtleFill(isDarkTheme),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(7.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                        )
                                        Text(
                                            text = "$cnt",
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isRight) emerald else MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.End,
                                            modifier = Modifier.width(24.dp)
                                        )
                                    }
                                }
                                if (q.blankCount > 0 || q.doubleCount > 0) {
                                    Text(
                                        text = buildString {
                                            append("Boş: ${q.blankCount}")
                                            if (q.doubleCount > 0) append("  •  Çift İşaretleme: ${q.doubleCount}")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3: ŞUBE / SINIF KARŞILAŞTIRMASI
            else -> {
                items(report.sectionSummaries, key = { "sec_${it.sectionLabel}" }) { sec ->
                    val secColor = when {
                        sec.avgScore100 >= 80.0 -> emerald
                        sec.avgScore100 >= 65.0 -> blue
                        else -> amber
                    }
                    OpticalStudioCard(isDark = isDarkTheme) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OpticalSectionHeader(
                                title = "Şube ${sec.sectionLabel}",
                                subtitle = "${sec.studentCount} öğrenci değerlendirildi",
                                icon = Icons.Default.Groups,
                                iconTint = secColor,
                                trailing = {
                                    OpticalStatusPill(
                                        text = "${OpticalExamAnalyticsEngine.formatDecimalTr(sec.avgScore100, 1)} Puan",
                                        accent = secColor,
                                        filled = true
                                    )
                                }
                            )
                        }
                        LinearProgressIndicator(
                            progress = { (sec.avgScore100 / 100.0).toFloat().coerceIn(0f, 1f) },
                            color = secColor,
                            trackColor = secColor.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(6.dp))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OpticalMetricTile("Ort. Net", OpticalExamAnalyticsEngine.formatDecimalTr(sec.avgNet, 2), blue, isDarkTheme, Modifier.weight(1f))
                            OpticalMetricTile("En Yüksek", OpticalExamAnalyticsEngine.formatDecimalTr(sec.maxScore100, 1), emerald, isDarkTheme, Modifier.weight(1f))
                            OpticalMetricTile("En Düşük", OpticalExamAnalyticsEngine.formatDecimalTr(sec.minScore100, 1), rose, isDarkTheme, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    // Bireysel Öğrenci Sınav Sonuç Karnesi Modalı (her zaman en güncel değerlendirmeyi okur)
    val activeDetailEval = detailResultId?.let { id -> report.evaluations.firstOrNull { it.result.id == id } }
    activeDetailEval?.let { eval ->
        StudentOpticalReportCardDialog(
            report = report,
            eval = eval,
            isDarkTheme = isDarkTheme,
            onDismiss = { detailResultId = null },
            onExportPdf = { shareOnly -> exportIndividualPdf(listOf(eval), shareOnly) },
            onEdit = {
                detailResultId = null
                onEditResult(eval.result)
            },
            onDelete = {
                detailResultId = null
                onDeleteResult(eval.result)
            }
        )
    }

    if (showPublishConfirmDialog) {
        val isUpdate = exam.isPublishedToParents
        AlertDialog(
            onDismissRequest = { if (!isPublishing) showPublishConfirmDialog = false },
            title = {
                Text(
                    text = if (isUpdate) "Yayınlanan Sonuçları Güncelle" else "Sınavı Velilere Yayınla",
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Text(
                    text = if (isUpdate) {
                        "Güncel ${results.size} öğrencinin sınav verileri ve sınıf ortalamaları yeniden hesaplanarak veli Sınavlar sekmesine yansıtılacak.\n\nHer veli yalnızca kendi öğrencisinin kişisel sonuç belgesini ve sınıf ortalamasını görür."
                    } else {
                        "\"${exam.title}\" sınavının sonuçları (${results.size} öğrenci) Veli Portalındaki Sınavlar bölümünde yayınlanacak ve velilere bildirim gönderilecek.\n\nKVKK koruması: Her veli yalnızca kendi öğrencisinin karne verisini, derecesini ve anonim sınıf ortalamalarını görür; diğer öğrencilerin adları ve puanları paylaşılmaz."
                    }
                )
            },
            confirmButton = {
                Button(
                    enabled = !isPublishing,
                    onClick = {
                        showPublishConfirmDialog = false
                        isPublishing = true
                        scope.launch {
                            val res = OpticalExamPersistenceHelper.publishExamToParents(
                                context = context,
                                classId = classRoom.id,
                                exam = exam,
                                results = results,
                                notifyParents = !isUpdate
                            )
                            isPublishing = false
                            res.onSuccess { updated ->
                                onExamUpdated(updated)
                                Toast.makeText(
                                    context,
                                    if (isUpdate) "Veli sınav sonuçları güncellendi!" else "Sınav velilere yayınlandı!",
                                    Toast.LENGTH_LONG
                                ).show()
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    "Yayınlama tamamlanamadı: ${err.message ?: "Bağlantı hatası"}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = emerald, contentColor = Color.White)
                ) {
                    Text(if (isUpdate) "Güncelle" else "Yayınla", fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isPublishing,
                    onClick = { showPublishConfirmDialog = false }
                ) {
                    Text("Vazgeç")
                }
            }
        )
    }

    if (showUnpublishConfirmDialog) {
        AlertDialog(
            onDismissRequest = { if (!isPublishing) showUnpublishConfirmDialog = false },
            title = { Text("Sınavı Yayından Kaldır", fontWeight = FontWeight.ExtraBold) },
            text = {
                Text("\"${exam.title}\" sınavı Veli Portalındaki Sınavlar bölümünden gizlenecek. Öğretmen analiziniz ve okunan kağıtlarınız silinmez; istediğiniz zaman tekrar yayınlayabilirsiniz.")
            },
            confirmButton = {
                Button(
                    enabled = !isPublishing,
                    onClick = {
                        showUnpublishConfirmDialog = false
                        isPublishing = true
                        scope.launch {
                            val res = OpticalExamPersistenceHelper.unpublishExamFromParents(
                                context = context,
                                classId = classRoom.id,
                                exam = exam
                            )
                            isPublishing = false
                            res.onSuccess { updated ->
                                onExamUpdated(updated)
                                Toast.makeText(context, "Sınav veli görünümünden kaldırıldı.", Toast.LENGTH_SHORT).show()
                            }.onFailure { err ->
                                Toast.makeText(
                                    context,
                                    "Kaldırılamadı: ${err.message ?: "Bağlantı hatası"}",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = rose, contentColor = Color.White)
                ) {
                    Text("Yayından Kaldır", fontWeight = FontWeight.ExtraBold)
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isPublishing,
                    onClick = { showUnpublishConfirmDialog = false }
                ) {
                    Text("Vazgeç")
                }
            }
        )
    }
}

@Composable
private fun MiniStatBadge(text: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = accent.copy(alpha = 0.12f)
    ) {
        Text(
            text = text,
            color = accent,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun StudentOpticalReportCardDialog(
    report: OpticalClassEvaluationReport,
    eval: OpticalStudentEvaluation,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onExportPdf: (shareOnly: Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val emerald = OpticalDesignTokens.Emerald
    val crimson = OpticalDesignTokens.Crimson
    val blue = OpticalDesignTokens.Blue
    val amber = OpticalDesignTokens.Amber
    val slate = OpticalDesignTokens.Slate

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 560.dp)
                .testTag("student_optical_report_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = OpticalDesignTokens.cardSurface(isDarkTheme),
            border = BorderStroke(1.dp, OpticalDesignTokens.cardBorder(isDarkTheme)),
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Üst Kurumsal Başlık
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(OpticalDesignTokens.heroGradient(isDarkTheme))
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ÖĞRENCİ SINAV KARNESİ",
                                color = OpticalDesignTokens.Turquoise,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.9.sp
                            )
                            Text(
                                text = eval.result.studentName,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "No: ${eval.result.studentNumber.ifBlank { "-" }} • ${eval.result.gradeSectionLabel} • Kitapçık ${eval.result.booklet}",
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 11.5.sp
                            )
                        }
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Default.Edit, contentDescription = "Cevapları Düzenle", tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Default.Delete, contentDescription = "Sonucu Sil", tint = Color(0xFFFCA5A5), modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Kapat", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OpticalMetricTile("Puan", OpticalExamAnalyticsEngine.formatDecimalTr(eval.score100, 1), blue, isDarkTheme, Modifier.weight(1f))
                        OpticalMetricTile("Sıra", "${eval.classRank}/${report.participantCount}", OpticalDesignTokens.Rose, isDarkTheme, Modifier.weight(1f))
                        OpticalMetricTile("Net", OpticalExamAnalyticsEngine.formatDecimalTr(eval.totalNet, 2), emerald, isDarkTheme, Modifier.weight(1f))
                        OpticalMetricTile("D/Y/B", "${eval.totalCorrect}/${eval.totalWrong}/${eval.totalBlank}", amber, isDarkTheme, Modifier.weight(1f))
                    }

                    HorizontalDivider(color = OpticalDesignTokens.cardBorder(isDarkTheme))

                    // Görsel Cevap Rehberi (Veli & Öğretmen İçin Tek Bakışta Anlaşılır)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                color = emerald.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, emerald.copy(alpha = 0.30f))
                            ) {
                                Text(
                                    text = "✓ A",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = emerald,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text("Doğru", fontSize = 10.5.sp, color = slate, fontWeight = FontWeight.SemiBold)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                color = crimson.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, crimson.copy(alpha = 0.30f))
                            ) {
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(
                                            SpanStyle(
                                                color = crimson,
                                                fontWeight = FontWeight.Black,
                                                textDecoration = TextDecoration.LineThrough
                                            )
                                        ) { append("B") }
                                        withStyle(SpanStyle(color = slate, fontWeight = FontWeight.Normal)) { append(" → ") }
                                        withStyle(SpanStyle(color = emerald, fontWeight = FontWeight.Black)) { append("A") }
                                    },
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text("Yanlış (Doğrusu A)", fontSize = 10.5.sp, color = slate, fontWeight = FontWeight.SemiBold)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                color = slate.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, slate.copy(alpha = 0.28f))
                            ) {
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(color = slate, fontWeight = FontWeight.Bold)) { append("Boş") }
                                        withStyle(SpanStyle(color = slate, fontWeight = FontWeight.Normal)) { append(" → ") }
                                        withStyle(SpanStyle(color = emerald, fontWeight = FontWeight.Black)) { append("A") }
                                    },
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Text("Boş", fontSize = 10.5.sp, color = slate, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 350.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        eval.subjectScores.forEach { ss ->
                            val classAvg = report.subjectSummaries.firstOrNull { it.subjectId == ss.subjectId }?.avgNet ?: 0.0
                            val key = report.exam.answerKeyFor(eval.result.booklet, ss.subjectId)
                            val ans = eval.result.answersBySubject[ss.subjectId].orEmpty()

                            Surface(
                                color = OpticalDesignTokens.subtleFill(isDarkTheme),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, OpticalDesignTokens.cardBorder(isDarkTheme))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(ss.subjectName, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                        Text(
                                            text = "${ss.correct}D ${ss.wrong}Y ${ss.blank}B • Net: ${OpticalExamAnalyticsEngine.formatDecimalTr(ss.net, 1)} (Snf: ${OpticalExamAnalyticsEngine.formatDecimalTr(classAvg, 1)})",
                                            fontSize = 11.sp,
                                            color = blue,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        for (i in 0 until ss.questionCount) {
                                            val expected = key.getOrElse(i) { "" }
                                            val given = ans.getOrElse(i) { "" }
                                            val ok = expected.isNotEmpty() && given == expected
                                            val blank = given.isEmpty()
                                            val isDouble = given == OpticalExamAnalyticsEngine.DOUBLE_MARK_TOKEN
                                            val tint = when {
                                                ok -> emerald
                                                blank -> slate
                                                isDouble -> amber
                                                expected.isEmpty() -> slate
                                                else -> crimson
                                            }
                                            Surface(
                                                color = tint.copy(alpha = 0.14f),
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(1.dp, tint.copy(alpha = 0.28f))
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Text("${i + 1}", fontSize = 9.sp, color = slate, fontWeight = FontWeight.Bold)
                                                    Text(
                                                        text = buildAnnotatedString {
                                                            when {
                                                                ok -> withStyle(SpanStyle(color = emerald, fontWeight = FontWeight.Black)) {
                                                                    append("✓ $given")
                                                                }
                                                                blank -> {
                                                                    withStyle(SpanStyle(color = slate, fontWeight = FontWeight.Bold)) {
                                                                        append("Boş")
                                                                    }
                                                                    if (expected.isNotEmpty()) {
                                                                        withStyle(SpanStyle(color = slate, fontWeight = FontWeight.Normal)) {
                                                                            append(" → ")
                                                                        }
                                                                        withStyle(SpanStyle(color = emerald, fontWeight = FontWeight.Black)) {
                                                                            append(expected)
                                                                        }
                                                                    }
                                                                }
                                                                isDouble -> {
                                                                    withStyle(
                                                                        SpanStyle(
                                                                            color = amber,
                                                                            fontWeight = FontWeight.Black,
                                                                            textDecoration = TextDecoration.LineThrough
                                                                        )
                                                                    ) { append("Çift") }
                                                                    if (expected.isNotEmpty()) {
                                                                        withStyle(SpanStyle(color = slate, fontWeight = FontWeight.Normal)) {
                                                                            append(" → ")
                                                                        }
                                                                        withStyle(SpanStyle(color = emerald, fontWeight = FontWeight.Black)) {
                                                                            append(expected)
                                                                        }
                                                                    }
                                                                }
                                                                expected.isEmpty() -> withStyle(SpanStyle(color = slate, fontWeight = FontWeight.Bold)) {
                                                                    append(given)
                                                                }
                                                                else -> {
                                                                    withStyle(
                                                                        SpanStyle(
                                                                            color = crimson,
                                                                            fontWeight = FontWeight.Black,
                                                                            textDecoration = TextDecoration.LineThrough
                                                                        )
                                                                    ) { append(given) }
                                                                    withStyle(SpanStyle(color = slate, fontWeight = FontWeight.Normal)) {
                                                                        append(" → ")
                                                                    }
                                                                    withStyle(SpanStyle(color = emerald, fontWeight = FontWeight.Black)) {
                                                                        append(expected)
                                                                    }
                                                                }
                                                            }
                                                        },
                                                        fontSize = 10.5.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onEdit,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("student_optical_report_edit_button")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kağıdı Kontrol Et / Cevapları Düzenle", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onExportPdf(false) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Karne PDF İndir", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        OutlinedButton(
                            onClick = { onExportPdf(true) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Paylaş", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}
