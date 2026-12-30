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
import com.example.data.model.OpticalIndividualCoachingInsights
import com.example.data.model.OpticalIndividualQuestionRow
import com.example.data.model.OpticalQuestionDifficulty
import com.example.data.model.OpticalQuestionItemAnalysis
import com.example.data.model.OpticalQuestionOutcome
import com.example.data.model.OpticalStudentEvaluation
import com.example.data.model.OpticalSubjectScore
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

    private const val TURQUOISE = 0xFF0E7490.toInt()
    private const val BLUE = 0xFF2563EB.toInt()
    private const val VIOLET = 0xFF7C3AED.toInt()
    private const val AMBER_SOFT = 0xFFFFFBEB.toInt()

    private data class IndividualQuestionSubjectChunk(
        val subjectId: String,
        val subjectName: String,
        val questionRangeLabel: String?,
        val subjectScore: OpticalSubjectScore?,
        val classAvgPercent: Double?,
        val isContinuation: Boolean,
        val rows: List<OpticalIndividualQuestionRow>
    )

    /**
     * Bir veya tüm öğrenciler için veliye dağıtmaya hazır A4 Bireysel Sınav Sonuç & Soru Analiz Karnesi PDF'i üretir.
     * Her öğrenci kendi Sayfa 1 (Özet, Sınıf Karşılaştırması, Ders Analizi & Çalışma Rehberi) +
     * Sayfa 2..K (Tüm Soruların Detay Analizi ve Optik Cevap Karnesi) sayfalarından oluşur.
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
        var globalPageNumber = 0
        try {
            val preparedPlans = list.map { eval ->
                val questionRows = OpticalExamAnalyticsEngine.buildIndividualQuestionRows(
                    exam = report.exam,
                    report = report,
                    eval = eval
                )
                val insights = OpticalExamAnalyticsEngine.buildIndividualCoachingInsights(
                    eval = eval,
                    questionRows = questionRows
                )
                val questionPages = paginateIndividualQuestionPages(
                    exam = report.exam,
                    report = report,
                    eval = eval,
                    questionRows = questionRows
                )
                Triple(eval, insights, questionPages)
            }
            val totalPdfPages = preparedPlans.sumOf { (_, _, qPages) -> 1 + qPages.size }.coerceAtLeast(1)

            preparedPlans.forEach { (eval, insights, questionPages) ->
                val studentTotalPages = 1 + questionPages.size

                // Sayfa 1: Üst Hero + Puan Halkası, KPI'lar, Sınıf Karşılaştırması, Ders Başarısı & Çalışma Rehberi
                globalPageNumber++
                val p1 = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, globalPageNumber).create())
                drawStudentReportOverviewPage(
                    canvas = p1.canvas,
                    classRoom = classRoom,
                    report = report,
                    eval = eval,
                    insights = insights,
                    studentPageNumber = 1,
                    studentTotalPages = studentTotalPages,
                    globalPageNumber = globalPageNumber,
                    totalPdfPages = totalPdfPages,
                    isBatchExport = list.size > 1
                )
                pdf.finishPage(p1)

                // Sayfa 2..K: Soru Bazlı Detay Analizi & Optik Cevap Karnesi (Sınıf % + Zorluk)
                questionPages.forEachIndexed { qPageIdx, chunks ->
                    globalPageNumber++
                    val pq = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, globalPageNumber).create())
                    drawStudentQuestionAnalysisPage(
                        canvas = pq.canvas,
                        classRoom = classRoom,
                        report = report,
                        eval = eval,
                        chunks = chunks,
                        studentPageNumber = qPageIdx + 2,
                        studentTotalPages = studentTotalPages,
                        globalPageNumber = globalPageNumber,
                        totalPdfPages = totalPdfPages,
                        isBatchExport = list.size > 1,
                        isContinuationPage = qPageIdx > 0
                    )
                    pdf.finishPage(pq)
                }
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
                pageCount = globalPageNumber.coerceAtLeast(1),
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

    private fun paginateIndividualQuestionPages(
        exam: OpticalExamDefinition,
        report: OpticalClassEvaluationReport,
        eval: OpticalStudentEvaluation,
        questionRows: List<OpticalIndividualQuestionRow>
    ): List<List<IndividualQuestionSubjectChunk>> {
        if (questionRows.isEmpty()) return emptyList()

        val rowsBySubject = questionRows.groupBy { it.subjectId }
        val scoreBySubject = eval.subjectScores.associateBy { it.subjectId }
        val summaryBySubject = report.subjectSummaries.associateBy { it.subjectId }

        val pages = mutableListOf<List<IndividualQuestionSubjectChunk>>()
        var currentChunks = mutableListOf<IndividualQuestionSubjectChunk>()

        val firstPageStartY = 116f // Başlık bandı (50f) + boşluk + rehber şeridi (16f) + alt boşluk
        val nextPageStartY = 92f   // Devam başlık bandı (50f)
        val maxY = PAGE_H - 46f
        val bannerH = 22f
        val tableHeaderH = 17f
        val rowH = 17.5f
        val blockGap = 11f
        var y = firstPageStartY

        exam.subjects.forEach { subj ->
            val subjRows = rowsBySubject[subj.id].orEmpty()
            if (subjRows.isEmpty()) return@forEach

            val rangeLbl = if (exam.isContinuousMiniExam && exam.subjects.size > 1) {
                exam.subjectQuestionRangeLabel(subj.id)
            } else {
                null
            }
            val subjScore = scoreBySubject[subj.id]
            val classPct = summaryBySubject[subj.id]?.successPercent

            var offset = 0
            var continued = false

            while (offset < subjRows.size) {
                val neededPrefix = (if (currentChunks.isNotEmpty()) blockGap else 0f) + bannerH + tableHeaderH + rowH
                if (currentChunks.isNotEmpty() && y + neededPrefix > maxY) {
                    pages.add(currentChunks)
                    currentChunks = mutableListOf()
                    y = nextPageStartY
                }
                if (currentChunks.isNotEmpty()) {
                    y += blockGap
                }

                val availableForRows = maxY - (y + bannerH + tableHeaderH)
                val maxVisualRowPairs = (availableForRows / rowH).toInt().coerceAtLeast(1)
                // 2 sütunlu yan yana soru tablosu -> her görsel satır 2 soru barındırır
                val maxQuestionsInChunk = maxVisualRowPairs * 2
                val endIdx = (offset + maxQuestionsInChunk).coerceAtMost(subjRows.size)
                val slice = subjRows.subList(offset, endIdx)
                val visualRowPairsUsed = (slice.size + 1) / 2

                currentChunks.add(
                    IndividualQuestionSubjectChunk(
                        subjectId = subj.id,
                        subjectName = subj.name,
                        questionRangeLabel = rangeLbl,
                        subjectScore = subjScore,
                        classAvgPercent = classPct,
                        isContinuation = continued,
                        rows = slice
                    )
                )

                y += bannerH + tableHeaderH + visualRowPairsUsed * rowH
                offset = endIdx
                continued = true

                if (offset < subjRows.size) {
                    pages.add(currentChunks)
                    currentChunks = mutableListOf()
                    y = nextPageStartY
                }
            }
        }

        if (currentChunks.isNotEmpty()) {
            pages.add(currentChunks)
        }
        return pages
    }

    private fun drawStudentReportOverviewPage(
        canvas: Canvas,
        classRoom: ClassRoom,
        report: OpticalClassEvaluationReport,
        eval: OpticalStudentEvaluation,
        insights: OpticalIndividualCoachingInsights,
        studentPageNumber: Int,
        studentTotalPages: Int,
        globalPageNumber: Int,
        totalPdfPages: Int,
        isBatchExport: Boolean
    ) {
        val exam = report.exam
        canvas.drawColor(Color.WHITE)

        val hasClassStats = report.participantCount > 1
        val standing = report.resolveStudentStanding(eval)
        val perfAccent = when {
            eval.score100 >= 85.0 -> EMERALD
            eval.score100 >= 70.0 -> BLUE
            eval.score100 >= 50.0 -> AMBER
            else -> ROSE
        }

        // 1) ÜST KURUMSAL HERO & PUAN HALKASI KARTI
        val headerRect = RectF(MARGIN, MARGIN, PAGE_W - MARGIN, MARGIN + 102f)
        canvas.drawRoundRect(headerRect, 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NAVY })

        val topTagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF5EEAD4.toInt()
            textSize = 7.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val whiteBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val whiteMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFCBD5E1.toInt()
            textSize = 8.2f
        }
        val trLocale = Locale("tr", "TR")
        val textMaxW = CONTENT_W - 118f

        canvas.drawText("BİRİZ • BİREYSEL SINAV SONUÇ & ANALİZ BELGESİ", headerRect.left + 14f, headerRect.top + 18f, topTagPaint)
        whiteBold.textSize = 11.5f
        canvas.drawText(
            truncateText(exam.title.uppercase(trLocale), whiteBold, textMaxW),
            headerRect.left + 14f,
            headerRect.top + 35f,
            whiteBold
        )
        val metaLine = listOfNotNull(
            classRoom.schoolName.takeIf { it.isNotBlank() },
            OpticalExamAnalyticsEngine.formatYmdTr(exam.examDateYmd),
            "${eval.result.booklet} Kitapçığı",
            "${exam.totalQuestions} Soru",
            exam.penaltyRule.label
        ).joinToString(" • ")
        canvas.drawText(truncateText(metaLine, whiteMuted, textMaxW), headerRect.left + 14f, headerRect.top + 49f, whiteMuted)

        // Öğrenci Adı & Kimlik Satırı (Hero Alt Şeridi)
        whiteBold.textSize = 13f
        canvas.drawText(
            truncateText(eval.result.studentName.uppercase(trLocale), whiteBold, textMaxW),
            headerRect.left + 14f,
            headerRect.top + 71f,
            whiteBold
        )
        val sectionText = eval.result.gradeSectionLabel.ifBlank { "${classRoom.gradeLevel}/${classRoom.section}" }
        val studentSub = "Okul No: ${eval.result.studentNumber.ifBlank { "-" }}   •   Şube: $sectionText   •   Durum: ${insights.performanceLabel}"
        canvas.drawText(
            truncateText(studentSub, Paint(whiteMuted).apply { color = 0xFFBAE6FD.toInt() }, textMaxW),
            headerRect.left + 14f,
            headerRect.top + 87f,
            Paint(whiteMuted).apply { color = 0xFFBAE6FD.toInt() }
        )

        // Sağ Dairesel Puan Göstergesi
        val ringCx = headerRect.right - 52f
        val ringCy = headerRect.top + 51f
        val ringR = 32f
        val ringRect = RectF(ringCx - ringR, ringCy - ringR, ringCx + ringR, ringCy + ringR)
        canvas.drawArc(
            ringRect, -90f, 360f, false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x33FFFFFF
                style = Paint.Style.STROKE
                strokeWidth = 6.2f
            }
        )
        val sweepAngle = ((eval.score100 / 100.0).coerceIn(0.0, 1.0) * 360.0).toFloat()
        canvas.drawArc(
            ringRect, -90f, sweepAngle, false,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = perfAccent
                style = Paint.Style.STROKE
                strokeWidth = 6.2f
                strokeCap = Paint.Cap.ROUND
            }
        )
        canvas.drawText(
            OpticalExamAnalyticsEngine.formatDecimalTr(eval.score100, 1),
            ringCx,
            ringCy + 3.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 14.5f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        )
        canvas.drawText(
            "${OpticalExamAnalyticsEngine.formatDecimalTr(eval.totalNet, 1)} Net",
            ringCx,
            ringCy + 16f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFBAE6FD.toInt()
                textSize = 7.2f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        )

        var y = headerRect.bottom + 10f

        // 2) 4 ANA KPI KUTUSU
        val gap = 8f
        val kpiW = (CONTENT_W - gap * 3) / 4f
        val rankDisplay = if (hasClassStats && eval.classRank > 0) {
            "${eval.classRank} / ${report.participantCount}"
        } else {
            "%${OpticalExamAnalyticsEngine.formatDecimalTr(eval.score100, 0)}"
        }
        val rankLabel = if (hasClassStats && eval.classRank > 0) "SINIF SIRASI" else "BAŞARI ORANI"

        drawKpiCard(canvas, RectF(MARGIN, y, MARGIN + kpiW, y + 46f), "SINAV PUANI", "${OpticalExamAnalyticsEngine.formatDecimalTr(eval.score100, 1)} / 100", NAVY)
        drawKpiCard(canvas, RectF(MARGIN + (kpiW + gap), y, MARGIN + kpiW * 2 + gap, y + 46f), rankLabel, rankDisplay, CRIMSON)
        drawKpiCard(canvas, RectF(MARGIN + (kpiW + gap) * 2, y, MARGIN + kpiW * 3 + gap * 2, y + 46f), "TOPLAM NET", "${OpticalExamAnalyticsEngine.formatDecimalTr(eval.totalNet, 2)} / ${eval.totalQuestions}", EMERALD)
        drawKpiCard(canvas, RectF(MARGIN + (kpiW + gap) * 3, y, PAGE_W - MARGIN, y + 46f), "D / Y / B", "${eval.totalCorrect}D • ${eval.totalWrong}Y • ${eval.totalBlank}B", AMBER)
        y += 58f

        val secTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NAVY
            textSize = 10.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        // 3) SINIF KARŞILAŞTIRMASI, DERECE, YÜZDELİK DİLİM & PUAN DAĞILIMI
        if (hasClassStats) {
            canvas.drawText("SINIF KARŞILAŞTIRMASI & BAŞARI DAĞILIMI (${report.participantCount} ÖĞRENCİ)", MARGIN, y, secTitlePaint)
            y += 6f

            // Üst Karşılaştırma Şeridi: Yüzdelik Dilim + Ort. Farkı + Sınıf Ort / Ortanca / En Yük / En Düş
            val compBoxH = 38f
            val compRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + compBoxH)
            canvas.drawRoundRect(compRect, 7f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT_BG })
            canvas.drawRoundRect(compRect, 7f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = BORDER; style = Paint.Style.STROKE; strokeWidth = 0.7f
            })

            val scoreDelta = OpticalExamAnalyticsEngine.round2(eval.score100 - report.avgScore100)
            val deltaSign = if (scoreDelta >= 0.0) "+" else ""
            val deltaColor = if (scoreDelta >= 0.0) EMERALD else ROSE
            val pctText = if (standing != null && standing.percentile > 0.0) {
                "İlk %${standing.percentile.toInt().coerceAtLeast(1)}"
            } else {
                "—"
            }
            val medianVal = if (report.medianScore100 > 0.0) report.medianScore100 else report.avgScore100

            val benchCols = listOf(
                Triple("Yüzdelik Dilim", pctText, VIOLET),
                Triple("Ort. Farkı", "$deltaSign${OpticalExamAnalyticsEngine.formatDecimalTr(scoreDelta, 1)}", deltaColor),
                Triple("Sınıf Ort.", OpticalExamAnalyticsEngine.formatDecimalTr(report.avgScore100, 1), NAVY),
                Triple("Ortanca", OpticalExamAnalyticsEngine.formatDecimalTr(medianVal, 1), SLATE),
                Triple("En Yüksek", OpticalExamAnalyticsEngine.formatDecimalTr(report.highestScore100, 1), EMERALD),
                Triple("En Düşük", OpticalExamAnalyticsEngine.formatDecimalTr(report.lowestScore100, 1), ROSE)
            )
            val colSpan = CONTENT_W / benchCols.size
            benchCols.forEachIndexed { idx, (lbl, valTxt, clr) ->
                val cx = MARGIN + colSpan * (idx + 0.5f)
                if (idx > 0) {
                    val divX = MARGIN + colSpan * idx
                    canvas.drawLine(divX, y + 6f, divX, y + compBoxH - 6f, Paint().apply { color = BORDER; strokeWidth = 0.6f })
                }
                canvas.drawText(
                    valTxt, cx, y + 17.5f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = clr; textSize = 10.2f; textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                )
                canvas.drawText(
                    lbl, cx, y + 30f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = SLATE; textSize = 7.0f; textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                )
            }
            y += compBoxH + 6f

            // Çoklu şube varsa şube sırası bandı
            if (report.sectionSummaries.size > 1 && standing != null && standing.sectionLabel.isNotBlank() && standing.sectionRank > 0) {
                val secInfo = report.sectionSummaries.firstOrNull { it.sectionLabel.equals(standing.sectionLabel, ignoreCase = true) }
                val secRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 18f)
                canvas.drawRoundRect(secRect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE6FFFA.toInt() })
                canvas.drawRoundRect(secRect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = TURQUOISE; style = Paint.Style.STROKE; strokeWidth = 0.55f
                })
                canvas.drawText(
                    "Şube ${standing.sectionLabel} Sırası: ${standing.sectionRank} / ${standing.sectionParticipantCount}",
                    secRect.left + 8f, secRect.top + 12.2f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = NAVY; textSize = 7.9f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                )
                if (secInfo != null) {
                    canvas.drawText(
                        "Şube Ort: ${OpticalExamAnalyticsEngine.formatDecimalTr(secInfo.avgScore100, 1)}",
                        secRect.right - 8f, secRect.top + 12.2f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = TURQUOISE; textSize = 7.9f; textAlign = Paint.Align.RIGHT
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        }
                    )
                }
                y += 23f
            }

            // 4 Puan Dilimi & "Öğrencimiz Burada"
            if (report.scoreBuckets.isNotEmpty()) {
                val studentBucketKey = when {
                    eval.score100 >= 85.0 -> "85-100"
                    eval.score100 >= 70.0 -> "70-84"
                    eval.score100 >= 50.0 -> "50-69"
                    else -> "0-49"
                }
                val buckets = listOf(
                    Triple("85-100", "Pekiyi", EMERALD),
                    Triple("70-84", "İyi", BLUE),
                    Triple("50-69", "Orta", AMBER),
                    Triple("0-49", "Destek", ROSE)
                )
                val bGap = 6f
                val bW = (CONTENT_W - bGap * 3) / 4f
                val bH = 34f
                buckets.forEachIndexed { idx, (key, lbl, clr) ->
                    val bx = MARGIN + idx * (bW + bGap)
                    val bRect = RectF(bx, y, bx + bW, y + bH)
                    val isHere = key == studentBucketKey
                    val cnt = report.scoreBuckets[key] ?: 0
                    val bgColor = if (isHere) {
                        Color.argb(30, Color.red(clr), Color.green(clr), Color.blue(clr))
                    } else SOFT_BG
                    canvas.drawRoundRect(bRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor })
                    canvas.drawRoundRect(bRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (isHere) clr else BORDER
                        style = Paint.Style.STROKE
                        strokeWidth = if (isHere) 1.4f else 0.65f
                    })
                    canvas.drawText(
                        "$cnt kişi ($key)", bRect.centerX(), bRect.top + 13.5f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = if (isHere) clr else TEXT_DARK
                            textSize = 8.0f; textAlign = Paint.Align.CENTER
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        }
                    )
                    canvas.drawText(
                        if (isHere) "★ Öğrencimiz Burada" else lbl,
                        bRect.centerX(), bRect.top + 26.5f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = if (isHere) clr else SLATE
                            textSize = if (isHere) 7.1f else 7.2f
                            textAlign = Paint.Align.CENTER
                            typeface = Typeface.create(Typeface.SANS_SERIF, if (isHere) Typeface.BOLD else Typeface.NORMAL)
                        }
                    )
                }
                y += bH + 12f
            }
        }

        // 4) DERS BAZLI PERFORMANS, GÖRSEL ÇUBUKLAR & KOÇLUK KARTLARI
        canvas.drawText("DERS BAZLI PERFORMANS & SINIF KARŞILAŞTIRMASI", MARGIN, y, secTitlePaint)
        y += 6f

        if (eval.subjectScores.size >= 2 && insights.strongestSubject != null) {
            val coachGap = 8f
            val hasFocus = insights.focusSubject != null
            val leftW = if (hasFocus) (CONTENT_W - coachGap) / 2f else CONTENT_W
            val coachH = 30f

            val strongRect = RectF(MARGIN, y, MARGIN + leftW, y + coachH)
            canvas.drawRoundRect(strongRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GREEN_SOFT })
            canvas.drawRoundRect(strongRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = EMERALD; style = Paint.Style.STROKE; strokeWidth = 0.7f
            })
            val st = insights.strongestSubject
            canvas.drawText(
                "EN GÜÇLÜ DERS: ${st.subjectName}",
                strongRect.left + 8f, strongRect.top + 12.5f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF047857.toInt(); textSize = 7.4f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            )
            canvas.drawText(
                "%${OpticalExamAnalyticsEngine.formatDecimalTr(st.scorePercent, 1)} Başarı  •  ${OpticalExamAnalyticsEngine.formatDecimalTr(st.net, 2)} Net (${st.correct}D ${st.wrong}Y ${st.blank}B)",
                strongRect.left + 8f, strongRect.top + 23.5f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TEXT_DARK; textSize = 7.6f }
            )

            insights.focusSubject?.let { foc ->
                val focusRect = RectF(MARGIN + leftW + coachGap, y, PAGE_W - MARGIN, y + coachH)
                canvas.drawRoundRect(focusRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AMBER_SOFT })
                canvas.drawRoundRect(focusRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = AMBER; style = Paint.Style.STROKE; strokeWidth = 0.7f
                })
                canvas.drawText(
                    "GELİŞİM ALANI: ${foc.subjectName}",
                    focusRect.left + 8f, focusRect.top + 12.5f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = 0xFFB45309.toInt(); textSize = 7.4f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                )
                canvas.drawText(
                    "%${OpticalExamAnalyticsEngine.formatDecimalTr(foc.scorePercent, 1)} Başarı  •  ${foc.wrong + foc.blank} eksik soru (tekrarla hızlı gelişim)",
                    focusRect.left + 8f, focusRect.top + 23.5f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TEXT_DARK; textSize = 7.6f }
                )
            }
            y += coachH + 6f
        }

        val colWidths = floatArrayOf(118f, 30f, 28f, 28f, 28f, 44f, 46f, 46f, 44f, CONTENT_W - 412f)
        val headers = listOf("Ders", "Soru", "D", "Y", "B", "Net", "Snf Ort.", "En Yük.", "Fark", "Başarı % (Öğr. vs Snf)")
        y = drawTableRow(canvas, MARGIN, y, 19f, colWidths, headers, isHeader = true, bgColor = NAVY)

        eval.subjectScores.forEachIndexed { idx, ss ->
            val summary = report.subjectSummaries.firstOrNull { it.subjectId == ss.subjectId }
            val classAvgNet = summary?.avgNet ?: ss.net
            val classAvgPct = summary?.successPercent ?: ss.scorePercent
            val highestSubjNet = summary?.highestNet?.takeIf { it > 0.0 } ?: ss.net
            val netDiff = OpticalExamAnalyticsEngine.round2(ss.net - classAvgNet)
            val diffText = if (hasClassStats) {
                val sign = if (netDiff >= 0.0) "+" else ""
                "$sign${OpticalExamAnalyticsEngine.formatDecimalTr(netDiff, 1)}"
            } else "—"

            y = drawSubjectComparisonRowWithBars(
                canvas = canvas,
                startX = MARGIN,
                y = y,
                height = 24f,
                colWidths = colWidths,
                subjectName = ss.subjectName,
                questionCount = ss.questionCount,
                correct = ss.correct,
                wrong = ss.wrong,
                blank = ss.blank,
                studentNet = ss.net,
                classAvgNet = if (hasClassStats) classAvgNet else null,
                highestNet = if (hasClassStats) highestSubjNet else null,
                diffText = diffText,
                diffPositive = netDiff >= 0.0,
                studentPercent = ss.scorePercent,
                classAvgPercent = if (hasClassStats) classAvgPct else null,
                bgColor = if (idx % 2 == 1) SOFT_BG else Color.WHITE
            )
        }

        // 5) KİŞİSEL ÇALIŞMA & TEKRAR ÖZETİ (ZORLUK PERFORMANSI + DİKKAT HATALARI + TEKRAR SORU LİSTESİ)
        y += 12f
        if (y + 52f < PAGE_H - 44f) {
            canvas.drawText("KİŞİSEL SORU ANALİZİ & ÇALIŞMA REHBERİ", MARGIN, y, secTitlePaint)
            y += 6f

            val boxLeft = MARGIN
            val boxRight = PAGE_W - MARGIN
            val innerTextW = CONTENT_W - 18f
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TEXT_DARK; textSize = 8.0f }
            val boldLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = NAVY; textSize = 8.1f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }

            val guideParagraphs = buildList<Pair<String, String>> {
                if (insights.challengingTotalCount > 0) {
                    val label = insights.challengingQuestionsLabel.ifBlank { "Zorlayıcı Sorularda" }
                    add("$label:" to "${insights.challengingHitCount} / ${insights.challengingTotalCount} soruda doğru yanıt verildi.")
                }
                if (insights.quickWinMissedQuestions.isNotEmpty()) {
                    val quickList = insights.quickWinMissedQuestions.joinToString(" • ") { q ->
                        val pct = q.classSuccessPercent?.toInt() ?: 0
                        "${q.subjectName} ${q.questionNumber}. soru (Sınıf %$pct)"
                    }
                    add("Öncelikli Tekrar (Hızlı Net Artışı):" to "Sınıfın yarıdan fazlasının doğru yaptığı ancak kaçırılan sorular → $quickList")
                }
                if (insights.missedQuestionsBySubject.isEmpty()) {
                    add("Tekrar Durumu:" to "Tebrikler! Sınavdaki tüm sorular eksiksiz doğru yanıtlandı.")
                } else {
                    val missedText = insights.missedQuestionsBySubject.joinToString("   |   ") { (sName, nums) ->
                        "$sName: ${nums.joinToString(", ")}"
                    }
                    add("Kitapçıktan Tekrar Edilecek Sorular:" to missedText)
                }
                if (eval.totalInvalidDouble > 0) {
                    add("Optik İşaretleme Notu:" to "${eval.totalInvalidDouble} soruda çift şık işaretlendiği için geçersiz sayılmıştır.")
                }
            }

            // Gerekli yüksekliği dinamik hesapla
            val renderedBlocks = mutableListOf<Pair<String, List<String>>>()
            var neededH = 12f
            guideParagraphs.forEach { (heading, text) ->
                val wrapped = wrapTextToLines(text, bodyPaint, innerTextW, maxLines = 4)
                renderedBlocks.add(heading to wrapped)
                neededH += 11f + wrapped.size * 10.5f + 5f
            }
            val maxAvailH = (PAGE_H - 44f - y).coerceAtLeast(48f)
            val boxH = neededH.coerceAtMost(maxAvailH)
            val guideRect = RectF(boxLeft, y, boxRight, y + boxH)
            canvas.drawRoundRect(guideRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT_BG })
            canvas.drawRoundRect(guideRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = BORDER; style = Paint.Style.STROKE; strokeWidth = 0.75f
            })
            canvas.drawRoundRect(
                RectF(boxLeft, y, boxLeft + 4f, y + boxH),
                4f, 4f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = TURQUOISE }
            )

            var gy = y + 14f
            renderedBlocks.forEach { (heading, lines) ->
                if (gy + 12f > guideRect.bottom - 6f) return@forEach
                canvas.drawText(heading, boxLeft + 10f, gy, boldLabelPaint)
                gy += 11f
                lines.forEach { line ->
                    if (gy + 8f <= guideRect.bottom - 4f) {
                        canvas.drawText(line, boxLeft + 10f, gy, bodyPaint)
                        gy += 10.5f
                    }
                }
                gy += 4f
            }
        }

        val pageFooterRight = if (isBatchExport) {
            "Öğrenci Sayfa $studentPageNumber/$studentTotalPages • Belge $globalPageNumber/$totalPdfPages"
        } else {
            "Sayfa $studentPageNumber / $studentTotalPages"
        }
        drawFooter(canvas, "BİRİZ Optik Değerlendirme • ${classRoom.teacherName}", pageFooterRight)
    }

    private fun drawStudentQuestionAnalysisPage(
        canvas: Canvas,
        classRoom: ClassRoom,
        report: OpticalClassEvaluationReport,
        eval: OpticalStudentEvaluation,
        chunks: List<IndividualQuestionSubjectChunk>,
        studentPageNumber: Int,
        studentTotalPages: Int,
        globalPageNumber: Int,
        totalPdfPages: Int,
        isBatchExport: Boolean,
        isContinuationPage: Boolean
    ) {
        val exam = report.exam
        canvas.drawColor(Color.WHITE)

        // Üst Kompakt Başlık Bandı
        val headerRect = RectF(MARGIN, MARGIN, PAGE_W - MARGIN, MARGIN + 50f)
        canvas.drawRoundRect(headerRect, 9f, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = NAVY })
        canvas.drawText(
            if (isContinuationPage) "SORU BAZLI DETAY ANALİZİ & OPTİK CEVAP KARNESİ (DEVAM)"
            else "SORU BAZLI DETAY ANALİZİ & OPTİK CEVAP KARNESİ",
            headerRect.left + 12f, headerRect.top + 18f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF5EEAD4.toInt(); textSize = 8.0f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        )
        val subLine = "${eval.result.studentName} (${eval.result.booklet} Kitapçığı)  •  ${exam.title}"
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 10.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(truncateText(subLine, titlePaint, CONTENT_W - 110f), headerRect.left + 12f, headerRect.top + 36f, titlePaint)
        canvas.drawText(
            "Puan: ${OpticalExamAnalyticsEngine.formatDecimalTr(eval.score100, 1)}",
            headerRect.right - 12f, headerRect.top + 30f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; textSize = 9.5f; textAlign = Paint.Align.RIGHT
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        )

        var y = headerRect.bottom + 8f
        if (!isContinuationPage) {
            y = drawAnswerComparisonLegend(canvas, MARGIN, y) + 8f
        } else {
            y += 2f
        }

        val colGap = 11f
        val halfW = (CONTENT_W - colGap) / 2f
        // 260f içinde: Soru(24) + Anahtar(30) + Öğrenci(54) + Durum(44) + Snf%(36) + Zorluk(rest)
        val pairCols = floatArrayOf(24f, 30f, 54f, 44f, 36f, halfW - 188f)
        val pairHeaders = listOf("Soru", "Doğru", "Öğrenci", "Durum", "Snf %", "Zorluk")

        chunks.forEachIndexed { idx, chunk ->
            if (idx > 0) y += 11f

            // Ders Başlık Şeridi
            val barRect = RectF(MARGIN, y, PAGE_W - MARGIN, y + 22f)
            canvas.drawRoundRect(barRect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = SOFT_BG })
            canvas.drawRoundRect(barRect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = BORDER; style = Paint.Style.STROKE; strokeWidth = 0.65f
            })
            canvas.drawRoundRect(
                RectF(MARGIN, y, MARGIN + 4f, y + 22f),
                3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CRIMSON }
            )

            val subjTitle = buildString {
                append(chunk.subjectName.uppercase(Locale("tr", "TR")))
                chunk.questionRangeLabel?.let { append(" ($it)") }
                if (chunk.isContinuation) append(" — Devam")
            }
            canvas.drawText(
                subjTitle,
                barRect.left + 10f,
                barRect.top + 14.5f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = NAVY; textSize = 8.9f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
            )

            val rightSummary = buildString {
                chunk.subjectScore?.let { ss ->
                    append("${ss.correct}D ${ss.wrong}Y ${ss.blank}B • Net ${OpticalExamAnalyticsEngine.formatDecimalTr(ss.net, 1)} (%${ss.scorePercent.toInt()})")
                }
                chunk.classAvgPercent?.takeIf { report.participantCount > 1 }?.let { avg ->
                    if (isNotEmpty()) append(" • ")
                    append("Snf Ort %${avg.toInt()}")
                }
            }
            if (rightSummary.isNotBlank()) {
                canvas.drawText(
                    rightSummary,
                    barRect.right - 8f,
                    barRect.top + 14.2f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = SLATE; textSize = 7.7f; textAlign = Paint.Align.RIGHT
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                )
            }
            y += 22f

            // Sol & Sağ Sütun Tablo Başlıkları
            val leftStart = MARGIN
            val rightStart = MARGIN + halfW + colGap
            val splitIdx = (chunk.rows.size + 1) / 2
            val leftList = chunk.rows.subList(0, splitIdx)
            val rightList = chunk.rows.subList(splitIdx, chunk.rows.size)

            drawCompactTableHeaderRow(canvas, leftStart, y, 17f, pairCols, pairHeaders)
            if (rightList.isNotEmpty()) {
                drawCompactTableHeaderRow(canvas, rightStart, y, 17f, pairCols, pairHeaders)
            }
            y += 17f

            for (rIdx in leftList.indices) {
                val leftRow = leftList[rIdx]
                drawIndividualQuestionRowCell(
                    canvas = canvas,
                    startX = leftStart,
                    y = y,
                    height = 17.5f,
                    colWidths = pairCols,
                    row = leftRow,
                    alternate = rIdx % 2 == 1
                )
                rightList.getOrNull(rIdx)?.let { rightRow ->
                    drawIndividualQuestionRowCell(
                        canvas = canvas,
                        startX = rightStart,
                        y = y,
                        height = 17.5f,
                        colWidths = pairCols,
                        row = rightRow,
                        alternate = rIdx % 2 == 1
                    )
                }
                y += 17.5f
            }
        }

        val pageFooterRight = if (isBatchExport) {
            "Öğrenci Sayfa $studentPageNumber/$studentTotalPages • Belge $globalPageNumber/$totalPdfPages"
        } else {
            "Sayfa $studentPageNumber / $studentTotalPages"
        }
        drawFooter(canvas, "BİRİZ Optik Değerlendirme • ${classRoom.teacherName}", pageFooterRight)
    }

    private fun drawSubjectComparisonRowWithBars(
        canvas: Canvas,
        startX: Float,
        y: Float,
        height: Float,
        colWidths: FloatArray,
        subjectName: String,
        questionCount: Int,
        correct: Int,
        wrong: Int,
        blank: Int,
        studentNet: Double,
        classAvgNet: Double?,
        highestNet: Double?,
        diffText: String,
        diffPositive: Boolean,
        studentPercent: Double,
        classAvgPercent: Double?,
        bgColor: Int
    ): Float {
        val totalW = colWidths.sum()
        canvas.drawRect(startX, y, startX + totalW, y + height, Paint().apply { color = bgColor })
        val borderPaint = Paint().apply { color = BORDER; style = Paint.Style.STROKE; strokeWidth = 0.6f }
        canvas.drawRect(startX, y, startX + totalW, y + height, borderPaint)

        val cells = listOf(
            subjectName,
            questionCount.toString(),
            correct.toString(),
            wrong.toString(),
            blank.toString(),
            OpticalExamAnalyticsEngine.formatDecimalTr(studentNet, 2),
            classAvgNet?.let { OpticalExamAnalyticsEngine.formatDecimalTr(it, 2) } ?: "—",
            highestNet?.let { OpticalExamAnalyticsEngine.formatDecimalTr(it, 1) } ?: "—",
            diffText
        )

        var x = startX
        val baseline = y + height * 0.5f + 2.6f
        for (idx in 0 until colWidths.lastIndex) {
            val w = colWidths[idx]
            if (idx > 0) canvas.drawLine(x, y, x, y + height, borderPaint)
            val txt = cells[idx]
            val txtColor = when (idx) {
                2 -> EMERALD
                3 -> ROSE
                8 -> if (txt == "—") SLATE else if (diffPositive) EMERALD else ROSE
                else -> TEXT_DARK
            }
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = txtColor
                textSize = if (idx == 0) 7.9f else 7.7f
                typeface = Typeface.create(
                    Typeface.SANS_SERIF,
                    if (idx == 0 || idx == 5 || idx == 8) Typeface.BOLD else Typeface.NORMAL
                )
            }
            val clean = truncateText(txt, p, w - 5f)
            if (idx == 0) {
                p.textAlign = Paint.Align.LEFT
                canvas.drawText(clean, x + 4f, baseline, p)
            } else {
                p.textAlign = Paint.Align.CENTER
                canvas.drawText(clean, x + w * 0.5f, baseline, p)
            }
            x += w
        }

        // Son Sütun: Başarı % + Çift Karşılaştırma Çubuğu (Öğrenci vs Sınıf Ort.)
        val lastW = colWidths.last()
        canvas.drawLine(x, y, x, y + height, borderPaint)
        val stuColor = when {
            studentPercent >= 85.0 -> EMERALD
            studentPercent >= 70.0 -> BLUE
            studentPercent >= 50.0 -> AMBER
            else -> ROSE
        }
        val pctLabel = if (classAvgPercent != null) {
            "Öğr %${studentPercent.toInt()} / Snf %${classAvgPercent.toInt()}"
        } else {
            "%${OpticalExamAnalyticsEngine.formatDecimalTr(studentPercent, 1)}"
        }
        canvas.drawText(
            pctLabel,
            x + 5f,
            y + 9.2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_DARK
                textSize = 6.8f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        )

        val barLeft = x + 5f
        val barRight = x + lastW - 5f
        val barW = (barRight - barLeft).coerceAtLeast(10f)
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE2E8F0.toInt() }

        // Öğrenci çubuğu
        val stuBarRect = RectF(barLeft, y + 12.2f, barRight, y + 16.0f)
        canvas.drawRoundRect(stuBarRect, 2f, 2f, trackPaint)
        val stuFillW = ((studentPercent / 100.0).coerceIn(0.0, 1.0) * barW).toFloat()
        if (stuFillW > 0f) {
            canvas.drawRoundRect(
                RectF(barLeft, stuBarRect.top, barLeft + stuFillW, stuBarRect.bottom),
                2f, 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = stuColor }
            )
        }

        // Sınıf Ort. çubuğu (varsa)
        if (classAvgPercent != null) {
            val clsBarRect = RectF(barLeft, y + 17.8f, barRight, y + 20.8f)
            canvas.drawRoundRect(clsBarRect, 1.5f, 1.5f, trackPaint)
            val clsFillW = ((classAvgPercent / 100.0).coerceIn(0.0, 1.0) * barW).toFloat()
            if (clsFillW > 0f) {
                canvas.drawRoundRect(
                    RectF(barLeft, clsBarRect.top, barLeft + clsFillW, clsBarRect.bottom),
                    1.5f, 1.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AMBER }
                )
            }
        }

        return y + height
    }

    private fun drawCompactTableHeaderRow(
        canvas: Canvas,
        startX: Float,
        y: Float,
        height: Float,
        colWidths: FloatArray,
        headers: List<String>
    ) {
        val totalW = colWidths.sum()
        canvas.drawRect(startX, y, startX + totalW, y + height, Paint().apply { color = NAVY })
        val borderPaint = Paint().apply { color = 0xFF334155.toInt(); style = Paint.Style.STROKE; strokeWidth = 0.5f }
        canvas.drawRect(startX, y, startX + totalW, y + height, borderPaint)

        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7.1f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        var x = startX
        val baseline = y + height * 0.5f + 2.4f
        colWidths.forEachIndexed { idx, w ->
            if (idx > 0) canvas.drawLine(x, y, x, y + height, borderPaint)
            canvas.drawText(headers.getOrElse(idx) { "" }, x + w * 0.5f, baseline, p)
            x += w
        }
    }

    private fun drawIndividualQuestionRowCell(
        canvas: Canvas,
        startX: Float,
        y: Float,
        height: Float,
        colWidths: FloatArray,
        row: OpticalIndividualQuestionRow,
        alternate: Boolean
    ) {
        val totalW = colWidths.sum()
        val emeraldDark = 0xFF047857.toInt()
        val rowBg = when (row.outcome) {
            OpticalQuestionOutcome.CORRECT -> if (alternate) 0xFFE6F9F0.toInt() else GREEN_SOFT
            OpticalQuestionOutcome.WRONG -> if (alternate) 0xFFFEE2E2.toInt() else RED_SOFT
            OpticalQuestionOutcome.DOUBLE_MARKED -> AMBER_SOFT
            OpticalQuestionOutcome.BLANK, OpticalQuestionOutcome.NO_KEY -> if (alternate) SOFT_BG else Color.WHITE
        }
        canvas.drawRect(startX, y, startX + totalW, y + height, Paint().apply { color = rowBg })
        val borderPaint = Paint().apply { color = BORDER; style = Paint.Style.STROKE; strokeWidth = 0.5f }
        canvas.drawRect(startX, y, startX + totalW, y + height, borderPaint)

        val baseline = y + height * 0.5f + 2.4f
        var x = startX

        // 0: Soru No
        val w0 = colWidths[0]
        canvas.drawText(
            "${row.questionNumber}.",
            x + w0 * 0.5f,
            baseline,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = TEXT_DARK; textSize = 7.4f; textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        )
        x += w0

        // 1: Doğru Cevap Anahtarı
        val w1 = colWidths[1]
        canvas.drawLine(x, y, x, y + height, borderPaint)
        canvas.drawText(
            row.expectedChoice.ifBlank { "—" },
            x + w1 * 0.5f,
            baseline,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = NAVY; textSize = 7.8f; textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        )
        x += w1

        // 2: Öğrenci Cevabı (✓ A veya B̶ → A veya Boş → A)
        val w2 = colWidths[2]
        canvas.drawLine(x, y, x, y + height, borderPaint)
        val ansCx = x + w2 * 0.5f
        when (row.outcome) {
            OpticalQuestionOutcome.CORRECT -> {
                canvas.drawText(
                    "✓ ${row.givenChoice}",
                    ansCx,
                    baseline,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = emeraldDark; textSize = 7.6f; textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    }
                )
            }
            OpticalQuestionOutcome.WRONG -> {
                drawStrikethroughArrowAnswer(
                    canvas = canvas,
                    centerX = ansCx,
                    baselineY = baseline,
                    leftText = row.givenChoice,
                    leftColor = ROSE,
                    leftStrikethrough = true,
                    leftSize = 7.3f,
                    rightText = row.expectedChoice,
                    rightColor = emeraldDark,
                    rightSize = 7.6f
                )
            }
            OpticalQuestionOutcome.DOUBLE_MARKED -> {
                if (row.expectedChoice.isNotEmpty()) {
                    drawStrikethroughArrowAnswer(
                        canvas = canvas,
                        centerX = ansCx,
                        baselineY = baseline,
                        leftText = "Çift",
                        leftColor = AMBER,
                        leftStrikethrough = true,
                        leftSize = 6.2f,
                        rightText = row.expectedChoice,
                        rightColor = emeraldDark,
                        rightSize = 7.2f
                    )
                } else {
                    canvas.drawText(
                        "Çift", ansCx, baseline,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = AMBER; textSize = 6.8f; textAlign = Paint.Align.CENTER
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        }
                    )
                }
            }
            OpticalQuestionOutcome.BLANK -> {
                if (row.expectedChoice.isNotEmpty()) {
                    drawStrikethroughArrowAnswer(
                        canvas = canvas,
                        centerX = ansCx,
                        baselineY = baseline,
                        leftText = "Boş",
                        leftColor = SLATE,
                        leftStrikethrough = false,
                        leftSize = 6.3f,
                        rightText = row.expectedChoice,
                        rightColor = emeraldDark,
                        rightSize = 7.3f
                    )
                } else {
                    canvas.drawText(
                        "Boş", ansCx, baseline,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = SLATE; textSize = 6.8f; textAlign = Paint.Align.CENTER
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        }
                    )
                }
            }
            OpticalQuestionOutcome.NO_KEY -> {
                canvas.drawText(
                    row.givenChoice.ifBlank { "—" },
                    ansCx,
                    baseline,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = SLATE; textSize = 7.2f; textAlign = Paint.Align.CENTER
                    }
                )
            }
        }
        x += w2

        // 3: Durum
        val w3 = colWidths[3]
        canvas.drawLine(x, y, x, y + height, borderPaint)
        val statusColor = when (row.outcome) {
            OpticalQuestionOutcome.CORRECT -> emeraldDark
            OpticalQuestionOutcome.WRONG -> ROSE
            OpticalQuestionOutcome.DOUBLE_MARKED -> AMBER
            OpticalQuestionOutcome.BLANK, OpticalQuestionOutcome.NO_KEY -> SLATE
        }
        canvas.drawText(
            row.outcome.shortBadge,
            x + w3 * 0.5f,
            baseline,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = statusColor; textSize = 6.9f; textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        )
        x += w3

        // 4: Sınıf %
        val w4 = colWidths[4]
        canvas.drawLine(x, y, x, y + height, borderPaint)
        val pctTxt = row.classSuccessPercent?.let { "%${it.toInt()}" } ?: "—"
        canvas.drawText(
            pctTxt,
            x + w4 * 0.5f,
            baseline,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = SLATE; textSize = 7.1f; textAlign = Paint.Align.CENTER
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
        )
        x += w4

        // 5: Zorluk Derecesi
        val w5 = colWidths[5]
        canvas.drawLine(x, y, x, y + height, borderPaint)
        val diffTxt = row.difficulty?.label ?: "—"
        val diffColor = when (row.difficulty) {
            OpticalQuestionDifficulty.VERY_HARD -> ROSE
            OpticalQuestionDifficulty.HARD -> 0xFFC2410C.toInt()
            OpticalQuestionDifficulty.MEDIUM -> AMBER
            OpticalQuestionDifficulty.EASY -> BLUE
            OpticalQuestionDifficulty.VERY_EASY -> EMERALD
            null -> SLATE
        }
        val diffPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = diffColor; textSize = 6.7f; textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, if (row.difficulty != null) Typeface.BOLD else Typeface.NORMAL)
        }
        canvas.drawText(truncateText(diffTxt, diffPaint, w5 - 4f), x + w5 * 0.5f, baseline, diffPaint)
    }

    private fun wrapTextToLines(
        raw: String,
        paint: Paint,
        maxWidth: Float,
        maxLines: Int = 6
    ): List<String> {
        val clean = raw.trim()
        if (clean.isEmpty()) return emptyList()
        val words = clean.split(Regex("\\s+"))
        val lines = mutableListOf<String>()
        var current = StringBuilder()

        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) {
                    lines.add(current.toString())
                    if (lines.size >= maxLines) {
                        lines[lines.lastIndex] = truncateText("${lines.last()} …", paint, maxWidth)
                        return lines
                    }
                    current = StringBuilder(word)
                } else {
                    lines.add(truncateText(word, paint, maxWidth))
                    if (lines.size >= maxLines) return lines
                    current = StringBuilder()
                }
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) {
            lines.add(current.toString())
        }
        return lines
    }

    private fun truncateText(raw: String, paint: Paint, maxW: Float): String {
        if (paint.measureText(raw) <= maxW) return raw
        var clean = raw
        while (clean.length > 1 && paint.measureText("$clean…") > maxW) {
            clean = clean.dropLast(1)
        }
        return if (clean.length < raw.length) "$clean…" else clean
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
        val blankLabel = "Boş (Doğrusu A)"
        canvas.drawText(blankLabel, x, baseline, labelPaint)

        val rightNotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SLATE
            textSize = 6.9f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
        }
        canvas.drawText(
            "Snf %: Sınıf Doğru Oranı • Zorluk: Madde Güçlüğü",
            PAGE_W - MARGIN,
            baseline,
            rightNotePaint
        )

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
