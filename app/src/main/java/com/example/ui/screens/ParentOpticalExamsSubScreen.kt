package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.data.model.ClassRoom
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalLongitudinalAnalyticsEngine
import com.example.data.model.OpticalStudentEvaluation
import com.example.data.model.OpticalStudentScanResult
import com.example.data.model.PublishedOpticalExamStats
import com.example.data.model.PublishedSubjectClassStat
import com.example.data.model.Student
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkSurface
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTurquoise
import com.example.util.OpticalReportPdfGenerator
import com.example.util.OpticalSheetPdfGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class ParentAnswerStatus {
    CORRECT,
    WRONG,
    DOUBLE_MARKED,
    BLANK,
    NO_KEY
}

private data class ParentQuestionAnswerRow(
    val questionNumber: Int,
    val localIndex: Int,
    val expectedChoice: String,
    val givenChoice: String,
    val status: ParentAnswerStatus
)

private data class ParentExamTrendPoint(
    val examId: String,
    val shortTitle: String,
    val studentScore: Double,
    val classAvgScore: Double
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentOpticalExamsSubScreen(
    student: Student,
    classRoom: ClassRoom?,
    publishedExams: List<OpticalExamDefinition>,
    studentResultsByExamId: Map<String, OpticalStudentScanResult>,
    isSyncing: Boolean,
    isDarkTheme: Boolean,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val canvasBg = CommDesignTokens.chatCanvasBackground(isDarkTheme)
    val cardBg = CommDesignTokens.cardSurface(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val mutedText = CommDesignTokens.secondaryText(isDarkTheme)

    val emerald = Color(0xFF10B981)
    val amber = Color(0xFFF59E0B)
    val blue = Color(0xFF2563EB)
    val rose = Color(0xFFE11D48)

    val orderedExams = remember(publishedExams) {
        OpticalLongitudinalAnalyticsEngine.sortExamsNewestFirst(publishedExams)
    }

    // 0 = Sınav Analizi (mevcut tek-sınav karnesi), 1 = Genel Gelişim (çoklu sınav bütünsel + ders takibi)
    var parentViewMode by remember(student.id) { mutableIntStateOf(0) }
    var showExamArchiveDialog by remember(student.id) { mutableStateOf(false) }

    var selectedExamId by remember(student.id, orderedExams.firstOrNull()?.id) {
        mutableStateOf(orderedExams.firstOrNull()?.id.orEmpty())
    }
    LaunchedEffect(orderedExams) {
        if (orderedExams.isNotEmpty() && orderedExams.none { it.id == selectedExamId }) {
            selectedExamId = orderedExams.first().id
        }
    }

    val selectedExam = remember(orderedExams, selectedExamId) {
        orderedExams.firstOrNull { it.id == selectedExamId } ?: orderedExams.firstOrNull()
    }
    val selectedResult = remember(selectedExam, studentResultsByExamId) {
        selectedExam?.let { studentResultsByExamId[it.id] }
    }
    val selectedEval: OpticalStudentEvaluation? = remember(selectedExam, selectedResult) {
        if (selectedExam != null && selectedResult != null) {
            val raw = OpticalExamAnalyticsEngine.evaluateStudent(selectedExam, selectedResult)
            val standing = selectedExam.publishedClassStats?.standingFor(selectedResult.studentId, selectedResult.studentNumber)
            raw.copy(classRank = standing?.rank ?: 0)
        } else null
    }

    val longitudinalReport = remember(student.id, student.fullName, student.studentNumber, orderedExams, studentResultsByExamId) {
        OpticalLongitudinalAnalyticsEngine.buildStudentLongitudinalReport(
            studentId = student.id,
            studentName = student.fullName,
            studentNumber = student.studentNumber,
            exams = orderedExams,
            studentResultsByExamId = studentResultsByExamId
        )
    }

    var selectedAnswerSubjectId by remember(selectedExam?.id) {
        mutableStateOf(selectedExam?.subjects?.firstOrNull()?.id.orEmpty())
    }
    var onlyWrongOrBlank by remember(selectedExam?.id) { mutableStateOf(false) }
    var isExportingPdf by remember { mutableStateOf(false) }

    // Çoklu sınav gelişim trendi (kronolojik sıra: eski -> yeni)
    val trendPoints = remember(orderedExams, studentResultsByExamId) {
        OpticalLongitudinalAnalyticsEngine.sortExamsChronological(orderedExams)
            .mapNotNull { exam ->
                val res = studentResultsByExamId[exam.id] ?: return@mapNotNull null
                val ev = OpticalExamAnalyticsEngine.evaluateStudent(exam, res)
                val classAvg = exam.publishedClassStats?.avgScore100 ?: ev.score100
                ParentExamTrendPoint(
                    examId = exam.id,
                    shortTitle = exam.title.take(14),
                    studentScore = ev.score100,
                    classAvgScore = classAvg
                )
            }
    }

    fun exportPersonalPdf(shareOnly: Boolean) {
        val exam = selectedExam ?: return
        val res = selectedResult ?: return
        val room = classRoom ?: return
        if (isExportingPdf) return
        isExportingPdf = true
        scope.launch {
            val pdfRes = withContext(Dispatchers.IO) {
                runCatching {
                    val syntheticReport = OpticalExamAnalyticsEngine.buildSyntheticReportForParent(
                        exam = exam,
                        studentResult = res,
                        stats = exam.publishedClassStats
                    )
                    OpticalReportPdfGenerator.exportIndividualReportCardsPdf(
                        context = context,
                        classRoom = room,
                        report = syntheticReport,
                        targetEvaluations = syntheticReport.evaluations,
                        forShareOnly = shareOnly
                    )
                }.getOrNull()
            }
            isExportingPdf = false
            if (pdfRes == null) {
                Toast.makeText(context, "Sonuç belgesi PDF'i oluşturulamadı.", Toast.LENGTH_SHORT).show()
            } else if (shareOnly || !pdfRes.savedToDownloads) {
                OpticalSheetPdfGenerator.openSharePdfIntent(context, pdfRes.uri, "Kişisel Sınav Sonuç Belgesini Paylaş")
            } else {
                Toast.makeText(context, "İndirilenler/BIRIZ klasörüne kaydedildi: ${pdfRes.fileName}", Toast.LENGTH_LONG).show()
                OpticalSheetPdfGenerator.openViewPdfIntent(context, pdfRes.uri)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasBg)
            .testTag("screen_parent_optical_exams")
    ) {
        // 1. ÜST OCEAN-TEAL STUDIO BAŞLIK KARTI + MOD SEÇİCİ
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.Transparent,
                shadowElevation = if (isDarkTheme) 0.dp else 5.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CommDesignTokens.heroGradient(isDarkTheme))
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.08f),
                                radius = size.height * 0.9f,
                                center = Offset(size.width * 0.92f, size.height * 0.1f)
                            )
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.18f),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.FactCheck,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Sınavlar",
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                                Text(
                                    text = "${student.fullName} • ${orderedExams.size} Sınav",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White.copy(alpha = 0.82f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Surface(
                            onClick = { if (!isSyncing) onRefresh() },
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("btn_refresh_parent_exams")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isSyncing) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = "Sınavları Yenile",
                                        tint = Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (orderedExams.isNotEmpty()) {
                val activeAccent = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = OpticalDesignTokens.subtleFill(isDarkTheme),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            Triple(0, "Sınav Analizi", Icons.Default.FactCheck),
                            Triple(1, "Genel Gelişim", Icons.Default.AutoGraph)
                        ).forEach { (idx, label, icon) ->
                            val selected = parentViewMode == idx
                            Surface(
                                onClick = { parentViewMode = idx },
                                shape = RoundedCornerShape(11.dp),
                                color = if (selected) activeAccent else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("parent_exams_mode_$idx")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) Color.White else mutedText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = if (selected) Color.White else mutedText,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (parentViewMode == 1 && orderedExams.isNotEmpty()) {
            OpticalStudentLongitudinalView(
                report = longitudinalReport,
                isDarkTheme = isDarkTheme,
                onOpenExamAnalysis = { clickedExam ->
                    selectedExamId = clickedExam.id
                    parentViewMode = 0
                },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // BOŞ DURUM: Henüz yayınlanmış sınav yok
                if (orderedExams.isEmpty()) {
                    item(key = "parent_exams_empty") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, cardBorder),
                            shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(CommDesignTokens.heroGradient(isDarkTheme)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Analytics,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                                Text(
                                    text = "Yayınlanmış sınav yok",
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = primaryText,
                                    textAlign = TextAlign.Center
                                )
                                OutlinedButton(
                                    onClick = onRefresh,
                                    enabled = !isSyncing,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Yenile", fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                    return@LazyColumn
                }

                // 2. SINAV SEÇİCİ ŞERİDİ (En güncel en başta + Onlarca sınav için Tümü arşivi)
                item(key = "parent_exams_selector") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (orderedExams.size >= 4) {
                            Surface(
                                onClick = { showExamArchiveDialog = true },
                                shape = RoundedCornerShape(14.dp),
                                color = OpticalDesignTokens.subtleFill(isDarkTheme),
                                border = BorderStroke(1.dp, cardBorder),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_parent_exam_archive")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = "Tüm Sınavları Listele",
                                        tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Tümü (${orderedExams.size})",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                    )
                                }
                            }
                        }
                        orderedExams.forEach { ex ->
                            val isSelected = ex.id == selectedExam?.id
                            val childRes = studentResultsByExamId[ex.id]
                            val quickScore = remember(ex, childRes) {
                                childRes?.let { OpticalExamAnalyticsEngine.evaluateStudent(ex, it).score100 }
                            }
                            Surface(
                                onClick = { selectedExamId = ex.id },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) {
                                    if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                } else cardBg,
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) Color.Transparent else cardBorder
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("parent_exam_chip_${ex.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column {
                                Text(
                                    text = ex.title,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isSelected) Color.White else primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = ex.examDateYmd.ifBlank { ex.gradeBadge },
                                    fontSize = 10.sp,
                                    color = if (isSelected) Color.White.copy(alpha = 0.8f) else mutedText
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = when {
                                    quickScore == null -> Color.Gray.copy(alpha = 0.2f)
                                    isSelected -> Color.White.copy(alpha = 0.22f)
                                    quickScore >= 85.0 -> emerald.copy(alpha = 0.16f)
                                    quickScore >= 70.0 -> blue.copy(alpha = 0.16f)
                                    else -> amber.copy(alpha = 0.18f)
                                }
                            ) {
                                Text(
                                    text = quickScore?.let { OpticalExamAnalyticsEngine.formatDecimalTr(it, 1) } ?: "—",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = when {
                                        quickScore == null -> if (isSelected) Color.White else mutedText
                                        isSelected -> Color.White
                                        quickScore >= 85.0 -> emerald
                                        quickScore >= 70.0 -> blue
                                        else -> amber
                                    },
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. ÇOKLU SINAV GELİŞİM GRAFİĞİ (2+ sınavda sonucu varsa)
        if (trendPoints.size >= 2) {
            item(key = "parent_exams_trend_chart") {
                ParentExamTrendCard(
                    points = trendPoints,
                    isDarkTheme = isDarkTheme,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    primaryText = primaryText,
                    mutedText = mutedText
                )
            }
        }

        val exam = selectedExam ?: return@LazyColumn
        val stats = exam.publishedClassStats

        // 4. SEÇİLİ SINAVDA ÖĞRENCİ KATILMADIYSA BİLGİ KARTI
        if (selectedResult == null || selectedEval == null) {
            item(key = "parent_exam_no_participation_${exam.id}") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = amber,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = exam.title,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Bu sınav için ${student.fullName} adına okutulmuş optik form sonucu bulunmuyor. Öğrenciniz sınava sonradan katıldıysa veya kağıdı yeni okutuluyorsa öğretmeniniz sonuçları güncellediğinde burada görünecektir.",
                            fontSize = 12.5.sp,
                            color = mutedText,
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        )
                        if (stats != null && stats.participantCount > 0) {
                            HorizontalDivider(color = cardBorder)
                            Text(
                                text = "Sınıf Geneli Özet: ${stats.participantCount} Katılımcı • Ort. Puan: ${OpticalExamAnalyticsEngine.formatDecimalTr(stats.avgScore100, 1)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryText
                            )
                        }
                    }
                }
            }
            return@LazyColumn
        }

        // =========================================================================
        // 5. RESMİ KİŞİSEL SINAV SONUÇ BELGESİ HERO KARTI
        // =========================================================================
        item(key = "parent_exam_scorecard_hero_${exam.id}") {
            val scoreColor = when {
                selectedEval.score100 >= 85.0 -> emerald
                selectedEval.score100 >= 70.0 -> Color(0xFF38BDF8)
                selectedEval.score100 >= 50.0 -> amber
                else -> rose
            }
            val performanceLabel = when {
                selectedEval.score100 >= 85.0 -> "Üstün Başarı"
                selectedEval.score100 >= 70.0 -> "İyi Düzey"
                selectedEval.score100 >= 50.0 -> "Gelişmekte"
                else -> "Destek Gerekiyor"
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = cardBg,
                border = BorderStroke(1.2.dp, cardBorder),
                shadowElevation = if (isDarkTheme) 0.dp else 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("parent_exam_scorecard_hero")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Üst Resmi Belge Şeridi (Ocean-Teal Studio)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CommDesignTokens.heroGradient(isDarkTheme))
                            .drawBehind {
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.08f),
                                    radius = size.height * 0.72f,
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
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Verified,
                                            contentDescription = null,
                                            tint = Color(0xFF5EEAD4),
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "KİŞİSEL SINAV SONUÇ BELGESİ",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color(0xFFCCFBF1),
                                            letterSpacing = 0.6.sp
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = scoreColor.copy(alpha = 0.22f)
                                ) {
                                    Text(
                                        text = performanceLabel,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (exam.isTestPreviewActive) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFF59E0B).copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, Color(0xFFFCD34D).copy(alpha = 0.55f))
                                ) {
                                    Text(
                                        text = "TEST ÖNİZLEME • Bu sınav yalnızca seçili test hesabında görünür (sınıfa henüz yayınlanmadı)",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFEF3C7),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = exam.title,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White
                                )
                                Text(
                                    text = listOfNotNull(
                                        exam.examDateYmd.takeIf { it.isNotBlank() },
                                        "${selectedResult.booklet} Kitapçığı",
                                        "${exam.totalQuestions} Soru",
                                        exam.penaltyRule.label
                                    ).joinToString(" • "),
                                    fontSize = 11.5.sp,
                                    color = Color(0xFFCBD5E1)
                                )
                            }

                            // Öğrenci Kimliği + Dairesel Puan Göstergesi
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = student.fullName.uppercase(Locale("tr", "TR")),
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val classLabel = classRoom?.let { "${it.gradeLevel}/${it.section}" }
                                    val numberLabel = student.studentNumber.takeIf { it.isNotBlank() }?.let { "No: $it" }
                                    Text(
                                        text = listOfNotNull(classLabel, numberLabel).joinToString("  •  "),
                                        fontSize = 12.sp,
                                        color = Color(0xFF93C5FD)
                                    )

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        HeroMiniPill("Doğru", "${selectedEval.totalCorrect}", Color(0xFF34D399))
                                        HeroMiniPill("Yanlış", "${selectedEval.totalWrong}", Color(0xFFFB7185))
                                        HeroMiniPill("Boş", "${selectedEval.totalBlank}", Color(0xFFCBD5E1))
                                    }
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                // Dairesel Puan Göstergesi (0–100)
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.size(92.dp)
                                ) {
                                    val sweep = ((selectedEval.score100 / 100.0).coerceIn(0.0, 1.0) * 360.0).toFloat()
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val strokePx = 8.dp.toPx()
                                        val inset = strokePx / 2f
                                        drawArc(
                                            color = Color.White.copy(alpha = 0.16f),
                                            startAngle = -90f,
                                            sweepAngle = 360f,
                                            useCenter = false,
                                            topLeft = Offset(inset, inset),
                                            size = Size(size.width - strokePx, size.height - strokePx),
                                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                        )
                                        drawArc(
                                            color = scoreColor,
                                            startAngle = -90f,
                                            sweepAngle = sweep,
                                            useCenter = false,
                                            topLeft = Offset(inset, inset),
                                            size = Size(size.width - strokePx, size.height - strokePx),
                                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = OpticalExamAnalyticsEngine.formatDecimalTr(selectedEval.score100, 1),
                                            fontSize = 21.sp,
                                            fontWeight = FontWeight.Black,
                                            color = Color.White
                                        )
                                        Text(
                                            text = "${OpticalExamAnalyticsEngine.formatDecimalTr(selectedEval.totalNet, 2)} Net",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFFBAE6FD)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Alt PDF İndir / Paylaş Şeridi
                    if (classRoom != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CommGradientActionButton(
                                text = "Sonuç Belgesi PDF",
                                icon = Icons.Default.PictureAsPdf,
                                gradient = CommDesignTokens.heroGradient(isDarkTheme),
                                enabled = !isExportingPdf,
                                onClick = { exportPersonalPdf(shareOnly = false) },
                                modifier = Modifier
                                    .weight(1.25f)
                                    .testTag("btn_parent_exam_pdf_download")
                            )
                            OutlinedButton(
                                onClick = { exportPersonalPdf(shareOnly = true) },
                                enabled = !isExportingPdf,
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(0.85f)
                                    .heightIn(min = 48.dp)
                                    .testTag("btn_parent_exam_pdf_share")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Paylaş", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 6. SINIF KARŞILAŞTIRMASI, DERECE, YÜZDELİK DİLİM & PUAN DAĞILIMI
        // =========================================================================
        if (stats != null && stats.participantCount > 0) {
            item(key = "parent_exam_class_comparison_${exam.id}") {
                ParentExamClassComparisonCard(
                    studentEval = selectedEval,
                    studentResult = selectedResult,
                    stats = stats,
                    isDarkTheme = isDarkTheme,
                    cardBg = cardBg,
                    cardBorder = cardBorder,
                    primaryText = primaryText,
                    mutedText = mutedText
                )
            }
        }

        // =========================================================================
        // 7. DERS BAZLI BAŞARI KARNESİ & KOÇLUK ÖZETİ
        // =========================================================================
        item(key = "parent_exam_subjects_card_${exam.id}") {
            ParentExamSubjectBreakdownCard(
                studentEval = selectedEval,
                classSubjectStats = stats?.subjectAverages.orEmpty(),
                isDarkTheme = isDarkTheme,
                cardBg = cardBg,
                cardBorder = cardBorder,
                primaryText = primaryText,
                mutedText = mutedText
            )
        }

        // =========================================================================
        // 8. SORU BAZLI OPTİK CEVAP KARNESİ (CEVAP ANAHTARI & SINIF BAŞARI %)
        // =========================================================================
        item(key = "parent_exam_answers_review_${exam.id}") {
            val activeSubjId = selectedAnswerSubjectId.takeIf { id -> exam.subjects.any { it.id == id } }
                ?: exam.subjects.firstOrNull()?.id.orEmpty()
            val activeSubject = exam.subjects.firstOrNull { it.id == activeSubjId }
            val allAnswersForSubject = remember(exam, selectedResult, activeSubjId) {
                val subj = exam.subjects.firstOrNull { it.id == activeSubjId } ?: return@remember emptyList()
                val keyList = exam.answerKeyFor(selectedResult.booklet, subj.id)
                val givenList = selectedResult.answersBySubject[subj.id].orEmpty()
                List(subj.questionCount) { idx ->
                    val expected = keyList.getOrElse(idx) { "" }.trim().uppercase(Locale.US)
                    val given = givenList.getOrElse(idx) { "" }.trim().uppercase(Locale.US)
                    val status = when {
                        given.isEmpty() -> ParentAnswerStatus.BLANK
                        given == OpticalExamAnalyticsEngine.DOUBLE_MARK_TOKEN -> ParentAnswerStatus.DOUBLE_MARKED
                        expected.isEmpty() -> ParentAnswerStatus.NO_KEY
                        given == expected -> ParentAnswerStatus.CORRECT
                        else -> ParentAnswerStatus.WRONG
                    }
                    ParentQuestionAnswerRow(
                        questionNumber = exam.displayQuestionNumber(subj.id, idx),
                        localIndex = idx,
                        expectedChoice = expected,
                        givenChoice = given,
                        status = status
                    )
                }
            }
            val displayedAnswers = remember(allAnswersForSubject, onlyWrongOrBlank) {
                if (onlyWrongOrBlank) {
                    allAnswersForSubject.filter { it.status != ParentAnswerStatus.CORRECT }
                } else {
                    allAnswersForSubject
                }
            }
            val classQuestionPercents = stats?.questionSuccessPercents?.get(activeSubjId).orEmpty()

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
                            .background(CommDesignTokens.OceanTeal)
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
                            Text(
                                text = "Optik Cevap Karnesi",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Black,
                                color = primaryText
                            )
                            if (activeSubject != null) {
                                val wrongBlankCnt = allAnswersForSubject.count { it.status != ParentAnswerStatus.CORRECT }
                                Text(
                                    text = "$wrongBlankCnt eksik / ${activeSubject.questionCount}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = mutedText
                                )
                            }
                        }

                        // Ders Seçim Çipleri (CommFilterPill)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            exam.subjects.forEach { subj ->
                                val chipLabel = if (exam.isContinuousMiniExam && exam.subjects.size > 1) {
                                    "${subj.name} (${exam.subjectQuestionRangeLabel(subj.id)})"
                                } else {
                                    subj.name
                                }
                                CommFilterPill(
                                    label = chipLabel,
                                    selected = subj.id == activeSubjId,
                                    isDark = isDarkTheme,
                                    accentColor = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanNavy,
                                    onClick = { selectedAnswerSubjectId = subj.id }
                                )
                            }
                        }

                        // Sadece Yanlış & Boşlar Filtresi (CommFilterPill)
                        CommFilterPill(
                            label = "Sadece Yanlış & Boşlar",
                            selected = onlyWrongOrBlank,
                            isDark = isDarkTheme,
                            accentColor = rose,
                            onClick = { onlyWrongOrBlank = !onlyWrongOrBlank }
                        )

                    if (displayedAnswers.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = emerald.copy(alpha = if (isDarkTheme) 0.18f else 0.10f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = emerald)
                                Text(
                                    text = "Harika! Bu derste yanlış veya boş bırakılan soru yok.",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = emerald
                                )
                            }
                        }
                    } else {
                        // Tablo Başlığı
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isDarkTheme) Color(0xFF17253D) else Color(0xFFF1F5F9))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Soru", fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = mutedText, modifier = Modifier.width(42.dp))
                            Text("Anahtar", fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = mutedText, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                            Text("Öğrenci", fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = mutedText, textAlign = TextAlign.Center, modifier = Modifier.weight(1.15f))
                            Text("Durum", fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = mutedText, textAlign = TextAlign.Center, modifier = Modifier.weight(1.1f))
                            Text("Sınıf %", fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = mutedText, textAlign = TextAlign.End, modifier = Modifier.width(56.dp))
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            displayedAnswers.forEach { qa ->
                                val (statusText, statusColor) = when (qa.status) {
                                    ParentAnswerStatus.CORRECT -> "✓ Doğru" to emerald
                                    ParentAnswerStatus.WRONG -> "✕ Yanlış" to rose
                                    ParentAnswerStatus.DOUBLE_MARKED -> "⚠ Çift" to amber
                                    ParentAnswerStatus.BLANK -> "○ Boş" to mutedText
                                    ParentAnswerStatus.NO_KEY -> "• —" to mutedText
                                }
                                val classPct = classQuestionPercents.getOrNull(qa.localIndex)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when (qa.status) {
                                                ParentAnswerStatus.CORRECT -> emerald.copy(alpha = if (isDarkTheme) 0.10f else 0.06f)
                                                ParentAnswerStatus.WRONG -> rose.copy(alpha = if (isDarkTheme) 0.14f else 0.07f)
                                                ParentAnswerStatus.DOUBLE_MARKED -> amber.copy(alpha = if (isDarkTheme) 0.14f else 0.08f)
                                                else -> if (isDarkTheme) Color(0xFF101C32) else Color(0xFFF8FAFC)
                                            }
                                        )
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${qa.questionNumber}.",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = primaryText,
                                        modifier = Modifier.width(42.dp)
                                    )
                                    Text(
                                        text = qa.expectedChoice.ifBlank { "—" },
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Black,
                                        color = primaryText,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = buildAnnotatedString {
                                            when (qa.status) {
                                                ParentAnswerStatus.CORRECT -> {
                                                    withStyle(SpanStyle(color = emerald, fontWeight = FontWeight.Black)) {
                                                        append("✓ ${qa.givenChoice}")
                                                    }
                                                }
                                                ParentAnswerStatus.WRONG -> {
                                                    withStyle(
                                                        SpanStyle(
                                                            color = rose,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            textDecoration = TextDecoration.LineThrough
                                                        )
                                                    ) { append(qa.givenChoice) }
                                                    if (qa.expectedChoice.isNotBlank()) {
                                                        withStyle(SpanStyle(color = mutedText, fontWeight = FontWeight.Normal)) {
                                                            append(" → ")
                                                        }
                                                        withStyle(SpanStyle(color = emerald, fontWeight = FontWeight.Black)) {
                                                            append(qa.expectedChoice)
                                                        }
                                                    }
                                                }
                                                ParentAnswerStatus.DOUBLE_MARKED -> {
                                                    withStyle(
                                                        SpanStyle(
                                                            color = amber,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            textDecoration = TextDecoration.LineThrough
                                                        )
                                                    ) { append("Çift") }
                                                    if (qa.expectedChoice.isNotBlank()) {
                                                        withStyle(SpanStyle(color = mutedText, fontWeight = FontWeight.Normal)) {
                                                            append(" → ")
                                                        }
                                                        withStyle(SpanStyle(color = emerald, fontWeight = FontWeight.Black)) {
                                                            append(qa.expectedChoice)
                                                        }
                                                    }
                                                }
                                                ParentAnswerStatus.BLANK -> {
                                                    withStyle(SpanStyle(color = mutedText, fontWeight = FontWeight.Bold)) {
                                                        append("Boş")
                                                    }
                                                    if (qa.expectedChoice.isNotBlank()) {
                                                        withStyle(SpanStyle(color = mutedText, fontWeight = FontWeight.Normal)) {
                                                            append(" → ")
                                                        }
                                                        withStyle(SpanStyle(color = emerald, fontWeight = FontWeight.Black)) {
                                                            append(qa.expectedChoice)
                                                        }
                                                    }
                                                }
                                                ParentAnswerStatus.NO_KEY -> {
                                                    withStyle(SpanStyle(color = mutedText, fontWeight = FontWeight.Bold)) {
                                                        append(qa.givenChoice.ifBlank { "—" })
                                                    }
                                                }
                                            }
                                        },
                                        fontSize = 12.5.sp,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1.15f)
                                    )
                                    Text(
                                        text = statusText,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = statusColor,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.weight(1.1f)
                                    )
                                    Text(
                                        text = classPct?.let { "%${it.toInt()}" } ?: "—",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = mutedText,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.width(56.dp)
                                    )
                                }
                            }
                        }
                    }
                }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(36.dp)) }
            }
        }
    }

    if (showExamArchiveDialog) {
        OpticalExamArchiveDialog(
            title = "Tüm Sınavlar (${student.fullName})",
            examsNewestFirst = orderedExams,
            selectedExamId = selectedExam?.id.orEmpty(),
            isDarkTheme = isDarkTheme,
            showPublishFilter = false,
            badgeProvider = { ex ->
                val res = studentResultsByExamId[ex.id]
                val ev = res?.let { OpticalExamAnalyticsEngine.evaluateStudent(ex, it) }
                val classAvg = ex.publishedClassStats?.avgScore100
                if (ev != null) {
                    val c = when {
                        ev.score100 >= 85.0 -> emerald
                        ev.score100 >= 70.0 -> blue
                        ev.score100 >= 50.0 -> amber
                        else -> rose
                    }
                    OpticalArchiveExamBadge(
                        primaryText = OpticalExamAnalyticsEngine.formatDecimalTr(ev.score100, 1),
                        secondaryText = classAvg?.let { "Sınıf ${OpticalExamAnalyticsEngine.formatDecimalTr(it, 1)}" },
                        accentColor = c
                    )
                } else {
                    OpticalArchiveExamBadge(
                        primaryText = "Katılmadı",
                        secondaryText = classAvg?.let { "Sınıf ${OpticalExamAnalyticsEngine.formatDecimalTr(it, 1)}" },
                        accentColor = mutedText
                    )
                }
            },
            onSelectExam = { picked ->
                selectedExamId = picked.id
                parentViewMode = 0
            },
            onDismiss = { showExamArchiveDialog = false }
        )
    }
}

