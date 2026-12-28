package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingFlat
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalLongitudinalAnalyticsEngine
import com.example.data.model.OpticalStudentExamPoint
import com.example.data.model.OpticalStudentLongitudinalReport
import com.example.data.model.OpticalStudentSubjectProgress
import com.example.ui.theme.BirizTurquoise
import java.util.Locale
import kotlin.math.abs

/**
 * Sınav Arşivi / Hızlı Seçici diyalogunda her sınav satırı için hafif özet verisi.
 */
data class OpticalArchiveExamBadge(
    val primaryText: String,
    val secondaryText: String? = null,
    val accentColor: Color
)

/**
 * Onlarca sınavı en güncel olanı en başta olacak şekilde aramalı ve filtreli seçmeye yarayan ortak diyalog.
 * Hem Öğretmen hem Veli ekranlarında kullanılır.
 */
@Composable
fun OpticalExamArchiveDialog(
    title: String,
    examsNewestFirst: List<OpticalExamDefinition>,
    selectedExamId: String,
    isDarkTheme: Boolean,
    showPublishFilter: Boolean = false,
    badgeProvider: (OpticalExamDefinition) -> OpticalArchiveExamBadge,
    onSelectExam: (OpticalExamDefinition) -> Unit,
    onDismiss: () -> Unit
) {
    val surfaceBg = if (isDarkTheme) Color(0xFF0F1E36) else Color.White
    val cardBg = OpticalDesignTokens.cardSurface(isDarkTheme)
    val cardBorder = OpticalDesignTokens.cardBorder(isDarkTheme)
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val mutedText = CommDesignTokens.secondaryText(isDarkTheme)
    val activeAccent = if (isDarkTheme) OpticalDesignTokens.Turquoise else OpticalDesignTokens.Navy

    var query by remember { mutableStateOf("") }
    // 0=Tümü, 1=Genel Deneme (Tam A4), 2=Mini Sınav (Yarım Sayfa), 3=Yayında (öğretmen)
    var filterMode by remember { mutableIntStateOf(0) }

    val filtered = remember(examsNewestFirst, query, filterMode) {
        val q = query.trim().lowercase(Locale("tr", "TR"))
        examsNewestFirst.filter { ex ->
            val typeOk = when (filterMode) {
                1 -> !ex.isHalfSheetTwoUp
                2 -> ex.isHalfSheetTwoUp
                3 -> ex.isPublishedToParents
                else -> true
            }
            if (!typeOk) return@filter false
            if (q.isEmpty()) return@filter true
            ex.title.lowercase(Locale("tr", "TR")).contains(q) ||
                ex.examDateYmd.contains(q) ||
                OpticalExamAnalyticsEngine.formatYmdTr(ex.examDateYmd).lowercase(Locale("tr", "TR")).contains(q) ||
                ex.subjects.any { it.name.lowercase(Locale("tr", "TR")).contains(q) }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = surfaceBg,
            border = BorderStroke(1.dp, cardBorder),
            shadowElevation = 20.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .widthIn(max = 520.dp)
                .heightIn(max = 660.dp)
                .testTag("optical_exam_archive_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                CommGradientDialogHeader(
                    title = title,
                    subtitle = "${examsNewestFirst.size} sınav • En güncel en üstte",
                    icon = Icons.Default.History,
                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                    onDismiss = onDismiss
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Sınav adı, ders veya tarih ara...", fontSize = 12.5.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Temizle", modifier = Modifier.size(18.dp))
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("optical_archive_search_input")
                    )

                    val filterLabels = buildList {
                        add(0 to "Tümü (${examsNewestFirst.size})")
                        add(1 to "Genel Deneme")
                        add(2 to "Mini Sınav")
                        if (showPublishFilter) add(3 to "Yayında")
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        filterLabels.forEach { (idx, lbl) ->
                            CommFilterPill(
                                label = lbl,
                                selected = filterMode == idx,
                                isDark = isDarkTheme,
                                accentColor = activeAccent,
                                onClick = { filterMode = idx }
                            )
                        }
                    }
                }

                HorizontalDivider(color = cardBorder.copy(alpha = 0.7f))

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Aramanızla eşleşen sınav bulunamadı.",
                            fontSize = 13.sp,
                            color = mutedText,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { "archive_${it.id}" }) { exam ->
                            val isSelected = exam.id == selectedExamId
                            val badge = badgeProvider(exam)
                            Surface(
                                onClick = {
                                    onSelectExam(exam)
                                    onDismiss()
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) {
                                    activeAccent.copy(alpha = if (isDarkTheme) 0.20f else 0.09f)
                                } else cardBg,
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) activeAccent else cardBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("optical_archive_item_${exam.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 58.dp)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Tarih Kutusu
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = OpticalDesignTokens.subtleFill(isDarkTheme),
                                        modifier = Modifier.width(54.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = OpticalLongitudinalAnalyticsEngine.formatShortDateTr(exam.examDateYmd),
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Black,
                                                color = primaryText,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = if (exam.isHalfSheetTwoUp) "MİNİ" else "GENEL",
                                                fontSize = 8.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (exam.isHalfSheetTwoUp) OpticalDesignTokens.Amber else OpticalDesignTokens.Turquoise,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = exam.title,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${exam.totalQuestions} Soru • ${exam.subjects.size} Ders • ${exam.gradeBadge}",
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
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = badge.accentColor.copy(alpha = 0.14f)
                                        ) {
                                            Text(
                                                text = badge.primaryText,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = badge.accentColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        if (!badge.secondaryText.isNullOrBlank()) {
                                            Text(
                                                text = badge.secondaryText,
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = mutedText,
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
}

/**
 * Çoklu sınav gelişim çizgi grafiği için ortak veri noktası.
 */
data class LongitudinalChartPoint(
    val id: String,
    val shortTitle: String,
    val fullTitle: String,
    val dateLabel: String,
    val primaryValue: Double,
    val comparisonValue: Double? = null,
    val detailBadge: String? = null
)

/**
 * 2 sınavdan 50+ sınava kadar ölçeklenen, yatay kaydırılabilir, dokunarak nokta inceleme destekli
 * gradyan alanlı çoklu sınav gelişim grafiği.
 */
@Composable
fun OpticalLongitudinalTrendChart(
    points: List<LongitudinalChartPoint>,
    primaryLegend: String,
    comparisonLegend: String?,
    primaryLineColor: Color,
    comparisonLineColor: Color = OpticalDesignTokens.Amber,
    isDarkTheme: Boolean,
    cardBg: Color,
    primaryText: Color,
    mutedText: Color,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 152.dp
) {
    if (points.isEmpty()) return

    // 10+ sınavda kullanıcı ister "Son 10" ister "Tümü" görebilsin
    var showOnlyRecent10 by remember(points.size) { mutableStateOf(points.size > 12) }
    val visiblePoints = remember(points, showOnlyRecent10) {
        if (showOnlyRecent10 && points.size > 10) points.takeLast(10) else points
    }

    var selectedIdx by remember(visiblePoints) { mutableIntStateOf(visiblePoints.lastIndex.coerceAtLeast(0)) }
    val safeSelectedIdx = selectedIdx.coerceIn(0, (visiblePoints.size - 1).coerceAtLeast(0))
    val selectedPoint = visiblePoints.getOrNull(safeSelectedIdx)

    val hScroll = rememberScrollState()
    LaunchedEffect(visiblePoints.size) {
        // En güncel sınavlar sağ tarafta olduğundan otomatik olarak en sona kaydır
        hScroll.scrollTo(hScroll.maxValue)
    }

    val gridColor = if (isDarkTheme) Color.White.copy(alpha = 0.08f) else Color(0xFFE2E8F0)
    val needsHorizontalScroll = visiblePoints.size > 7
    val canvasMinWidth = if (needsHorizontalScroll) (visiblePoints.size * 52).dp else 0.dp

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (points.size > 10) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CommFilterPill(
                        label = "Son 10",
                        selected = showOnlyRecent10,
                        isDark = isDarkTheme,
                        accentColor = primaryLineColor,
                        onClick = { showOnlyRecent10 = true }
                    )
                    CommFilterPill(
                        label = "Tümü (${points.size})",
                        selected = !showOnlyRecent10,
                        isDark = isDarkTheme,
                        accentColor = primaryLineColor,
                        onClick = { showOnlyRecent10 = false }
                    )
                }
            }
        }

        // Y Ekseni + Kaydırılabilir Çizgi Grafik
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            // Sabit Y ekseni etiketleri (100 / 50 / 0)
            Column(
                modifier = Modifier
                    .width(26.dp)
                    .height(chartHeight)
                    .padding(vertical = 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                Text("100", fontSize = 9.sp, color = mutedText, fontWeight = FontWeight.SemiBold)
                Text("50", fontSize = 9.sp, color = mutedText, fontWeight = FontWeight.SemiBold)
                Text("0", fontSize = 9.sp, color = mutedText, fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.width(4.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(if (needsHorizontalScroll) Modifier.horizontalScroll(hScroll) else Modifier)
            ) {
                Column(
                    modifier = if (needsHorizontalScroll) Modifier.width(canvasMinWidth) else Modifier.fillMaxWidth()
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(chartHeight)
                            .pointerInput(visiblePoints) {
                                detectTapGestures { tapOffset ->
                                    if (visiblePoints.isEmpty()) return@detectTapGestures
                                    val padX = 18.dp.toPx()
                                    val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
                                    val stepX = if (visiblePoints.size > 1) usableW / (visiblePoints.size - 1) else 0f
                                    var bestIdx = 0
                                    var bestDist = Float.MAX_VALUE
                                    visiblePoints.indices.forEach { i ->
                                        val x = if (visiblePoints.size == 1) size.width / 2f else padX + i * stepX
                                        val d = abs(tapOffset.x - x)
                                        if (d < bestDist) {
                                            bestDist = d
                                            bestIdx = i
                                        }
                                    }
                                    selectedIdx = bestIdx
                                }
                            }
                    ) {
                        val w = size.width
                        val h = size.height
                        val padX = 18.dp.toPx()
                        val padY = 12.dp.toPx()
                        val usableW = (w - padX * 2f).coerceAtLeast(1f)
                        val usableH = (h - padY * 2f).coerceAtLeast(1f)

                        // Yatay referans çizgileri (0, 25, 50, 75, 100)
                        listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
                            val y = padY + usableH * (1f - frac)
                            drawLine(gridColor, Offset(padX, y), Offset(w - padX, y), strokeWidth = 1.dp.toPx())
                        }

                        val stepX = if (visiblePoints.size > 1) usableW / (visiblePoints.size - 1) else 0f
                        fun xFor(i: Int): Float = if (visiblePoints.size == 1) w / 2f else padX + i * stepX
                        fun yFor(v: Double): Float = padY + usableH * (1f - (v / 100.0).toFloat().coerceIn(0f, 1f))

                        // Karşılaştırma çizgisi (Sınıf Ortalaması) - kesikli
                        val compPoints = visiblePoints.mapIndexedNotNull { idx, pt ->
                            pt.comparisonValue?.let { idx to it }
                        }
                        if (compPoints.size >= 2) {
                            val compPath = Path()
                            compPoints.forEachIndexed { cIdx, (i, value) ->
                                val x = xFor(i)
                                val y = yFor(value)
                                if (cIdx == 0) compPath.moveTo(x, y) else compPath.lineTo(x, y)
                            }
                            drawPath(
                                path = compPath,
                                color = comparisonLineColor,
                                style = Stroke(
                                    width = 2.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                )
                            )
                        } else if (compPoints.size == 1) {
                            val (i, value) = compPoints.first()
                            drawCircle(color = comparisonLineColor, radius = 3.5.dp.toPx(), center = Offset(xFor(i), yFor(value)))
                        }

                        // Ana eğri altında yumuşak alan gradyanı
                        if (visiblePoints.size >= 2) {
                            val fillPath = Path()
                            visiblePoints.forEachIndexed { idx, pt ->
                                val x = xFor(idx)
                                val y = yFor(pt.primaryValue)
                                if (idx == 0) fillPath.moveTo(x, y) else fillPath.lineTo(x, y)
                            }
                            fillPath.lineTo(xFor(visiblePoints.lastIndex), padY + usableH)
                            fillPath.lineTo(xFor(0), padY + usableH)
                            fillPath.close()
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        primaryLineColor.copy(alpha = if (isDarkTheme) 0.28f else 0.18f),
                                        primaryLineColor.copy(alpha = 0.0f)
                                    ),
                                    startY = padY,
                                    endY = padY + usableH
                                )
                            )

                            val mainPath = Path()
                            visiblePoints.forEachIndexed { idx, pt ->
                                val x = xFor(idx)
                                val y = yFor(pt.primaryValue)
                                if (idx == 0) mainPath.moveTo(x, y) else mainPath.lineTo(x, y)
                            }
                            drawPath(
                                path = mainPath,
                                color = primaryLineColor,
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }

                        // Seçili dikey kılavuz + veri düğümleri
                        val selX = xFor(safeSelectedIdx)
                        drawLine(
                            color = primaryLineColor.copy(alpha = 0.28f),
                            start = Offset(selX, padY),
                            end = Offset(selX, padY + usableH),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        )

                        visiblePoints.forEachIndexed { idx, pt ->
                            val x = xFor(idx)
                            val y = yFor(pt.primaryValue)
                            val isSel = idx == safeSelectedIdx
                            if (isSel) {
                                drawCircle(color = primaryLineColor.copy(alpha = 0.22f), radius = 10.dp.toPx(), center = Offset(x, y))
                            }
                            drawCircle(color = cardBg, radius = if (isSel) 6.dp.toPx() else 4.8.dp.toPx(), center = Offset(x, y))
                            drawCircle(color = primaryLineColor, radius = if (isSel) 4.4.dp.toPx() else 3.3.dp.toPx(), center = Offset(x, y))
                        }
                    }

                    // Alt tarih etiketleri
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (visiblePoints.size <= 6 || needsHorizontalScroll) {
                            visiblePoints.forEachIndexed { idx, pt ->
                                Text(
                                    text = pt.dateLabel,
                                    fontSize = 9.sp,
                                    fontWeight = if (idx == safeSelectedIdx) FontWeight.ExtraBold else FontWeight.Medium,
                                    color = if (idx == safeSelectedIdx) primaryLineColor else mutedText,
                                    maxLines = 1,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            // 7-10 arası sıkışmadan ilk, orta, son tarih
                            Text(visiblePoints.first().dateLabel, fontSize = 9.sp, color = mutedText)
                            Text(visiblePoints[visiblePoints.size / 2].dateLabel, fontSize = 9.sp, color = mutedText)
                            Text(visiblePoints.last().dateLabel, fontSize = 9.sp, color = primaryLineColor, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Seçili Sınav Noktası Canlı Özet Şeridi
        if (selectedPoint != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = OpticalDesignTokens.subtleFill(isDarkTheme),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedPoint.fullTitle,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = listOfNotNull(selectedPoint.dateLabel, selectedPoint.detailBadge).joinToString(" • "),
                            fontSize = 10.sp,
                            color = mutedText,
                            maxLines = 1
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = OpticalExamAnalyticsEngine.formatDecimalTr(selectedPoint.primaryValue, 1),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Black,
                                color = primaryLineColor
                            )
                            if (selectedPoint.comparisonValue != null) {
                                Text(
                                    text = "Sınıf: ${OpticalExamAnalyticsEngine.formatDecimalTr(selectedPoint.comparisonValue, 1)}",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = comparisonLineColor
                                )
                            }
                        }
                    }
                }
            }
        }

        // Lejant
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(primaryLineColor))
                Text(primaryLegend, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = primaryText)
            }
            if (!comparisonLegend.isNullOrBlank() && visiblePoints.any { it.comparisonValue != null }) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(comparisonLineColor))
                    Text(comparisonLegend, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = mutedText)
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            Text("Dokunarak incele", fontSize = 9.5.sp, color = mutedText)
        }
    }
}

