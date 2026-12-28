package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingFlat
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ClassRoom
import com.example.data.model.OpticalClassEvaluationReport
import com.example.data.model.OpticalClassExamPoint
import com.example.data.model.OpticalClassLongitudinalReport
import com.example.data.model.OpticalClassSubjectProgress
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalLongitudinalAnalyticsEngine
import com.example.data.model.OpticalStudentLongitudinalSummary
import com.example.data.model.OpticalStudentScanResult
import android.widget.Toast
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.example.data.model.Student
import com.example.ui.theme.BirizTurquoise
import com.example.util.OpticalLongitudinalPdfGenerator
import com.example.util.OpticalSheetPdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

/**
 * Öğretmen Optik Sınav "Genel Gelişim" görünümü:
 * - Mevcut tek-sınav Analiz sekmesine (OpticalEvaluationTab) dokunmadan sınıfın ve her öğrencinin
 *   onlarca sınav boyunca bütünsel ve ders bazlı gelişimini takip etmesini sağlar.
 */
@Composable
fun TeacherOpticalLongitudinalTab(
    classRoom: ClassRoom,
    examsNewestFirst: List<OpticalExamDefinition>,
    allResultsByExamId: Map<String, List<OpticalStudentScanResult>>,
    rosterStudents: List<Student>,
    isSyncingAll: Boolean,
    isDarkTheme: Boolean,
    onRefreshAll: () -> Unit,
    onOpenExamAnalysis: (OpticalExamDefinition) -> Unit,
    modifier: Modifier = Modifier
) {
    val cardBg = CommDesignTokens.cardSurface(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val mutedText = CommDesignTokens.secondaryText(isDarkTheme)
    val activeAccent = if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy
    val emerald = OpticalDesignTokens.Emerald
    val amber = OpticalDesignTokens.Amber
    val blue = OpticalDesignTokens.Blue
    val rose = OpticalDesignTokens.Rose

    val classLongReport = remember(examsNewestFirst, allResultsByExamId, rosterStudents) {
        OpticalLongitudinalAnalyticsEngine.buildClassLongitudinalReport(
            exams = examsNewestFirst,
            resultsByExamId = allResultsByExamId,
            rosterStudents = rosterStudents
        )
    }

    // 0 = Sınıf Geneli, 1 = Öğrenci Takibi
    var subMode by remember { mutableIntStateOf(0) }
    var selectedChartScope by remember { mutableStateOf("OVERALL") }
    var examSearchQuery by remember { mutableStateOf("") }
    var studentSearchQuery by remember { mutableStateOf("") }
    // 0=Ortalama, 1=Yükselenler, 2=Destek Gereken, 3=Okul No
    var studentSortMode by remember { mutableIntStateOf(0) }
    var inspectedStudent by remember { mutableStateOf<OpticalStudentLongitudinalSummary?>(null) }

    val pdfContext = LocalContext.current
    val pdfScope = rememberCoroutineScope()
    var exportingPdfStudentId by remember { mutableStateOf<String?>(null) }

    val classReportsByExamId = remember(examsNewestFirst, allResultsByExamId) {
        examsNewestFirst.mapNotNull { ex ->
            val list = allResultsByExamId[ex.id].orEmpty()
            if (list.isEmpty()) null
            else ex.id to OpticalExamAnalyticsEngine.evaluateClass(ex, list)
        }.toMap()
    }

    fun buildStudentReport(target: OpticalStudentLongitudinalSummary) =
        OpticalLongitudinalAnalyticsEngine.buildStudentLongitudinalReport(
            studentId = target.studentId,
            studentName = target.studentName,
            studentNumber = target.studentNumber,
            exams = examsNewestFirst,
            studentResultsByExamId = OpticalLongitudinalAnalyticsEngine.extractResultsForStudent(
                studentId = target.studentId,
                studentNumber = target.studentNumber,
                resultsByExamId = allResultsByExamId
            ),
            classReportsByExamId = classReportsByExamId
        )

    fun exportLongitudinalPdfForStudent(
        target: OpticalStudentLongitudinalSummary,
        shareOnly: Boolean
    ) {
        if (exportingPdfStudentId != null) return
        val stuReport = buildStudentReport(target)
        if (stuReport.participatedExamCount == 0) {
            Toast.makeText(pdfContext, "Bu öğrenci için henüz okunmuş sınav bulunmuyor.", Toast.LENGTH_SHORT).show()
            return
        }
        exportingPdfStudentId = target.studentId
        pdfScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    OpticalLongitudinalPdfGenerator.exportStudentLongitudinalPdf(
                        context = pdfContext,
                        classRoom = classRoom,
                        report = stuReport,
                        forShareOnly = shareOnly
                    )
                }.getOrNull()
            }
            exportingPdfStudentId = null
            if (res == null) {
                Toast.makeText(pdfContext, "Gelişim karnesi PDF oluşturulamadı.", Toast.LENGTH_SHORT).show()
            } else if (shareOnly || !res.savedToDownloads) {
                OpticalSheetPdfGenerator.openSharePdfIntent(
                    pdfContext,
                    res.uri,
                    "${target.studentName} - Genel Gelişim Karnesi"
                )
            } else {
                Toast.makeText(
                    pdfContext,
                    "İndirilenler/BIRIZ klasörüne kaydedildi: ${res.fileName}",
                    Toast.LENGTH_LONG
                ).show()
                OpticalSheetPdfGenerator.openViewPdfIntent(pdfContext, res.uri)
            }
        }
    }

    val filteredStudents = remember(classLongReport.studentSummaries, studentSearchQuery, studentSortMode) {
        val q = studentSearchQuery.trim().lowercase(Locale("tr", "TR"))
        val base = classLongReport.studentSummaries.filter { st ->
            if (q.isEmpty()) true
            else st.studentName.lowercase(Locale("tr", "TR")).contains(q) ||
                st.studentNumber.contains(q)
        }
        when (studentSortMode) {
            1 -> base.sortedWith(
                compareByDescending<OpticalStudentLongitudinalSummary> { it.trendDelta != null }
                    .thenByDescending { it.trendDelta ?: Double.NEGATIVE_INFINITY }
                    .thenByDescending { it.avgScore100 }
            )
            2 -> base.sortedWith(
                compareByDescending<OpticalStudentLongitudinalSummary> { it.participatedCount > 0 }
                    .thenBy { it.avgScore100 }
                    .thenBy { it.trendDelta ?: 0.0 }
            )
            3 -> base.sortedWith(
                compareBy<OpticalStudentLongitudinalSummary> { it.studentNumber.toIntOrNull() ?: Int.MAX_VALUE }
                    .thenBy { it.studentName.lowercase(Locale("tr", "TR")) }
            )
            else -> base
        }
    }

    val filteredClassExams = remember(classLongReport.examHistoryNewestFirst, examSearchQuery) {
        val q = examSearchQuery.trim().lowercase(Locale("tr", "TR"))
        if (q.isEmpty()) classLongReport.examHistoryNewestFirst
        else classLongReport.examHistoryNewestFirst.filter { pt ->
            pt.exam.title.lowercase(Locale("tr", "TR")).contains(q) ||
                pt.exam.examDateYmd.contains(q) ||
                OpticalExamAnalyticsEngine.formatYmdTr(pt.exam.examDateYmd).lowercase(Locale("tr", "TR")).contains(q)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("teacher_optical_longitudinal_tab"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Üst Alt-Sekme Seçici: Sınıf Geneli | Öğrenci Takibi + Yenile
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = OpticalDesignTokens.subtleFill(isDarkTheme),
                modifier = Modifier.weight(1f)
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(
                        Triple(0, "Sınıf Geneli", Icons.Default.Groups),
                        Triple(1, "Öğrenci Takibi (${classLongReport.studentSummaries.size})", Icons.Default.Person)
                    ).forEach { (idx, label, icon) ->
                        val selected = subMode == idx
                        Surface(
                            onClick = { subMode = idx },
                            shape = RoundedCornerShape(11.dp),
                            color = if (selected) activeAccent else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("teacher_long_subtab_$idx")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (selected) Color.White else mutedText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = label,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (selected) Color.White else mutedText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            OpticalCompactIconAction(
                icon = Icons.Default.Refresh,
                contentDescription = "Tüm Sınav Sonuçlarını Eşitle",
                onClick = { if (!isSyncingAll) onRefreshAll() },
                enabled = !isSyncingAll,
                tint = activeAccent,
                containerColor = OpticalDesignTokens.subtleFill(isDarkTheme),
                borderColor = cardBorder,
                visualSizeDp = 40,
                modifier = Modifier.testTag("btn_teacher_longitudinal_refresh")
            )
        }

        if (isSyncingAll && classLongReport.evaluatedExamCount == 0) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = activeAccent)
                    Text("Tüm sınav verileri yükleniyor...", fontSize = 12.5.sp, color = mutedText)
                }
            }
            return@Column
        }

        if (classLongReport.evaluatedExamCount == 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                OpticalStudioCard(isDark = isDarkTheme, modifier = Modifier.widthIn(max = 440.dp)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(58.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(BirizTurquoise.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.AutoGraph, contentDescription = null, tint = BirizTurquoise, modifier = Modifier.size(30.dp))
                        }
                        Text(
                            text = "Genel Gelişim İçin Sonuç Bekleniyor",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            color = primaryText,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Sınav kağıtlarını okuttukça sınıfınızın ve her öğrencinizin tüm sınavlardaki bütünsel ve ders bazlı gelişimi burada otomatik olarak birikir.",
                            fontSize = 12.5.sp,
                            color = mutedText,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
            return@Column
        }

        if (subMode == 0) {
            // =================================================================
            // ALT SEKME 0: SINIF GENELİ GELİŞİM VE SINAV ARŞİVİ
            // =================================================================
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 2.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Sınıf Genel Durumu Hero Kartı
                item(key = "class_long_hero") {
                    ClassLongitudinalHeroCard(
                        classRoom = classRoom,
                        report = classLongReport,
                        isSyncing = isSyncingAll,
                        isDarkTheme = isDarkTheme
                    )
                }

                // 2. Sınıf Gelişim Grafiği (Genel + Ders Bazlı Seçilebilir)
                item(key = "class_long_chart") {
                    val activeSubj = remember(selectedChartScope, classLongReport.subjectProgressList) {
                        classLongReport.subjectProgressList.firstOrNull { it.canonicalKey == selectedChartScope }
                    }
                    val chartPoints = remember(selectedChartScope, classLongReport, activeSubj) {
                        if (activeSubj == null) {
                            classLongReport.examTimelineChronological.map { pt ->
                                LongitudinalChartPoint(
                                    id = pt.exam.id,
                                    shortTitle = OpticalLongitudinalAnalyticsEngine.shortExamLabel(pt.exam.title, 12),
                                    fullTitle = pt.exam.title,
                                    dateLabel = OpticalLongitudinalAnalyticsEngine.formatShortDateTr(pt.exam.examDateYmd),
                                    primaryValue = pt.avgScore100,
                                    comparisonValue = null,
                                    detailBadge = "${pt.participantCount} Öğrenci • En Yüksek: ${OpticalExamAnalyticsEngine.formatDecimalTr(pt.highestScore100, 1)}"
                                )
                            }
                        } else {
                            activeSubj.timeline.map { sp ->
                                LongitudinalChartPoint(
                                    id = sp.examId,
                                    shortTitle = OpticalLongitudinalAnalyticsEngine.shortExamLabel(sp.examTitle, 12),
                                    fullTitle = sp.examTitle,
                                    dateLabel = OpticalLongitudinalAnalyticsEngine.formatShortDateTr(sp.examDateYmd),
                                    primaryValue = sp.avgSuccessPercent,
                                    comparisonValue = null,
                                    detailBadge = "Ort. ${OpticalExamAnalyticsEngine.formatDecimalTr(sp.avgNet, 1)} / ${sp.questionCount} Net"
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        shadowElevation = if (isDarkTheme) 0.dp else 1.5.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(4.dp)
                                    .fillMaxHeight()
                                    .background(BirizTurquoise)
                            )
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.AutoGraph, contentDescription = null, tint = BirizTurquoise, modifier = Modifier.size(20.dp))
                                        Text(
                                            text = if (activeSubj == null) "Sınıf Gelişim Grafiği" else "Sınıf • ${activeSubj.displayName}",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Black,
                                            color = primaryText
                                        )
                                    }
                                    Text(
                                        text = "${chartPoints.size} Sınav",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = mutedText
                                    )
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CommFilterPill(
                                        label = "Sınıf Geneli",
                                        selected = activeSubj == null,
                                        isDark = isDarkTheme,
                                        accentColor = activeAccent,
                                        onClick = { selectedChartScope = "OVERALL" }
                                    )
                                    classLongReport.subjectProgressList.forEach { subj ->
                                        CommFilterPill(
                                            label = "${subj.displayName} (${subj.examCount})",
                                            selected = selectedChartScope == subj.canonicalKey,
                                            isDark = isDarkTheme,
                                            accentColor = activeAccent,
                                            onClick = { selectedChartScope = subj.canonicalKey }
                                        )
                                    }
                                }

                                OpticalLongitudinalTrendChart(
                                    points = chartPoints,
                                    primaryLegend = if (activeSubj == null) "Sınıf Ortalaması" else "${activeSubj.displayName} Başarı %",
                                    comparisonLegend = null,
                                    primaryLineColor = BirizTurquoise,
                                    isDarkTheme = isDarkTheme,
                                    cardBg = cardBg,
                                    primaryText = primaryText,
                                    mutedText = mutedText
                                )
                            }
                        }
                    }
                }

                // 3. Ders Bazlı Sınıf Genel Durumu
                if (classLongReport.subjectProgressList.isNotEmpty()) {
                    item(key = "class_long_subjects") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, cardBorder),
                            shadowElevation = if (isDarkTheme) 0.dp else 1.5.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.MenuBook, contentDescription = null, tint = blue, modifier = Modifier.size(19.dp))
                                        Text(
                                            text = "Ders Bazlı Sınıf Genel Durumu",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Black,
                                            color = primaryText
                                        )
                                    }
                                    Text(
                                        text = "${classLongReport.subjectProgressList.size} Ders",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = mutedText
                                    )
                                }

                                classLongReport.subjectProgressList.forEach { subj ->
                                    ClassSubjectLongitudinalRow(
                                        subject = subj,
                                        isDarkTheme = isDarkTheme,
                                        cardBorder = cardBorder,
                                        primaryText = primaryText,
                                        mutedText = mutedText,
                                        onClick = { selectedChartScope = subj.canonicalKey }
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Tüm Sınavlar Kronolojik Arşivi (En Güncel En Üstte)
                item(key = "class_long_history_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Icon(Icons.Default.History, contentDescription = null, tint = BirizTurquoise, modifier = Modifier.size(19.dp))
                                Text(
                                    text = "Sınav Geçmişi (${classLongReport.examHistoryNewestFirst.size})",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Black,
                                    color = primaryText
                                )
                            }
                            Text(
                                text = "Detay için dokunun",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = mutedText
                            )
                        }
                        if (classLongReport.examHistoryNewestFirst.size >= 5) {
                            OutlinedTextField(
                                value = examSearchQuery,
                                onValueChange = { examSearchQuery = it },
                                placeholder = { Text("Sınav adı veya tarih ara...", fontSize = 12.sp) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                trailingIcon = if (examSearchQuery.isNotEmpty()) {
                                    {
                                        IconButton(onClick = { examSearchQuery = "" }) {
                                            Icon(Icons.Default.Close, contentDescription = "Temizle", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                } else null,
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                items(filteredClassExams, key = { "class_hist_${it.exam.id}" }) { pt ->
                    ClassHistoryExamRowCard(
                        point = pt,
                        isDarkTheme = isDarkTheme,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        primaryText = primaryText,
                        mutedText = mutedText,
                        onClick = { onOpenExamAnalysis(pt.exam) }
                    )
                }
            }
        } else {
            // =================================================================
            // ALT SEKME 1: ÖĞRENCİ BAZLI GENEL TAKİP LİSTESİ
            // =================================================================
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 2.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "student_tracker_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = studentSearchQuery,
                            onValueChange = { studentSearchQuery = it },
                            placeholder = { Text("Öğrenci adı veya okul no ara...", fontSize = 12.5.sp) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = if (studentSearchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { studentSearchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Temizle", modifier = Modifier.size(18.dp))
                                    }
                                }
                            } else null,
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("teacher_long_student_search")
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                0 to "Ortalama",
                                1 to "En Çok Gelişen",
                                2 to "Destek Gereken",
                                3 to "Okul No"
                            ).forEach { (idx, lbl) ->
                                CommFilterPill(
                                    label = lbl,
                                    selected = studentSortMode == idx,
                                    isDark = isDarkTheme,
                                    accentColor = activeAccent,
                                    onClick = { studentSortMode = idx }
                                )
                            }
                        }
                    }
                }

                items(filteredStudents, key = { "long_stu_${it.studentId}" }) { stu ->
                    TeacherStudentLongitudinalSummaryCard(
                        summary = stu,
                        isDarkTheme = isDarkTheme,
                        cardBg = cardBg,
                        cardBorder = cardBorder,
                        primaryText = primaryText,
                        mutedText = mutedText,
                        emerald = emerald,
                        blue = blue,
                        amber = amber,
                        rose = rose,
                        isExportingPdf = exportingPdfStudentId == stu.studentId,
                        onQuickExportPdf = { exportLongitudinalPdfForStudent(stu, shareOnly = false) },
                        onClick = { inspectedStudent = stu }
                    )
                }
            }
        }
    }

    // Seçilen Öğrencinin Detaylı Bütünsel + Ders Bazlı Gelişim Penceresi
    inspectedStudent?.let { target ->
        val studentReport = remember(target, examsNewestFirst, allResultsByExamId, classReportsByExamId) {
            buildStudentReport(target)
        }
        val isExportingStudentPdf = exportingPdfStudentId == target.studentId

        Dialog(
            onDismissRequest = { inspectedStudent = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                color = CommDesignTokens.chatCanvasBackground(isDarkTheme),
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .testTag("teacher_student_longitudinal_dialog")
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    CommGradientDialogHeader(
                        title = target.studentName,
                        subtitle = listOfNotNull(
                            target.studentNumber.takeIf { it.isNotBlank() }?.let { "No: $it" },
                            "${classRoom.gradeLevel}/${classRoom.section}",
                            "${studentReport.participatedExamCount} Sınav"
                        ).joinToString(" • "),
                        icon = Icons.Default.AutoGraph,
                        gradient = CommDesignTokens.heroGradient(isDarkTheme),
                        onDismiss = { inspectedStudent = null }
                    )

                    // Üst Hızlı Aksiyon Şeridi: Tek Tıkla Dönemlik Gelişim Karnesi PDF & Paylaş
                    Surface(
                        color = OpticalDesignTokens.cardSurface(isDarkTheme),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { exportLongitudinalPdfForStudent(target, shareOnly = false) },
                                enabled = !isExportingStudentPdf && studentReport.participatedExamCount > 0,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isDarkTheme) BirizTurquoise else OpticalDesignTokens.Navy,
                                    contentColor = if (isDarkTheme) Color(0xFF042F2E) else Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(1.35f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_export_student_longitudinal_pdf")
                            ) {
                                if (isExportingStudentPdf) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = if (isDarkTheme) Color(0xFF042F2E) else Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Hazırlanıyor...",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.PictureAsPdf,
                                        contentDescription = "Gelişim Karnesi PDF",
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Gelişim Karnesi PDF",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = { exportLongitudinalPdfForStudent(target, shareOnly = true) },
                                enabled = !isExportingStudentPdf && studentReport.participatedExamCount > 0,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, OpticalDesignTokens.cardBorder(isDarkTheme)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .weight(0.85f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_share_student_longitudinal_pdf")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Gelişim Karnesini Paylaş",
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Paylaş",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = OpticalDesignTokens.cardBorder(isDarkTheme))

                    OpticalStudentLongitudinalView(
                        report = studentReport,
                        isDarkTheme = isDarkTheme,
                        onOpenExamAnalysis = { exam ->
                            inspectedStudent = null
                            onOpenExamAnalysis(exam)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ClassLongitudinalHeroCard(
    classRoom: ClassRoom,
    report: OpticalClassLongitudinalReport,
    isSyncing: Boolean,
    isDarkTheme: Boolean
) {
    val trendVal = report.recentVsEarlierDelta ?: report.classTrendDelta
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        shadowElevation = if (isDarkTheme) 0.dp else 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("class_longitudinal_hero_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(CommDesignTokens.heroGradient(isDarkTheme))
                .drawBehind {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.08f),
                        radius = size.height * 0.8f,
                        center = Offset(size.width * 0.92f, size.height * 0.14f)
                    )
                }
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = BirizTurquoise.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, BirizTurquoise.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "${classRoom.gradeLevel}/${classRoom.section} SINIF GENEL GELİŞİMİ",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFFCCFBF1),
                            letterSpacing = 0.5.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (isSyncing) {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = Color.White, modifier = Modifier.size(16.dp))
                    } else {
                        Text(
                            text = "${report.evaluatedExamCount}/${report.totalExamCount} Sınav",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFFBAE6FD)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Genel Sınıf Ortalaması",
                            fontSize = 11.5.sp,
                            color = Color(0xFFCBD5E1),
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = OpticalExamAnalyticsEngine.formatDecimalTr(report.overallClassAvgScore100, 1),
                                fontSize = 30.sp,
                                fontWeight = FontWeight.Black,
                                color = Color.White
                            )
                            Text(
                                text = "/ 100",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF93C5FD),
                                modifier = Modifier.padding(bottom = 5.dp)
                            )
                        }
                    }

                    if (trendVal != null) {
                        val positive = trendVal >= 0.0
                        val badgeColor = if (positive) Color(0xFF34D399) else Color(0xFFFB7185)
                        val sign = if (positive) "+" else ""
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = badgeColor.copy(alpha = 0.2f),
                            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (positive) Icons.Default.TrendingUp else Icons.Default.TrendingDown,
                                    contentDescription = null,
                                    tint = badgeColor,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "$sign${OpticalExamAnalyticsEngine.formatDecimalTr(trendVal, 1)} Puan",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ClassHeroMetricChip(
                        label = "Son Sınav Ort.",
                        value = report.latestClassAvgScore100?.let { OpticalExamAnalyticsEngine.formatDecimalTr(it, 1) } ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                    ClassHeroMetricChip(
                        label = "Ort. Katılım",
                        value = report.avgParticipationRatePercent?.let { "%${it.toInt()}" } ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                    ClassHeroMetricChip(
                        label = "Okunan Kağıt",
                        value = "${report.totalScannedSheets}",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ClassHeroMetricChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.15f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, fontSize = 9.5.sp, color = Color(0xFFCBD5E1), fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(value, fontSize = 14.sp, color = Color.White, fontWeight = FontWeight.Black, maxLines = 1)
        }
    }
}

@Composable
private fun ClassSubjectLongitudinalRow(
    subject: OpticalClassSubjectProgress,
    isDarkTheme: Boolean,
    cardBorder: Color,
    primaryText: Color,
    mutedText: Color,
    onClick: () -> Unit
) {
    val emerald = OpticalDesignTokens.Emerald
    val amber = OpticalDesignTokens.Amber
    val rose = OpticalDesignTokens.Rose

    val barColor = when {
        subject.avgSuccessPercent >= 78.0 -> emerald
        subject.avgSuccessPercent >= 60.0 -> BirizTurquoise
        subject.avgSuccessPercent >= 45.0 -> amber
        else -> rose
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (isDarkTheme) Color(0xFF101C32) else Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, cardBorder.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(subject.displayName, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = primaryText)
                    Text(
                        text = "${subject.examCount} sınav • Son: %${subject.latestSuccessPercent.toInt()} • En Yüksek: %${subject.bestSuccessPercent.toInt()}",
                        fontSize = 10.5.sp,
                        color = mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    subject.trendDeltaPercent?.let { td ->
                        val tColor = when {
                            td >= 1.0 -> emerald
                            td <= -1.0 -> rose
                            else -> mutedText
                        }
                        val sign = if (td >= 0.0) "+" else ""
                        Surface(shape = RoundedCornerShape(8.dp), color = tColor.copy(alpha = 0.13f)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        td >= 1.0 -> Icons.Default.TrendingUp
                                        td <= -1.0 -> Icons.Default.TrendingDown
                                        else -> Icons.Default.TrendingFlat
                                    },
                                    contentDescription = null,
                                    tint = tColor,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "$sign${OpticalExamAnalyticsEngine.formatDecimalTr(td, 1)}",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = tColor
                                )
                            }
                        }
                    }
                    Text(
                        text = "%${OpticalExamAnalyticsEngine.formatDecimalTr(subject.avgSuccessPercent, 1)}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        color = barColor
                    )
                }
            }

            LinearProgressIndicator(
                progress = { (subject.avgSuccessPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                color = barColor,
                trackColor = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFE2E8F0),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
        }
    }
}

