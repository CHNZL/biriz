package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.model.Book
import com.example.data.model.ClassRoom
import com.example.data.model.ReadingRecord
import com.example.data.model.Student
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.util.ExcelPdfHelper
import com.example.util.LibraryPdfReportsHelper
import com.example.util.ReadingPaceAnalysisHelper
import com.example.util.ReadingPaceAnalysisHelper.PaceAnomalyLevel

private enum class PaceSortMode(val label: String) {
    RISK_FIRST("Şüpheliler Üstte"),
    PEAK_DESC("En Yüksek Pik"),
    AVERAGE_DESC("Günlük Ortalama"),
    NUMBER_ASC("Okul No")
}

@Composable
fun ReadingPaceReportDialog(
    classRoom: ClassRoom,
    books: List<Book>,
    records: List<ReadingRecord>,
    students: List<Student>,
    isDarkTheme: Boolean,
    initialExpandedStudentId: String? = null,
    onApprovalsChanged: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    var suspiciousThreshold by remember {
        mutableIntStateOf(ReadingPaceAnalysisHelper.DEFAULT_SUSPICIOUS_PAGES_PER_DAY)
    }
    var sortMode by remember { mutableStateOf(PaceSortMode.RISK_FIRST) }
    var onlyFlagged by remember { mutableStateOf(false) }
    var expandedStudentId by remember(initialExpandedStudentId) {
        mutableStateOf(initialExpandedStudentId)
    }
    var showDayByDay by remember { mutableStateOf(false) }
    var approvedDayKeys by remember(classRoom.id) {
        mutableStateOf(ReadingPaceAnalysisHelper.getApprovedDayKeys(context, classRoom.id))
    }

    val summary = remember(students, records, books, suspiciousThreshold, approvedDayKeys) {
        ReadingPaceAnalysisHelper.analyzeClass(
            students = students,
            records = records,
            books = books,
            suspiciousThresholdPagesPerDay = suspiciousThreshold,
            approvedDayKeys = approvedDayKeys
        )
    }

    val displayedReports = remember(summary, sortMode, onlyFlagged) {
        val base = if (onlyFlagged) {
            summary.studentReports.filter {
                it.overallRisk == PaceAnomalyLevel.SUSPICIOUS || it.overallRisk == PaceAnomalyLevel.ELEVATED
            }
        } else {
            summary.studentReports
        }
        when (sortMode) {
            PaceSortMode.RISK_FIRST -> base
            PaceSortMode.PEAK_DESC -> base.sortedWith(
                compareByDescending<ReadingPaceAnalysisHelper.StudentReadingPaceReport> { it.peakDailyPages }
                    .thenByDescending { it.averageDailyPages }
            )
            PaceSortMode.AVERAGE_DESC -> base.sortedWith(
                compareByDescending<ReadingPaceAnalysisHelper.StudentReadingPaceReport> { it.averageDailyPages }
                    .thenByDescending { it.peakDailyPages }
            )
            PaceSortMode.NUMBER_ASC -> base.sortedWith(
                compareBy<ReadingPaceAnalysisHelper.StudentReadingPaceReport> {
                    it.student.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE
                }.thenBy { it.student.studentNumber.trim() }
            )
        }
    }

    val containerBg = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val cardBg = if (isDarkTheme) Color(0xFF1E293B) else Color.White
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val borderColor = if (isDarkTheme) Color(0xFF334155) else BirizBorder
    val brandAccent = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 640.dp)
                .fillMaxHeight(0.90f)
                .testTag("reading_pace_report_dialog"),
            shape = RoundedCornerShape(22.dp),
            color = containerBg,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Surface(
                    color = cardBg,
                    tonalElevation = 1.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = brandAccent.copy(alpha = 0.14f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Speed,
                                        contentDescription = "Okuma Hızları",
                                        tint = brandAccent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Okuma Hızları & Doğruluk",
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Çakışmalı günlük sayfa yükü • Sahte okuma denetimi",
                                    fontSize = 11.5.sp,
                                    color = secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Button(
                                onClick = {
                                    val uri = LibraryPdfReportsHelper.exportReadingSpeedAnalysisPdf(
                                        context = context,
                                        classRoom = classRoom,
                                        records = records,
                                        students = students,
                                        books = books,
                                        suspiciousThresholdPagesPerDay = suspiciousThreshold,
                                        onlyFlaggedStudents = onlyFlagged,
                                        approvedDayKeys = approvedDayKeys
                                    )
                                    ExcelPdfHelper.shareFile(
                                        context = context,
                                        uri = uri,
                                        mimeType = "application/pdf",
                                        chooserTitle = "Okuma Hızları ve Doğruluk Analizi"
                                    )
                                },
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("export_reading_pace_pdf_button"),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFDC2626),
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PictureAsPdf,
                                    contentDescription = "A4 PDF İndir",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "A4 PDF",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("close_reading_pace_dialog_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Kapat",
                                    tint = secondaryText
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // 3 KPI Kartı
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PaceKpiMiniCard(
                                label = "Sınıf Ort.",
                                value = "${ReadingPaceAnalysisHelper.formatPages(summary.classAverageDailyPages)} sf/g",
                                sub = "${summary.activeStudentsCount}/${summary.totalStudents} aktif",
                                accent = Color(0xFF0D9488),
                                isDark = isDarkTheme,
                                modifier = Modifier.weight(1f)
                            )
                            val peakColor = if (summary.highestPeakDailyPages >= suspiciousThreshold) {
                                Color(0xFFDC2626)
                            } else {
                                Color(0xFF2563EB)
                            }
                            PaceKpiMiniCard(
                                label = "En Yüksek Pik",
                                value = if (summary.highestPeakDailyPages > 0.0) {
                                    "${ReadingPaceAnalysisHelper.formatPages(summary.highestPeakDailyPages)} sf"
                                } else "-",
                                sub = if (summary.highestPeakStudentName.isNotBlank()) {
                                    "${summary.highestPeakStudentName.substringBefore(" ")} • ${summary.highestPeakDateLabel}"
                                } else "Kayıt yok",
                                accent = peakColor,
                                isDark = isDarkTheme,
                                modifier = Modifier.weight(1f)
                            )
                            val flaggedTotal = summary.suspiciousStudentsCount + summary.elevatedStudentsCount
                            PaceKpiMiniCard(
                                label = "İncelenmeli",
                                value = if (flaggedTotal == 0) "Temiz" else "${summary.suspiciousStudentsCount} Şüp • ${summary.elevatedStudentsCount} Dik",
                                sub = when {
                                    summary.approvedStudentsCount > 0 -> "${summary.approvedStudentsCount} öğrenci onaylı"
                                    summary.totalOverlapDaysAcrossClass > 0 -> "${summary.totalOverlapDaysAcrossClass} çakışmalı gün"
                                    else -> "Eşik ≥$suspiciousThreshold sf/g"
                                },
                                accent = if (summary.suspiciousStudentsCount > 0) Color(0xFFDC2626)
                                else if (summary.elevatedStudentsCount > 0) Color(0xFFD97706)
                                else Color(0xFF059669),
                                isDark = isDarkTheme,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Şüphe Eşiği Seçici
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Şüphe Eşiği:",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = secondaryText
                            )
                            ReadingPaceAnalysisHelper.THRESHOLD_PRESETS.forEach { preset ->
                                val selected = suspiciousThreshold == preset
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { suspiciousThreshold = preset }
                                        .testTag("pace_threshold_$preset"),
                                    color = if (selected) Color(0xFFDC2626) else if (isDarkTheme) Color(0xFF334155) else Color(0xFFF1F5F9),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "≥$preset sf/g",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.White else primaryText,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Sıralama ve Filtre Şeridi
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PaceSortMode.entries.forEach { mode ->
                                val isSelected = sortMode == mode
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { sortMode = mode },
                                    color = if (isSelected) brandAccent else if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = mode.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) Color.White else primaryText,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onlyFlagged = !onlyFlagged }
                                    .testTag("pace_only_flagged_chip"),
                                color = if (onlyFlagged) Color(0xFFD97706) else Color.Transparent,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (onlyFlagged) Color(0xFFD97706) else Color(0xFFD97706).copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = if (onlyFlagged) "✓ Sadece Şüpheli/Dikkat" else "Sadece Şüpheli/Dikkat",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (onlyFlagged) Color.White else Color(0xFFD97706),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = borderColor)

                // Bilgi Bandı + Öğrenci Listesi
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item(key = "method_explainer") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDarkTheme) Color(0xFF172554) else Color(0xFFEFF6FF),
                            border = BorderStroke(
                                1.dp,
                                if (isDarkTheme) Color(0xFF1D4ED8) else Color(0xFFBFDBFE)
                            )
                        ) {
                            Text(
                                text = "Her kitabın sayfa sayısı okunduğu günlere (başlangıç–bitiş dahil) bölünür. Aynı tarihlere denk gelen kitapların günlük sayfa ortalamaları toplanarak o günün gerçek okuma yükü hesaplanır. Detayı görmek için öğrenciye dokunun.",
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                color = if (isDarkTheme) Color(0xFFBFDBFE) else Color(0xFF1E3A8A),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }

                    if (displayedReports.isEmpty()) {
                        item(key = "empty_state") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = cardBg,
                                border = BorderStroke(1.dp, borderColor)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = if (onlyFlagged) "✅ Şüpheli veya dikkat gerektiren kayıt bulunamadı" else "📚 Henüz okuma kaydı bulunmuyor",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = primaryText
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = if (onlyFlagged) {
                                            "Seçili ≥$suspiciousThreshold sf/gün eşiğine göre tüm öğrencilerin okuma hızları olağan görünüyor."
                                        } else {
                                            "Öğrenciler kitap bitirdikçe tarih aralığı bazlı okuma hızları burada otomatik oluşacaktır."
                                        },
                                        fontSize = 12.sp,
                                        color = secondaryText
                                    )
                                }
                            }
                        }
                    } else {
                        items(displayedReports, key = { it.student.id }) { report ->
                            val isExpanded = expandedStudentId == report.student.id
                            StudentPaceReportCard(
                                report = report,
                                suspiciousThreshold = suspiciousThreshold,
                                isExpanded = isExpanded,
                                showDayByDay = showDayByDay,
                                isDarkTheme = isDarkTheme,
                                cardBg = cardBg,
                                borderColor = borderColor,
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                onToggleExpand = {
                                    expandedStudentId = if (isExpanded) null else report.student.id
                                },
                                onToggleDayByDay = { showDayByDay = !showDayByDay },
                                onApproveDays = { dayKeysToApprove ->
                                    approvedDayKeys = ReadingPaceAnalysisHelper.markDaysApproved(
                                        context = context,
                                        classRoomId = classRoom.id,
                                        studentId = report.student.id,
                                        dayKeys = dayKeysToApprove
                                    )
                                    onApprovalsChanged()
                                },
                                onRevokeDays = { dayKeysToRevoke ->
                                    approvedDayKeys = ReadingPaceAnalysisHelper.unmarkDaysApproved(
                                        context = context,
                                        classRoomId = classRoom.id,
                                        studentId = report.student.id,
                                        dayKeys = dayKeysToRevoke
                                    )
                                    onApprovalsChanged()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaceKpiMiniCard(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (isDark) accent.copy(alpha = 0.14f) else accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp)) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDark) BirizDarkTextSecondary else BirizTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                fontSize = 9.5.sp,
                color = if (isDark) BirizDarkTextSecondary else BirizTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StudentPaceReportCard(
    report: ReadingPaceAnalysisHelper.StudentReadingPaceReport,
    suspiciousThreshold: Int,
    isExpanded: Boolean,
    showDayByDay: Boolean,
    isDarkTheme: Boolean,
    cardBg: Color,
    borderColor: Color,
    primaryText: Color,
    secondaryText: Color,
    onToggleExpand: () -> Unit,
    onToggleDayByDay: () -> Unit,
    onApproveDays: (List<String>) -> Unit,
    onRevokeDays: (List<String>) -> Unit
) {
    val approvedAccent = Color(0xFF0D9488)
    val riskColor = if (report.isFullyTeacherApproved) approvedAccent else riskColorFor(report.overallRisk)
    val cardBorder = when {
        report.overallRisk == PaceAnomalyLevel.SUSPICIOUS -> Color(0xFFDC2626).copy(alpha = 0.55f)
        report.overallRisk == PaceAnomalyLevel.ELEVATED -> Color(0xFFD97706).copy(alpha = 0.50f)
        report.isFullyTeacherApproved -> approvedAccent.copy(alpha = 0.45f)
        else -> borderColor
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_pace_card_${report.student.id}"),
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Özet satırı (tıklanabilir)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = report.activeDaysCount > 0) { onToggleExpand() }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = riskColor.copy(alpha = 0.14f),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = report.student.studentNumber.ifBlank { "-" },
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = riskColor
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = report.student.fullName,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (report.activeDaysCount > 0) {
                                "${report.totalBooks} kitap • ${report.totalPages} sf • ${report.activeDaysCount} aktif gün"
                            } else {
                                "Tamamlanmış okuma kaydı yok"
                            },
                            fontSize = 11.sp,
                            color = secondaryText
                        )
                    }

                    // Durum rozeti
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = riskColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, riskColor.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = ReadingPaceAnalysisHelper.studentStatusLabel(report),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = riskColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    if (report.activeDaysCount > 0) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (isExpanded) "Daralt" else "Detayı Gör",
                            tint = secondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                if (report.activeDaysCount > 0) {
                    Spacer(modifier = Modifier.height(8.dp))

                    // 3 Metrik satırı
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricPill(
                            label = "Günlük Ort.",
                            value = "${ReadingPaceAnalysisHelper.formatPages(report.averageDailyPages)} sf/g",
                            valueColor = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                            isDarkTheme = isDarkTheme,
                            modifier = Modifier.weight(1f)
                        )
                        MetricPill(
                            label = "Pik Gün (${report.peakDayLabel})",
                            value = "${ReadingPaceAnalysisHelper.formatPages(report.peakDailyPages)} sf",
                            valueColor = riskColor,
                            isDarkTheme = isDarkTheme,
                            modifier = Modifier.weight(1f)
                        )
                        MetricPill(
                            label = "Maks. Çakışma",
                            value = if (report.maxConcurrentBooks > 1) "${report.maxConcurrentBooks} kitap" else "Yok (1 ktp)",
                            valueColor = if (report.maxConcurrentBooks >= 3 && !report.isFullyTeacherApproved) Color(0xFFDC2626)
                            else if (report.maxConcurrentBooks == 2) Color(0xFF4F46E5)
                            else secondaryText,
                            isDarkTheme = isDarkTheme,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Pik hız çubuğu
                    Spacer(modifier = Modifier.height(6.dp))
                    val peakProgress = (report.peakDailyPages / suspiciousThreshold.toDouble())
                        .toFloat()
                        .coerceIn(0.03f, 1f)
                    LinearProgressIndicator(
                        progress = { peakProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = riskColor,
                        trackColor = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
                    )

                    // Uyarı gerekçeleri (onaylanmamış şüpheli/dikkat günleri varsa)
                    if (report.flagReasons.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = riskColor.copy(alpha = 0.10f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = "İnceleme Uyarısı",
                                    tint = riskColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = report.flagReasons.joinToString(" • ") +
                                        if (!isExpanded) " • İnceleyip onaylamak için dokunun" else "",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = riskColor,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    }

                    // Öğretmen onay notu ("Öğretmen onayladı")
                    if (report.approvalNote != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = approvedAccent.copy(alpha = 0.11f),
                            border = BorderStroke(1.dp, approvedAccent.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Öğretmen Onayladı",
                                    tint = approvedAccent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Açıklama: ${report.approvalNote}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = approvedAccent,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    }
                }
            }

            // Genişletilmiş tarih aralığı / gün gün kırılımı
            AnimatedVisibility(visible = isExpanded && report.activeDaysCount > 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF8FAFC))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (showDayByDay) "📅 Gün Gün Sayfa Yükü (${report.dailyLoads.size} gün)"
                            else "📆 Tarih Aralığı Bazlı Yük (${report.intervals.size} aralık)",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = primaryText
                        )
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onToggleDayByDay() },
                            color = if (isDarkTheme) Color(0xFF1E293B) else Color.White,
                            border = BorderStroke(1.dp, borderColor),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (showDayByDay) "Aralık Özetine Geç" else "Gün Gün Göster",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (showDayByDay) {
                        report.dailyLoads.forEach { day ->
                            val dayKeys = listOf(day.dayKey)
                            IntervalOrDayRow(
                                itemTagKey = "${report.student.id}_${day.dayKey}",
                                dateLabel = day.dateLabel,
                                dayCountBadge = "1 gün",
                                dailyPages = day.totalDailyPages,
                                books = day.books,
                                anomalyLevel = day.anomalyLevel,
                                isTeacherApproved = day.isTeacherApproved,
                                suspiciousThreshold = suspiciousThreshold,
                                isDarkTheme = isDarkTheme,
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                onApproveClick = { onApproveDays(dayKeys) },
                                onRevokeApprovalClick = { onRevokeDays(dayKeys) }
                            )
                        }
                    } else {
                        report.intervals.forEach { iv ->
                            val ivKeys = iv.dayKeys.ifEmpty { listOf(iv.startDayKey) }
                            IntervalOrDayRow(
                                itemTagKey = "${report.student.id}_${iv.startDayKey}_${iv.endDayKey}",
                                dateLabel = iv.rangeLabel,
                                dayCountBadge = "${iv.dayCount} gün",
                                dailyPages = iv.dailyPages,
                                books = iv.books,
                                anomalyLevel = iv.anomalyLevel,
                                isTeacherApproved = iv.isTeacherApproved,
                                suspiciousThreshold = suspiciousThreshold,
                                isDarkTheme = isDarkTheme,
                                primaryText = primaryText,
                                secondaryText = secondaryText,
                                onApproveClick = { onApproveDays(ivKeys) },
                                onRevokeApprovalClick = { onRevokeDays(ivKeys) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricPill(
    label: String,
    value: String,
    valueColor: Color,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(9.dp),
        color = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFFF1F5F9)
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
            Text(
                text = label,
                fontSize = 9.5.sp,
                color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun IntervalOrDayRow(
    itemTagKey: String,
    dateLabel: String,
    dayCountBadge: String,
    dailyPages: Double,
    books: List<ReadingPaceAnalysisHelper.BookDailyShare>,
    anomalyLevel: PaceAnomalyLevel,
    isTeacherApproved: Boolean,
    suspiciousThreshold: Int,
    isDarkTheme: Boolean,
    primaryText: Color,
    secondaryText: Color,
    onApproveClick: () -> Unit,
    onRevokeApprovalClick: () -> Unit
) {
    val approvedAccent = Color(0xFF0D9488)
    val levelColor = if (isTeacherApproved) approvedAccent else riskColorFor(anomalyLevel)
    val rowBg = when {
        isTeacherApproved -> if (isDarkTheme) Color(0xFF0F2E28) else Color(0xFFECFDF5)
        anomalyLevel == PaceAnomalyLevel.SUSPICIOUS -> if (isDarkTheme) Color(0xFF3F151A) else Color(0xFFFEF2F2)
        anomalyLevel == PaceAnomalyLevel.ELEVATED -> if (isDarkTheme) Color(0xFF3B2810) else Color(0xFFFFFBEB)
        else -> if (isDarkTheme) Color(0xFF1E293B) else Color.White
    }
    val rowBorder = when {
        isTeacherApproved -> approvedAccent.copy(alpha = 0.45f)
        anomalyLevel == PaceAnomalyLevel.SUSPICIOUS -> Color(0xFFDC2626).copy(alpha = 0.45f)
        anomalyLevel == PaceAnomalyLevel.ELEVATED -> Color(0xFFD97706).copy(alpha = 0.45f)
        else -> if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
    }

    val needsReview = anomalyLevel == PaceAnomalyLevel.SUSPICIOUS || anomalyLevel == PaceAnomalyLevel.ELEVATED

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = rowBg,
        border = BorderStroke(1.dp, rowBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateLabel,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = primaryText
                )
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
                ) {
                    Text(
                        text = dayCountBadge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = secondaryText,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (books.size > 1) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF4F46E5).copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "${books.size} kitap çakıştı",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) Color(0xFFA5B4FC) else Color(0xFF4338CA),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "${ReadingPaceAnalysisHelper.formatPages(dailyPages)} sf/gün",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = levelColor
                )
            }

            Spacer(modifier = Modifier.height(5.dp))
            LinearProgressIndicator(
                progress = { (dailyPages / suspiciousThreshold.toDouble()).toFloat().coerceIn(0.03f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = levelColor,
                trackColor = if (isDarkTheme) Color(0xFF334155) else Color(0xFFE2E8F0)
            )

            Spacer(modifier = Modifier.height(5.dp))
            books.forEach { share ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "• ${share.bookName}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${share.totalPages} sf / ${share.spanDays}g = ${ReadingPaceAnalysisHelper.formatPages(share.dailyPages)} sf/g",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = secondaryText
                    )
                }
            }

            // Öğretmen İnceleme & Onay Satırı (yalnızca şüpheli/dikkat veya öğretmen onaylı işlemlerde gösterilir)
            if (isTeacherApproved) {
                Spacer(modifier = Modifier.height(7.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Şüpheli Değil",
                            tint = approvedAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Şüpheli Değil • ${ReadingPaceAnalysisHelper.TEACHER_APPROVED_NOTE}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = approvedAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onRevokeApprovalClick() }
                            .testTag("revoke_pace_item_$itemTagKey"),
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, approvedAccent.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Undo,
                                contentDescription = "Onayı Kaldır",
                                tint = approvedAccent,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Geri Al",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = approvedAccent
                            )
                        }
                    }
                }
            } else if (needsReview) {
                Spacer(modifier = Modifier.height(7.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (anomalyLevel == PaceAnomalyLevel.SUSPICIOUS) "Şüpheli işlem • İncelenebilir" else "Yüksek tempo • İncelenebilir",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = levelColor
                    )
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onApproveClick() }
                            .testTag("approve_pace_item_$itemTagKey"),
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF0D9488)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Şüpheli Değil Olarak Onayla",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Şüpheli Değil • Onayla",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun riskColorFor(level: PaceAnomalyLevel): Color = when (level) {
    PaceAnomalyLevel.SUSPICIOUS -> Color(0xFFDC2626)
    PaceAnomalyLevel.ELEVATED -> Color(0xFFD97706)
    PaceAnomalyLevel.NORMAL -> Color(0xFF059669)
    PaceAnomalyLevel.NO_DATA -> Color(0xFF64748B)
}
