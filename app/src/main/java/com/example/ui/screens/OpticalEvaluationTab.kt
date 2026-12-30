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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.text.input.KeyboardType
import com.example.data.model.Announcement
import com.example.data.model.AnnouncementTargetType
import com.example.data.model.ClassRoom
import com.example.data.model.DailyQuiz
import com.example.data.model.OpticalClassEvaluationReport
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalQuestionDifficulty
import com.example.data.model.OpticalRemediationAnnouncementDraft
import com.example.data.model.OpticalRemediationBridgeHelper
import com.example.data.model.OpticalStudentEvaluation
import com.example.data.model.OpticalStudentScanResult
import com.example.data.model.Student
import com.example.data.repository.OpticalExamPersistenceHelper
import com.example.ui.components.BatchWhatsAppQueueDialog
import com.example.ui.components.BatchWhatsAppQueueItem
import com.example.util.AnnouncementIdentityHelper
import com.example.util.DailyQuizAnalyticsHelper
import com.example.util.DirectWhatsAppHelper
import com.example.util.OpticalReportPdfGenerator
import com.example.util.OpticalSheetPdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun OpticalEvaluationTab(
    classRoom: ClassRoom,
    exam: OpticalExamDefinition,
    results: List<OpticalStudentScanResult>,
    students: List<Student> = emptyList(),
    onEditResult: (OpticalStudentScanResult) -> Unit,
    onDeleteResult: (OpticalStudentScanResult) -> Unit,
    onExamUpdated: (OpticalExamDefinition) -> Unit = {},
    onPublishAnnouncement: (Announcement) -> Unit = {},
    onSendToDailyQuiz: (DailyQuiz) -> Unit = {},
    onUpdateParentPhone: (String, String?, String, String?) -> Unit = { _, _, _, _ -> },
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
    var showBatchWhatsAppQueue by remember { mutableStateOf(false) }
    var inAppPreviewCandidateKey by remember { mutableStateOf<String?>(null) }
    var remediationAnnouncementDraft by remember(exam.id) { mutableStateOf<OpticalRemediationAnnouncementDraft?>(null) }

    val availableSections = remember(results) {
        val secs = results.map { it.gradeSectionLabel.trim().ifBlank { "Sınıf" } }.distinct().sorted()
        if (secs.size > 1) listOf("TÜMÜ") + secs else emptyList()
    }
    val report = remember(exam, results, selectedSection) {
        OpticalExamAnalyticsEngine.evaluateClass(exam, results, selectedSection)
    }

    fun resolveStudentForEvaluation(eval: OpticalStudentEvaluation): Student? {
        val sid = eval.result.studentId.trim()
        val sNo = eval.result.studentNumber.trim()
        val sName = eval.result.studentName.trim()
        return students.firstOrNull { sid.isNotBlank() && it.id == sid }
            ?: students.firstOrNull { sNo.isNotBlank() && it.studentNumber.trim() == sNo }
            ?: students.firstOrNull { sName.isNotBlank() && it.fullName.equals(sName, ignoreCase = true) }
    }

    fun sendSingleStudentPdfViaWhatsApp(eval: OpticalStudentEvaluation, phone: String) {
        if (isExportingPdf) return
        isExportingPdf = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    OpticalReportPdfGenerator.exportIndividualReportCardsPdf(
                        context,
                        classRoom,
                        report,
                        listOf(eval),
                        true
                    )
                }.getOrNull()
            }
            isExportingPdf = false
            if (res == null) {
                Toast.makeText(context, "Karne PDF'i oluşturulamadı.", Toast.LENGTH_SHORT).show()
            } else {
                val caption = "Sayın Velimiz, ${eval.result.studentName} — ${exam.title} sınav analiz karnesi ektedir."
                DirectWhatsAppHelper.sendPdfToWhatsApp(
                    context = context,
                    phone = phone,
                    pdfUri = res.uri,
                    caption = caption
                )
            }
        }
    }

    fun sendSingleStudentPdfViaGmail(eval: OpticalStudentEvaluation, recipientEmails: List<String>) {
        if (isExportingPdf || recipientEmails.isEmpty()) return
        isExportingPdf = true
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    OpticalReportPdfGenerator.exportIndividualReportCardsPdf(
                        context,
                        classRoom,
                        report,
                        listOf(eval),
                        true
                    )
                }.getOrNull()
            }
            isExportingPdf = false
            if (res == null) {
                Toast.makeText(context, "Karne PDF'i oluşturulamadı.", Toast.LENGTH_SHORT).show()
            } else {
                val subject = "${exam.title} — ${eval.result.studentName} Sınav Analiz Karnesi"
                val summary = DirectWhatsAppHelper.buildOpticalStudentSummaryText(classRoom, report, eval)
                val ok = DirectWhatsAppHelper.sendEmailWithOptionalPdf(
                    context = context,
                    recipientEmails = recipientEmails,
                    subject = subject,
                    body = summary,
                    pdfUri = res.uri
                )
                if (!ok) {
                    Toast.makeText(context, "Gmail uygulaması açılamadı.", Toast.LENGTH_SHORT).show()
                }
            }
        }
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
                        text = "Henüz okunan form yok",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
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
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Form Tara", fontWeight = FontWeight.Bold)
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

        // 1. Sade Yönetici Özeti + Başarı Dağılımı + Tek Satır Aksiyon Çubuğu
        item(key = "eval_summary_card") {
            val avgScoreColor = when {
                report.avgScore100 >= 85.0 -> emerald
                report.avgScore100 >= 70.0 -> blue
                report.avgScore100 >= 50.0 -> amber
                else -> crimson
            }
            val primaryAccent = if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = surfaceColor,
                border = BorderStroke(1.dp, borderColor),
                shadowElevation = if (isDarkTheme) 0.dp else 1.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Üst Metrik Satırı: Büyük Ort. Puan + 3 Temiz İstatistik
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = OpticalExamAnalyticsEngine.formatDecimalTr(report.avgScore100, 1),
                                color = avgScoreColor,
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Black,
                                lineHeight = 30.sp
                            )
                            Text(
                                text = if (selectedSection == "TÜMÜ") "Ort. Puan" else "Şube $selectedSection • Ort.",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${report.participantCount}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Katılım",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(24.dp)
                                    .background(borderColor)
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = OpticalExamAnalyticsEngine.formatDecimalTr(report.avgNet, 1),
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = emerald
                                )
                                Text(
                                    text = "Ort. Net",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(24.dp)
                                    .background(borderColor)
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${report.lowestScore100.toInt()}–${report.highestScore100.toInt()}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Aralık",
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Minimal Başarı Dağılım Çubuğu
                    OpticalScoreDistributionBar(
                        scoreBuckets = report.scoreBuckets,
                        totalParticipants = report.participantCount,
                        isDark = isDarkTheme
                    )

                    HorizontalDivider(color = borderColor.copy(alpha = 0.65f))

                    // Tek Satır Rapor & Veli Yayın Aksiyonları
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = { exportClassPdf(shareOnly = false) },
                            enabled = !isExportingPdf,
                            shape = RoundedCornerShape(11.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primaryAccent,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("optical_export_class_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "Genel Rapor PDF", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Genel PDF",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { exportIndividualPdf(report.evaluations, shareOnly = false) },
                            enabled = !isExportingPdf,
                            shape = RoundedCornerShape(11.dp),
                            border = BorderStroke(1.dp, borderColor),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("optical_export_all_cards_pdf_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = "Tüm Karneler PDF", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Karneler",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val publishedDelta = results.size - (exam.publishedClassStats?.participantCount ?: results.size)
                        if (exam.isPublishedToParents) {
                            val hasNewStudents = publishedDelta > 0
                            Button(
                                onClick = { showPublishConfirmDialog = true },
                                enabled = !isPublishing && results.isNotEmpty(),
                                shape = RoundedCornerShape(11.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (hasNewStudents) {
                                        amber.copy(alpha = if (isDarkTheme) 0.24f else 0.16f)
                                    } else {
                                        emerald.copy(alpha = if (isDarkTheme) 0.22f else 0.14f)
                                    },
                                    contentColor = if (hasNewStudents) amber else emerald
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(0.95f)
                                    .heightIn(min = 48.dp)
                                    .testTag("optical_republish_parents_button")
                            ) {
                                if (isPublishing) {
                                    CircularProgressIndicator(
                                        color = if (hasNewStudents) amber else emerald,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(15.dp)
                                    )
                                } else {
                                    Icon(Icons.Default.CloudDone, contentDescription = "Sonuçları Güncelle", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (hasNewStudents) "Güncelle +$publishedDelta" else "Yayında",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            OpticalCompactIconAction(
                                icon = Icons.Default.VisibilityOff,
                                contentDescription = "Yayından Kaldır",
                                onClick = { if (!isPublishing) showUnpublishConfirmDialog = true },
                                tint = rose,
                                containerColor = rose.copy(alpha = if (isDarkTheme) 0.16f else 0.09f),
                                borderColor = rose.copy(alpha = 0.35f),
                                modifier = Modifier.testTag("optical_unpublish_parents_button")
                            )
                        } else if (exam.isTestPreviewActive) {
                            Button(
                                onClick = { showPublishConfirmDialog = true },
                                enabled = !isPublishing && results.isNotEmpty(),
                                shape = RoundedCornerShape(11.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = amber.copy(alpha = if (isDarkTheme) 0.24f else 0.16f),
                                    contentColor = amber
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(0.95f)
                                    .heightIn(min = 48.dp)
                                    .testTag("optical_test_preview_parents_button")
                            ) {
                                if (isPublishing) {
                                    CircularProgressIndicator(
                                        color = amber,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(15.dp)
                                    )
                                } else {
                                    Icon(Icons.Default.CloudUpload, contentDescription = "Önizle ve Yayınla", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Test (${exam.previewStudentIds.size})",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            OpticalCompactIconAction(
                                icon = Icons.Default.VisibilityOff,
                                contentDescription = "Test Yayınını Kapat",
                                onClick = { if (!isPublishing) showUnpublishConfirmDialog = true },
                                tint = rose,
                                containerColor = rose.copy(alpha = if (isDarkTheme) 0.16f else 0.09f),
                                borderColor = rose.copy(alpha = 0.35f),
                                modifier = Modifier.testTag("optical_unpublish_parents_button")
                            )
                        } else {
                            Button(
                                onClick = { showPublishConfirmDialog = true },
                                enabled = !isPublishing && results.isNotEmpty(),
                                shape = RoundedCornerShape(11.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = emerald,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(0.95f)
                                    .heightIn(min = 48.dp)
                                    .testTag("optical_publish_parents_button")
                            ) {
                                if (isPublishing) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(15.dp)
                                    )
                                } else {
                                    Icon(Icons.Default.CloudUpload, contentDescription = "Önizle ve Yayınla", modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Yayınla",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Sıfır Kota — Doğrudan Veli WhatsApp & Gmail Sıralı PDF / Özet Gönderim Çubuğu
                    if (report.evaluations.isNotEmpty()) {
                        val readyPhoneCount = remember(report.evaluations, students) {
                            report.evaluations.count { ev ->
                                val st = resolveStudentForEvaluation(ev)
                                st != null && DirectWhatsAppHelper.resolveParentContacts(st).isNotEmpty()
                            }
                        }
                        val readyEmailCount = remember(report.evaluations, students) {
                            report.evaluations.count { ev ->
                                val st = resolveStudentForEvaluation(ev)
                                st != null && DirectWhatsAppHelper.resolveParentEmailContacts(st).isNotEmpty()
                            }
                        }
                        Surface(
                            onClick = { showBatchWhatsAppQueue = true },
                            shape = RoundedCornerShape(12.dp),
                            color = emerald.copy(alpha = if (isDarkTheme) 0.18f else 0.10f),
                            border = BorderStroke(1.dp, emerald.copy(alpha = 0.42f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("optical_batch_whatsapp_queue_button")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "WhatsApp ve Gmail Sıralı Gönderim",
                                        tint = emerald,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Veliye Sıralı Gönder (WhatsApp & Gmail)",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = emerald,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Her öğrencinin analiz PDF'i veya özeti • 0 Firestore kotası",
                                            fontSize = 10.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = emerald
                                ) {
                                    Text(
                                        text = if (readyPhoneCount > 0) {
                                            "$readyPhoneCount Tel • $readyEmailCount Mail"
                                        } else {
                                            "$readyEmailCount/${report.evaluations.size} Mail"
                                        },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. 4 Analiz Görünüm Sekmesi (Kompakt Yatay Segmented Bar)
        item(key = "eval_view_tabs") {
            Surface(
                shape = RoundedCornerShape(13.dp),
                color = OpticalDesignTokens.subtleFill(isDarkTheme),
                border = BorderStroke(1.dp, borderColor.copy(alpha = 0.8f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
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
                            Row(
                                modifier = Modifier.padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = lbl,
                                    tint = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = lbl,
                                    color = if (sel) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.sp,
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
                                        text = "Genel",
                                        color = if (allSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.Bold,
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
                                            fontWeight = FontWeight.Bold,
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
                        var menuExpanded by remember(ev.result.id) { mutableStateOf(false) }

                        Surface(
                            onClick = { detailResultId = ev.result.id },
                            color = surfaceColor,
                            shape = RoundedCornerShape(15.dp),
                            border = BorderStroke(1.dp, borderColor),
                            shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
                            modifier = Modifier.testTag("optical_eval_student_${ev.result.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 64.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.5.dp)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                                        .background(scoreColor)
                                )
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 10.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(rankBg.copy(alpha = if (ev.classRank <= 3) 0.22f else 0.13f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${ev.classRank}",
                                            color = rankBg,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = ev.result.studentName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildAnnotatedString {
                                                append("${ev.result.studentNumber.ifBlank { "-" }} • ${ev.result.gradeSectionLabel} • ${ev.result.booklet}  ")
                                                withStyle(SpanStyle(color = emerald, fontWeight = FontWeight.Bold)) {
                                                    append("${ev.totalCorrect}D")
                                                }
                                                append(" ")
                                                withStyle(SpanStyle(color = crimson, fontWeight = FontWeight.Bold)) {
                                                    append("${ev.totalWrong}Y")
                                                }
                                                if (ev.totalBlank > 0) {
                                                    append(" ")
                                                    withStyle(SpanStyle(color = slate, fontWeight = FontWeight.Medium)) {
                                                        append("${ev.totalBlank}B")
                                                    }
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = OpticalExamAnalyticsEngine.formatDecimalTr(ev.score100, 1),
                                            color = scoreColor,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 16.5.sp
                                        )
                                        Text(
                                            text = "${OpticalExamAnalyticsEngine.formatDecimalTr(ev.totalNet, 1)} net",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Box {
                                        IconButton(
                                            onClick = { menuExpanded = true },
                                            modifier = Modifier.testTag("optical_eval_menu_${ev.result.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.MoreVert,
                                                contentDescription = "Öğrenci Seçenekleri",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = menuExpanded,
                                            onDismissRequest = { menuExpanded = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Karneyi Gör") },
                                                leadingIcon = {
                                                    Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    detailResultId = ev.result.id
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Düzenle") },
                                                leadingIcon = {
                                                    Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    onEditResult(ev.result)
                                                },
                                                modifier = Modifier.testTag("optical_eval_edit_${ev.result.id}")
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Sil", color = MaterialTheme.colorScheme.error) },
                                                leadingIcon = {
                                                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    onDeleteResult(ev.result)
                                                },
                                                modifier = Modifier.testTag("optical_eval_delete_${ev.result.id}")
                                            )
                                        }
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
                            shape = RoundedCornerShape(15.dp),
                            border = BorderStroke(1.dp, borderColor),
                            shadowElevation = if (isDarkTheme) 0.dp else 1.dp
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = activeRankingSubject.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${activeRankingSubject.questionCount} soru • Maks ${OpticalExamAnalyticsEngine.formatDecimalTr(highestSubjNet, 1)} net • Üstü $aboveOrAtAvgCount" +
                                            if (belowAvgCount > 0) " • Destek $belowAvgCount" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (subjSummary != null) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    OpticalStatusPill(
                                        text = "%${OpticalExamAnalyticsEngine.formatDecimalTr(subjSummary.successPercent, 1)}",
                                        accent = if (subjSummary.successPercent >= 70.0) emerald else if (subjSummary.successPercent >= 50.0) amber else crimson,
                                        filled = true
                                    )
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
                            else -> "0%"
                        }
                        val diffColor = when {
                            entry.diffFromClassAvgPercent >= 0.1 -> emerald
                            entry.diffFromClassAvgPercent <= -0.1 -> crimson
                            else -> slate
                        }
                        var menuExpanded by remember(activeRankingSubject.id, ev.result.id) { mutableStateOf(false) }

                        Surface(
                            onClick = { detailResultId = ev.result.id },
                            color = surfaceColor,
                            shape = RoundedCornerShape(15.dp),
                            border = BorderStroke(1.dp, borderColor),
                            shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
                            modifier = Modifier.testTag("optical_eval_subject_student_${activeRankingSubject.id}_${ev.result.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 64.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.5.dp)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                                        .background(pctColor)
                                )
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 10.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(rankBg.copy(alpha = if (entry.subjectRank <= 3) 0.22f else 0.13f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${entry.subjectRank}",
                                            color = rankBg,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 13.sp
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = ev.result.studentName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = buildAnnotatedString {
                                                append("${ev.result.studentNumber.ifBlank { "-" }} • #${ev.classRank}  ")
                                                withStyle(SpanStyle(color = emerald, fontWeight = FontWeight.Bold)) {
                                                    append("${ss.correct}D")
                                                }
                                                append(" ")
                                                withStyle(SpanStyle(color = crimson, fontWeight = FontWeight.Bold)) {
                                                    append("${ss.wrong}Y")
                                                }
                                                if (ss.blank > 0) {
                                                    append(" ")
                                                    withStyle(SpanStyle(color = slate, fontWeight = FontWeight.Medium)) {
                                                        append("${ss.blank}B")
                                                    }
                                                }
                                                append(" · ")
                                                withStyle(SpanStyle(color = diffColor, fontWeight = FontWeight.Bold)) {
                                                    append(diffLabel)
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "%${OpticalExamAnalyticsEngine.formatDecimalTr(ss.scorePercent, 1)}",
                                            color = pctColor,
                                            fontWeight = FontWeight.Black,
                                            fontSize = 16.sp
                                        )
                                        Text(
                                            text = "${OpticalExamAnalyticsEngine.formatDecimalTr(ss.net, 1)}/${ss.questionCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    Box {
                                        IconButton(
                                            onClick = { menuExpanded = true },
                                            modifier = Modifier.testTag("optical_eval_menu_${ev.result.id}")
                                        ) {
                                            Icon(
                                                Icons.Default.MoreVert,
                                                contentDescription = "Öğrenci Seçenekleri",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = menuExpanded,
                                            onDismissRequest = { menuExpanded = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Karneyi Gör") },
                                                leadingIcon = {
                                                    Icon(Icons.Default.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    detailResultId = ev.result.id
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Düzenle") },
                                                leadingIcon = {
                                                    Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    onEditResult(ev.result)
                                                },
                                                modifier = Modifier.testTag("optical_eval_edit_${ev.result.id}")
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Sil", color = MaterialTheme.colorScheme.error) },
                                                leadingIcon = {
                                                    Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    onDeleteResult(ev.result)
                                                },
                                                modifier = Modifier.testTag("optical_eval_delete_${ev.result.id}")
                                            )
                                        }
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
                                    text = "${ss.questionCount} soru",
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
                                        val sLabel = if (exam.isContinuousMiniExam && exam.subjects.size > 1) {
                                            "${s.name} (${exam.subjectQuestionRangeLabel(s.id)})"
                                        } else {
                                            "${s.name} (${s.questionCount})"
                                        }
                                        Text(
                                            text = sLabel,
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

                if (report.itemAnalyses.any { it.totalResponses > 0 }) {
                    item(key = "optical_remediation_bridge_card") {
                        val topHardestForQuiz = remember(report) {
                            OpticalRemediationBridgeHelper.selectHardestQuestionsForRemediation(
                                report = report,
                                maxPerSubject = 2,
                                maxTotal = 3,
                                difficultyThresholdPct = 70.0
                            )
                        }
                        OpticalStudioCard(
                            isDark = isDarkTheme,
                            modifier = Modifier.testTag("optical_remediation_bridge_card")
                        ) {
                            OpticalSectionHeader(
                                title = "Telafi & Tekrar Köprüsü",
                                subtitle = "Zorlanılan soruları tek dokunuşla veliye ödev duyurusu veya kitapçık fotoğraflı Günün Sorusu yapın",
                                icon = Icons.Default.AutoAwesome,
                                iconTint = if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val draft = OpticalRemediationBridgeHelper.buildRemediationAnnouncementDraft(
                                            exam = exam,
                                            report = report
                                        )
                                        if (draft == null) {
                                            Toast.makeText(context, "Duyuru için yeterli soru verisi bulunamadı.", Toast.LENGTH_SHORT).show()
                                        } else {
                                            remediationAnnouncementDraft = draft
                                        }
                                    },
                                    shape = RoundedCornerShape(11.dp),
                                    border = BorderStroke(1.dp, borderColor),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_optical_remediation_announcement")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Campaign,
                                        contentDescription = "Tekrar Ödevi Duyurusu",
                                        tint = amber,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Tekrar Duyurusu",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Button(
                                    onClick = {
                                        val draft = OpticalRemediationBridgeHelper.buildDailyQuizDraftFromOpticalQuestions(
                                            classId = classRoom.id,
                                            teacherName = classRoom.teacherName,
                                            exam = exam,
                                            selectedItems = topHardestForQuiz,
                                            publishDateKey = DailyQuizAnalyticsHelper.todayDateKey()
                                        )
                                        if (draft == null) {
                                            Toast.makeText(context, "Aktarılacak soru bulunamadı.", Toast.LENGTH_SHORT).show()
                                        } else {
                                            onSendToDailyQuiz(draft)
                                        }
                                    },
                                    enabled = topHardestForQuiz.isNotEmpty(),
                                    shape = RoundedCornerShape(11.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy,
                                        contentColor = if (isDarkTheme) Color(0xFF042F2E) else Color.White
                                    ),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .weight(1.1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_optical_hardest_to_daily_quiz")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CameraAlt,
                                        contentDescription = "En Zor Soruları Günün Sorusu Yap",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "En Zor ${topHardestForQuiz.size} → Günün Sorusu",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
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

                            OutlinedButton(
                                onClick = {
                                    val draft = OpticalRemediationBridgeHelper.buildDailyQuizDraftFromOpticalQuestions(
                                        classId = classRoom.id,
                                        teacherName = classRoom.teacherName,
                                        exam = exam,
                                        selectedItems = listOf(q),
                                        publishDateKey = DailyQuizAnalyticsHelper.todayDateKey()
                                    )
                                    if (draft != null) {
                                        onSendToDailyQuiz(draft)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, borderColor),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_optical_q_to_daily_quiz_${q.subjectId}_${q.questionNumber}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = "Günün Sorusu Yap",
                                    tint = if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Kitapçıktan Fotoğrafla Günün Sorusu Yap",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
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
        val matchedStudent = resolveStudentForEvaluation(eval)
        StudentOpticalReportCardDialog(
            report = report,
            eval = eval,
            matchedStudent = matchedStudent,
            isDarkTheme = isDarkTheme,
            onDismiss = { detailResultId = null },
            onExportPdf = { shareOnly -> exportIndividualPdf(listOf(eval), shareOnly) },
            onSendWhatsAppPdf = { phone -> sendSingleStudentPdfViaWhatsApp(eval, phone) },
            onSendWhatsAppText = { phone ->
                val summary = DirectWhatsAppHelper.buildOpticalStudentSummaryText(classRoom, report, eval)
                val ok = DirectWhatsAppHelper.sendTextToWhatsApp(context, phone, summary)
                if (!ok) {
                    Toast.makeText(context, "WhatsApp açılamadı.", Toast.LENGTH_SHORT).show()
                }
            },
            onSendGmailPdf = { emails -> sendSingleStudentPdfViaGmail(eval, emails) },
            onSaveParentPhone = if (matchedStudent != null) {
                { targetEmail, rawPhone, rel ->
                    onUpdateParentPhone(matchedStudent.id, targetEmail, rawPhone, rel ?: "Veli")
                }
            } else null,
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

    if (showBatchWhatsAppQueue && report.evaluations.isNotEmpty()) {
        val queueItems = remember(report.evaluations, students, exam.id, classRoom) {
            report.evaluations.map { eval ->
                val st = resolveStudentForEvaluation(eval)
                val contacts = st?.let { DirectWhatsAppHelper.resolveParentContacts(it) } ?: emptyList()
                val emailContacts = st?.let { DirectWhatsAppHelper.resolveParentEmailContacts(it) } ?: emptyList()
                val scoreText = OpticalExamAnalyticsEngine.formatDecimalTr(eval.score100, 1)
                val netText = OpticalExamAnalyticsEngine.formatDecimalTr(eval.totalNet, 1)
                BatchWhatsAppQueueItem(
                    id = eval.result.id,
                    studentId = st?.id ?: eval.result.studentId,
                    studentNumber = eval.result.studentNumber,
                    studentName = eval.result.studentName,
                    subtitle = "Puan: $scoreText • ${eval.totalCorrect}D ${eval.totalWrong}Y ${eval.totalBlank}B • Net: $netText • #${eval.classRank}",
                    contacts = contacts,
                    emailContacts = emailContacts,
                    emailSubject = "${exam.title} — ${eval.result.studentName} Sınav Analiz Karnesi",
                    defaultTextMessage = DirectWhatsAppHelper.buildOpticalStudentSummaryText(classRoom, report, eval),
                    pdfCaption = "Sayın Velimiz, ${eval.result.studentName} — ${exam.title} sınav analiz karnesi ektedir.",
                    studentRef = st
                )
            }
        }
        BatchWhatsAppQueueDialog(
            title = "Sınav Karnesi Sıralı Gönderim",
            subtitle = "${exam.title} • WhatsApp & Gmail (0 Kota)",
            classRoom = classRoom,
            items = queueItems,
            isDarkTheme = isDarkTheme,
            pdfActionLabel = "WA PDF",
            gmailActionLabel = "Gmail PDF",
            textActionLabel = "WA Özet",
            supportsPdf = true,
            allowCustomMessageTemplate = false,
            onGeneratePdfUri = { item ->
                val targetEval = report.evaluations.firstOrNull { it.result.id == item.id }
                    ?: error("Öğrenci değerlendirmesi bulunamadı")
                OpticalReportPdfGenerator.exportIndividualReportCardsPdf(
                    context,
                    classRoom,
                    report,
                    listOf(targetEval),
                    true
                ).uri
            },
            onSaveParentPhone = { studentId, email, rawPhone, rel ->
                if (studentId.isNotBlank()) {
                    onUpdateParentPhone(studentId, email, rawPhone, rel)
                }
            },
            onDismiss = { showBatchWhatsAppQueue = false }
        )
    }

    if (showPublishConfirmDialog) {
        val isUpdate = exam.isPublishedToParents
        OpticalPreviewAndPublishDialog(
            exam = exam,
            results = results,
            students = students,
            isDarkTheme = isDarkTheme,
            isPublishing = isPublishing,
            onDismiss = { if (!isPublishing) showPublishConfirmDialog = false },
            onOpenInAppPreview = { candidate ->
                showPublishConfirmDialog = false
                inAppPreviewCandidateKey = candidate.key
            },
            onPublishSelectedTestStudents = { selectedIds, resolvedResults ->
                showPublishConfirmDialog = false
                isPublishing = true
                scope.launch {
                    val res = OpticalExamPersistenceHelper.publishExamToParents(
                        context = context,
                        classId = classRoom.id,
                        exam = exam,
                        results = resolvedResults,
                        notifyParents = false,
                        previewStudentIds = selectedIds
                    )
                    isPublishing = false
                    res.onSuccess { updated ->
                        onExamUpdated(updated)
                        Toast.makeText(
                            context,
                            "Sessiz test yayını açıldı! Yalnızca seçili ${selectedIds.size} öğrenci velisi Veli > Sınavlar sekmesinde görebilir.",
                            Toast.LENGTH_LONG
                        ).show()
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            "Test yayını başlatılamadı: ${err.message ?: "Bağlantı hatası"}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            },
            onPublishFullClass = { notifyParents ->
                showPublishConfirmDialog = false
                isPublishing = true
                scope.launch {
                    val res = OpticalExamPersistenceHelper.publishExamToParents(
                        context = context,
                        classId = classRoom.id,
                        exam = exam,
                        results = results,
                        notifyParents = notifyParents,
                        previewStudentIds = emptyList()
                    )
                    isPublishing = false
                    res.onSuccess { updated ->
                        onExamUpdated(updated)
                        Toast.makeText(
                            context,
                            if (isUpdate) {
                                "Veli sınav sonuçları güncellendi (${results.size} öğrenci)!"
                            } else {
                                "Sınav tüm sınıf velilerine yayınlandı (${results.size} öğrenci)!"
                            },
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
            onUnpublish = {
                showPublishConfirmDialog = false
                showUnpublishConfirmDialog = true
            }
        )
    }

    inAppPreviewCandidateKey?.let { initialKey ->
        val candidates = remember(exam, results, students) {
            buildPublishCandidates(exam, results, students)
        }
        OpticalParentPreviewDialog(
            classRoom = classRoom,
            exam = exam,
            results = results,
            candidates = candidates,
            initialCandidateKey = initialKey,
            isDarkTheme = isDarkTheme,
            onDismiss = { inAppPreviewCandidateKey = null }
        )
    }

    if (showUnpublishConfirmDialog) {
        val isTestMode = exam.isTestPreviewActive
        OpticalGradientConfirmDialog(
            title = if (isTestMode) "Test Yayınını Kapat" else "Yayından Kaldır",
            subtitle = exam.title,
            message = if (isTestMode) {
                "Seçili test öğrencilerinin veli önizleme erişimi kapatılacak; okunan kağıtlar ve öğretmen analiziniz korunur."
            } else {
                "Sınav veli portalından gizlenecek; okunan kağıtlar ve öğretmen analiziniz korunur."
            },
            icon = Icons.Default.VisibilityOff,
            gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
            confirmText = if (isTestMode) "Testi Kapat" else "Yayından Kaldır",
            isDarkTheme = isDarkTheme,
            confirmEnabled = !isPublishing,
            cancelEnabled = !isPublishing,
            onDismiss = { if (!isPublishing) showUnpublishConfirmDialog = false },
            onConfirm = {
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
                        Toast.makeText(
                            context,
                            if (isTestMode) "Test önizleme yayını kapatıldı." else "Sınav veli görünümünden kaldırıldı.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }.onFailure { err ->
                        Toast.makeText(
                            context,
                            "Kaldırılamadı: ${err.message ?: "Bağlantı hatası"}",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        )
    }

    remediationAnnouncementDraft?.let { draft ->
        OpticalRemediationAnnouncementDialog(
            draft = draft,
            isDarkTheme = isDarkTheme,
            onDismiss = { remediationAnnouncementDraft = null },
            onPublish = { finalTitle, finalContent ->
                val allParentNames = AnnouncementIdentityHelper.formatExpectedRecipientsForAnnouncement(
                    targetType = AnnouncementTargetType.ALL_CLASS,
                    targetStudentIds = emptyList(),
                    allStudents = students
                )
                val now = System.currentTimeMillis()
                val ann = Announcement(
                    id = UUID.randomUUID().toString(),
                    classId = classRoom.id,
                    title = finalTitle.trim(),
                    content = finalContent.trim(),
                    targetType = AnnouncementTargetType.ALL_CLASS,
                    targetStudentIds = emptyList(),
                    targetStudentNames = emptyList(),
                    poll = null,
                    createdAt = now,
                    updatedAt = now,
                    isEdited = false,
                    deliveredToParentNames = allParentNames,
                    readReceipts = emptyMap()
                )
                onPublishAnnouncement(ann)
                remediationAnnouncementDraft = null
                Toast.makeText(context, "Tekrar ödevi duyurusu tüm sınıfa yayınlandı!", Toast.LENGTH_LONG).show()
            }
        )
    }
}

@Composable
private fun OpticalRemediationAnnouncementDialog(
    draft: OpticalRemediationAnnouncementDraft,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onPublish: (title: String, content: String) -> Unit
) {
    var title by remember(draft) { mutableStateOf(draft.title) }
    var content by remember(draft) { mutableStateOf(draft.body) }
    val surfaceColor = OpticalDesignTokens.cardSurface(isDarkTheme)
    val borderColor = OpticalDesignTokens.cardBorder(isDarkTheme)
    val primaryAccent = if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy
    val primaryContentColor = if (isDarkTheme) Color(0xFF042F2E) else Color.White

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = surfaceColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 560.dp)
                .testTag("optical_remediation_announcement_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = "Tekrar Ödevi Duyurusu",
                    subtitle = "${draft.highlightedQuestionCount} zorlanılan soru • Tüm sınıf velilerine",
                    icon = Icons.Default.Campaign,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismiss
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Metni göndermeden önce dilediğiniz gibi düzenleyebilirsiniz. Veliler kitapçıktaki bu soru numaralarını çocuklarıyla evde tekrar edecektir.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Duyuru Başlığı") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_remediation_announcement_title")
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { next -> content = next },
                        label = { Text("Duyuru İçeriği") },
                        minLines = 7,
                        maxLines = 14,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_remediation_announcement_content")
                    )
                }
                HorizontalDivider(color = borderColor)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier
                            .weight(0.85f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_cancel_remediation_announcement")
                    ) {
                        Text("Vazgeç", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { onPublish(title, content) },
                        enabled = title.isNotBlank() && content.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = primaryAccent,
                            contentColor = primaryContentColor
                        ),
                        modifier = Modifier
                            .weight(1.35f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_publish_remediation_announcement")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Campaign,
                            contentDescription = "Duyuruyu Yayınla",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tüm Sınıfa Yayınla", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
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
    matchedStudent: Student? = null,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onExportPdf: (shareOnly: Boolean) -> Unit,
    onSendWhatsAppPdf: ((phone: String) -> Unit)? = null,
    onSendWhatsAppText: ((phone: String) -> Unit)? = null,
    onSendGmailPdf: ((recipientEmails: List<String>) -> Unit)? = null,
    onSaveParentPhone: ((targetParentEmail: String?, rawPhone: String, relationship: String?) -> Unit)? = null,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val emerald = OpticalDesignTokens.Emerald
    val crimson = OpticalDesignTokens.Crimson
    val blue = OpticalDesignTokens.Blue
    val amber = OpticalDesignTokens.Amber
    val slate = OpticalDesignTokens.Slate
    val parentContacts = remember(matchedStudent) {
        matchedStudent?.let { DirectWhatsAppHelper.resolveParentContacts(it) } ?: emptyList()
    }
    val parentEmailContacts = remember(matchedStudent) {
        matchedStudent?.let { DirectWhatsAppHelper.resolveParentEmailContacts(it) } ?: emptyList()
    }
    var selectedContactIndex by remember(eval.result.id, parentContacts.size) { mutableIntStateOf(0) }
    var showQuickPhoneInput by remember(eval.result.id) { mutableStateOf(false) }
    var quickPhoneDraft by remember(eval.result.id) { mutableStateOf(TextFieldValue("")) }
    var quickPhoneRel by remember(eval.result.id) { mutableStateOf("Veli") }
    var quickPhoneTargetEmail by remember(eval.result.id) { mutableStateOf<String?>(null) }
    var confirmQuickDelete by remember(eval.result.id, selectedContactIndex) { mutableStateOf(false) }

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
                                        val subjHeader = if (report.exam.isContinuousMiniExam && report.exam.subjects.size > 1) {
                                            "${ss.subjectName} (${report.exam.subjectQuestionRangeLabel(ss.subjectId)})"
                                        } else {
                                            ss.subjectName
                                        }
                                        Text(subjHeader, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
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
                                                    Text("${report.exam.displayQuestionNumber(ss.subjectId, i)}", fontSize = 9.sp, color = slate, fontWeight = FontWeight.Bold)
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

                    // Doğrudan Veli WhatsApp Gönderim Kartı (0 Firestore Kotası)
                    if (onSendWhatsAppPdf != null && onSendWhatsAppText != null) {
                        val activeContact = parentContacts.getOrNull(selectedContactIndex.coerceIn(0, (parentContacts.size - 1).coerceAtLeast(0)))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = emerald.copy(alpha = if (isDarkTheme) 0.16f else 0.08f),
                            border = BorderStroke(1.dp, emerald.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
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
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Phone,
                                            contentDescription = null,
                                            tint = emerald,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = if (activeContact != null) {
                                                "Veli WhatsApp İletişim"
                                            } else {
                                                "Veliye Doğrudan WhatsApp (0 Kota)"
                                            },
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = emerald,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (activeContact != null) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = emerald.copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, emerald.copy(alpha = 0.45f))
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = null,
                                                    tint = emerald,
                                                    modifier = Modifier.size(11.dp)
                                                )
                                                Text(
                                                    text = "Kaydedildi",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = emerald
                                                )
                                            }
                                        }
                                    } else if (onSaveParentPhone != null) {
                                        TextButton(
                                            onClick = {
                                                quickPhoneTargetEmail = null
                                                quickPhoneRel = "Veli"
                                                quickPhoneDraft = TextFieldValue("")
                                                showQuickPhoneInput = !showQuickPhoneInput
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text(
                                                text = if (showQuickPhoneInput) "Kapat" else "+ Numara Ekle",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = emerald
                                            )
                                        }
                                    }
                                }

                                if (parentContacts.size > 1) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        parentContacts.forEachIndexed { idx, c ->
                                            val isPicked = idx == selectedContactIndex
                                            Surface(
                                                onClick = {
                                                    selectedContactIndex = idx
                                                    showQuickPhoneInput = false
                                                    confirmQuickDelete = false
                                                },
                                                shape = RoundedCornerShape(9.dp),
                                                color = if (isPicked) emerald.copy(alpha = 0.22f) else OpticalDesignTokens.cardSurface(isDarkTheme),
                                                border = BorderStroke(1.dp, if (isPicked) emerald else OpticalDesignTokens.cardBorder(isDarkTheme)),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                                                    Text(
                                                        text = c.label,
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                if (activeContact != null && !showQuickPhoneInput) {
                                    Surface(
                                        shape = RoundedCornerShape(11.dp),
                                        color = OpticalDesignTokens.cardSurface(isDarkTheme),
                                        border = BorderStroke(1.dp, emerald.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${activeContact.relationship}  ${activeContact.displayPhone}",
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (onSaveParentPhone != null) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(
                                                        onClick = {
                                                            confirmQuickDelete = false
                                                            quickPhoneTargetEmail = activeContact.email
                                                            quickPhoneRel = activeContact.relationship
                                                            val formattedQuick = DirectWhatsAppHelper.formatPhoneInputLive(activeContact.displayPhone)
                                                            quickPhoneDraft = TextFieldValue(formattedQuick, TextRange(formattedQuick.length))
                                                            showQuickPhoneInput = true
                                                        }
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Edit,
                                                            contentDescription = "Numarayı düzenle",
                                                            tint = emerald,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { confirmQuickDelete = !confirmQuickDelete }
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Delete,
                                                            contentDescription = "Numarayı sil",
                                                            tint = Color(0xFFDC2626),
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (confirmQuickDelete && onSaveParentPhone != null) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Kayıtlı numara silinsin mi?",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(
                                                onClick = { confirmQuickDelete = false },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Vazgeç", fontSize = 11.sp)
                                            }
                                            Button(
                                                onClick = {
                                                    onSaveParentPhone(activeContact.email, "", activeContact.relationship)
                                                    confirmQuickDelete = false
                                                },
                                                shape = RoundedCornerShape(9.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626)),
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("Sil", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { onSendWhatsAppPdf(activeContact.rawPhone) },
                                            shape = RoundedCornerShape(11.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = emerald, contentColor = Color.White),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .weight(1.1f)
                                                .heightIn(min = 48.dp)
                                                .testTag("student_optical_whatsapp_pdf_button")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("WhatsApp PDF", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = { onSendWhatsAppText(activeContact.rawPhone) },
                                            shape = RoundedCornerShape(11.dp),
                                            border = BorderStroke(1.dp, emerald.copy(alpha = 0.65f)),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .weight(0.95f)
                                                .heightIn(min = 48.dp)
                                                .testTag("student_optical_whatsapp_text_button")
                                        ) {
                                            Text("Özet Metin", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = emerald, maxLines = 1)
                                        }
                                    }
                                } else if (showQuickPhoneInput && onSaveParentPhone != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = quickPhoneDraft,
                                            onValueChange = { incoming ->
                                                val (formatted, cursor) = DirectWhatsAppHelper.formatPhoneInputWithCursor(
                                                    previousFormatted = quickPhoneDraft.text,
                                                    newRaw = incoming.text,
                                                    newCursorIndex = incoming.selection.end
                                                )
                                                quickPhoneDraft = TextFieldValue(
                                                    text = formatted,
                                                    selection = TextRange(cursor.coerceIn(0, formatted.length))
                                                )
                                            },
                                            placeholder = { Text("0506 381 41 41", fontSize = 12.sp) },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                            modifier = Modifier.weight(1f)
                                        )
                                        Button(
                                            onClick = {
                                                val clean = DirectWhatsAppHelper.formatPhoneInputLive(quickPhoneDraft.text)
                                                if (!DirectWhatsAppHelper.isValidPhone(clean)) {
                                                    Toast.makeText(context, "Geçerli bir telefon numarası girin (ör. 0506 381 41 41).", Toast.LENGTH_SHORT).show()
                                                    return@Button
                                                }
                                                onSaveParentPhone(quickPhoneTargetEmail, clean, quickPhoneRel)
                                                quickPhoneDraft = TextFieldValue("")
                                                showQuickPhoneInput = false
                                            },
                                            shape = RoundedCornerShape(11.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = emerald),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Kaydet", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                        }
                                    }
                                    if (activeContact != null) {
                                        TextButton(
                                            onClick = { showQuickPhoneInput = false },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Vazgeç", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                } else {
                                    Text(
                                        text = "Kayıtlı veli telefonu yok. Numara eklerseniz WhatsApp'tan, ya da bağlı veli varsa aşağıdan Gmail PDF ile gönderebilirsiniz.",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (onSendGmailPdf != null && parentEmailContacts.isNotEmpty()) {
                                    Button(
                                        onClick = { onSendGmailPdf(parentEmailContacts.map { it.email }) },
                                        shape = RoundedCornerShape(11.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFFDC2626),
                                            contentColor = Color.White
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("student_optical_gmail_pdf_button")
                                    ) {
                                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (parentEmailContacts.size > 1) {
                                                "Gmail ile Analiz PDF Gönder (${parentEmailContacts.size} Veli)"
                                            } else {
                                                "Gmail ile Analiz PDF Gönder"
                                            },
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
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