@Composable
private fun ClassHistoryExamRowCard(
    point: OpticalClassExamPoint,
    isDarkTheme: Boolean,
    cardBg: Color,
    cardBorder: Color,
    primaryText: Color,
    mutedText: Color,
    onClick: () -> Unit
) {
    val emerald = OpticalDesignTokens.Emerald
    val amber = OpticalDesignTokens.Amber
    val blue = OpticalDesignTokens.Blue
    val rose = OpticalDesignTokens.Rose

    val avgColor = when {
        point.avgScore100 >= 80.0 -> emerald
        point.avgScore100 >= 65.0 -> blue
        point.avgScore100 >= 50.0 -> amber
        else -> rose
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("class_history_exam_${point.exam.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 66.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(11.dp),
                color = OpticalDesignTokens.subtleFill(isDarkTheme),
                modifier = Modifier.width(54.dp)
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = OpticalLongitudinalAnalyticsEngine.formatShortDateTr(point.exam.examDateYmd),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = primaryText,
                        maxLines = 1
                    )
                    Text(
                        text = if (point.exam.isHalfSheetTwoUp) "MİNİ" else "GENEL",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (point.exam.isHalfSheetTwoUp) amber else BirizTurquoise
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = point.exam.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${point.participantCount} Öğrenci • En Yüksek: ${OpticalExamAnalyticsEngine.formatDecimalTr(point.highestScore100, 1)} • ${if (point.exam.isPublishedToParents) "Yayında" else "Taslak"}",
                    fontSize = 10.5.sp,
                    color = mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = OpticalExamAnalyticsEngine.formatDecimalTr(point.avgScore100, 1),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    color = avgColor
                )
                point.deltaFromPrevExam?.let { delta ->
                    val dColor = if (delta >= 0.0) emerald else rose
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Icon(
                            imageVector = if (delta >= 0.0) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                            contentDescription = null,
                            tint = dColor,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = OpticalExamAnalyticsEngine.formatDecimalTr(abs(delta), 1),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = dColor
                        )
                    }
                }
            }

            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = "Sınav Analizini Aç",
                tint = mutedText.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun TeacherStudentLongitudinalSummaryCard(
    summary: OpticalStudentLongitudinalSummary,
    isDarkTheme: Boolean,
    cardBg: Color,
    cardBorder: Color,
    primaryText: Color,
    mutedText: Color,
    emerald: Color,
    blue: Color,
    amber: Color,
    rose: Color,
    isExportingPdf: Boolean = false,
    onQuickExportPdf: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val hasExams = summary.participatedCount > 0
    val scoreColor = when {
        !hasExams -> mutedText
        summary.avgScore100 >= 85.0 -> emerald
        summary.avgScore100 >= 70.0 -> blue
        summary.avgScore100 >= 50.0 -> amber
        else -> rose
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = if (isDarkTheme) 0.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("teacher_long_student_card_${summary.studentId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 66.dp)
                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(scoreColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = summary.studentNumber.ifBlank { summary.studentName.take(1) },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    color = scoreColor
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = summary.studentName,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (hasExams) {
                    Text(
                        text = buildString {
                            append("${summary.participatedCount}/${summary.totalEvaluatedExams} sınav")
                            summary.strongestSubjectName?.let { append(" • Güçlü: $it") }
                            summary.focusSubjectName?.let { append(" • Odak: $it") }
                        },
                        fontSize = 10.5.sp,
                        color = mutedText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = "Henüz okunmuş sınavı yok",
                        fontSize = 10.5.sp,
                        color = mutedText
                    )
                }
            }

            if (summary.sparklineScores.size >= 2) {
                OpticalMiniSparkline(
                    scores = summary.sparklineScores,
                    lineColor = scoreColor,
                    modifier = Modifier
                        .width(40.dp)
                        .height(22.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (hasExams) OpticalExamAnalyticsEngine.formatDecimalTr(summary.avgScore100, 1) else "—",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    color = scoreColor
                )
                summary.trendDelta?.let { td ->
                    val tColor = if (td >= 0.0) emerald else rose
                    val sign = if (td >= 0.0) "+" else ""
                    Text(
                        text = "$sign${OpticalExamAnalyticsEngine.formatDecimalTr(td, 1)}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = tColor
                    )
                }
            }

            if (hasExams && onQuickExportPdf != null) {
                IconButton(
                    onClick = onQuickExportPdf,
                    enabled = !isExportingPdf,
                    modifier = Modifier.testTag("btn_quick_student_long_pdf_${summary.studentId}")
                ) {
                    if (isExportingPdf) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = if (isDarkTheme) BirizTurquoise else OpticalDesignTokens.Navy,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.PictureAsPdf,
                            contentDescription = "Gelişim Karnesi PDF",
                            tint = if (isDarkTheme) BirizTurquoise else OpticalDesignTokens.Navy,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Öğrenci Gelişim Detayı",
                    tint = mutedText.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
