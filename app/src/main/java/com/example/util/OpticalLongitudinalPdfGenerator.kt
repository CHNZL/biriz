package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.model.ClassRoom
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalLongitudinalAnalyticsEngine
import com.example.data.model.OpticalStudentExamPoint
import com.example.data.model.OpticalStudentLongitudinalReport
import com.example.data.model.OpticalStudentSubjectProgress
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dönemlik "Öğrenci Genel Gelişim Karnesi" A4 PDF Üreticisi.
 * Veli toplantıları ve bireysel gelişim takibi için tek dokunuşla 1+ sayfa kurumsal rapor üretir.
 */
object OpticalLongitudinalPdfGenerator {

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 32f
    private const val CONTENT_W = PAGE_W - MARGIN * 2

    private const val NAVY = 0xFF13294B.toInt()
    private const val TURQUOISE = 0xFF0E7490.toInt()
    private const val EMERALD = 0xFF059669.toInt()
    private const val BLUE = 0xFF1D4ED8.toInt()
    private const val AMBER = 0xFFD97706.toInt()
    private const val ROSE = 0xFFDC2626.toInt()
    private const val SLATE = 0xFF475569.toInt()
    private const val TEXT_DARK = 0xFF0F172A.toInt()
    private const val BORDER = 0xFFCBD5E1.toInt()
    private const val SOFT_BG = 0xFFF8FAFC.toInt()

    fun exportStudentLongitudinalPdf(
        context: Context,
        classRoom: ClassRoom,
        report: OpticalStudentLongitudinalReport,
        forShareOnly: Boolean = false
    ): OpticalSheetPdfGenerator.PdfExportResult {
        val pdf = PdfDocument()
        val generatedDate = SimpleDateFormat("dd.MM.yyyy", Locale("tr", "TR")).format(Date())
        try {
            val allHistory = report.examHistoryNewestFirst
            // Sayfa 1'de üst özet + grafik + ders tablosu + ilk 8 sınav sığar; fazlaysa ek sayfalara taşar
            val firstPageExams = allHistory.take(8)
            val overflowChunks = if (allHistory.size > 8) allHistory.drop(8).chunked(24) else emptyList()
            val totalPages = 1 + overflowChunks.size

            val p1 = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, 1).create())
            drawOverviewPage(
                canvas = p1.canvas,
                classRoom = classRoom,
                report = report,
                firstPageExams = firstPageExams,
                generatedDate = generatedDate,
                totalPages = totalPages
            )
            pdf.finishPage(p1)

            overflowChunks.forEachIndexed { idx, chunk ->
                val pageNum = idx + 2
                val page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
                drawOverflowHistoryPage(
                    canvas = page.canvas,
                    classRoom = classRoom,
                    report = report,
                    rows = chunk,
                    generatedDate = generatedDate,
                    pageNumber = pageNum,
                    totalPages = totalPages
                )
                pdf.finishPage(page)
            }

