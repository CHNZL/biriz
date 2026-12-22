package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ClassRoom
import com.example.data.model.OpticalClassEvaluationReport
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalStudentEvaluation
import com.example.data.model.OpticalStudentScanResult
import com.example.util.OpticalReportPdfGenerator
import com.example.util.OpticalSheetPdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun OpticalEvaluationTab(
    classRoom: ClassRoom,
    exam: OpticalExamDefinition,
    results: List<OpticalStudentScanResult>,
    onEditResult: (OpticalStudentScanResult) -> Unit,
    onDeleteResult: (OpticalStudentScanResult) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val surfaceColor = MaterialTheme.colorScheme.surface
    val borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    val emerald = Color(0xFF059669)
    val amber = Color(0xFFD97706)
    val blue = Color(0xFF2563EB)
    val crimson = Color(0xFFB81D4D)
    val slate = Color(0xFF64748B)

    var selectedSection by remember(exam.id) { mutableStateOf("TÜMÜ") }
    var viewMode by remember { mutableIntStateOf(0) } // 0=Sıralama, 1=Dersler, 2=Sorular, 3=Şubeler
    var selectedItemSubjectId by remember(exam.id) { mutableStateOf(exam.subjects.firstOrNull()?.id.orEmpty()) }
    var detailResultId by remember { mutableStateOf<String?>(null) }
    var isExportingPdf by remember { mutableStateOf(false) }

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

    if (results.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize().padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = surfaceColor,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, borderColor)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("📊 Henüz Okunan Optik Form Yok", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text(
                        text = "Önce '📷 Optik Oku' sekmesinden öğrenci formlarını kamerayla tarayın veya hızlı giriş yapın. İlk form kaydedildiği anda genel, derssel, şubesel ve bireysel analizler burada otomatik oluşur.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Şube Filtresi (birden fazla şube okutulduysa)
        if (availableSections.isNotEmpty()) {
            item(key = "eval_section_filter") {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableSections.forEach { sec ->
                        val sel = selectedSection == sec
                        Surface(
                            onClick = { selectedSection = sec },
                            shape = RoundedCornerShape(12.dp),
                            color = if (sel) MaterialTheme.colorScheme.primary else surfaceColor,
                            border = BorderStroke(1.dp, if (sel) MaterialTheme.colorScheme.primary else borderColor),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (sec == "TÜMÜ") "Tüm Şubeler (${results.size})" else "Şube $sec",
                                color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                            )
                        }
                    }
                }
            }
        }

        // Genel KPI + Puan Dağılımı + PDF Rapor Butonları
        item(key = "eval_summary_card") {
            Surface(
                color = surfaceColor,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, borderColor)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("📈 Genel Sınav Özeti", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EvalKpiBox("Katılım", "${report.participantCount}", blue, Modifier.weight(1f))
                        EvalKpiBox("Ort. Puan", OpticalExamAnalyticsEngine.formatDecimalTr(report.avgScore100, 1), emerald, Modifier.weight(1f))
                        EvalKpiBox("Ort. Net", OpticalExamAnalyticsEngine.formatDecimalTr(report.avgNet, 1), crimson, Modifier.weight(1f))
                        EvalKpiBox("En Yüksek", OpticalExamAnalyticsEngine.formatDecimalTr(report.highestScore100, 1), amber, Modifier.weight(1f))
                    }

                    // 4 Bantlı Başarı Dağılımı
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val bucketColors = mapOf(
                            "85-100" to emerald,
                            "70-84" to blue,
                            "50-69" to amber,
                            "0-49" to crimson
                        )
                        report.scoreBuckets.forEach { (band, cnt) ->
                            val accent = bucketColors[band] ?: slate
                            Surface(
                                color = accent.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(band, fontSize = 10.sp, color = accent, fontWeight = FontWeight.Bold)
                                    Text("$cnt kişi", fontSize = 11.sp, color = accent, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }

                    // PDF Çıktı Butonları
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { exportClassPdf(shareOnly = false) },
                            enabled = !isExportingPdf,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("optical_export_class_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Genel Rapor PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Tüm Karneler PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 4 Analiz Görünüm Sekmesi
        item(key = "eval_view_tabs") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    0 to "🏆 Sıralama",
                    1 to "📚 Dersler",
                    2 to "🔍 Sorular",
                    3 to "🏫 Şubeler"
                ).forEach { (idx, lbl) ->
                    val sel = viewMode == idx
                    Surface(
                        onClick = { viewMode = idx },
                        shape = RoundedCornerShape(12.dp),
                        color = if (sel) MaterialTheme.colorScheme.primary else surfaceColor,
                        border = BorderStroke(1.dp, if (sel) MaterialTheme.colorScheme.primary else borderColor),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("optical_eval_tab_$idx")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                            Text(
                                text = lbl,
                                color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        when (viewMode) {
            // 0: BİREYSEL ÖĞRENCİ SIRALAMASI
            0 -> {
                items(report.evaluations, key = { "ev_st_${it.result.id}" }) { ev ->
                    val scoreColor = when {
                        ev.score100 >= 85.0 -> emerald
                        ev.score100 >= 70.0 -> blue
                        ev.score100 >= 50.0 -> amber
                        else -> crimson
                    }
                    Surface(
                        onClick = { detailResultId = ev.result.id },
                        color = surfaceColor,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier.testTag("optical_eval_student_${ev.result.id}")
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
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(scoreColor.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${ev.classRank}.",
                                    color = scoreColor,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = ev.result.studentName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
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
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("${ev.totalCorrect} Doğru", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = emerald)
                                    Text("${ev.totalWrong} Yanlış", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFDC2626))
                                    Text("${ev.totalBlank} Boş", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = slate)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = OpticalExamAnalyticsEngine.formatDecimalTr(ev.score100, 1),
                                    color = scoreColor,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp
                                )
                                Text(
                                    text = "${OpticalExamAnalyticsEngine.formatDecimalTr(ev.totalNet, 1)} net",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = slate
                                )
                            }
                            IconButton(
                                onClick = { onEditResult(ev.result) },
                                modifier = Modifier.testTag("optical_eval_edit_${ev.result.id}")
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    contentDescription = "Kağıdı Kontrol Et ve Düzenle",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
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
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = "Karne Detayı", tint = slate, modifier = Modifier.size(20.dp))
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
                        else -> amber
                    }
                    Surface(
                        color = surfaceColor,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${ss.subjectName} (${ss.questionCount} Soru)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "%${OpticalExamAnalyticsEngine.formatDecimalTr(ss.successPercent, 1)}",
                                    color = pctColor,
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (ss.successPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                                color = pctColor,
                                trackColor = pctColor.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                            )
                            Text(
                                text = "Ort. Doğru: ${OpticalExamAnalyticsEngine.formatDecimalTr(ss.avgCorrect, 1)}  •  Ort. Yanlış: ${OpticalExamAnalyticsEngine.formatDecimalTr(ss.avgWrong, 1)}  •  Ort. Boş: ${OpticalExamAnalyticsEngine.formatDecimalTr(ss.avgBlank, 1)}  •  Ort. Net: ${OpticalExamAnalyticsEngine.formatDecimalTr(ss.avgNet, 2)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 2: SORU BAZLI MADDE & ÇELDİRİCİ ANALİZİ
            2 -> {
                if (report.hardestQuestions.isNotEmpty()) {
                    item(key = "hardest_card") {
                        Surface(
                            color = crimson.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, crimson.copy(alpha = 0.3f))
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "⚠️ En Çok Zorlanılan 5 Soru (Tekrar Önerisi)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = crimson
                                )
                                report.hardestQuestions.forEach { q ->
                                    Text(
                                        text = "• ${q.subjectName} ${q.questionNumber}. Soru (Doğru: ${q.correctChoice}) — Başarı %${OpticalExamAnalyticsEngine.formatDecimalTr(q.successPercent, 1)} (${q.correctCount}D / ${q.wrongCount}Y / ${q.blankCount}B)",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "item_subj_filter") {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        exam.subjects.forEach { s ->
                            val sel = selectedItemSubjectId == s.id
                            Surface(
                                onClick = { selectedItemSubjectId = s.id },
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) MaterialTheme.colorScheme.primary else surfaceColor,
                                border = BorderStroke(1.dp, if (sel) MaterialTheme.colorScheme.primary else borderColor),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = s.name,
                                    color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp)
                                )
                            }
                        }
                    }
                }

                val subjItems = report.itemAnalyses.filter { it.subjectId == selectedItemSubjectId }
                items(subjItems, key = { "q_${it.subjectId}_${it.questionNumber}" }) { q ->
                    val qColor = when {
                        q.successPercent >= 75.0 -> emerald
                        q.successPercent >= 45.0 -> amber
                        else -> crimson
                    }
                    Surface(
                        color = surfaceColor,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${q.questionNumber}. Soru • Cevap: ${q.correctChoice.ifBlank { "-" }}",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "%${OpticalExamAnalyticsEngine.formatDecimalTr(q.successPercent, 1)} doğru",
                                    color = qColor,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 12.sp
                                )
                            }
                            val dist = q.choiceDistribution.entries.joinToString("   ") { (ch, cnt) ->
                                val mark = if (ch == q.correctChoice) "✓" else ""
                                "$ch$mark:$cnt"
                            }
                            Text(
                                text = "$dist   •   Boş:${q.blankCount}" + if (q.doubleCount > 0) "  Çift:${q.doubleCount}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 3: ŞUBE / SINIF KARŞILAŞTIRMASI
            else -> {
                items(report.sectionSummaries, key = { "sec_${it.sectionLabel}" }) { sec ->
                    Surface(
                        color = surfaceColor,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, borderColor)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("🏫 Şube ${sec.sectionLabel}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                Text("${sec.studentCount} öğrenci", style = MaterialTheme.typography.labelMedium, color = slate)
                            }
                            Text(
                                text = "Ort. Puan: ${OpticalExamAnalyticsEngine.formatDecimalTr(sec.avgScore100, 1)}  •  Ort. Net: ${OpticalExamAnalyticsEngine.formatDecimalTr(sec.avgNet, 2)}",
                                fontWeight = FontWeight.Bold,
                                color = blue,
                                fontSize = 13.sp
                            )
                            Text(
                                text = "En Yüksek: ${OpticalExamAnalyticsEngine.formatDecimalTr(sec.maxScore100, 1)}  •  En Düşük: ${OpticalExamAnalyticsEngine.formatDecimalTr(sec.minScore100, 1)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
}

@Composable
private fun StudentOpticalReportCardDialog(
    report: OpticalClassEvaluationReport,
    eval: OpticalStudentEvaluation,
    onDismiss: () -> Unit,
    onExportPdf: (shareOnly: Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val emerald = Color(0xFF059669)
    val crimson = Color(0xFFB81D4D)
    val blue = Color(0xFF2563EB)
    val amber = Color(0xFFD97706)
    val slate = Color(0xFF64748B)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 540.dp)
                .testTag("student_optical_report_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(eval.result.studentName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        Text(
                            text = "No: ${eval.result.studentNumber.ifBlank { "-" }} • ${eval.result.gradeSectionLabel} • Kitapçık ${eval.result.booklet}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Default.Edit, contentDescription = "Cevapları Düzenle", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Sonucu Sil", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Kapat", modifier = Modifier.size(22.dp))
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EvalKpiBox("Puan", OpticalExamAnalyticsEngine.formatDecimalTr(eval.score100, 1), blue, Modifier.weight(1f))
                    EvalKpiBox("Sıra", "${eval.classRank}/${report.participantCount}", crimson, Modifier.weight(1f))
                    EvalKpiBox("Net", OpticalExamAnalyticsEngine.formatDecimalTr(eval.totalNet, 2), emerald, Modifier.weight(1f))
                    EvalKpiBox("D/Y/B", "${eval.totalCorrect}/${eval.totalWrong}/${eval.totalBlank}", amber, Modifier.weight(1f))
                }

                HorizontalDivider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    eval.subjectScores.forEach { ss ->
                        val classAvg = report.subjectSummaries.firstOrNull { it.subjectId == ss.subjectId }?.avgNet ?: 0.0
                        val key = report.exam.answerKeyFor(eval.result.booklet, ss.subjectId)
                        val ans = eval.result.answersBySubject[ss.subjectId].orEmpty()

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(ss.subjectName, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                    Text(
                                        text = "${ss.correct}D ${ss.wrong}Y ${ss.blank}B • Net: ${OpticalExamAnalyticsEngine.formatDecimalTr(ss.net, 1)} (Sınıf: ${OpticalExamAnalyticsEngine.formatDecimalTr(classAvg, 1)})",
                                        fontSize = 11.sp,
                                        color = blue,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                // Soru şeridi
                                Row(
                                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    for (i in 0 until ss.questionCount) {
                                        val expected = key.getOrElse(i) { "" }
                                        val given = ans.getOrElse(i) { "" }
                                        val ok = expected.isNotEmpty() && given == expected
                                        val blank = given.isEmpty()
                                        val tint = when {
                                            ok -> emerald
                                            blank -> slate
                                            else -> crimson
                                        }
                                        Surface(
                                            color = tint.copy(alpha = 0.14f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text("${i + 1}", fontSize = 9.sp, color = slate)
                                                Text(
                                                    text = if (ok) given else if (blank) "-/$expected" else "$given/$expected",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = tint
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

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onExportPdf(false) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Karne PDF İndir", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { onExportPdf(true) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Paylaş", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun EvalKpiBox(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = accent.copy(alpha = 0.10f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, fontSize = 10.sp, color = accent, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(value, fontSize = 14.sp, color = accent, fontWeight = FontWeight.Black, maxLines = 1)
        }
    }
}
