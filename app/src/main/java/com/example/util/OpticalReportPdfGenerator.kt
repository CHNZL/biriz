package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.model.ClassRoom
import com.example.data.model.OpticalClassEvaluationReport
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalQuestionDifficulty
import com.example.data.model.OpticalQuestionItemAnalysis
import com.example.data.model.OpticalStudentEvaluation
import com.example.data.model.OpticalSubjectStudentRankEntry
import java.util.Locale

/**
 * Optik Sınav Değerlendirme PDF Raporları Üreticisi:
 * 1) Bireysel Öğrenci Sınav Sonuç Karnesi (tek öğrenci veya tüm sınıf tek PDF'te)
 * 2) Genel Sınıf, Şube, Ders ve Soru Analizi Değerlendirme Raporu
 */
object OpticalReportPdfGenerator {

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 32f
    private const val CONTENT_W = PAGE_W - MARGIN * 2

    private const val NAVY = 0xFF13294B.toInt()
    private const val CRIMSON = 0xFFB81D4D.toInt()
    private const val EMERALD = 0xFF059669.toInt()
    private const val ROSE = 0xFFDC2626.toInt()
    private const val AMBER = 0xFFD97706.toInt()
    private const val SLATE = 0xFF475569.toInt()
    private const val TEXT_DARK = 0xFF0F172A.toInt()
    private const val BORDER = 0xFFCBD5E1.toInt()
    private const val SOFT_BG = 0xFFF8FAFC.toInt()
    private const val GREEN_SOFT = 0xFFECFDF5.toInt()
    private const val RED_SOFT = 0xFFFEF2F2.toInt()