@Composable
private fun HeroMiniPill(label: String, value: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color.White.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(value, fontSize = 12.sp, fontWeight = FontWeight.Black, color = color)
            Text(label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFE2E8F0))
        }
    }
}

@Composable
private fun ParentExamClassComparisonCard(
    studentEval: OpticalStudentEvaluation,
    studentResult: OpticalStudentScanResult,
    stats: PublishedOpticalExamStats,
    isDarkTheme: Boolean,
    cardBg: Color,
    cardBorder: Color,
    primaryText: Color,
    mutedText: Color
) {
    val standing = stats.standingFor(studentResult.studentId, studentResult.studentNumber)
    val scoreDelta = OpticalExamAnalyticsEngine.round2(studentEval.score100 - stats.avgScore100)
    val isAboveAvg = scoreDelta >= 0.0
    val emerald = Color(0xFF10B981)
    val blue = Color(0xFF2563EB)
    val amber = Color(0xFFF59E0B)
    val rose = Color(0xFFE11D48)

    val studentBucketKey = when {
        studentEval.score100 >= 85.0 -> "85-100"
        studentEval.score100 >= 70.0 -> "70-84"
        studentEval.score100 >= 50.0 -> "50-69"
        else -> "0-49"
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = if (isDarkTheme) 0.dp else 1.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("parent_exam_class_comparison_card")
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
                    .background(CommDesignTokens.AmberGold)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = null,
                        tint = CommDesignTokens.AmberGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Sınıf Karşılaştırması (${stats.participantCount})",
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Black,
                        color = primaryText
                    )
                }

            // 3 Ana Karşılaştırma Kutusu
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ComparisonKpiBox(
                    title = "Sınıf Sırası",
                    value = if (standing != null && standing.rank > 0) "${standing.rank} / ${stats.participantCount}" else "—",
                    accent = blue,
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.weight(1f)
                )
                ComparisonKpiBox(
                    title = "Yüzdelik Dilim",
                    value = if (standing != null && standing.percentile > 0.0) "İlk %${standing.percentile.toInt().coerceAtLeast(1)}" else "—",
                    accent = Color(0xFF7C3AED),
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.weight(1f)
                )
                val deltaPrefix = if (isAboveAvg) "+" else ""
                ComparisonKpiBox(
                    title = "Ort. Farkı",
                    value = "$deltaPrefix${OpticalExamAnalyticsEngine.formatDecimalTr(scoreDelta, 1)}",
                    accent = if (isAboveAvg) emerald else rose,
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.weight(1f)
                )
            }

            // Anonim Sınıf Referans Değerleri (Ort / Medyan / Max / Min)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isDarkTheme) Color(0xFF111E35) else Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, cardBorder.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    BenchmarkMiniStat("Sınıf Ort.", OpticalExamAnalyticsEngine.formatDecimalTr(stats.avgScore100, 1), primaryText, mutedText)
                    BenchmarkMiniStat("Ortanca", OpticalExamAnalyticsEngine.formatDecimalTr(stats.medianScore100, 1), primaryText, mutedText)
                    BenchmarkMiniStat("En Yüksek", OpticalExamAnalyticsEngine.formatDecimalTr(stats.highestScore100, 1), emerald, mutedText)
                    BenchmarkMiniStat("En Düşük", OpticalExamAnalyticsEngine.formatDecimalTr(stats.lowestScore100, 1), mutedText, mutedText)
                }
            }

            // Çoklu şube varsa şube içi sıralama bandı
            if (stats.sectionSummaries.size > 1 && standing != null && standing.sectionLabel.isNotBlank() && standing.sectionRank > 0) {
                val secInfo = stats.sectionSummaries.firstOrNull { it.sectionLabel.equals(standing.sectionLabel, ignoreCase = true) }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BirizTurquoise.copy(alpha = if (isDarkTheme) 0.16f else 0.10f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Şube ${standing.sectionLabel} Sırası: ${standing.sectionRank} / ${standing.sectionParticipantCount}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText
                        )
                        if (secInfo != null) {
                            Text(
                                text = "Şube Ort: ${OpticalExamAnalyticsEngine.formatDecimalTr(secInfo.avgScore100, 1)}",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = BirizTurquoise
                            )
                        }
                    }
                }
            }

            // Sınıf Puan Dağılımı & "Çocuğunuz Burada" Vurgusu
            if (stats.scoreBuckets.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Sınıf Başarı Dağılımı & Çocuğunuzun Konumu",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = mutedText
                    )
                    val orderedBuckets = listOf(
                        Triple("85-100", "Pekiyi", emerald),
                        Triple("70-84", "İyi", blue),
                        Triple("50-69", "Orta", amber),
                        Triple("0-49", "Destek", rose)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        orderedBuckets.forEach { (key, label, color) ->
                            val cnt = stats.scoreBuckets[key] ?: 0
                            val isChildHere = key == studentBucketKey
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isChildHere) color.copy(alpha = if (isDarkTheme) 0.28f else 0.16f)
                                else if (isDarkTheme) Color(0xFF101C32) else Color(0xFFF8FAFC),
                                border = BorderStroke(
                                    width = if (isChildHere) 1.8.dp else 1.dp,
                                    color = if (isChildHere) color else cardBorder.copy(alpha = 0.7f)
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "$cnt kişi",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Black,
                                        color = if (isChildHere) color else primaryText
                                    )
                                    Text(
                                        text = key,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = mutedText
                                    )
                                    Text(
                                        text = if (isChildHere) "★ Burada" else label,
                                        fontSize = 9.5.sp,
                                        fontWeight = if (isChildHere) FontWeight.ExtraBold else FontWeight.Medium,
                                        color = if (isChildHere) color else mutedText,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun ComparisonKpiBox(
    title: String,
    value: String,
    accent: Color,
    isDarkTheme: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = accent.copy(alpha = if (isDarkTheme) 0.18f else 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = value,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                color = if (isDarkTheme) Color.White else accent,
                maxLines = 1
            )
            Text(
                text = title,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDarkTheme) Color(0xFFCBD5E1) else Color(0xFF475569),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BenchmarkMiniStat(label: String, value: String, valueColor: Color, mutedText: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = valueColor)
        Text(label, fontSize = 10.sp, color = mutedText)
    }
}

@Composable
private fun ParentExamSubjectBreakdownCard(
    studentEval: OpticalStudentEvaluation,
    classSubjectStats: List<PublishedSubjectClassStat>,
    isDarkTheme: Boolean,
    cardBg: Color,
    cardBorder: Color,
    primaryText: Color,
    mutedText: Color
) {
    val emerald = Color(0xFF10B981)
    val amber = Color(0xFFF59E0B)
    val rose = Color(0xFFE11D48)

    val strongest = remember(studentEval.subjectScores) {
        studentEval.subjectScores.maxByOrNull { it.scorePercent }
    }
    val focusArea = remember(studentEval.subjectScores) {
        studentEval.subjectScores.minByOrNull { it.scorePercent }
            ?.takeIf { it.subjectId != strongest?.subjectId || it.scorePercent < 80.0 }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = if (isDarkTheme) 0.dp else 1.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("parent_exam_subjects_card")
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
                    .background(CommDesignTokens.Emerald)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Ders Bazlı Başarı",
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Black,
                    color = primaryText
                )

            // Akıllı Koçluk Özeti (En Güçlü Ders & Öncelikli Çalışma Alanı)
            if (strongest != null && studentEval.subjectScores.size >= 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = emerald.copy(alpha = if (isDarkTheme) 0.16f else 0.09f),
                        border = BorderStroke(1.dp, emerald.copy(alpha = 0.4f)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("🌟 En Güçlü Ders", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = emerald)
                            Text(
                                text = strongest.subjectName,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = primaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "%${strongest.scorePercent.toInt()} • ${OpticalExamAnalyticsEngine.formatDecimalTr(strongest.net, 2)} Net",
                                fontSize = 11.sp,
                                color = mutedText
                            )
                        }
                    }
                    if (focusArea != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = amber.copy(alpha = if (isDarkTheme) 0.16f else 0.10f),
                            border = BorderStroke(1.dp, amber.copy(alpha = 0.45f)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text("🎯 Gelişim Alanı", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = amber)
                                Text(
                                    text = focusArea.subjectName,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "%${focusArea.scorePercent.toInt()} • ${focusArea.wrong + focusArea.blank} eksik soru",
                                    fontSize = 11.sp,
                                    color = mutedText
                                )
                            }
                        }
                    }
                }
            }

            // Her Dersin Detaylı Karşılaştırma Satırı
            studentEval.subjectScores.forEach { subj ->
                val classStat = classSubjectStats.firstOrNull { it.subjectId == subj.subjectId }
                val netDiff = classStat?.let { OpticalExamAnalyticsEngine.round2(subj.net - it.avgNet) }
                val diffPositive = (netDiff ?: 0.0) >= 0.0

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isDarkTheme) Color(0xFF101C32) else Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, cardBorder.copy(alpha = 0.7f)),
                    modifier = Modifier.fillMaxWidth()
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = subj.subjectName,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = primaryText
                                )
                                Text(
                                    text = "${subj.questionCount} Soru  •  ${subj.correct}D  ${subj.wrong}Y  ${subj.blank}B",
                                    fontSize = 11.sp,
                                    color = mutedText
                                )
                            }
                            if (netDiff != null) {
                                val diffColor = if (diffPositive) emerald else rose
                                val sign = if (diffPositive) "+" else ""
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = diffColor.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "$sign${OpticalExamAnalyticsEngine.formatDecimalTr(netDiff, 1)} Net",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = diffColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        // Çift Karşılaştırma Çubuğu: Öğrenci vs Sınıf Ortalaması
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Öğrenci", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BirizTurquoise)
                                Text(
                                    text = "${OpticalExamAnalyticsEngine.formatDecimalTr(subj.net, 2)} Net (%${subj.scorePercent.toInt()})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = primaryText
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (subj.scorePercent / 100.0).toFloat().coerceIn(0f, 1f) },
                                color = BirizTurquoise,
                                trackColor = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFE2E8F0),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )

                            if (classStat != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Sınıf Ort.", fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = mutedText)
                                    Text(
                                        text = "${OpticalExamAnalyticsEngine.formatDecimalTr(classStat.avgNet, 2)} Net (%${classStat.successPercent.toInt()})  •  En Yüksek: ${OpticalExamAnalyticsEngine.formatDecimalTr(classStat.highestNet, 1)}",
                                        fontSize = 10.5.sp,
                                        color = mutedText
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { (classStat.successPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                                    color = amber.copy(alpha = 0.85f),
                                    trackColor = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFE2E8F0),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun ParentExamTrendCard(
    points: List<ParentExamTrendPoint>,
    isDarkTheme: Boolean,
    cardBg: Color,
    cardBorder: Color,
    primaryText: Color,
    mutedText: Color
) {
    val latest = points.last()
    val prev = points[points.lastIndex - 1]
    val delta = OpticalExamAnalyticsEngine.round2(latest.studentScore - prev.studentScore)
    val emerald = Color(0xFF10B981)
    val amber = Color(0xFFF59E0B)
    val rose = Color(0xFFE11D48)
    val deltaColor = if (delta >= 0.0) emerald else rose

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = cardBg,
        border = BorderStroke(1.dp, cardBorder),
        shadowElevation = if (isDarkTheme) 0.dp else 1.5.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("parent_exam_trend_card")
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
                    .background(CommDesignTokens.Sky)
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
                        Icon(Icons.Default.TrendingUp, contentDescription = null, tint = CommDesignTokens.OceanTeal, modifier = Modifier.size(20.dp))
                        Text("Gelişim Trendi (${points.size} Sınav)", fontSize = 14.sp, fontWeight = FontWeight.Black, color = primaryText)
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = deltaColor.copy(alpha = 0.14f)
                    ) {
                        val sign = if (delta >= 0.0) "+" else ""
                        Text(
                            text = "$sign${OpticalExamAnalyticsEngine.formatDecimalTr(delta, 1)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = deltaColor,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }

            // Çizgi Grafiği (Canvas)
            val gridLineColor = if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color(0xFFE2E8F0)
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                val w = size.width
                val h = size.height
                val padX = 14.dp.toPx()
                val padY = 10.dp.toPx()
                val usableW = (w - padX * 2).coerceAtLeast(1f)
                val usableH = (h - padY * 2).coerceAtLeast(1f)

                // Yatay referans çizgileri (25, 50, 75, 100)
                listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                    val y = padY + usableH * (1f - frac)
                    drawLine(gridLineColor, Offset(padX, y), Offset(w - padX, y), strokeWidth = 1.dp.toPx())
                }

                val stepX = if (points.size > 1) usableW / (points.size - 1) else 0f

                // Sınıf ortalaması kesikli çizgi
                val classPath = Path()
                points.forEachIndexed { idx, pt ->
                    val x = padX + idx * stepX
                    val y = padY + usableH * (1f - (pt.classAvgScore / 100.0).toFloat().coerceIn(0f, 1f))
                    if (idx == 0) classPath.moveTo(x, y) else classPath.lineTo(x, y)
                }
                drawPath(
                    path = classPath,
                    color = amber,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                )

                // Öğrenci puan çizgisi
                val studentPath = Path()
                points.forEachIndexed { idx, pt ->
                    val x = padX + idx * stepX
                    val y = padY + usableH * (1f - (pt.studentScore / 100.0).toFloat().coerceIn(0f, 1f))
                    if (idx == 0) studentPath.moveTo(x, y) else studentPath.lineTo(x, y)
                }
                drawPath(
                    path = studentPath,
                    color = BirizTurquoise,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )

                // Veri noktaları
                points.forEachIndexed { idx, pt ->
                    val x = padX + idx * stepX
                    val yS = padY + usableH * (1f - (pt.studentScore / 100.0).toFloat().coerceIn(0f, 1f))
                    drawCircle(color = cardBg, radius = 5.5.dp.toPx(), center = Offset(x, yS))
                    drawCircle(color = BirizTurquoise, radius = 4.dp.toPx(), center = Offset(x, yS))
                }
            }

            // Lejant
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(BirizTurquoise))
                    Text("Öğrenci Puanı", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = primaryText)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(amber))
                    Text("Sınıf Ortalaması", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = mutedText)
                }
            }
        }
        }
    }
}