            val safeName = report.studentName
                .replace(Regex("[^A-Za-z0-9ÇĞİÖŞÜçğıöşü _-]"), "")
                .trim()
                .replace(Regex("\\s+"), "_")
                .take(26)
                .ifBlank { "Ogrenci" }
            return OpticalSheetPdfGenerator.saveOrCachePdf(
                context = context,
                pdf = pdf,
                fileName = "BIRIZ_Genel_Gelisim_${safeName}.pdf",
                pageCount = totalPages,
                forShareOnly = forShareOnly
            )
        } finally {
            pdf.close()
        }
    }

    private fun drawOverviewPage(
        canvas: Canvas,
        classRoom: ClassRoom,
        report: OpticalStudentLongitudinalReport,
        firstPageExams: List<OpticalStudentExamPoint>,
        generatedDate: String,
        totalPages: Int
    ) {
        canvas.drawColor(Color.WHITE)

        // 1. Üst Kurumsal Başlık Bandı
        val headerRect = RectF(MARGIN, MARGIN, PAGE_W - MARGIN, MARGIN + 68f)
        canvas.drawRoundRect(headerRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NAVY })

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF67E8F9.toInt()
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 14.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            textSize = 8.8f
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.8f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        canvas.drawText("BİRİZ • DÖNEMLİK ÖĞRENCİ GENEL GELİŞİM KARNESİ", headerRect.left + 14f, headerRect.top + 18f, badgePaint)
        canvas.drawText(report.studentName.ifBlank { "Öğrenci" }, headerRect.left + 14f, headerRect.top + 38f, titlePaint)
        val infoSub = buildString {
            append(classRoom.schoolName.ifBlank { "Sınıf Takip Raporu" })
            append("  •  ${classRoom.gradeLevel}/${classRoom.section}")
            if (report.studentNumber.isNotBlank()) append("  •  No: ${report.studentNumber}")
        }
        canvas.drawText(truncateText(infoSub, subPaint, CONTENT_W - 135f), headerRect.left + 14f, headerRect.top + 55f, subPaint)
        canvas.drawText("Tarih: $generatedDate", headerRect.right - 14f, headerRect.top + 28f, rightPaint)
        canvas.drawText(
            "${report.participatedExamCount}/${report.totalAvailableExamCount} Sınav",
            headerRect.right - 14f,
            headerRect.top + 46f,
            Paint(subPaint).apply { textAlign = Paint.Align.RIGHT; color = 0xFF67E8F9.toInt() }
        )

        var y = headerRect.bottom + 12f

        // 2. 4 KPI Kutusu
        val gap = 8f
        val kpiW = (CONTENT_W - gap * 3f) / 4f
        val kpiH = 46f
        val trendVal = report.recentVsEarlierDelta ?: report.lastExamDelta
        val trendText = trendVal?.let {
            val sign = if (it >= 0.0) "+" else ""
            "$sign${OpticalExamAnalyticsEngine.formatDecimalTr(it, 1)}"
        } ?: "—"
        val trendColor = when {
            trendVal == null -> SLATE
            trendVal >= 1.0 -> EMERALD
            trendVal <= -1.0 -> ROSE
            else -> BLUE
        }

        drawKpiBox(
            canvas, RectF(MARGIN, y, MARGIN + kpiW, y + kpiH),
            "GENEL ORTALAMA",
            OpticalExamAnalyticsEngine.formatDecimalTr(report.overallAvgScore100, 1),
            NAVY
        )
        drawKpiBox(
            canvas, RectF(MARGIN + (kpiW + gap), y, MARGIN + kpiW * 2 + gap, y + kpiH),
            "EN YÜKSEK PUAN",
            OpticalExamAnalyticsEngine.formatDecimalTr(report.bestExamPoint?.evaluation?.score100 ?: 0.0, 1),
            EMERALD
        )
        drawKpiBox(
            canvas, RectF(MARGIN + (kpiW + gap) * 2, y, MARGIN + kpiW * 3 + gap * 2, y + kpiH),
            "ORTALAMA NET",
            OpticalExamAnalyticsEngine.formatDecimalTr(report.overallAvgNet, 2),
            TURQUOISE
        )
        drawKpiBox(
            canvas, RectF(MARGIN + (kpiW + gap) * 3, y, MARGIN + CONTENT_W, y + kpiH),
            "GELİŞİM EĞİLİMİ",
            trendText,
            trendColor
        )
        y += kpiH + 12f

        // 3. Güçlü / Odak Ders Özet Şeridi
        val highlightLine = buildString {
            report.strongestSubject?.let {
                append("Güçlü Ders: ${it.displayName} (%${it.avgScorePercent.toInt()})")
            }
            report.focusSubject?.let {
                if (isNotEmpty()) append("   •   ")
                append("Desteklenecek Ders: ${it.displayName} (%${it.avgScorePercent.toInt()})")
            }
            report.mostImprovedSubject?.let { imp ->
                imp.trendDeltaPercent?.let { d ->
                    if (d >= 1.0) {
                        if (isNotEmpty()) append("   •   ")
                        append("En Çok Yükselen: ${imp.displayName} (+${OpticalExamAnalyticsEngine.formatDecimalTr(d, 1)})")
                    }
                }
            }
        }
        if (highlightLine.isNotBlank()) {
            val stripRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 24f)
            canvas.drawRoundRect(stripRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT_BG })
            canvas.drawRoundRect(stripRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = BORDER; style = Paint.Style.STROKE; strokeWidth = 0.7f
            })
            val hlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_DARK
                textSize = 8.2f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText(truncateText(highlightLine, hlPaint, CONTENT_W - 16f), stripRect.left + 8f, stripRect.top + 15f, hlPaint)
            y += 32f
        }

        // 4. Puan Gelişim Grafiği (2+ sınav varsa)
        val chronological = report.examTimelineChronological
        if (chronological.size >= 2) {
            y = drawSectionHeading(canvas, "PUAN GELİŞİM GRAFİĞİ (ÖĞRENCİ VS SINIF ORTALAMASI)", y)
            val chartRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 128f)
            drawTrendChart(canvas, chartRect, chronological)
            y = chartRect.bottom + 14f
        }

        // 5. Ders Bazlı Birikimli Başarı Tablosu
        if (report.subjectProgressList.isNotEmpty()) {
            y = drawSectionHeading(canvas, "DERS BAZLI BİRİKİMLİ BAŞARI", y)
            val colW = floatArrayOf(155f, 52f, 76f, 76f, 76f, CONTENT_W - 435f)
            y = drawTableRow(
                canvas, MARGIN, y, 20f, colW,
                listOf("Ders", "Sınav", "Ort. Başarı", "En Yüksek", "Gelişim", "Değerlendirme"),
                isHeader = true, bgColor = NAVY
            )
            report.subjectProgressList.take(8).forEachIndexed { idx, subj ->
                val bg = if (idx % 2 == 0) Color.WHITE else SOFT_BG
                val deltaStr = subj.trendDeltaPercent?.let { d ->
                    val sign = if (d >= 0.0) "+" else ""
                    "$sign${OpticalExamAnalyticsEngine.formatDecimalTr(d, 1)}%"
                } ?: "—"
                val statusLabel = when {
                    subj.avgScorePercent >= 80.0 -> "Çok İyi"
                    subj.avgScorePercent >= 65.0 -> "İyi"
                    subj.avgScorePercent >= 50.0 -> "Geliştirilmeli"
                    else -> "Öncelikli Destek"
                }
                y = drawTableRow(
                    canvas, MARGIN, y, 18.5f, colW,
                    listOf(
                        subj.displayName,
                        "${subj.examCount}",
                        "%${OpticalExamAnalyticsEngine.formatDecimalTr(subj.avgScorePercent, 1)}",
                        "%${OpticalExamAnalyticsEngine.formatDecimalTr(subj.bestScorePercent, 1)}",
                        deltaStr,
                        statusLabel
                    ),
                    isHeader = false,
                    bgColor = bg
                )
            }
            y += 12f
        }

        // 6. Sınav Geçmişi Tablosu (En Güncel En Üstte)
        if (firstPageExams.isNotEmpty() && y < PAGE_H - 115f) {
            y = drawSectionHeading(canvas, "SINAV GEÇMİŞİ (EN GÜNCEL EN ÜSTTE)", y)
            val colW = floatArrayOf(64f, 185f, 58f, 64f, 64f, CONTENT_W - 435f)
            y = drawTableRow(
                canvas, MARGIN, y, 20f, colW,
                listOf("Tarih", "Sınav Adı", "Puan", "Net", "Snf Ort.", "Sıra"),
                isHeader = true, bgColor = TURQUOISE
            )
            firstPageExams.forEachIndexed { idx, pt ->
                if (y + 18.5f > PAGE_H - 54f) return@forEachIndexed
                val bg = if (idx % 2 == 0) Color.WHITE else SOFT_BG
                val classAvgStr = pt.classAvgScore100?.let { OpticalExamAnalyticsEngine.formatDecimalTr(it, 1) } ?: "—"
                val rankVal = pt.classRank ?: 0
                val partVal = pt.participantCount ?: 0
                val rankStr = if (rankVal > 0 && partVal > 0) "$rankVal/$partVal" else "—"
                y = drawTableRow(
                    canvas, MARGIN, y, 18.5f, colW,
                    listOf(
                        OpticalLongitudinalAnalyticsEngine.formatShortDateTr(pt.exam.examDateYmd),
                        pt.exam.title,
                        OpticalExamAnalyticsEngine.formatDecimalTr(pt.evaluation.score100, 1),
                        OpticalExamAnalyticsEngine.formatDecimalTr(pt.evaluation.totalNet, 2),
                        classAvgStr,
                        rankStr
                    ),
                    isHeader = false,
                    bgColor = bg
                )
            }
        }

        drawFooter(
            canvas = canvas,
            leftText = "BİRİZ • Veli Toplantısı ve Öğrenci Gelişim Takip Belgesi${classRoom.teacherName.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()}",
            rightText = "Sayfa 1 / $totalPages"
        )
    }

    private fun drawOverflowHistoryPage(
        canvas: Canvas,
        classRoom: ClassRoom,
        report: OpticalStudentLongitudinalReport,
        rows: List<OpticalStudentExamPoint>,
        generatedDate: String,
        pageNumber: Int,
        totalPages: Int
    ) {
        canvas.drawColor(Color.WHITE)
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NAVY
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(
            "${report.studentName} — Sınav Geçmişi (Devam) • ${classRoom.gradeLevel}/${classRoom.section}",
            MARGIN,
            MARGIN + 14f,
            headerPaint
        )
        var y = MARGIN + 26f
        val colW = floatArrayOf(64f, 185f, 58f, 64f, 64f, CONTENT_W - 435f)
        y = drawTableRow(
            canvas, MARGIN, y, 20f, colW,
            listOf("Tarih", "Sınav Adı", "Puan", "Net", "Snf Ort.", "Sıra"),
            isHeader = true, bgColor = TURQUOISE
        )
        rows.forEachIndexed { idx, pt ->
            val bg = if (idx % 2 == 0) Color.WHITE else SOFT_BG
            val classAvgStr = pt.classAvgScore100?.let { OpticalExamAnalyticsEngine.formatDecimalTr(it, 1) } ?: "—"
            val rankVal = pt.classRank ?: 0
            val partVal = pt.participantCount ?: 0
            val rankStr = if (rankVal > 0 && partVal > 0) "$rankVal/$partVal" else "—"
            y = drawTableRow(
                canvas, MARGIN, y, 20f, colW,
                listOf(
                    OpticalLongitudinalAnalyticsEngine.formatShortDateTr(pt.exam.examDateYmd),
                    pt.exam.title,
                    OpticalExamAnalyticsEngine.formatDecimalTr(pt.evaluation.score100, 1),
                    OpticalExamAnalyticsEngine.formatDecimalTr(pt.evaluation.totalNet, 2),
                    classAvgStr,
                    rankStr
                ),
                isHeader = false,
                bgColor = bg
            )
        }
        drawFooter(
            canvas = canvas,
            leftText = "BİRİZ • Öğrenci Genel Gelişim Karnesi • $generatedDate",
            rightText = "Sayfa $pageNumber / $totalPages"
        )
    }

    private fun drawTrendChart(
        canvas: Canvas,
        rect: RectF,
        points: List<OpticalStudentExamPoint>
    ) {
        canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT_BG })
        canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BORDER; style = Paint.Style.STROKE; strokeWidth = 0.8f
        })

        val plotLeft = rect.left + 32f
        val plotRight = rect.right - 16f
        val plotTop = rect.top + 18f
        val plotBottom = rect.bottom - 24f
        val plotW = (plotRight - plotLeft).coerceAtLeast(10f)
        val plotH = (plotBottom - plotTop).coerceAtLeast(10f)

        val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BORDER; strokeWidth = 0.6f
        }
        val axisLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SLATE; textSize = 7.2f; textAlign = Paint.Align.RIGHT
        }
        listOf(100, 75, 50, 25, 0).forEach { score ->
            val gy = plotBottom - (score / 100f) * plotH
            canvas.drawLine(plotLeft, gy, plotRight, gy, gridPaint)
            canvas.drawText("$score", plotLeft - 5f, gy + 2.5f, axisLabelPaint)
        }

        val shown = if (points.size > 12) points.takeLast(12) else points
        val stepX = if (shown.size > 1) plotW / (shown.size - 1) else 0f

        // Sınıf ortalaması kesikli çizgi
        val classPath = Path()
        var startedClass = false
        shown.forEachIndexed { idx, pt ->
            val avg = pt.classAvgScore100 ?: return@forEachIndexed
            val cx = plotLeft + idx * stepX
            val cy = plotBottom - ((avg.toFloat().coerceIn(0f, 100f)) / 100f) * plotH
            if (!startedClass) {
                classPath.moveTo(cx, cy)
                startedClass = true
            } else {
                classPath.lineTo(cx, cy)
            }
        }
        if (startedClass) {
            val classPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AMBER
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
                pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
            }
            canvas.drawPath(classPath, classPaint)
        }

        // Öğrenci puan çizgisi
        val stuPath = Path()
        shown.forEachIndexed { idx, pt ->
            val cx = plotLeft + idx * stepX
            val cy = plotBottom - ((pt.evaluation.score100.toFloat().coerceIn(0f, 100f)) / 100f) * plotH
            if (idx == 0) stuPath.moveTo(cx, cy) else stuPath.lineTo(cx, cy)
        }
        val stuLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NAVY
            style = Paint.Style.STROKE
            strokeWidth = 2.2f
        }
        canvas.drawPath(stuPath, stuLinePaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TURQUOISE }
        val scorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NAVY; textSize = 7.4f; textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val xLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SLATE; textSize = 6.8f; textAlign = Paint.Align.CENTER
        }

        shown.forEachIndexed { idx, pt ->
            val cx = plotLeft + idx * stepX
            val cy = plotBottom - ((pt.evaluation.score100.toFloat().coerceIn(0f, 100f)) / 100f) * plotH
            canvas.drawCircle(cx, cy, 3.4f, dotPaint)
            canvas.drawText(
                OpticalExamAnalyticsEngine.formatDecimalTr(pt.evaluation.score100, 0),
                cx,
                (cy - 6f).coerceAtLeast(plotTop + 6f),
                scorePaint
            )
            val dateLbl = OpticalLongitudinalAnalyticsEngine.formatShortDateTr(pt.exam.examDateYmd)
                .ifBlank { "S${idx + 1}" }
            canvas.drawText(dateLbl, cx, plotBottom + 13f, xLabelPaint)
        }

        // Mini Lejant (sağ üst)
        val legPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 7.2f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        legPaint.color = NAVY
        canvas.drawText("━ Öğrenci Puanı", rect.right - 148f, rect.top + 11f, legPaint)
        legPaint.color = AMBER
        canvas.drawText("┄ Sınıf Ort.", rect.right - 66f, rect.top + 11f, legPaint)
    }

    private fun drawSectionHeading(canvas: Canvas, title: String, y: Float): Float {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NAVY
            textSize = 9.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(title, MARGIN, y + 10f, paint)
        return y + 16f
    }

    private fun drawKpiBox(canvas: Canvas, rect: RectF, label: String, value: String, accent: Int) {
        canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT_BG })
        canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent; style = Paint.Style.STROKE; strokeWidth = 1.0f
        })
        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SLATE; textSize = 7.0f; textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent; textSize = 13.5f; textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(label, rect.centerX(), rect.top + 16f, lblPaint)
        canvas.drawText(value, rect.centerX(), rect.top + 36f, valPaint)
    }

    private fun drawTableRow(
        canvas: Canvas,
        startX: Float,
        y: Float,
        height: Float,
        colWidths: FloatArray,
        cells: List<String>,
        isHeader: Boolean,
        bgColor: Int
    ): Float {
        val totalW = colWidths.sum()
        canvas.drawRect(startX, y, startX + totalW, y + height, Paint().apply { color = bgColor })
        val borderPaint = Paint().apply { color = BORDER; style = Paint.Style.STROKE; strokeWidth = 0.55f }
        canvas.drawRect(startX, y, startX + totalW, y + height, borderPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isHeader) Color.WHITE else TEXT_DARK
            textSize = if (isHeader) 8.0f else 7.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, if (isHeader) Typeface.BOLD else Typeface.NORMAL)
        }
        var x = startX
        colWidths.forEachIndexed { idx, w ->
            if (idx > 0) canvas.drawLine(x, y, x, y + height, borderPaint)
            val txt = cells.getOrElse(idx) { "" }
            val clean = truncateText(txt, textPaint, w - 6f)
            val baseline = y + height * 0.5f + 2.7f
            if (idx == 0 || (idx == 1 && cells.size == 6 && colWidths[1] > 120f)) {
                textPaint.textAlign = Paint.Align.LEFT
                canvas.drawText(clean, x + 4f, baseline, textPaint)
            } else {
                textPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(clean, x + w * 0.5f, baseline, textPaint)
            }
            x += w
        }
        return y + height
    }

    private fun truncateText(raw: String, paint: Paint, maxW: Float): String {
        if (paint.measureText(raw) <= maxW) return raw
        var clean = raw
        while (clean.length > 1 && paint.measureText("$clean…") > maxW) {
            clean = clean.dropLast(1)
        }
        return if (clean.length < raw.length) "$clean…" else clean
    }

    private fun drawFooter(canvas: Canvas, leftText: String, rightText: String) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SLATE; textSize = 7.4f }
        val pr = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SLATE; textSize = 7.4f; textAlign = Paint.Align.RIGHT }
        canvas.drawLine(MARGIN, PAGE_H - 34f, PAGE_W - MARGIN, PAGE_H - 34f, Paint().apply { color = BORDER; strokeWidth = 0.6f })
        canvas.drawText(leftText, MARGIN, PAGE_H - 20f, p)
        canvas.drawText(rightText, PAGE_W - MARGIN, PAGE_H - 20f, pr)
    }
}