/**
 * Öğretmen öğrenci listesinde tek bakışta yükseliş/düşüş gösteren zarif mini sparkline.
 */
@Composable
fun OpticalMiniSparkline(
    scores: List<Double>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    if (scores.size < 2) return
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val pad = 3.dp.toPx()
        val usableW = (w - pad * 2f).coerceAtLeast(1f)
        val usableH = (h - pad * 2f).coerceAtLeast(1f)
        val minV = (scores.minOrNull() ?: 0.0).coerceAtMost(40.0)
        val maxV = (scores.maxOrNull() ?: 100.0).coerceAtLeast(minV + 20.0)
        val span = (maxV - minV).coerceAtLeast(1.0)
        val stepX = usableW / (scores.size - 1)
        val path = Path()
        scores.forEachIndexed { i, sc ->
            val x = pad + i * stepX
            val y = pad + usableH * (1f - ((sc - minV) / span).toFloat().coerceIn(0f, 1f))
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color = lineColor, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        val lastX = pad + (scores.size - 1) * stepX
        val lastY = pad + usableH * (1f - ((scores.last() - minV) / span).toFloat().coerceIn(0f, 1f))
        drawCircle(color = lineColor, radius = 2.6.dp.toPx(), center = Offset(lastX, lastY))
    }
}