    /**
     * Bir veya tüm öğrenciler için veliye dağıtmaya hazır A4 Bireysel Sınav Sonuç Karnesi PDF'i üretir.
     */
    fun exportIndividualReportCardsPdf(
        context: Context,
        classRoom: ClassRoom,
        report: OpticalClassEvaluationReport,
        targetEvaluations: List<OpticalStudentEvaluation>,
        forShareOnly: Boolean = false
    ): OpticalSheetPdfGenerator.PdfExportResult {
        val list = targetEvaluations.ifEmpty { report.evaluations }
        val pdf = PdfDocument()
        try {
            list.forEachIndexed { idx, eval ->
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, idx + 1).create()
                val page = pdf.startPage(pageInfo)
                drawStudentReportCardPage(
                    canvas = page.canvas,
                    classRoom = classRoom,
                    report = report,
                    eval = eval,
                    pageNumber = idx + 1,
                    totalPages = list.size
                )
                pdf.finishPage(page)
            }
            val safeExam = report.exam.title.replace(Regex("[^A-Za-z0-9ÇĞİÖŞÜçğıöşü _-]"), "")
                .trim().replace(Regex("\\s+"), "_").take(28).ifBlank { "Optik_Sinav" }
            val suffix = if (list.size == 1) {
                list.first().result.studentName.replace(Regex("[^A-Za-z0-9ÇĞİÖŞÜçğıöşü _-]"), "")
                    .trim().replace(Regex("\\s+"), "_").take(20).ifBlank { "Ogrenci" }
            } else {
                "Tum_Sinif_Karneleri"
            }
            return OpticalSheetPdfGenerator.saveOrCachePdf(
                context = context,
                pdf = pdf,
                fileName = "BIRIZ_${safeExam}_${suffix}.pdf",
                pageCount = list.size.coerceAtLeast(1),
                forShareOnly = forShareOnly
            )
        } finally {
            pdf.close()
        }
    }

    /**
     * Genel Sınıf, Şube, Ders, Madde Analizi (ders ders tüm sorular en zordan en kolaya),
     * Genel Öğrenci Sıralaması ve Ders Bazlı Öğrenci Başarı Listesi PDF'i üretir.
     */
    fun exportClassEvaluationReportPdf(
        context: Context,
        classRoom: ClassRoom,
        report: OpticalClassEvaluationReport,
        forShareOnly: Boolean = false
    ): OpticalSheetPdfGenerator.PdfExportResult {
        val pdf = PdfDocument()
        try {
            val rowsPerPage = 26
            val rankingChunks = report.evaluations.chunked(rowsPerPage).ifEmpty { listOf(emptyList()) }
            val questionPages = paginateSubjectQuestionAnalyses(report)
            val subjectRankingPages = paginateSubjectStudentRankings(report)
            val totalPages = 1 + rankingChunks.size + questionPages.size + subjectRankingPages.size

            var pageNumber = 1
            // Sayfa 1: Genel Özet, Ders Ortalamaları, Şube Karşılaştırması, Puan & Ders Bazlı Zorluk Dağılımı
            val p1 = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create())
            drawClassOverviewPage(p1.canvas, classRoom, report, pageNumber, totalPages)
            pdf.finishPage(p1)

            // Sayfa 2..K: Tüm Öğrencilerin Genel Sıralı Puan & Net Tablosu
            rankingChunks.forEachIndexed { chunkIdx, pageRows ->
                pageNumber++
                val p = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create())
                drawStudentRankingTablePage(
                    canvas = p.canvas,
                    classRoom = classRoom,
                    report = report,
                    rows = pageRows,
                    pageNumber = pageNumber,
                    totalPages = totalPages,
                    isContinuation = chunkIdx > 0
                )
                pdf.finishPage(p)
            }

            // Sayfa K+1..M: Ders Ders Tüm Soruların Zorluk Derecesi ve Madde Analizi (En Zordan En Kolaya)
            questionPages.forEachIndexed { qPageIdx, pageBlocks ->
                pageNumber++
                val p = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create())
                drawSubjectQuestionAnalysisPage(
                    canvas = p.canvas,
                    classRoom = classRoom,
                    report = report,
                    blocks = pageBlocks,
                    pageNumber = pageNumber,
                    totalPages = totalPages,
                    isContinuation = qPageIdx > 0
                )
                pdf.finishPage(p)
            }

            // Sayfa M+1..Son: Her Ders İçin Ayrı Ayrı Öğrenci Başarı Sıralama Listeleri
            subjectRankingPages.forEachIndexed { srPageIdx, pageBlocks ->
                pageNumber++
                val p = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create())
                drawSubjectStudentRankingPage(
                    canvas = p.canvas,
                    classRoom = classRoom,
                    report = report,
                    blocks = pageBlocks,
                    pageNumber = pageNumber,
                    totalPages = totalPages,
                    isContinuation = srPageIdx > 0
                )
                pdf.finishPage(p)
            }

            val safeExam = report.exam.title.replace(Regex("[^A-Za-z0-9ÇĞİÖŞÜçğıöşü _-]"), "")
                .trim().replace(Regex("\\s+"), "_").take(30).ifBlank { "Optik_Sinav" }
            return OpticalSheetPdfGenerator.saveOrCachePdf(
                context = context,
                pdf = pdf,
                fileName = "BIRIZ_${safeExam}_Genel_Degerlendirme.pdf",
                pageCount = pageNumber,
                forShareOnly = forShareOnly
            )
        } finally {
            pdf.close()
        }
    }

    private data class SubjectDifficultyChunk(
        val subjectName: String,
        val totalQuestionsInSubject: Int,
        val subjectSuccessPercent: Double?,
        val isContinuation: Boolean,
        val rows: List<Pair<Int, OpticalQuestionItemAnalysis>>
    )

    private fun paginateSubjectQuestionAnalyses(
        report: OpticalClassEvaluationReport
    ): List<List<SubjectDifficultyChunk>> {
        val grouped = OpticalExamAnalyticsEngine.groupItemsBySubjectHardestFirst(
            exam = report.exam,
            itemAnalyses = report.itemAnalyses
        )
        if (grouped.isEmpty()) return emptyList()

        val summaryBySubjectId = report.subjectSummaries.associateBy { it.subjectId }
        val pages = mutableListOf<List<SubjectDifficultyChunk>>()
        var currentBlocks = mutableListOf<SubjectDifficultyChunk>()
        val startY = 76f
        val maxY = PAGE_H - 46f
        val bannerH = 22f
        val headerH = 19f
        val rowH = 18f
        val blockGap = 12f
        var y = startY

        grouped.forEach { (subj, sortedItems) ->
            val indexed = sortedItems.mapIndexed { idx, item -> (idx + 1) to item }
            val subjPct = summaryBySubjectId[subj.id]?.successPercent
            var offset = 0
            var continued = false

            while (offset < indexed.size) {
                val neededPrefix = (if (currentBlocks.isNotEmpty()) blockGap else 0f) + bannerH + headerH + rowH
                if (currentBlocks.isNotEmpty() && y + neededPrefix > maxY) {
                    pages.add(currentBlocks)
                    currentBlocks = mutableListOf()
                    y = startY
                }
                if (currentBlocks.isNotEmpty()) {
                    y += blockGap
                }
                val availableForRows = maxY - (y + bannerH + headerH)
                val fitCount = (availableForRows / rowH).toInt().coerceAtLeast(1)
                val endIdx = (offset + fitCount).coerceAtMost(indexed.size)
                val slice = indexed.subList(offset, endIdx)

                currentBlocks.add(
                    SubjectDifficultyChunk(
                        subjectName = subj.name,
                        totalQuestionsInSubject = subj.questionCount,
                        subjectSuccessPercent = subjPct,
                        isContinuation = continued,
                        rows = slice
                    )
                )
                y += bannerH + headerH + slice.size * rowH
                offset = endIdx
                continued = true

                if (offset < indexed.size) {
                    pages.add(currentBlocks)
                    currentBlocks = mutableListOf()
                    y = startY
                }
            }
        }
        if (currentBlocks.isNotEmpty()) {
            pages.add(currentBlocks)
        }
        return pages
    }

    private data class SubjectRankingChunk(
        val subjectName: String,
        val questionCount: Int,
        val avgNet: Double?,
        val avgSuccessPercent: Double?,
        val isContinuation: Boolean,
        val rows: List<OpticalSubjectStudentRankEntry>
    )

    private fun paginateSubjectStudentRankings(
        report: OpticalClassEvaluationReport
    ): List<List<SubjectRankingChunk>> {
        val grouped = OpticalExamAnalyticsEngine.buildSubjectRankings(report)
        if (grouped.isEmpty()) return emptyList()

        val summaryBySubjectId = report.subjectSummaries.associateBy { it.subjectId }
        val pages = mutableListOf<List<SubjectRankingChunk>>()
        var currentBlocks = mutableListOf<SubjectRankingChunk>()
        val startY = 76f
        val maxY = PAGE_H - 46f
        val bannerH = 22f
        val headerH = 19f
        val rowH = 19f
        val blockGap = 14f
        var y = startY

        grouped.forEach { (subj, entries) ->
            val summary = summaryBySubjectId[subj.id]
            var offset = 0
            var continued = false

            while (offset < entries.size) {
                val neededPrefix = (if (currentBlocks.isNotEmpty()) blockGap else 0f) + bannerH + headerH + rowH
                if (currentBlocks.isNotEmpty() && y + neededPrefix > maxY) {
                    pages.add(currentBlocks)
                    currentBlocks = mutableListOf()
                    y = startY
                }
                if (currentBlocks.isNotEmpty()) {
                    y += blockGap
                }
                val availableForRows = maxY - (y + bannerH + headerH)
                val fitCount = (availableForRows / rowH).toInt().coerceAtLeast(1)
                val endIdx = (offset + fitCount).coerceAtMost(entries.size)
                val slice = entries.subList(offset, endIdx)

                currentBlocks.add(
                    SubjectRankingChunk(
                        subjectName = subj.name,
                        questionCount = subj.questionCount,
                        avgNet = summary?.avgNet,
                        avgSuccessPercent = summary?.successPercent,
                        isContinuation = continued,
                        rows = slice
                    )
                )
                y += bannerH + headerH + slice.size * rowH
                offset = endIdx
                continued = true

                if (offset < entries.size) {
                    pages.add(currentBlocks)
                    currentBlocks = mutableListOf()
                    y = startY
                }
            }
        }
        if (currentBlocks.isNotEmpty()) {
            pages.add(currentBlocks)
        }
        return pages
    }

    /**
     * Seçilen kitapçık(lar) için yazdırılabilir ve paylaşılabilir A4 Cevap Anahtarı PDF'i üretir.
     */
    fun exportAnswerKeyPdf(
        context: Context,
        classRoom: ClassRoom,
        exam: OpticalExamDefinition,
        targetBooklets: List<String>,
        forShareOnly: Boolean = false
    ): OpticalSheetPdfGenerator.PdfExportResult {
        val booklets = targetBooklets
            .map { it.trim().uppercase(Locale.US) }
            .filter { it in exam.bookletLetters }
            .distinct()
            .ifEmpty { listOf(exam.bookletLetters.firstOrNull() ?: "A") }

        val pdf = PdfDocument()
        var pageNumber = 0
        try {
            booklets.forEach { booklet ->
                pageNumber++
                var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create())
                var canvas = page.canvas
                var y = drawAnswerKeyHeader(
                    canvas = canvas,
                    classRoom = classRoom,
                    exam = exam,
                    booklet = booklet,
                    isContinuation = false
                )

                val colsPerRow = 5
                val cellGap = 6f
                val cellW = (CONTENT_W - cellGap * (colsPerRow - 1)) / colsPerRow
                val cellH = 21f
                val rowStep = cellH + 4f
                val maxY = PAGE_H - 46f

                exam.subjects.forEach { subj ->
                    val answers = exam.answerKeyFor(booklet, subj.id)
                    val subjRows = (0 until subj.questionCount).chunked(colsPerRow)

                    // Ders başlığı + en az 1 satır sığmıyorsa yeni sayfaya geç
                    val classLabel = "${classRoom.gradeLevel}/${classRoom.section}"
                    if (y + 24f + rowStep > maxY) {
                        drawFooter(canvas, "BİRİZ Optik Cevap Anahtarı • $classLabel", "Kitapçık $booklet • Sayfa $pageNumber")
                        pdf.finishPage(page)
                        pageNumber++
                        page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create())
                        canvas = page.canvas
                        y = drawAnswerKeyHeader(
                            canvas = canvas,
                            classRoom = classRoom,
                            exam = exam,
                            booklet = booklet,
                            isContinuation = true
                        )
                    }

                    // Ders Başlık Şeridi
                    val barRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 20f)
                    canvas.drawRoundRect(barRect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT_BG })
                    canvas.drawRoundRect(barRect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = BORDER; style = Paint.Style.STROKE; strokeWidth = 0.7f
                    })
                    canvas.drawRoundRect(
                        RectF(MARGIN, y, MARGIN + 4f, y + 20f),
                        3f,
                        3f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NAVY }
                    )
                    val subjTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = NAVY
                        textSize = 9.5f
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                    val filledInSubj = answers.count { it.isNotBlank() }
                    val subjRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = SLATE
                        textSize = 8.2f
                        textAlign = Paint.Align.RIGHT
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                    val subjTitleText = if (exam.isContinuousMiniExam && exam.subjects.size > 1) {
                        "${subj.name} (${exam.subjectQuestionRangeLabel(subj.id)})"
                    } else {
                        subj.name
                    }
                    canvas.drawText(subjTitleText, MARGIN + 10f, y + 13.5f, subjTitlePaint)
                    canvas.drawText(
                        "$filledInSubj / ${subj.questionCount} Soru",
                        PAGE_W - MARGIN - 8f,
                        y + 13.2f,
                        subjRightPaint
                    )
                    y += 24f

                    subjRows.forEach { chunk ->
                        if (y + cellH > maxY) {
                            drawFooter(canvas, "BİRİZ Optik Cevap Anahtarı • $classLabel", "Kitapçık $booklet • Sayfa $pageNumber")
                            pdf.finishPage(page)
                            pageNumber++
                            page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create())
                            canvas = page.canvas
                            y = drawAnswerKeyHeader(
                                canvas = canvas,
                                classRoom = classRoom,
                                exam = exam,
                                booklet = booklet,
                                isContinuation = true
                            )
                        }
                        chunk.forEachIndexed { colIdx, qIdx ->
                            val x = MARGIN + colIdx * (cellW + cellGap)
                            val rect = RectF(x, y, x + cellW, y + cellH)
                            val ans = answers.getOrElse(qIdx) { "" }.trim()
                            val hasAns = ans.isNotBlank()
                            val cellBg = if (colIdx % 2 == 0) SOFT_BG else Color.WHITE
                            canvas.drawRoundRect(
                                rect,
                                4f,
                                4f,
                                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = cellBg
                                }
                            )
                            canvas.drawRoundRect(
                                rect,
                                4f,
                                4f,
                                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = BORDER
                                    style = Paint.Style.STROKE
                                    strokeWidth = 0.65f
                                }
                            )
                            val qNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = SLATE
                                textSize = 8.4f
                                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                            }
                            val ansPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = if (hasAns) NAVY else SLATE
                                textSize = 10.2f
                                textAlign = Paint.Align.RIGHT
                                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                            }
                            val displayQNo = exam.displayQuestionNumber(subj.id, qIdx)
                            canvas.drawText(String.format(Locale.US, "%02d.", displayQNo), x + 8f, y + 14f, qNumPaint)
                            canvas.drawText(if (hasAns) ans else "-", x + cellW - 10f, y + 14.5f, ansPaint)
                        }
                        y += rowStep
                    }
                    y += 8f
                }

                val classLabel = "${classRoom.gradeLevel}/${classRoom.section}"
                drawFooter(canvas, "BİRİZ Optik Cevap Anahtarı • $classLabel", "Kitapçık $booklet • Sayfa $pageNumber")
                pdf.finishPage(page)
            }

            val safeExam = exam.title.replace(Regex("[^A-Za-z0-9ÇĞİÖŞÜçğıöşü _-]"), "")
                .trim().replace(Regex("\\s+"), "_").take(28).ifBlank { "Optik_Sinav" }
            val bookletTag = booklets.joinToString("-")
            return OpticalSheetPdfGenerator.saveOrCachePdf(
                context = context,
                pdf = pdf,
                fileName = "BIRIZ_${safeExam}_Cevap_Anahtari_${bookletTag}.pdf",
                pageCount = pageNumber.coerceAtLeast(1),
                forShareOnly = forShareOnly
            )
        } finally {
            pdf.close()
        }
    }

    private fun drawAnswerKeyHeader(
        canvas: Canvas,
        classRoom: ClassRoom,
        exam: OpticalExamDefinition,
        booklet: String,
        isContinuation: Boolean
    ): Float {
        canvas.drawColor(Color.WHITE)
        val headerH = if (isContinuation) 56f else 84f
        val headerRect = RectF(MARGIN, MARGIN, PAGE_W - MARGIN, MARGIN + headerH)
        canvas.drawRoundRect(headerRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NAVY })

        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF38BDF8.toInt()
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = if (isContinuation) 12.5f else 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE2E8F0.toInt()
            textSize = 8.8f
        }

        val topLabel = if (isContinuation) "CEVAP ANAHTARI (DEVAM)" else "BİRİZ OPTİK CEVAP ANAHTARI"
        canvas.drawText(topLabel, MARGIN + 14f, MARGIN + 19f, badgePaint)
        canvas.drawText(exam.title, MARGIN + 14f, MARGIN + (if (isContinuation) 38f else 41f), titlePaint)
        if (!isContinuation) {
            val answered = exam.answeredKeyCount(booklet)
            val classDesc = listOfNotNull(
                classRoom.schoolName.takeIf { it.isNotBlank() },
                "${classRoom.gradeLevel}/${classRoom.section}"
            ).joinToString(" • ")
            val meta = "$classDesc • ${OpticalExamAnalyticsEngine.formatYmdTr(exam.examDateYmd)} • $answered/${exam.totalQuestions} İşaretli"
            canvas.drawText(meta, MARGIN + 14f, MARGIN + 61f, subPaint)
        }

        // Sağ Kitapçık Rozeti
        val pillW = 92f
        val pillH = 26f
        val pillX = PAGE_W - MARGIN - pillW - 12f
        val pillY = MARGIN + (headerH - pillH) * 0.5f
        canvas.drawRoundRect(
            RectF(pillX, pillY, pillX + pillW, pillY + pillH),
            7f,
            7f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0F766E.toInt() }
        )
        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 10f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("$booklet KİTAPÇIĞI", pillX + pillW * 0.5f, pillY + 16.5f, pillTextPaint)

        return MARGIN + headerH + 14f
    }

    private fun drawStudentReportCardPage(
        canvas: Canvas,
        classRoom: ClassRoom,
        report: OpticalClassEvaluationReport,
        eval: OpticalStudentEvaluation,
        pageNumber: Int,
        totalPages: Int
    ) {
        val exam = report.exam
        canvas.drawColor(Color.WHITE)

        // Üst Lacivert Başlık Bandı
        val headerRect = RectF(MARGIN, MARGIN, PAGE_W - MARGIN, 102f)
        canvas.drawRoundRect(headerRect, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NAVY })

        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val whiteMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            textSize = 8.5f
        }
        whiteBold.textSize = 14f
        canvas.drawText("BİREYSEL SINAV SONUÇ BELGESİ", MARGIN + 16f, 56f, whiteBold)
        whiteBold.textSize = 10.5f
        canvas.drawText(exam.title.uppercase(Locale("tr", "TR")), MARGIN + 16f, 74f, whiteBold)
        canvas.drawText(
            "${classRoom.schoolName.ifBlank { "BİRİZ Sınıf" }} • ${OpticalExamAnalyticsEngine.formatYmdTr(exam.examDateYmd)}",
            MARGIN + 16f,
            90f,
            whiteMuted
        )

        // Öğrenci Kimlik Kartı
        var y = 114f
        val infoRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 54f)
        canvas.drawRoundRect(infoRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT_BG })
        canvas.drawRoundRect(infoRect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BORDER; style = Paint.Style.STROKE; strokeWidth = 1f
        })
        val darkBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val slateText = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SLATE; textSize = 9f }
        darkBold.textSize = 13f
        canvas.drawText(eval.result.studentName, MARGIN + 14f, y + 22f, darkBold)
        canvas.drawText(
            "Okul No: ${eval.result.studentNumber.ifBlank { "-" }}   •   Şube: ${eval.result.gradeSectionLabel.ifBlank { "${classRoom.gradeLevel}/${classRoom.section}" }}   •   Kitapçık: ${eval.result.booklet}",
            MARGIN + 14f,
            y + 40f,
            slateText
        )

        // 4 KPI Kutusu (Puan, Sıra, Net, D/Y/B)
        y += 66f
        val gap = 8f
        val kpiW = (CONTENT_W - gap * 3) / 4f
        drawKpiCard(canvas, RectF(MARGIN, y, MARGIN + kpiW, y + 52f), "SINAV PUANI", OpticalExamAnalyticsEngine.formatDecimalTr(eval.score100, 1), NAVY)
        drawKpiCard(canvas, RectF(MARGIN + (kpiW + gap), y, MARGIN + kpiW * 2 + gap, y + 52f), "SINIF SIRASI", "${eval.classRank} / ${report.participantCount}", CRIMSON)
        drawKpiCard(canvas, RectF(MARGIN + (kpiW + gap) * 2, y, MARGIN + kpiW * 3 + gap * 2, y + 52f), "TOPLAM NET", "${OpticalExamAnalyticsEngine.formatDecimalTr(eval.totalNet, 2)} / ${eval.totalQuestions}", EMERALD)
        drawKpiCard(canvas, RectF(MARGIN + (kpiW + gap) * 3, y, PAGE_W - MARGIN, y + 52f), "D / Y / B", "${eval.totalCorrect}D • ${eval.totalWrong}Y • ${eval.totalBlank}B", AMBER)

        // Ders Bazlı Başarı & Sınıf Karşılaştırma Tablosu
        y += 68f
        darkBold.textSize = 11f
        canvas.drawText("DERS BAZLI PERFORMANS & SINIF KARŞILAŞTIRMASI", MARGIN, y, darkBold)
        y += 8f

        val colWidths = floatArrayOf(155f, 42f, 44f, 44f, 44f, 58f, 64f, CONTENT_W - 451f)
        val headers = listOf("Ders", "Soru", "Doğru", "Yanlış", "Boş", "Net", "Sınıf Ort.", "Başarı %")
        y = drawTableRow(canvas, MARGIN, y, 22f, colWidths, headers, isHeader = true, bgColor = NAVY)

        eval.subjectScores.forEachIndexed { idx, ss ->
            val classAvgNet = report.subjectSummaries.firstOrNull { it.subjectId == ss.subjectId }?.avgNet ?: 0.0
            val rowVals = listOf(
                ss.subjectName,
                ss.questionCount.toString(),
                ss.correct.toString(),
                ss.wrong.toString(),
                ss.blank.toString(),
                OpticalExamAnalyticsEngine.formatDecimalTr(ss.net, 2),
                OpticalExamAnalyticsEngine.formatDecimalTr(classAvgNet, 2),
                "%${OpticalExamAnalyticsEngine.formatDecimalTr(ss.scorePercent, 1)}"
            )
            y = drawTableRow(
                canvas, MARGIN, y, 21f, colWidths, rowVals,
                isHeader = false,
                bgColor = if (idx % 2 == 1) SOFT_BG else Color.WHITE
            )
        }

        // Soru Bazlı Cevap Anahtarı & Öğrenci Cevapları Tablosu
        y += 18f
        darkBold.textSize = 11f
        canvas.drawText("SORU BAZLI CEVAP KARŞILAŞTIRMASI", MARGIN, y, darkBold)
        y += 6f
        y = drawAnswerComparisonLegend(canvas, MARGIN, y)
        y += 8f

        val chipW = 33.2f
        val chipH = 28f
        val chipGap = 2.3f
        val perLine = ((CONTENT_W + chipGap) / (chipW + chipGap)).toInt().coerceAtLeast(10)

        val subjTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = CRIMSON
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val chipNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SLATE
            textSize = 6.3f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val emeraldDark = 0xFF047857.toInt()
        val amberSoft = 0xFFFFFBEB.toInt()

        exam.subjects.forEach { subj ->
            if (y > PAGE_H - 72f) return@forEach
            val subjHeaderText = if (exam.isContinuousMiniExam && exam.subjects.size > 1) {
                "${subj.name.uppercase(Locale("tr", "TR"))} (${exam.subjectQuestionRangeLabel(subj.id)})"
            } else {
                subj.name.uppercase(Locale("tr", "TR"))
            }
            canvas.drawText(subjHeaderText, MARGIN, y + 8f, subjTitlePaint)
            y += 12f
            val key = exam.answerKeyFor(eval.result.booklet, subj.id)
            val ans = eval.result.answersBySubject[subj.id].orEmpty()

            for (i in 0 until subj.questionCount) {
                val col = i % perLine
                if (i > 0 && col == 0) {
                    y += chipH + 3f
                    if (y > PAGE_H - 56f) break
                }
                val cx1 = MARGIN + col * (chipW + chipGap)
                val r = RectF(cx1, y, cx1 + chipW, y + chipH)
                val expected = key.getOrElse(i) { "" }
                val given = ans.getOrElse(i) { "" }
                val isCorrect = expected.isNotEmpty() && given == expected
                val isBlank = given.isEmpty()
                val isDouble = given == OpticalExamAnalyticsEngine.DOUBLE_MARK_TOKEN

                val bg = when {
                    isCorrect -> GREEN_SOFT
                    isBlank -> SOFT_BG
                    isDouble -> amberSoft
                    expected.isEmpty() -> SOFT_BG
                    else -> RED_SOFT
                }
                val borderTint = when {
                    isCorrect -> EMERALD
                    isBlank -> SLATE
                    isDouble -> AMBER
                    expected.isEmpty() -> SLATE
                    else -> ROSE
                }
                canvas.drawRoundRect(r, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg })
                canvas.drawRoundRect(r, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = borderTint; style = Paint.Style.STROKE; strokeWidth = 0.65f
                })
                canvas.drawText("${exam.displayQuestionNumber(subj.id, i)}", r.centerX(), r.top + 8.8f, chipNumPaint)

                val ansBaseline = r.top + 22.0f
                when {
                    isCorrect -> {
                        val okPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = emeraldDark
                            textSize = 8.2f
                            textAlign = Paint.Align.CENTER
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        }
                        canvas.drawText("✓ $given", r.centerX(), ansBaseline, okPaint)
                    }
                    isBlank -> {
                        if (expected.isNotEmpty()) {
                            drawStrikethroughArrowAnswer(
                                canvas = canvas,
                                centerX = r.centerX(),
                                baselineY = ansBaseline,
                                leftText = "Boş",
                                leftColor = SLATE,
                                leftStrikethrough = false,
                                leftSize = 6.2f,
                                rightText = expected,
                                rightColor = emeraldDark,
                                rightSize = 7.8f
                            )
                        } else {
                            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = SLATE
                                textSize = 6.8f
                                textAlign = Paint.Align.CENTER
                                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                            }
                            canvas.drawText("Boş", r.centerX(), ansBaseline, p)
                        }
                    }
                    isDouble -> {
                        if (expected.isNotEmpty()) {
                            drawStrikethroughArrowAnswer(
                                canvas = canvas,
                                centerX = r.centerX(),
                                baselineY = ansBaseline,
                                leftText = "Çift",
                                leftColor = AMBER,
                                leftStrikethrough = true,
                                leftSize = 5.9f,
                                rightText = expected,
                                rightColor = emeraldDark,
                                rightSize = 7.6f
                            )
                        } else {
                            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = AMBER
                                textSize = 6.6f
                                textAlign = Paint.Align.CENTER
                                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                            }
                            canvas.drawText("Çift", r.centerX(), ansBaseline, p)
                        }
                    }
                    expected.isEmpty() -> {
                        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = SLATE
                            textSize = 7.8f
                            textAlign = Paint.Align.CENTER
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        }
                        canvas.drawText(given, r.centerX(), ansBaseline, p)
                    }
                    else -> {
                        drawStrikethroughArrowAnswer(
                            canvas = canvas,
                            centerX = r.centerX(),
                            baselineY = ansBaseline,
                            leftText = given,
                            leftColor = ROSE,
                            leftStrikethrough = true,
                            leftSize = 7.8f,
                            rightText = expected,
                            rightColor = emeraldDark,
                            rightSize = 8.2f
                        )
                    }
                }
            }
            y += chipH + 10f
        }

        // Alt bilgi
        drawFooter(canvas, "BİRİZ Optik Değerlendirme • ${classRoom.teacherName}", "Sayfa $pageNumber / $totalPages")
    }

    /**
     * Yanlış / Boş / Çift işaretleme kutularında öğrencinin cevabını (gerekirse üstü çizili)
     * ve hemen yanında ok işaretiyle koyu yeşil doğru cevabı ortalayarak çizer (Örn: B̶ → A).
     */
    private fun drawStrikethroughArrowAnswer(
        canvas: Canvas,
        centerX: Float,
        baselineY: Float,
        leftText: String,
        leftColor: Int,
        leftStrikethrough: Boolean,
        leftSize: Float,
        rightText: String,
        rightColor: Int,
        rightSize: Float
    ) {
        val leftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = leftColor
            textSize = leftSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isStrikeThruText = leftStrikethrough
        }
        val arrowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SLATE
            textSize = (leftSize.coerceAtMost(rightSize) - 0.3f).coerceAtLeast(5.8f)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = rightColor
            textSize = rightSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val arrow = "→"
        val gap = 1.4f
        val leftW = leftPaint.measureText(leftText)
        val arrowW = arrowPaint.measureText(arrow)
        val rightW = rightPaint.measureText(rightText)
        val totalW = leftW + gap + arrowW + gap + rightW
        var x = centerX - totalW * 0.5f

        canvas.drawText(leftText, x, baselineY, leftPaint)
        x += leftW + gap
        canvas.drawText(arrow, x, baselineY, arrowPaint)
        x += arrowW + gap
        canvas.drawText(rightText, x, baselineY, rightPaint)
    }

    /**
     * Bireysel karne soru kutularının hemen üstüne velilerin tek bakışta anlayacağı görsel rehber çizer.
     */
    private fun drawAnswerComparisonLegend(canvas: Canvas, startX: Float, topY: Float): Float {
        val pillH = 16f
        val emeraldDark = 0xFF047857.toInt()
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SLATE
            textSize = 7.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val baseline = topY + 11.2f
        var x = startX

        // 1) Doğru örneği: [✓ A] Doğru
        val okRect = RectF(x, topY, x + 28f, topY + pillH)
        canvas.drawRoundRect(okRect, 3.5f, 3.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GREEN_SOFT })
        canvas.drawRoundRect(okRect, 3.5f, 3.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = EMERALD; style = Paint.Style.STROKE; strokeWidth = 0.6f
        })
        canvas.drawText(
            "✓ A",
            okRect.centerX(),
            baseline,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = emeraldDark; textSize = 7.5f; textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        )
        x = okRect.right + 5f
        val okLabel = "Doğru"
        canvas.drawText(okLabel, x, baseline, labelPaint)
        x += labelPaint.measureText(okLabel) + 14f

        // 2) Yanlış örneği: [B̶→A] Yanlış (Doğrusu A)
        val wrongRect = RectF(x, topY, x + 34f, topY + pillH)
        canvas.drawRoundRect(wrongRect, 3.5f, 3.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = RED_SOFT })
        canvas.drawRoundRect(wrongRect, 3.5f, 3.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ROSE; style = Paint.Style.STROKE; strokeWidth = 0.6f
        })
        drawStrikethroughArrowAnswer(
            canvas = canvas,
            centerX = wrongRect.centerX(),
            baselineY = baseline,
            leftText = "B",
            leftColor = ROSE,
            leftStrikethrough = true,
            leftSize = 7.4f,
            rightText = "A",
            rightColor = emeraldDark,
            rightSize = 7.8f
        )
        x = wrongRect.right + 5f
        val wrongLabel = "Yanlış (Doğrusu A)"
        canvas.drawText(wrongLabel, x, baseline, labelPaint)
        x += labelPaint.measureText(wrongLabel) + 14f

        // 3) Boş örneği: [Boş→A] Boş (Doğrusu A)
        val blankRect = RectF(x, topY, x + 36f, topY + pillH)
        canvas.drawRoundRect(blankRect, 3.5f, 3.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT_BG })
        canvas.drawRoundRect(blankRect, 3.5f, 3.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SLATE; style = Paint.Style.STROKE; strokeWidth = 0.6f
        })
        drawStrikethroughArrowAnswer(
            canvas = canvas,
            centerX = blankRect.centerX(),
            baselineY = baseline,
            leftText = "Boş",
            leftColor = SLATE,
            leftStrikethrough = false,
            leftSize = 6.2f,
            rightText = "A",
            rightColor = emeraldDark,
            rightSize = 7.6f
        )
        x = blankRect.right + 5f
        canvas.drawText("Boş (Doğrusu A)", x, baseline, labelPaint)

        return topY + pillH
    }

    private fun drawClassOverviewPage(
        canvas: Canvas,
        classRoom: ClassRoom,
        report: OpticalClassEvaluationReport,
        pageNumber: Int,
        totalPages: Int
    ) {
        val exam = report.exam
        canvas.drawColor(Color.WHITE)

        val headerRect = RectF(MARGIN, MARGIN, PAGE_W - MARGIN, 102f)
        canvas.drawRoundRect(headerRect, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NAVY })
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        whiteBold.textSize = 14f
        canvas.drawText("SINIF GENEL SINAV DEĞERLENDİRME RAPORU", MARGIN + 16f, 56f, whiteBold)
        whiteBold.textSize = 10.5f
        canvas.drawText(exam.title.uppercase(Locale("tr", "TR")), MARGIN + 16f, 74f, whiteBold)
        canvas.drawText(
            "${classRoom.schoolName.ifBlank { "BİRİZ" }} • ${classRoom.gradeLevel}/${classRoom.section} • ${OpticalExamAnalyticsEngine.formatYmdTr(exam.examDateYmd)}",
            MARGIN + 16f,
            90f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFCBD5E1.toInt(); textSize = 8.5f }
        )

        var y = 114f
        val gap = 8f
        val kpiW = (CONTENT_W - gap * 3) / 4f
        drawKpiCard(canvas, RectF(MARGIN, y, MARGIN + kpiW, y + 52f), "KATILIM", "${report.participantCount} Öğrenci", NAVY)
        drawKpiCard(canvas, RectF(MARGIN + (kpiW + gap), y, MARGIN + kpiW * 2 + gap, y + 52f), "SINIF ORT. PUAN", OpticalExamAnalyticsEngine.formatDecimalTr(report.avgScore100, 1), EMERALD)
        drawKpiCard(canvas, RectF(MARGIN + (kpiW + gap) * 2, y, MARGIN + kpiW * 3 + gap * 2, y + 52f), "ORTALAMA NET", "${OpticalExamAnalyticsEngine.formatDecimalTr(report.avgNet, 2)} / ${exam.totalQuestions}", CRIMSON)
        drawKpiCard(canvas, RectF(MARGIN + (kpiW + gap) * 3, y, PAGE_W - MARGIN, y + 52f), "EN YÜKSEK / DÜŞÜK", "${OpticalExamAnalyticsEngine.formatDecimalTr(report.highestScore100, 1)} / ${OpticalExamAnalyticsEngine.formatDecimalTr(report.lowestScore100, 1)}", AMBER)

        val secTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = TEXT_DARK; textSize = 11f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        // Ders Bazlı Sınıf Ortalamaları
        y += 68f
        canvas.drawText("DERS BAZLI SINIF ORTALAMALARI", MARGIN, y, secTitle)
        y += 8f
        val sWidths = floatArrayOf(175f, 48f, 58f, 58f, 58f, 62f, CONTENT_W - 459f)
        y = drawTableRow(canvas, MARGIN, y, 22f, sWidths, listOf("Ders", "Soru", "Ort. D", "Ort. Y", "Ort. B", "Ort. Net", "Başarı %"), true, NAVY)
        report.subjectSummaries.forEachIndexed { idx, s ->
            y = drawTableRow(
                canvas, MARGIN, y, 21f, sWidths,
                listOf(
                    s.subjectName,
                    s.questionCount.toString(),
                    OpticalExamAnalyticsEngine.formatDecimalTr(s.avgCorrect, 1),
                    OpticalExamAnalyticsEngine.formatDecimalTr(s.avgWrong, 1),
                    OpticalExamAnalyticsEngine.formatDecimalTr(s.avgBlank, 1),
                    OpticalExamAnalyticsEngine.formatDecimalTr(s.avgNet, 2),
                    "%${OpticalExamAnalyticsEngine.formatDecimalTr(s.successPercent, 1)}"
                ),
                false, if (idx % 2 == 1) SOFT_BG else Color.WHITE
            )
        }

        // Şube Bazlı Karşılaştırma (varsa)
        if (report.sectionSummaries.size > 1) {
            y += 18f
            canvas.drawText("ŞUBE BAZLI KARŞILAŞTIRMA", MARGIN, y, secTitle)
            y += 8f
            val secWidths = floatArrayOf(120f, 80f, 110f, 110f, CONTENT_W - 420f)
            y = drawTableRow(canvas, MARGIN, y, 21f, secWidths, listOf("Şube", "Öğrenci", "Ort. Puan", "Ort. Net", "En Yüksek / Düşük"), true, CRIMSON)
            report.sectionSummaries.forEachIndexed { idx, sec ->
                y = drawTableRow(
                    canvas, MARGIN, y, 20f, secWidths,
                    listOf(
                        sec.sectionLabel,
                        sec.studentCount.toString(),
                        OpticalExamAnalyticsEngine.formatDecimalTr(sec.avgScore100, 1),
                        OpticalExamAnalyticsEngine.formatDecimalTr(sec.avgNet, 2),
                        "${OpticalExamAnalyticsEngine.formatDecimalTr(sec.maxScore100, 1)} / ${OpticalExamAnalyticsEngine.formatDecimalTr(sec.minScore100, 1)}"
                    ),
                    false, if (idx % 2 == 1) SOFT_BG else Color.WHITE
                )
            }
        }

        // Puan Dağılımı
        y += 18f
        canvas.drawText("PUAN DAĞILIMI (100 ÜZERİNDEN)", MARGIN, y, secTitle)
        y += 8f
        val bWidths = floatArrayOf(CONTENT_W / 4f, CONTENT_W / 4f, CONTENT_W / 4f, CONTENT_W / 4f)
        y = drawTableRow(canvas, MARGIN, y, 20f, bWidths, listOf("85 - 100 (Çok İyi)", "70 - 84 (İyi)", "50 - 69 (Orta)", "0 - 49 (Destek)"), true, SLATE)
        y = drawTableRow(
            canvas, MARGIN, y, 22f, bWidths,
            listOf(
                "${report.scoreBuckets["85-100"] ?: 0} öğrenci",
                "${report.scoreBuckets["70-84"] ?: 0} öğrenci",
                "${report.scoreBuckets["50-69"] ?: 0} öğrenci",
                "${report.scoreBuckets["0-49"] ?: 0} öğrenci"
            ),
            false, SOFT_BG
        )

        // Ders Bazlı Soru Zorluk Dağılımı Özeti (Tüm soruların ayrıntılı listesi sonraki sayfalardadır)
        val groupedBySubject = OpticalExamAnalyticsEngine.groupItemsBySubjectHardestFirst(exam, report.itemAnalyses)
        val summaryNeededH = 38f + groupedBySubject.size * 20f + 22f
        if (groupedBySubject.isNotEmpty() && y + summaryNeededH < PAGE_H - 48f) {
            y += 18f
            canvas.drawText("DERS BAZLI SORU ZORLUK DAĞILIMI ÖZETİ", MARGIN, y, secTitle)
            y += 8f
            val dWidths = floatArrayOf(165f, 44f, 64f, 64f, 64f, 64f, CONTENT_W - 465f)
            y = drawTableRow(
                canvas, MARGIN, y, 21f, dWidths,
                listOf("Ders", "Soru", "Çok Zor", "Zor", "Orta", "Kolay", "Çok Kolay"),
                true, NAVY
            )
            groupedBySubject.forEachIndexed { idx, (subj, items) ->
                val veryHard = items.count { it.difficulty == OpticalQuestionDifficulty.VERY_HARD }
                val hard = items.count { it.difficulty == OpticalQuestionDifficulty.HARD }
                val med = items.count { it.difficulty == OpticalQuestionDifficulty.MEDIUM }
                val easy = items.count { it.difficulty == OpticalQuestionDifficulty.EASY }
                val veryEasy = items.count { it.difficulty == OpticalQuestionDifficulty.VERY_EASY }
                y = drawTableRow(
                    canvas, MARGIN, y, 20f, dWidths,
                    listOf(
                        subj.name,
                        items.size.toString(),
                        veryHard.toString(),
                        hard.toString(),
                        med.toString(),
                        easy.toString(),
                        veryEasy.toString()
                    ),
                    false, if (idx % 2 == 1) SOFT_BG else Color.WHITE
                )
            }
            y += 12f
            canvas.drawText(
                "* Ders bazlı tüm soruların zorluk analizi ve her dersin ayrı öğrenci başarı sıralaması sonraki sayfalarda yer almaktadır.",
                MARGIN,
                y,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SLATE; textSize = 7.7f }
            )
        }

        drawFooter(canvas, "BİRİZ Optik Değerlendirme Raporu • ${classRoom.teacherName}", "Sayfa $pageNumber / $totalPages")
    }

    private fun drawSubjectQuestionAnalysisPage(
        canvas: Canvas,
        classRoom: ClassRoom,
        report: OpticalClassEvaluationReport,
        blocks: List<SubjectDifficultyChunk>,
        pageNumber: Int,
        totalPages: Int,
        isContinuation: Boolean
    ) {
        canvas.drawColor(Color.WHITE)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NAVY
            textSize = 12.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(
            if (isContinuation) {
                "DERS BAZLI TÜM SORULARIN ZORLUK ANALİZİ (DEVAM)"
            } else {
                "DERS BAZLI TÜM SORULARIN ZORLUK ANALİZİ (EN ZORDAN EN KOLAYA)"
            },
            MARGIN,
            46f,
            titlePaint
        )
        canvas.drawText(
            "${report.exam.title} • ${classRoom.gradeLevel}/${classRoom.section} • ${report.participantCount} Öğrenci • En az doğru cevaplanandan en çok doğru cevaplanana sıralı",
            MARGIN,
            62f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SLATE; textSize = 8.2f }
        )

        var y = 76f
        val cols = floatArrayOf(28f, 42f, 36f, 44f, 48f, 76f, 58f, CONTENT_W - 332f)
        val headers = listOf("Sıra", "Soru", "Cevap", "Doğru", "Doğru %", "Zorluk Derecesi", "D / Y / B", "Şık Dağılımı")

        blocks.forEachIndexed { bIdx, block ->
            if (bIdx > 0) y += 12f

            // Ders Kategori Başlık Şeridi
            val barRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 22f)
            canvas.drawRoundRect(barRect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT_BG })
            canvas.drawRoundRect(barRect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = BORDER; style = Paint.Style.STROKE; strokeWidth = 0.7f
            })
            canvas.drawRoundRect(
                RectF(MARGIN, y, MARGIN + 4f, y + 22f),
                3f,
                3f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NAVY }
            )
            val subjPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = NAVY
                textSize = 9.4f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subjTitle = if (block.isContinuation) {
                "${block.subjectName} (Devam)"
            } else {
                block.subjectName
            }
            canvas.drawText(subjTitle, MARGIN + 10f, y + 14.5f, subjPaint)

            val rightMeta = buildString {
                append("${block.totalQuestionsInSubject} Soru")
                block.subjectSuccessPercent?.let {
                    append(" • Ders Ort: %${OpticalExamAnalyticsEngine.formatDecimalTr(it, 1)}")
                }
            }
            canvas.drawText(
                rightMeta,
                PAGE_W - MARGIN - 8f,
                y + 14.2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = SLATE
                    textSize = 8.2f
                    textAlign = Paint.Align.RIGHT
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            )
            y += 22f

            // Tablo Başlık Satırı
            y = drawTableRow(canvas, MARGIN, y, 19f, cols, headers, true, NAVY)

            // Dersin Soruları (En Zordan En Kolaya)
            block.rows.forEachIndexed { rIdx, (rankInSubj, q) ->
                val distText = q.choiceDistribution.entries.joinToString(" ") { "${it.key}:${it.value}" }
                val cells = listOf(
                    "$rankInSubj.",
                    "${q.questionNumber}.",
                    q.correctChoice.ifBlank { "-" },
                    "${q.correctCount}/${q.totalResponses}",
                    "%${OpticalExamAnalyticsEngine.formatDecimalTr(q.successPercent, 1)}",
                    q.difficulty.label,
                    "${q.correctCount}/${q.wrongCount}/${q.blankCount}",
                    distText
                )
                val diffColor = when (q.difficulty) {
                    OpticalQuestionDifficulty.VERY_HARD -> ROSE
                    OpticalQuestionDifficulty.HARD -> 0xFFC2410C.toInt()
                    OpticalQuestionDifficulty.MEDIUM -> AMBER
                    OpticalQuestionDifficulty.EASY -> 0xFF2563EB.toInt()
                    OpticalQuestionDifficulty.VERY_EASY -> EMERALD
                }
                y = drawQuestionDifficultyRow(
                    canvas = canvas,
                    startX = MARGIN,
                    y = y,
                    height = 18f,
                    colWidths = cols,
                    cells = cells,
                    bgColor = if (rIdx % 2 == 1) SOFT_BG else Color.WHITE,
                    difficultyColIdx = 5,
                    difficultyColor = diffColor
                )
            }
        }

        drawFooter(canvas, "BİRİZ Optik Değerlendirme Raporu • ${classRoom.teacherName}", "Sayfa $pageNumber / $totalPages")
    }

    private fun drawQuestionDifficultyRow(
        canvas: Canvas,
        startX: Float,
        y: Float,
        height: Float,
        colWidths: FloatArray,
        cells: List<String>,
        bgColor: Int,
        difficultyColIdx: Int,
        difficultyColor: Int
    ): Float {
        val totalW = colWidths.sum()
        canvas.drawRect(startX, y, startX + totalW, y + height, Paint().apply { color = bgColor })
        val borderPaint = Paint().apply { color = BORDER; style = Paint.Style.STROKE; strokeWidth = 0.6f }
        canvas.drawRect(startX, y, startX + totalW, y + height, borderPaint)

        var x = startX
        colWidths.forEachIndexed { idx, w ->
            if (idx > 0) canvas.drawLine(x, y, x, y + height, borderPaint)
            val txt = cells.getOrElse(idx) { "" }
            val isDiff = idx == difficultyColIdx
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isDiff) difficultyColor else TEXT_DARK
                textSize = 7.9f
                typeface = Typeface.create(Typeface.SANS_SERIF, if (isDiff || idx == 1) Typeface.BOLD else Typeface.NORMAL)
            }
            val maxW = w - 6f
            var clean = txt
            while (clean.length > 1 && textPaint.measureText(clean) > maxW) {
                clean = clean.dropLast(1)
            }
            if (clean.length < txt.length && clean.length > 1) clean = clean.dropLast(1) + "…"
            val baseline = y + height * 0.5f + 2.6f
            if (idx == cells.lastIndex) {
                textPaint.textAlign = Paint.Align.LEFT
                canvas.drawText(clean, x + 5f, baseline, textPaint)
            } else {
                textPaint.textAlign = Paint.Align.CENTER
                canvas.drawText(clean, x + w * 0.5f, baseline, textPaint)
            }
            x += w
        }
        return y + height
    }

    private fun drawStudentRankingTablePage(
        canvas: Canvas,
        classRoom: ClassRoom,
        report: OpticalClassEvaluationReport,
        rows: List<OpticalStudentEvaluation>,
        pageNumber: Int,
        totalPages: Int,
        isContinuation: Boolean
    ) {
        canvas.drawColor(Color.WHITE)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NAVY; textSize = 12.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(
            if (isContinuation) "ÖĞRENCİ SIRALAMA LİSTESİ (DEVAM)" else "ÖĞRENCİ BAŞARI SIRALAMASI VE PUAN LİSTESİ",
            MARGIN, 46f, titlePaint
        )
        canvas.drawText(
            "${report.exam.title} • ${classRoom.gradeLevel}/${classRoom.section}",
            MARGIN, 62f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SLATE; textSize = 8.5f }
        )

        var y = 74f
        val cols = floatArrayOf(34f, 46f, 175f, 46f, 36f, 38f, 38f, 38f, 42f, CONTENT_W - 493f)
        val headers = listOf("Sıra", "No", "Adı Soyadı", "Şube", "Kit.", "D", "Y", "B", "Net", "Puan")
        y = drawTableRow(canvas, MARGIN, y, 22f, cols, headers, true, NAVY)

        rows.forEachIndexed { idx, ev ->
            val values = listOf(
                "${ev.classRank}",
                ev.result.studentNumber.ifBlank { "-" },
                ev.result.studentName,
                ev.result.gradeSectionLabel.ifBlank { "-" },
                ev.result.booklet,
                ev.totalCorrect.toString(),
                ev.totalWrong.toString(),
                ev.totalBlank.toString(),
                OpticalExamAnalyticsEngine.formatDecimalTr(ev.totalNet, 1),
                OpticalExamAnalyticsEngine.formatDecimalTr(ev.score100, 1)
            )
            y = drawTableRow(
                canvas, MARGIN, y, 21f, cols, values,
                false, if (idx % 2 == 1) SOFT_BG else Color.WHITE
            )
        }

        drawFooter(canvas, "BİRİZ Optik Değerlendirme Raporu", "Sayfa $pageNumber / $totalPages")
    }

    private fun drawSubjectStudentRankingPage(
        canvas: Canvas,
        classRoom: ClassRoom,
        report: OpticalClassEvaluationReport,
        blocks: List<SubjectRankingChunk>,
        pageNumber: Int,
        totalPages: Int,
        isContinuation: Boolean
    ) {
        canvas.drawColor(Color.WHITE)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NAVY
            textSize = 12.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(
            if (isContinuation) {
                "DERS BAZLI ÖĞRENCİ BAŞARI SIRALAMASI (DEVAM)"
            } else {
                "DERS BAZLI ÖĞRENCİ BAŞARI SIRALAMASI"
            },
            MARGIN,
            46f,
            titlePaint
        )
        canvas.drawText(
            "${report.exam.title} • ${classRoom.gradeLevel}/${classRoom.section} • ${report.participantCount} Öğrenci • Her ders için ayrı başarı listesi",
            MARGIN,
            62f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SLATE; textSize = 8.2f }
        )

        var y = 76f
        val cols = floatArrayOf(32f, 42f, 158f, 42f, 32f, 32f, 32f, 44f, 50f, CONTENT_W - 464f)
        val headers = listOf("Sıra", "No", "Öğrenci Adı Soyadı", "Şube", "D", "Y", "B", "Net", "Başarı %", "Ort. Farkı")

        blocks.forEachIndexed { bIdx, block ->
            if (bIdx > 0) y += 14f

            // Ders Kategori Başlık Şeridi
            val barRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 22f)
            canvas.drawRoundRect(barRect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT_BG })
            canvas.drawRoundRect(barRect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = BORDER; style = Paint.Style.STROKE; strokeWidth = 0.7f
            })
            canvas.drawRoundRect(
                RectF(MARGIN, y, MARGIN + 4f, y + 22f),
                3f,
                3f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CRIMSON }
            )
            val subjPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = NAVY
                textSize = 9.4f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val subjTitle = if (block.isContinuation) {
                "${block.subjectName} — Öğrenci Başarı Listesi (Devam)"
            } else {
                "${block.subjectName} — Öğrenci Başarı Listesi"
            }
            canvas.drawText(subjTitle, MARGIN + 10f, y + 14.5f, subjPaint)

            val rightMeta = buildString {
                append("${block.questionCount} Soru")
                block.avgNet?.let {
                    append(" • Ort. Net: ${OpticalExamAnalyticsEngine.formatDecimalTr(it, 2)}")
                }
                block.avgSuccessPercent?.let {
                    append(" • Ort: %${OpticalExamAnalyticsEngine.formatDecimalTr(it, 1)}")
                }
            }
            canvas.drawText(
                rightMeta,
                PAGE_W - MARGIN - 8f,
                y + 14.2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = SLATE
                    textSize = 8.0f
                    textAlign = Paint.Align.RIGHT
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            )
            y += 22f

            // Tablo Başlık Satırı
            y = drawTableRow(canvas, MARGIN, y, 19f, cols, headers, true, NAVY)

            // Dersin Öğrenci Sıralaması
            block.rows.forEachIndexed { rIdx, entry ->
                val ev = entry.evaluation
                val ss = entry.subjectScore
                val diffText = when {
                    entry.diffFromClassAvgPercent >= 0.1 -> "+${OpticalExamAnalyticsEngine.formatDecimalTr(entry.diffFromClassAvgPercent, 1)}%"
                    entry.diffFromClassAvgPercent <= -0.1 -> "${OpticalExamAnalyticsEngine.formatDecimalTr(entry.diffFromClassAvgPercent, 1)}%"
                    else -> "0,0%"
                }
                val diffColor = when {
                    entry.diffFromClassAvgPercent >= 0.1 -> EMERALD
                    entry.diffFromClassAvgPercent <= -0.1 -> ROSE
                    else -> SLATE
                }
                val pctColor = when {
                    ss.scorePercent >= 85.0 -> EMERALD
                    ss.scorePercent >= 70.0 -> 0xFF2563EB.toInt()
                    ss.scorePercent >= 50.0 -> AMBER
                    else -> ROSE
                }
                val cells = listOf(
                    "${entry.subjectRank}.",
                    ev.result.studentNumber.ifBlank { "-" },
                    ev.result.studentName,
                    ev.result.gradeSectionLabel.ifBlank { "-" },
                    ss.correct.toString(),
                    ss.wrong.toString(),
                    ss.blank.toString(),
                    OpticalExamAnalyticsEngine.formatDecimalTr(ss.net, 1),
                    "%${OpticalExamAnalyticsEngine.formatDecimalTr(ss.scorePercent, 1)}",
                    diffText
                )
                y = drawSubjectRankingRow(
                    canvas = canvas,
                    startX = MARGIN,
                    y = y,
                    height = 19f,
                    colWidths = cols,
                    cells = cells,
                    bgColor = if (rIdx % 2 == 1) SOFT_BG else Color.WHITE,
                    pctColor = pctColor,
                    diffColor = diffColor
                )
            }
        }

        drawFooter(canvas, "BİRİZ Optik Değerlendirme Raporu • ${classRoom.teacherName}", "Sayfa $pageNumber / $totalPages")
    }

    private fun drawSubjectRankingRow(
        canvas: Canvas,
        startX: Float,
        y: Float,
        height: Float,
        colWidths: FloatArray,
        cells: List<String>,
        bgColor: Int,
        pctColor: Int,
        diffColor: Int
    ): Float {
        val totalW = colWidths.sum()
        canvas.drawRect(startX, y, startX + totalW, y + height, Paint().apply { color = bgColor })
        val borderPaint = Paint().apply { color = BORDER; style = Paint.Style.STROKE; strokeWidth = 0.6f }
        canvas.drawRect(startX, y, startX + totalW, y + height, borderPaint)

        var x = startX
        colWidths.forEachIndexed { idx, w ->
            if (idx > 0) canvas.drawLine(x, y, x, y + height, borderPaint)
            val txt = cells.getOrElse(idx) { "" }
            val textColor = when (idx) {
                8 -> pctColor
                9 -> diffColor
                else -> TEXT_DARK
            }
            val isBold = idx == 0 || idx == 8 || idx == 9
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColor
                textSize = 7.9f
                typeface = Typeface.create(Typeface.SANS_SERIF, if (isBold) Typeface.BOLD else Typeface.NORMAL)
            }
            val maxW = w - 6f
            var clean = txt
            while (clean.length > 1 && textPaint.measureText(clean) > maxW) {
                clean = clean.dropLast(1)
            }
            if (clean.length < txt.length && clean.length > 1) clean = clean.dropLast(1) + "…"
            val baseline = y + height * 0.5f + 2.6f
            if (idx == 2) {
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

    private fun drawKpiCard(canvas: Canvas, rect: RectF, label: String, value: String, accent: Int) {
        canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT_BG })
        canvas.drawRoundRect(rect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent; style = Paint.Style.STROKE; strokeWidth = 1.1f
        })
        val lblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SLATE; textSize = 7.4f; textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent; textSize = 12.5f; textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(label, rect.centerX(), rect.top + 18f, lblPaint)
        canvas.drawText(value, rect.centerX(), rect.top + 39f, valPaint)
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
        val borderPaint = Paint().apply { color = BORDER; style = Paint.Style.STROKE; strokeWidth = 0.6f }
        canvas.drawRect(startX, y, startX + totalW, y + height, borderPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isHeader) Color.WHITE else TEXT_DARK
            textSize = if (isHeader) 8.2f else 8.0f
            typeface = Typeface.create(Typeface.SANS_SERIF, if (isHeader) Typeface.BOLD else Typeface.NORMAL)
        }
        var x = startX
        colWidths.forEachIndexed { idx, w ->
            if (idx > 0) canvas.drawLine(x, y, x, y + height, borderPaint)
            val txt = cells.getOrElse(idx) { "" }
            val maxW = w - 6f
            var clean = txt
            while (clean.length > 1 && textPaint.measureText(clean) > maxW) {
                clean = clean.dropLast(1)
            }
            if (clean.length < txt.length && clean.length > 1) clean = clean.dropLast(1) + "…"
            val baseline = y + height * 0.5f + 2.8f
            if (idx == 0 && cells.size <= 8) {
                textPaint.textAlign = Paint.Align.LEFT
                canvas.drawText(clean, x + 4f, baseline, textPaint)
            } else if (idx == 2 && cells.size > 8) {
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

    private fun drawFooter(canvas: Canvas, leftText: String, rightText: String) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SLATE; textSize = 7.5f }
        val pr = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SLATE; textSize = 7.5f; textAlign = Paint.Align.RIGHT }
        canvas.drawLine(MARGIN, PAGE_H - 34f, PAGE_W - MARGIN, PAGE_H - 34f, Paint().apply { color = BORDER; strokeWidth = 0.6f })
        canvas.drawText(leftText, MARGIN, PAGE_H - 20f, p)
        canvas.drawText(rightText, PAGE_W - MARGIN, PAGE_H - 20f, pr)
    }
}
