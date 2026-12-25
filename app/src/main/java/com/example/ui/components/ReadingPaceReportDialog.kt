package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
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
import com.example.ui.screens.CommDesignTokens
import com.example.ui.screens.CommFilterPill
import com.example.ui.screens.CommIconActionButton
import com.example.util.ExcelPdfHelper
import com.example.util.LibraryPdfReportsHelper
import com.example.util.ReadingPaceAnalysisHelper
import com.example.util.ReadingPaceAnalysisHelper.PaceAnomalyLevel

private enum class PaceSortMode(val label: String) {
    RISK_FIRST("Şüpheliler"),
    PEAK_DESC("En Yüksek Pik"),
    AVERAGE_DESC("Günlük Ort."),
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

    val containerBg = CommDesignTokens.subtleSurface(isDarkTheme)
    val cardBg = CommDesignTokens.cardSurface(isDarkTheme)
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val secondaryText = CommDesignTokens.secondaryText(isDarkTheme)
    val borderColor = CommDesignTokens.cardBorder(isDarkTheme)
    val brandAccent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 640.dp)
                .fillMaxHeight(0.91f)
                .testTag("reading_pace_report_dialog"),
            shape = RoundedCornerShape(24.dp),
            color = containerBg,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = 10.dp
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Full-Bleed Canlı Ocean-Teal Hero Header + 3 KPI
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CommDesignTokens.heroGradient(isDarkTheme))
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.08f),
                                radius = size.height * 0.65f,
                                center = Offset(size.width * 0.90f, size.height * 0.14f)
                            )
                            drawCircle(
                                color = CommDesignTokens.TurquoiseGlow.copy(alpha = 0.09f),
                                radius = size.height * 0.45f,
                                center = Offset(size.width * 0.12f, size.height * 0.95f)
                            )
                        }
                        .padding(start = 16.dp, end = 10.dp, top = 12.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Speed,
                                    contentDescription = "Okuma Hızları",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Okuma Hızları & Doğruluk",
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Günlük sayfa yükü • çakışma denetimi",
                                fontSize = 11.sp,
                                color = Color.White.copy(alpha = 0.80f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // A4 PDF İndir (48.dp)
                        CommIconActionButton(
                            icon = Icons.Rounded.PictureAsPdf,
                            contentDescription = "A4 PDF İndir",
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
                            tint = Color.White,
                            containerColor = CommDesignTokens.Rose.copy(alpha = 0.90f),
                            borderColor = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier.testTag("export_reading_pace_pdf_button")
                        )

                        // Kapat (48.dp)
                        CommIconActionButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Kapat",
                            onClick = onDismiss,
                            tint = Color.White,
                            containerColor = Color.White.copy(alpha = 0.16f),
                            borderColor = Color.White.copy(alpha = 0.25f),
                            modifier = Modifier.testTag("close_reading_pace_dialog_button")
                        )
                    }

                    // 3 Translucent KPI Kartı
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PaceKpiMiniCard(
                            label = "Sınıf Ort.",
                            value = "${ReadingPaceAnalysisHelper.formatPages(summary.classAverageDailyPages)} sf/g",
                            sub = "${summary.activeStudentsCount}/${summary.totalStudents} aktif",
                            dotColor = Color(0xFF34D399),
                            modifier = Modifier.weight(1f)
                        )
                        val peakDot = if (summary.highestPeakDailyPages >= suspiciousThreshold) {
                            Color(0xFFFB7185)
                        } else {
                            Color(0xFF60A5FA)
                        }
                        PaceKpiMiniCard(
                            label = "En Yüksek Pik",
                            value = if (summary.highestPeakDailyPages > 0.0) {
                                "${ReadingPaceAnalysisHelper.formatPages(summary.highestPeakDailyPages)} sf"
                            } else "-",
                            sub = if (summary.highestPeakStudentName.isNotBlank()) {
                                "${summary.highestPeakStudentName.substringBefore(" ")} • ${summary.highestPeakDateLabel}"
                            } else "Kayıt yok",
                            dotColor = peakDot,
                            modifier = Modifier.weight(1f)
                        )
                        val flaggedTotal = summary.suspiciousStudentsCount + summary.elevatedStudentsCount
                        PaceKpiMiniCard(
                            label = "İncelenmeli",
                            value = if (flaggedTotal == 0) "Temiz" else "${summary.suspiciousStudentsCount} Şüp • ${summary.elevatedStudentsCount} Dik",
                            sub = when {
                                summary.approvedStudentsCount > 0 -> "${summary.approvedStudentsCount} onaylı"
                                summary.totalOverlapDaysAcrossClass > 0 -> "${summary.totalOverlapDaysAcrossClass} çakışma"
                                else -> "Eşik ≥$suspiciousThreshold"
                            },
                            dotColor = when {
                                summary.suspiciousStudentsCount > 0 -> Color(0xFFFB7185)
                                summary.elevatedStudentsCount > 0 -> Color(0xFFFBBF24)
                                else -> Color(0xFF34D399)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Eşik + Sıralama + Filtre Çubuğu
                Surface(
                    color = cardBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Eşik:",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = secondaryText
                            )
                            ReadingPaceAnalysisHelper.THRESHOLD_PRESETS.forEach { preset ->
                                CommFilterPill(
                                    label = "≥$preset sf/g",
                                    selected = suspiciousThreshold == preset,
                                    isDark = isDarkTheme,
                                    accentColor = CommDesignTokens.Rose,
                                    onClick = { suspiciousThreshold = preset },
                                    modifier = Modifier.testTag("pace_threshold_$preset")
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PaceSortMode.entries.forEach { mode ->
                                CommFilterPill(
                                    label = mode.label,
                                    selected = sortMode == mode,
                                    isDark = isDarkTheme,
                                    accentColor = brandAccent,
                                    onClick = { sortMode = mode }
                                )
                            }
                            CommFilterPill(
                                label = "Şüpheli/Dikkat",
                                selected = onlyFlagged,
                                isDark = isDarkTheme,
                                accentColor = CommDesignTokens.CoralAmber,
                                showLiveDot = !onlyFlagged && (summary.suspiciousStudentsCount + summary.elevatedStudentsCount > 0),
                                onClick = { onlyFlagged = !onlyFlagged },
                                modifier = Modifier.testTag("pace_only_flagged_chip")
                            )
                        }
                    }
                }

                HorizontalDivider(color = borderColor)

                // Öğrenci Listesi (gereksiz açıklama bloğu olmadan doğrudan net veri)
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (displayedReports.isEmpty()) {
                        item(key = "empty_state") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                color = cardBg,
                                border = BorderStroke(1.dp, borderColor)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(26.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = CommDesignTokens.Emerald.copy(alpha = 0.14f),
                                        modifier = Modifier.size(52.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = CommDesignTokens.Emerald,
                                                modifier = Modifier.size(26.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = if (onlyFlagged) "Şüpheli kayıt bulunamadı" else "Henüz okuma kaydı yok",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = primaryText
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
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.13f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = label,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sub,
                fontSize = 9.5.sp,
                color = Color.White.copy(alpha = 0.76f),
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
    val approvedAccent = CommDesignTokens.OceanTeal
    val riskColor = if (report.isFullyTeacherApproved) approvedAccent else riskColorFor(report.overallRisk)
    val cardBorder = when {
        report.overallRisk == PaceAnomalyLevel.SUSPICIOUS -> CommDesignTokens.Rose.copy(alpha = 0.55f)
        report.overallRisk == PaceAnomalyLevel.ELEVATED -> CommDesignTokens.CoralAmber.copy(alpha = 0.50f)
        report.isFullyTeacherApproved -> approvedAccent.copy(alpha = 0.45f)
        else -> borderColor
    }
    val brandAccent = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("student_pace_card_${report.student.id}"),
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = if (isDarkTheme) 0.dp else 1.5.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                // 4.dp Sol Risk Şeridi
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .fillMaxHeight()
                        .background(riskColor)
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = report.activeDaysCount > 0) { onToggleExpand() }
                        .padding(horizontal = 12.dp, vertical = 11.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(riskColor.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = report.student.studentNumber.ifBlank { "-" },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                color = riskColor
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = report.student.fullName,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (report.activeDaysCount > 0) {
                                    "${report.totalBooks} kitap • ${report.totalPages} sf • ${report.activeDaysCount} gün"
                                } else {
                                    "Kayıt yok"
                                },
                                fontSize = 11.sp,
                                color = secondaryText
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = riskColor.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, riskColor.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = ReadingPaceAnalysisHelper.studentStatusLabel(report),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = riskColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
                        Spacer(modifier = Modifier.height(9.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricPill(
                                label = "Günlük Ort.",
                                value = "${ReadingPaceAnalysisHelper.formatPages(report.averageDailyPages)} sf/g",
                                valueColor = brandAccent,
                                isDarkTheme = isDarkTheme,
                                modifier = Modifier.weight(1f)
                            )
                            MetricPill(
                                label = "Pik (${report.peakDayLabel})",
                                value = "${ReadingPaceAnalysisHelper.formatPages(report.peakDailyPages)} sf",
                                valueColor = riskColor,
                                isDarkTheme = isDarkTheme,
                                modifier = Modifier.weight(1f)
                            )
                            MetricPill(
                                label = "Çakışma",
                                value = if (report.maxConcurrentBooks > 1) "${report.maxConcurrentBooks} kitap" else "1 kitap",
                                valueColor = if (report.maxConcurrentBooks >= 3 && !report.isFullyTeacherApproved) CommDesignTokens.Rose
                                else if (report.maxConcurrentBooks == 2) Color(0xFF4F46E5)
                                else secondaryText,
                                isDarkTheme = isDarkTheme,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Spacer(modifier = Modifier.height(7.dp))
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
                            trackColor = borderColor.copy(alpha = 0.65f)
                        )

                        if (report.flagReasons.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(7.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = riskColor.copy(alpha = 0.10f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 9.dp, vertical = 6.dp),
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
                                        text = report.flagReasons.joinToString(" • "),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = riskColor,
                                        lineHeight = 14.sp
                                    )
                                }
                            }
                        }

                        if (report.approvalNote != null) {
                            Spacer(modifier = Modifier.height(7.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = approvedAccent.copy(alpha = 0.11f),
                                border = BorderStroke(1.dp, approvedAccent.copy(alpha = 0.28f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 9.dp, vertical = 6.dp),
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
                                        text = report.approvalNote,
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
            }

            // Genişletilmiş Kırılım
            AnimatedVisibility(visible = isExpanded && report.activeDaysCount > 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CommDesignTokens.subtleSurface(isDarkTheme))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (showDayByDay) "Gün Gün (${report.dailyLoads.size} gün)"
                            else "Tarih Aralıkları (${report.intervals.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText
                        )
                        Surface(
                            onClick = onToggleDayByDay,
                            color = cardBg,
                            border = BorderStroke(1.dp, brandAccent.copy(alpha = 0.40f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = if (showDayByDay) "Aralık Özeti" else "Gün Gün",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = brandAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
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
        shape = RoundedCornerShape(11.dp),
        color = CommDesignTokens.subtleSurface(isDarkTheme)
    ) {
        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)) {
            Text(
                text = label,
                fontSize = 9.5.sp,
                color = CommDesignTokens.secondaryText(isDarkTheme),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 12.sp,
                fontWeight = FontWeight.Black,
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
    val approvedAccent = CommDesignTokens.OceanTeal
    val levelColor = if (isTeacherApproved) approvedAccent else riskColorFor(anomalyLevel)
    val rowBg = when {
        isTeacherApproved -> if (isDarkTheme) Color(0xFF0F2E28) else Color(0xFFECFDF5)
        anomalyLevel == PaceAnomalyLevel.SUSPICIOUS -> if (isDarkTheme) Color(0xFF3F151A) else Color(0xFFFEF2F2)
        anomalyLevel == PaceAnomalyLevel.ELEVATED -> if (isDarkTheme) Color(0xFF3B2810) else Color(0xFFFFFBEB)
        else -> CommDesignTokens.cardSurface(isDarkTheme)
    }
    val rowBorder = when {
        isTeacherApproved -> approvedAccent.copy(alpha = 0.45f)
        anomalyLevel == PaceAnomalyLevel.SUSPICIOUS -> CommDesignTokens.Rose.copy(alpha = 0.45f)
        anomalyLevel == PaceAnomalyLevel.ELEVATED -> CommDesignTokens.CoralAmber.copy(alpha = 0.45f)
        else -> CommDesignTokens.cardBorder(isDarkTheme)
    }

    val needsReview = anomalyLevel == PaceAnomalyLevel.SUSPICIOUS || anomalyLevel == PaceAnomalyLevel.ELEVATED

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = rowBg,
        border = BorderStroke(1.dp, rowBorder)
    ) {
        Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateLabel,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = primaryText
                )
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = CommDesignTokens.cardBorder(isDarkTheme).copy(alpha = 0.55f)
                ) {
                    Text(
                        text = dayCountBadge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = secondaryText,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (books.size > 1) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = Color(0xFF4F46E5).copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "${books.size} çakışma",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color(0xFFA5B4FC) else Color(0xFF4338CA),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "${ReadingPaceAnalysisHelper.formatPages(dailyPages)} sf/g",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Black,
                    color = levelColor
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (dailyPages / suspiciousThreshold.toDouble()).toFloat().coerceIn(0.03f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = levelColor,
                trackColor = CommDesignTokens.cardBorder(isDarkTheme).copy(alpha = 0.65f)
            )

            Spacer(modifier = Modifier.height(6.dp))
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
                        fontWeight = FontWeight.SemiBold,
                        color = primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${share.totalPages} sf / ${share.spanDays}g = ${ReadingPaceAnalysisHelper.formatPages(share.dailyPages)} sf/g",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = secondaryText
                    )
                }
            }

            if (isTeacherApproved) {
                Spacer(modifier = Modifier.height(8.dp))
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
                            text = ReadingPaceAnalysisHelper.TEACHER_APPROVED_NOTE,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = approvedAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        onClick = onRevokeApprovalClick,
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, approvedAccent.copy(alpha = 0.50f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("revoke_pace_item_$itemTagKey")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = approvedAccent
                            )
                        }
                    }
                }
            } else if (needsReview) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (anomalyLevel == PaceAnomalyLevel.SUSPICIOUS) "Şüpheli tempo" else "Yüksek tempo",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = levelColor
                    )
                    Surface(
                        onClick = onApproveClick,
                        shape = RoundedCornerShape(10.dp),
                        color = CommDesignTokens.Emerald,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("approve_pace_item_$itemTagKey")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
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
                                text = "Onayla",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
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
    PaceAnomalyLevel.SUSPICIOUS -> CommDesignTokens.Rose
    PaceAnomalyLevel.ELEVATED -> CommDesignTokens.CoralAmber
    PaceAnomalyLevel.NORMAL -> CommDesignTokens.Emerald
    PaceAnomalyLevel.NO_DATA -> Color(0xFF64748B)
}