/**
 * Bir öğrencinin tüm sınavlardaki bütünsel + ders bazlı genel gelişim ve sınav geçmişi ekranı.
 * Hem Veli "Genel Gelişim" sekmesinde hem Öğretmen öğrenci-detay penceresinde ortak kullanılır.
 */
@Composable
fun OpticalStudentLongitudinalView(
    report: OpticalStudentLongitudinalReport,
    isDarkTheme: Boolean,
    onOpenExamAnalysis: (OpticalExamDefinition) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
) {
    val cardBg = CommDesignTokens.cardSurface(isDarkTheme)
    val cardBorder = CommDesignTokens.cardBorder(isDarkTheme)
    val primaryText = CommDesignTokens.primaryText(isDarkTheme)
    val mutedText = CommDesignTokens.secondaryText(isDarkTheme)
    val emerald = OpticalDesignTokens.Emerald
    val amber = OpticalDesignTokens.Amber
    val blue = OpticalDesignTokens.Blue
    val rose = OpticalDesignTokens.Rose

    // Grafik için seçili mod: "OVERALL" veya canonicalSubjectKey
    var selectedChartScope by remember(report.studentId) { mutableStateOf("OVERALL") }
    var historySearch by remember(report.studentId) { mutableStateOf("") }
    var historyFilter by remember(report.studentId) { mutableIntStateOf(0) } // 0=Tümü, 1=Genel, 2=Mini

    val filteredHistory = remember(report.examHistoryNewestFirst, historySearch, historyFilter) {
        val q = historySearch.trim().lowercase(Locale("tr", "TR"))
        report.examHistoryNewestFirst.filter { pt ->
            val typeOk = when (historyFilter) {
                1 -> !pt.exam.isHalfSheetTwoUp
                2 -> pt.exam.isHalfSheetTwoUp
                else -> true
            }
            if (!typeOk) return@filter false
            if (q.isEmpty()) return@filter true
            pt.exam.title.lowercase(Locale("tr", "TR")).contains(q) ||
                pt.exam.examDateYmd.contains(q) ||
                OpticalExamAnalyticsEngine.formatYmdTr(pt.exam.examDateYmd).lowercase(Locale("tr", "TR")).contains(q)
        }
    }

    if (report.participatedExamCount == 0) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(20.dp),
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
                            .background(BirizTurquoise.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.AutoGraph, contentDescription = null, tint = BirizTurquoise, modifier = Modifier.size(30.dp))
                    }
                    Text(
                        text = "Henüz Değerlendirilmiş Sınav Yok",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Black,
                        color = primaryText,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "${report.studentName} için optik sınav sonuçları kaydedildikçe bütünsel başarı ortalaması, ders bazlı gelişim eğrileri ve tüm geçmiş sınav arşivi burada otomatik olarak oluşacaktır.",
                        fontSize = 12.5.sp,
                        color = mutedText,
                        textAlign = TextAlign.Center,
                        lineHeight = 18.sp
                    )
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("optical_student_longitudinal_list"),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. BÜTÜNSEL GENEL BAŞARI HERO KARTI
        item(key = "student_long_hero") {
            val scoreColor = when {
                report.overallAvgScore100 >= 85.0 -> Color(0xFF34D399)
                report.overallAvgScore100 >= 70.0 -> Color(0xFF38BDF8)
                report.overallAvgScore100 >= 50.0 -> Color(0xFFFBBF24)
                else -> Color(0xFFFB7185)
            }
            val trendVal = report.recentVsEarlierDelta ?: report.lastExamDelta

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color.Transparent,
                shadowElevation = if (isDarkTheme) 0.dp else 4.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_longitudinal_hero_card")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CommDesignTokens.heroGradient(isDarkTheme))
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.08f),
                                radius = size.height * 0.78f,
                                center = Offset(size.width * 0.90f, size.height * 0.14f)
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
                                    text = "GENEL GELİŞİM ÖZETİ",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color(0xFFCCFBF1),
                                    letterSpacing = 0.6.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = scoreColor.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    text = report.performanceLabel,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = report.studentName,
                                    fontSize = 16.5.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${report.participatedExamCount}/${report.totalAvailableExamCount} Sınav • ${report.totalQuestionsSolved} Toplam Soru",
                                    fontSize = 11.5.sp,
                                    color = Color(0xFFCBD5E1)
                                )
                                Text(
                                    text = "${report.totalCorrect} Doğru • ${report.totalWrong} Yanlış • ${report.totalBlank} Boş (%${report.overallAccuracyPercent.toInt()})",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF93C5FD)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            // Dairesel Genel Ortalama Göstergesi
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(86.dp)
                            ) {
                                val sweep = ((report.overallAvgScore100 / 100.0).coerceIn(0.0, 1.0) * 360.0).toFloat()
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val strokePx = 7.5.dp.toPx()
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
                                        text = OpticalExamAnalyticsEngine.formatDecimalTr(report.overallAvgScore100, 1),
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Genel Ort.",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFBAE6FD)
                                    )
                                }
                            }
                        }

                        // 3 Mini KPI Hapı
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val trendText = trendVal?.let {
                                val s = if (it >= 0.0) "+" else ""
                                "$s${OpticalExamAnalyticsEngine.formatDecimalTr(it, 1)}"
                            } ?: "—"
                            val trendColor = when {
                                trendVal == null -> Color(0xFFCBD5E1)
                                trendVal >= 1.0 -> Color(0xFF34D399)
                                trendVal <= -1.0 -> Color(0xFFFB7185)
                                else -> Color(0xFF93C5FD)
                            }
                            HeroLongitudinalKpiPill(
                                label = "Gelişim",
                                value = trendText,
                                accent = trendColor,
                                modifier = Modifier.weight(1f)
                            )

                            val classDiffText = report.avgDeltaFromClass?.let {
                                val s = if (it >= 0.0) "+" else ""
                                "$s${OpticalExamAnalyticsEngine.formatDecimalTr(it, 1)}"
                            } ?: "—"
                            val classDiffColor = when {
                                report.avgDeltaFromClass == null -> Color(0xFFCBD5E1)
                                report.avgDeltaFromClass >= 0.0 -> Color(0xFF34D399)
                                else -> Color(0xFFFBBF24)
                            }
                            HeroLongitudinalKpiPill(
                                label = "Sınıfa Göre",
                                value = classDiffText,
                                accent = classDiffColor,
                                modifier = Modifier.weight(1f)
                            )

                            val bestText = report.bestExamPoint?.let {
                                OpticalExamAnalyticsEngine.formatDecimalTr(it.evaluation.score100, 1)
                            } ?: "—"
                            HeroLongitudinalKpiPill(
                                label = if (report.bestClassRank != null) "En İyi • #${report.bestClassRank}" else "En Yüksek",
                                value = bestText,
                                accent = Color(0xFFFDE68A),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 2. ÖNE ÇIKAN KOÇLUK KARTÇIKLARI (Güçlü Ders / En Çok Gelişen / Odak Dersi)
        if (report.strongestSubject != null || report.focusSubject != null || report.mostImprovedSubject != null) {
            item(key = "student_long_highlights") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    report.strongestSubject?.let { s ->
                        LongitudinalHighlightChip(
                            title = "En Güçlü Ders",
                            subjectName = s.displayName,
                            metric = "%${s.avgScorePercent.toInt()} ort.",
                            accent = emerald,
                            icon = Icons.Default.EmojiEvents,
                            isDarkTheme = isDarkTheme,
                            cardBg = cardBg
                        )
                    }
                    report.mostImprovedSubject?.let { s ->
                        val delta = s.trendDeltaPercent ?: 0.0
                        LongitudinalHighlightChip(
                            title = "En Çok Yükselen",
                            subjectName = s.displayName,
                            metric = "+${OpticalExamAnalyticsEngine.formatDecimalTr(delta, 1)} puan",
                            accent = blue,
                            icon = Icons.Default.TrendingUp,
                            isDarkTheme = isDarkTheme,
                            cardBg = cardBg
                        )
                    }
                    report.focusSubject?.let { s ->
                        LongitudinalHighlightChip(
                            title = "Odaklanılacak",
                            subjectName = s.displayName,
                            metric = "%${s.avgScorePercent.toInt()} ort.",
                            accent = amber,
                            icon = Icons.Default.Star,
                            isDarkTheme = isDarkTheme,
                            cardBg = cardBg
                        )
                    }
                }
            }
        }

        // 3. ETKİLEŞİMLİ BÜTÜNSEL & DERS BAZLI GELİŞİM GRAFİĞİ
        item(key = "student_long_chart") {
            val activeSubject = remember(selectedChartScope, report.subjectProgressList) {
                report.subjectProgressList.firstOrNull { it.canonicalKey == selectedChartScope }
            }
            val chartPoints = remember(selectedChartScope, report, activeSubject) {
                if (activeSubject == null) {
                    report.examTimelineChronological.map { pt ->
                        LongitudinalChartPoint(
                            id = pt.exam.id,
                            shortTitle = OpticalLongitudinalAnalyticsEngine.shortExamLabel(pt.exam.title, 12),
                            fullTitle = pt.exam.title,
                            dateLabel = OpticalLongitudinalAnalyticsEngine.formatShortDateTr(pt.exam.examDateYmd),
                            primaryValue = pt.evaluation.score100,
                            comparisonValue = pt.classAvgScore100,
                            detailBadge = "${pt.evaluation.totalCorrect}D ${pt.evaluation.totalWrong}Y • ${OpticalExamAnalyticsEngine.formatDecimalTr(pt.evaluation.totalNet, 1)} Net"
                        )
                    }
                } else {
                    activeSubject.timeline.map { sp ->
                        LongitudinalChartPoint(
                            id = sp.examId,
                            shortTitle = OpticalLongitudinalAnalyticsEngine.shortExamLabel(sp.examTitle, 12),
                            fullTitle = sp.examTitle,
                            dateLabel = OpticalLongitudinalAnalyticsEngine.formatShortDateTr(sp.examDateYmd),
                            primaryValue = sp.studentPercent,
                            comparisonValue = sp.classAvgPercent,
                            detailBadge = "${OpticalExamAnalyticsEngine.formatDecimalTr(sp.studentNet, 1)} / ${sp.questionCount} Net"
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = cardBg,
                border = BorderStroke(1.dp, cardBorder),
                shadowElevation = if (isDarkTheme) 0.dp else 1.5.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("student_longitudinal_chart_card")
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
                                    text = if (activeSubject == null) "Bütünsel Gelişim Grafiği" else "${activeSubject.displayName} Gelişimi",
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

                        // Bütünsel / Ders Seçici Haplar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            CommFilterPill(
                                label = "Genel Başarı",
                                selected = activeSubject == null,
                                isDark = isDarkTheme,
                                accentColor = if (isDarkTheme) BirizTurquoise else OpticalDesignTokens.Navy,
                                onClick = { selectedChartScope = "OVERALL" }
                            )
                            report.subjectProgressList.forEach { subj ->
                                CommFilterPill(
                                    label = "${subj.displayName} (${subj.examCount})",
                                    selected = selectedChartScope == subj.canonicalKey,
                                    isDark = isDarkTheme,
                                    accentColor = if (isDarkTheme) BirizTurquoise else OpticalDesignTokens.Navy,
                                    onClick = { selectedChartScope = subj.canonicalKey }
                                )
                            }
                        }

                        OpticalLongitudinalTrendChart(
                            points = chartPoints,
                            primaryLegend = if (activeSubject == null) "Öğrenci Puanı" else "Öğrenci %",
                            comparisonLegend = "Sınıf Ortalaması",
                            primaryLineColor = BirizTurquoise,
                            comparisonLineColor = amber,
                            isDarkTheme = isDarkTheme,
                            cardBg = cardBg,
                            primaryText = primaryText,
                            mutedText = mutedText
                        )
                    }
                }
            }
        }

        // 4. DERS BAZLI GENEL BAŞARI KARNESİ (TÜM SINAVLAR BİRLEŞİK)
        if (report.subjectProgressList.isNotEmpty()) {
            item(key = "student_long_subjects") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, cardBorder),
                    shadowElevation = if (isDarkTheme) 0.dp else 1.5.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_longitudinal_subjects_card")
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
                                    text = "Ders Bazlı Genel Başarı",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Black,
                                    color = primaryText
                                )
                            }
                            Text(
                                text = "${report.subjectProgressList.size} Ders",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = mutedText
                            )
                        }

                        report.subjectProgressList.forEach { subj ->
                            StudentSubjectLongitudinalRow(
                                subject = subj,
                                isDarkTheme = isDarkTheme,
                                cardBorder = cardBorder,
                                primaryText = primaryText,
                                mutedText = mutedText,
                                onSelectForChart = { selectedChartScope = subj.canonicalKey }
                            )
                        }
                    }
                }
            }
        }

        // 5. GEÇMİŞ SINAVLAR LİSTESİ (EN GÜNCEL EN ÜSTTE — TIKLAYINCA SINAV ANALİZİNE GİDER)
        item(key = "student_long_history_header") {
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
                        Icon(Icons.Default.History, contentDescription = null, tint = OpticalDesignTokens.Turquoise, modifier = Modifier.size(19.dp))
                        Text(
                            text = "Geçmiş Sınavlar (${report.examHistoryNewestFirst.size})",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Black,
                            color = primaryText
                        )
                    }
                    Text(
                        text = "En güncel en üstte",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = mutedText
                    )
                }

                if (report.examHistoryNewestFirst.size >= 5) {
                    OutlinedTextField(
                        value = historySearch,
                        onValueChange = { historySearch = it },
                        placeholder = { Text("Geçmiş sınavlarda ara...", fontSize = 12.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        trailingIcon = if (historySearch.isNotEmpty()) {
                            {
                                IconButton(onClick = { historySearch = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Temizle", modifier = Modifier.size(18.dp))
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0 to "Tümü", 1 to "Genel Deneme", 2 to "Mini Sınav").forEach { (idx, lbl) ->
                            CommFilterPill(
                                label = lbl,
                                selected = historyFilter == idx,
                                isDark = isDarkTheme,
                                accentColor = if (isDarkTheme) BirizTurquoise else OpticalDesignTokens.Navy,
                                onClick = { historyFilter = idx }
                            )
                        }
                    }
                }
            }
        }

        items(filteredHistory, key = { "student_hist_${it.exam.id}" }) { pt ->
            StudentHistoryExamRowCard(
                point = pt,
                isDarkTheme = isDarkTheme,
                cardBg = cardBg,
                cardBorder = cardBorder,
                primaryText = primaryText,
                mutedText = mutedText,
                onClick = { onOpenExamAnalysis(pt.exam) }
            )
        }

        item(key = "student_long_bottom_spacer") {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun HeroLongitudinalKpiPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color.White.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontSize = 9.5.sp,
                color = Color(0xFFCBD5E1),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 14.sp,
                color = accent,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun LongitudinalHighlightChip(
    title: String,
    subjectName: String,
    metric: String,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    isDarkTheme: Boolean,
    cardBg: Color
) {
    Surface(
        shape = RoundedCornerShape(15.dp),
        color = cardBg,
        border = BorderStroke(1.dp, accent.copy(alpha = if (isDarkTheme) 0.40f else 0.28f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(17.dp))
            }
            Column {
                Text(
                    text = title,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Text(
                    text = subjectName,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = CommDesignTokens.primaryText(isDarkTheme),
                    maxLines = 1
                )
                Text(
                    text = metric,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CommDesignTokens.secondaryText(isDarkTheme)
                )
            }
        }
    }
}

@Composable
private fun StudentSubjectLongitudinalRow(
    subject: OpticalStudentSubjectProgress,
    isDarkTheme: Boolean,
    cardBorder: Color,
    primaryText: Color,
    mutedText: Color,
    onSelectForChart: () -> Unit
) {
    val emerald = OpticalDesignTokens.Emerald
    val amber = OpticalDesignTokens.Amber
    val rose = OpticalDesignTokens.Rose

    val barColor = when {
        subject.avgScorePercent >= 80.0 -> emerald
        subject.avgScorePercent >= 60.0 -> BirizTurquoise
        subject.avgScorePercent >= 45.0 -> amber
        else -> rose
    }

    Surface(
        onClick = onSelectForChart,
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
                    Text(
                        text = subject.displayName,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = primaryText
                    )
                    Text(
                        text = "${subject.examCount} sınav • ${subject.totalQuestions} soru (${subject.totalCorrect}D ${subject.totalWrong}Y ${subject.totalBlank}B)",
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
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = tColor.copy(alpha = 0.13f)
                        ) {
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
                        text = "%${OpticalExamAnalyticsEngine.formatDecimalTr(subject.avgScorePercent, 1)}",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        color = barColor
                    )
                }
            }

            // Öğrenci ortalama çubuğu
            LinearProgressIndicator(
                progress = { (subject.avgScorePercent / 100.0).toFloat().coerceIn(0f, 1f) },
                color = barColor,
                trackColor = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFE2E8F0),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp))
            )

            // Sınıf karşılaştırma çubuğu (varsa)
            if (subject.avgClassScorePercent != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val diff = subject.deltaFromClassPercent ?: 0.0
                    val sign = if (diff >= 0.0) "+" else ""
                    Text(
                        text = "Sınıf Ort: %${OpticalExamAnalyticsEngine.formatDecimalTr(subject.avgClassScorePercent, 1)} ($sign${OpticalExamAnalyticsEngine.formatDecimalTr(diff, 1)})",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = mutedText
                    )
                    Text(
                        text = "Son: %${subject.latestScorePercent.toInt()} • En İyi: %${subject.bestScorePercent.toInt()}",
                        fontSize = 10.sp,
                        color = mutedText
                    )
                }
                LinearProgressIndicator(
                    progress = { (subject.avgClassScorePercent / 100.0).toFloat().coerceIn(0f, 1f) },
                    color = amber.copy(alpha = 0.85f),
                    trackColor = if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFE2E8F0),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            } else {
                Text(
                    text = "Son Sınav: %${subject.latestScorePercent.toInt()} • En İyi: %${subject.bestScorePercent.toInt()} • En Düşük: %${subject.lowestScorePercent.toInt()}",
                    fontSize = 10.sp,
                    color = mutedText
                )
            }
        }
    }
}

@Composable
private fun StudentHistoryExamRowCard(
    point: OpticalStudentExamPoint,
    isDarkTheme: Boolean,
    cardBg: Color,
    cardBorder: Color,
    primaryText: Color,
    mutedText: Color,
    onClick: () -> Unit
) {
    val emerald = OpticalDesignTokens.Emerald
    val blue = OpticalDesignTokens.Blue
    val amber = OpticalDesignTokens.Amber
    val rose = OpticalDesignTokens.Rose

    val scoreColor = when {
        point.evaluation.score100 >= 85.0 -> emerald
        point.evaluation.score100 >= 70.0 -> blue
        point.evaluation.score100 >= 50.0 -> amber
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
            .testTag("student_history_exam_${point.exam.id}")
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
                    text = buildString {
                        append("${point.evaluation.totalCorrect}D ${point.evaluation.totalWrong}Y ${point.evaluation.totalBlank}B")
                        if (point.classAvgScore100 != null) {
                            append(" • Sınıf: ${OpticalExamAnalyticsEngine.formatDecimalTr(point.classAvgScore100, 1)}")
                        }
                        if (point.classRank != null && point.participantCount != null) {
                            append(" • #${point.classRank}/${point.participantCount}")
                        }
                    },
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
                    text = OpticalExamAnalyticsEngine.formatDecimalTr(point.evaluation.score100, 1),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    color = scoreColor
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
