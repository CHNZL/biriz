package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.model.Book
import com.example.data.model.ClassRoom
import com.example.data.model.DailyQuizSubmission
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalLongitudinalAnalyticsEngine
import com.example.data.model.OpticalStudentLongitudinalReport
import com.example.data.model.ReadingRecord
import com.example.data.model.StarCategory
import com.example.data.model.StarRewardRecord
import com.example.data.model.Student
import com.example.data.repository.OpticalExamPersistenceHelper
import com.example.data.repository.StarRewardPersistenceHelper
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Dönem Sonu Öğrenci Gelişim Karnesi (Tek Sayfalık A4 Veli Karnesi PDF) Oluşturucu.
 * Her öğrenci için yıldız dağılımı, kitap okuma istatistikleri ve Günün Soruları
 * kategori başarısını tek sayfada estetik, yazdırılabilir ve paylaşılabilir PDF olarak üretir.
 *
 * Mevcut yerel önbellekteki verileri kullanır; ek Firestore okuma kotası tüketmez.
 */
object StudentReportCardPdfHelper {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 34f

    private val navyColor = 0xFF13294B.toInt()
    private val tealColor = 0xFF007A78.toInt()
    private val skyColor = 0xFF0284C7.toInt()
    private val amberColor = 0xFFD97706.toInt()
    private val emeraldColor = 0xFF059669.toInt()
    private val roseColor = 0xFFDC2626.toInt()
    private val darkText = 0xFF0F172A.toInt()
    private val mutedText = 0xFF64748B.toInt()
    private val cardBg = 0xFFF8FAFC.toInt()
    private val borderColor = 0xFFCBD5E1.toInt()

    data class StarCategoryBreakdownItem(
        val categoryId: String,
        val categoryName: String,
        val starCount: Int,
        val sharePercent: Int,
        val colorInt: Int
    )

    data class StudentDevelopmentReportData(
        val student: Student,
        val totalStars: Int,
        val starDistribution: List<StarCategoryBreakdownItem>,
        val completedBooksCount: Int,
        val totalPagesRead: Int,
        val avgPagesPerBook: Int,
        val currentlyReadingBooks: List<String>,
        val recentFinishedBooks: List<String>,
        val quizMastery: DailyQuizAnalyticsHelper.StudentMasterySummary,
        val milestoneBadges: List<StudentMilestoneBadgesHelper.MilestoneBadge> = emptyList(),
        val opticalSummary: OpticalStudentLongitudinalReport? = null,
        val summaryEvaluationNote: String
    )

    /**
     * Saf Kotlin veri birleştirici (JVM birim testleriyle doğrudan doğrulanabilir).
     */
    fun buildStudentReportData(
        student: Student,
        starRecords: List<StarRewardRecord>,
        books: List<Book>,
        readingRecords: List<ReadingRecord>,
        quizSubmissions: List<DailyQuizSubmission>,
        fallbackTotalStars: Int = 0,
        opticalSummary: OpticalStudentLongitudinalReport? = null
    ): StudentDevelopmentReportData {
        // 1. Yıldız Dağılımı
        val studentStarRecords = starRecords.filter { it.studentId == student.id }
        val byCat = LinkedHashMap<String, Int>()
        studentStarRecords.forEach { rec ->
            val catId = StarCategory.findById(rec.categoryId).id
            byCat[catId] = (byCat[catId] ?: 0) + rec.starCount
        }
        val computedTotalStars = byCat.values.sum().coerceAtLeast(0)
        val effectiveTotalStars = maxOf(computedTotalStars, fallbackTotalStars.coerceAtLeast(0))
        val positiveTotal = byCat.values.filter { it > 0 }.sum().coerceAtLeast(1)

        val starDist = byCat.entries
            .filter { it.value > 0 }
            .sortedByDescending { it.value }
            .map { (catId, count) ->
                val cat = StarCategory.findById(catId)
                StarCategoryBreakdownItem(
                    categoryId = cat.id,
                    categoryName = cat.name,
                    starCount = count,
                    sharePercent = ((count * 100.0) / positiveTotal).roundToInt().coerceIn(1, 100),
                    colorInt = cat.colorHex.toInt()
                )
            }

        // 2. Kitap Okuma Gelişimi
        val studentReading = readingRecords
            .filter { it.studentId == student.id }
            .sortedByDescending { it.endDate }
        val completedBooksCount = studentReading.size
        val totalPagesRead = studentReading.sumOf { it.pageCount.coerceAtLeast(0) }
        val avgPages = if (completedBooksCount > 0) (totalPagesRead.toDouble() / completedBooksCount).roundToInt() else 0
        val recentFinished = studentReading
            .map { rec ->
                if (rec.pageCount > 0) "${rec.bookName} (${rec.pageCount} sf.)" else rec.bookName
            }
            .filter { it.isNotBlank() }
            .take(5)
        val currentlyReading = books
            .filter { book ->
                book.currentStudentId == student.id ||
                    book.activeAssignments.any { it.studentId == student.id }
            }
            .map { it.name.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .take(3)

        // 3. Günün Soruları Kategori Başarısı
        val mastery = DailyQuizAnalyticsHelper.computeStudentMastery(
            student = student,
            allSubmissions = quizSubmissions,
            period = DailyQuizAnalyticsHelper.MasteryPeriod.ALL
        )

        // 3b. Okuma & Başarı Dönüm Noktası Rozetleri (Yerel veriden otomatik)
        val milestoneSummary = StudentMilestoneBadgesHelper.computeMilestones(
            completedBooksCount = completedBooksCount,
            totalStars = effectiveTotalStars,
            quizSubmissions = quizSubmissions,
            studentId = student.id
        )

        // 4. Otomatik Pedagojik Özet Değerlendirme
        val evalNote = buildPedagogicalSummaryNote(
            student = student,
            totalStars = effectiveTotalStars,
            topStarCategory = starDist.firstOrNull()?.categoryName,
            completedBooksCount = completedBooksCount,
            totalPagesRead = totalPagesRead,
            mastery = mastery,
            opticalSummary = opticalSummary
        )

        return StudentDevelopmentReportData(
            student = student,
            totalStars = effectiveTotalStars,
            starDistribution = starDist,
            completedBooksCount = completedBooksCount,
            totalPagesRead = totalPagesRead,
            avgPagesPerBook = avgPages,
            currentlyReadingBooks = currentlyReading,
            recentFinishedBooks = recentFinished,
            quizMastery = mastery,
            milestoneBadges = milestoneSummary.earnedBadges,
            opticalSummary = opticalSummary,
            summaryEvaluationNote = evalNote
        )
    }

    internal fun buildPedagogicalSummaryNote(
        student: Student,
        totalStars: Int,
        topStarCategory: String?,
        completedBooksCount: Int,
        totalPagesRead: Int,
        mastery: DailyQuizAnalyticsHelper.StudentMasterySummary,
        opticalSummary: OpticalStudentLongitudinalReport? = null
    ): String {
        val parts = mutableListOf<String>()
        val firstName = student.fullName.trim().substringBefore(" ").ifBlank { "Öğrencimiz" }

        if (totalStars > 0) {
            val topStr = if (!topStarCategory.isNullOrBlank()) " Özellikle $topStarCategory alanında öne çıkmıştır." else ""
            parts.add("$firstName dönem boyunca toplam $totalStars yıldız toplayarak sınıf içi etkinliklere aktif katılım göstermiştir.$topStr")
        }
        if (completedBooksCount > 0) {
            val pagesStr = if (totalPagesRead > 0) " ($totalPagesRead sayfa)" else ""
            parts.add("Kitaplık takibinde $completedBooksCount kitap$pagesStr tamamlayarak düzenli okuma alışkanlığını desteklemiştir.")
        } else {
            parts.add("Düzenli kitap okuma alışkanlığının ev desteğiyle pekiştirilmesi gelişimine büyük katkı sağlayacaktır.")
        }
        if (mastery.totalQuestions > 0) {
            val strongPart = mastery.strongestCategory?.let { " En güçlü alanı ${it.categoryName} (%${it.accuracyPercent})." }.orEmpty()
            val supportPart = mastery.supportNeededCategory?.let { " ${it.categoryName} alanında kısa tekrarlar faydalı olacaktır." }.orEmpty()
            parts.add("Günün Soruları etkinliklerinde ${mastery.completedQuizCount} paket çözerek %${mastery.accuracyPercent} genel doğruluk sağlamıştır.$strongPart$supportPart")
        }
        if (opticalSummary != null && opticalSummary.participatedExamCount > 0) {
            val avgStr = OpticalExamAnalyticsEngine.formatDecimalTr(opticalSummary.overallAvgScore100, 1)
            val strongPart = opticalSummary.strongestSubject?.let { " Güçlü ders: ${it.displayName} (%${it.avgScorePercent.toInt()})." }.orEmpty()
            val focusPart = opticalSummary.focusSubject?.let { " Desteklenecek ders: ${it.displayName}." }.orEmpty()
            parts.add("Optik sınavlarda ${opticalSummary.participatedExamCount} denemede $avgStr/100 ortalama elde etmiştir.$strongPart$focusPart")
        }

        return parts.joinToString(" ").ifBlank {
            "$firstName için dönem içi gelişim verileri BİRİZ üzerinden düzenli olarak takip edilmektedir."
        }
    }

    private fun buildLocalOpticalReportForStudent(
        context: Context,
        classId: String,
        student: Student,
        preloadedExams: List<com.example.data.model.OpticalExamDefinition>? = null,
        preloadedResultsByExamId: Map<String, List<com.example.data.model.OpticalStudentScanResult>>? = null,
        preloadedClassReportsByExamId: Map<String, com.example.data.model.OpticalClassEvaluationReport>? = null
    ): OpticalStudentLongitudinalReport? {
        val exams = preloadedExams ?: OpticalLongitudinalAnalyticsEngine.sortExamsNewestFirst(
            OpticalExamPersistenceHelper.loadExamsLocal(context, classId)
        )
        if (exams.isEmpty()) return null
        val allResults = preloadedResultsByExamId ?: OpticalExamPersistenceHelper.loadAllResultsLocalByExamId(context, classId, exams)
        if (allResults.isEmpty()) return null
        val classReports = preloadedClassReportsByExamId ?: exams.mapNotNull { ex ->
            val list = allResults[ex.id].orEmpty()
            if (list.isEmpty()) null else ex.id to OpticalExamAnalyticsEngine.evaluateClass(ex, list)
        }.toMap()
        val stuResults = OpticalLongitudinalAnalyticsEngine.extractResultsForStudent(
            studentId = student.id,
            studentNumber = student.studentNumber,
            resultsByExamId = allResults
        )
        if (stuResults.isEmpty()) return null
        return OpticalLongitudinalAnalyticsEngine.buildStudentLongitudinalReport(
            studentId = student.id,
            studentName = student.fullName,
            studentNumber = student.studentNumber,
            exams = exams,
            studentResultsByExamId = stuResults,
            classReportsByExamId = classReports
        )
    }

    /**
     * Tek bir öğrenci için 1 sayfalık A4 Veli Gelişim Karnesi PDF dosyası üretir.
     */
    fun exportStudentReportCardPdf(
        context: Context,
        classRoom: ClassRoom,
        student: Student
    ): Uri {
        val classId = classRoom.id
        val starRecords = StarRewardPersistenceHelper.loadStarRecords(context, classId)
        val starTotals = StarRewardPersistenceHelper.loadClassStarTotalsSummary(context, classId)
        val books = LibraryPersistenceHelper.loadBooks(context, classId)
        val readingRecords = LibraryPersistenceHelper.loadReadingRecords(context, classId)
        val quizSubmissions = DailyQuizPersistenceHelper.loadSubmissions(context, classId)
        val opticalReport = buildLocalOpticalReportForStudent(context, classId, student)

        val data = buildStudentReportData(
            student = student,
            starRecords = starRecords,
            books = books,
            readingRecords = readingRecords,
            quizSubmissions = quizSubmissions,
            fallbackTotalStars = starTotals[student.id] ?: 0,
            opticalSummary = opticalReport
        )

        val safeStudent = sanitizeFileName(student.fullName).take(28).ifBlank { "Ogrenci" }
        val file = File(context.cacheDir, "Gelisim_Karnesi_${student.studentNumber}_${safeStudent}_${System.currentTimeMillis()}.pdf")
        val pdf = PdfDocument()
        try {
            val emblem = renderEmblemBitmap(context, 44)
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = pdf.startPage(pageInfo)
            drawStudentReportPage(page.canvas, classRoom, data, emblem, pageNum = 1, totalPages = 1)
            pdf.finishPage(page)
            FileOutputStream(file).use { pdf.writeTo(it) }
        } finally {
            pdf.close()
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /**
     * Tüm sınıf için her öğrenciye 1 sayfa düşecek şekilde toplu Dönem Sonu Gelişim Karneleri PDF dosyası üretir.
     */
    fun exportClassReportCardsPdf(
        context: Context,
        classRoom: ClassRoom,
        students: List<Student>
    ): Uri {
        val classId = classRoom.id
        val starRecords = StarRewardPersistenceHelper.loadStarRecords(context, classId)
        val starTotals = StarRewardPersistenceHelper.loadClassStarTotalsSummary(context, classId)
        val books = LibraryPersistenceHelper.loadBooks(context, classId)
        val readingRecords = LibraryPersistenceHelper.loadReadingRecords(context, classId)
        val quizSubmissions = DailyQuizPersistenceHelper.loadSubmissions(context, classId)
        val opticalExams = OpticalLongitudinalAnalyticsEngine.sortExamsNewestFirst(
            OpticalExamPersistenceHelper.loadExamsLocal(context, classId)
        )
        val opticalResultsByExamId = if (opticalExams.isNotEmpty()) {
            OpticalExamPersistenceHelper.loadAllResultsLocalByExamId(context, classId, opticalExams)
        } else emptyMap()
        val opticalClassReportsByExamId = opticalExams.mapNotNull { ex ->
            val list = opticalResultsByExamId[ex.id].orEmpty()
            if (list.isEmpty()) null else ex.id to OpticalExamAnalyticsEngine.evaluateClass(ex, list)
        }.toMap()

        val sortedStudents = students.sortedWith(
            compareBy(
                { it.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE },
                { it.fullName.lowercase(Locale.forLanguageTag("tr")) }
            )
        )

        val safeSchool = sanitizeFileName(classRoom.schoolName).take(24).ifBlank { "Sinif" }
        val file = File(
            context.cacheDir,
            "Sinif_Gelisim_Karneleri_${safeSchool}_${classRoom.gradeLevel}${classRoom.section}_${System.currentTimeMillis()}.pdf"
        )
        val pdf = PdfDocument()
        try {
            val emblem = renderEmblemBitmap(context, 44)
            sortedStudents.forEachIndexed { idx, student ->
                val opticalReport = buildLocalOpticalReportForStudent(
                    context = context,
                    classId = classId,
                    student = student,
                    preloadedExams = opticalExams,
                    preloadedResultsByExamId = opticalResultsByExamId,
                    preloadedClassReportsByExamId = opticalClassReportsByExamId
                )
                val data = buildStudentReportData(
                    student = student,
                    starRecords = starRecords,
                    books = books,
                    readingRecords = readingRecords,
                    quizSubmissions = quizSubmissions,
                    fallbackTotalStars = starTotals[student.id] ?: 0,
                    opticalSummary = opticalReport
                )
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, idx + 1).create()
                val page = pdf.startPage(pageInfo)
                drawStudentReportPage(
                    canvas = page.canvas,
                    classRoom = classRoom,
                    data = data,
                    emblem = emblem,
                    pageNum = idx + 1,
                    totalPages = sortedStudents.size.coerceAtLeast(1)
                )
                pdf.finishPage(page)
            }
            FileOutputStream(file).use { pdf.writeTo(it) }
        } finally {
            pdf.close()
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun drawStudentReportPage(
        canvas: Canvas,
        classRoom: ClassRoom,
        data: StudentDevelopmentReportData,
        emblem: Bitmap?,
        pageNum: Int,
        totalPages: Int
    ) {
        val contentWidth = PAGE_WIDTH - (MARGIN * 2f)

        // 1. ÜST BANNER (Lacivert + Turkuaz şerit)
        val headerBg = Paint().apply { color = navyColor; style = Paint.Style.FILL; isAntiAlias = true }
        val headerRect = RectF(MARGIN, 26f, PAGE_WIDTH - MARGIN, 108f)
        canvas.drawRoundRect(headerRect, 12f, 12f, headerBg)

        val accentBar = Paint().apply { color = tealColor; style = Paint.Style.FILL; isAntiAlias = true }
        canvas.drawRoundRect(RectF(MARGIN, 102f, PAGE_WIDTH - MARGIN, 108f), 4f, 4f, accentBar)

        emblem?.let {
            canvas.drawBitmap(it, MARGIN + 14f, 42f, null)
        }
        val textX = MARGIN + if (emblem != null) 68f else 16f

        val schoolPaint = Paint().apply {
            color = Color.WHITE
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val titlePaint = Paint().apply {
            color = 0xFF7DD3FC.toInt()
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subPaint = Paint().apply {
            color = 0xFFE2E8F0.toInt()
            textSize = 9.2f
            isAntiAlias = true
        }

        val trLocale = Locale.forLanguageTag("tr")
        val schoolLine = "${classRoom.schoolName.uppercase(trLocale)} • ${classRoom.gradeLevel}/${classRoom.section} SINIFI"
        canvas.drawText(ellipsize(schoolLine, schoolPaint, contentWidth - 86f), textX, 49f, schoolPaint)
        canvas.drawText("ÖĞRENCİ GELİŞİM KARNESİ", textX, 70f, titlePaint)
        val dateStr = SimpleDateFormat("dd.MM.yyyy", trLocale).format(Date())
        val teacherText = classRoom.teacherName.takeIf { it.isNotBlank() }?.let { "Öğretmen: $it  •  " } ?: ""
        canvas.drawText("${teacherText}Tarih: $dateStr", textX, 88f, subPaint)

        // 2. ÖĞRENCİ KİMLİK KARTI
        var y = 122f
        drawCardBox(canvas, MARGIN, y, PAGE_WIDTH - MARGIN, y + 46f, cardBg, borderColor)

        val studentNamePaint = Paint().apply {
            color = navyColor
            textSize = 14.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val studentMetaPaint = Paint().apply {
            color = mutedText
            textSize = 9.5f
            isAntiAlias = true
        }
        val badgePaint = Paint().apply { color = tealColor; style = Paint.Style.FILL; isAntiAlias = true }
        canvas.drawRoundRect(RectF(MARGIN + 12f, y + 9f, MARGIN + 56f, y + 37f), 8f, 8f, badgePaint)
        val noPaint = Paint().apply {
            color = Color.WHITE
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        canvas.drawText(data.student.studentNumber.ifBlank { "-" }, MARGIN + 34f, y + 27.5f, noPaint)

        canvas.drawText(data.student.fullName, MARGIN + 68f, y + 22f, studentNamePaint)
        val parentLabel = data.student.parentName?.takeIf { it.isNotBlank() }?.let { "Veli: $it" } ?: "Veli Bilgilendirme Raporu"
        canvas.drawText("${classRoom.gradeLevel}/${classRoom.section} Sınıfı  •  $parentLabel", MARGIN + 68f, y + 36f, studentMetaPaint)

        // 3. KPI ÖZET KARTLARI (Optik Sınav verisi varsa 4'lü, yoksa 3'lü)
        val optical = data.opticalSummary?.takeIf { it.participatedExamCount > 0 }
        val hasOptical = optical != null
        y += 56f
        val gap = if (hasOptical) 7f else 10f
        val kpiCount = if (hasOptical) 4 else 3
        val kpiW = (contentWidth - gap * (kpiCount - 1)) / kpiCount
        val kpiH = 58f

        drawKpiTile(
            canvas = canvas,
            left = MARGIN,
            top = y,
            width = kpiW,
            height = kpiH,
            accent = amberColor,
            label = "TOPLAM YILDIZ",
            value = "${data.totalStars} ★",
            detail = if (data.starDistribution.isNotEmpty()) "${data.starDistribution.size} farklı alanda" else "Henüz kayıt yok"
        )
        drawKpiTile(
            canvas = canvas,
            left = MARGIN + kpiW + gap,
            top = y,
            width = kpiW,
            height = kpiH,
            accent = emeraldColor,
            label = "KİTAP OKUMA",
            value = "${data.completedBooksCount} Kitap",
            detail = if (data.totalPagesRead > 0) "Toplam ${data.totalPagesRead} sayfa" else "Okuma takibi"
        )
        val quizVal = if (data.quizMastery.totalQuestions > 0) "%${data.quizMastery.accuracyPercent}" else "-"
        val quizDetail = if (data.quizMastery.totalQuestions > 0) {
            "${data.quizMastery.completedQuizCount} görev • ${data.quizMastery.correctCount}/${data.quizMastery.totalQuestions}"
        } else {
            "Henüz çözülmedi"
        }
        drawKpiTile(
            canvas = canvas,
            left = MARGIN + (kpiW + gap) * 2f,
            top = y,
            width = kpiW,
            height = kpiH,
            accent = skyColor,
            label = "GÜNÜN SORULARI",
            value = quizVal,
            detail = quizDetail
        )
        if (optical != null) {
            val optTrend = optical.recentVsEarlierDelta ?: optical.lastExamDelta
            val trendPart = optTrend?.let { d ->
                val arrow = if (d >= 0.0) "▲" else "▼"
                " • $arrow${OpticalExamAnalyticsEngine.formatDecimalTr(kotlin.math.abs(d), 1)}"
            }.orEmpty()
            drawKpiTile(
                canvas = canvas,
                left = MARGIN + (kpiW + gap) * 3f,
                top = y,
                width = kpiW,
                height = kpiH,
                accent = tealColor,
                label = "OPTİK SINAVLAR",
                value = OpticalExamAnalyticsEngine.formatDecimalTr(optical.overallAvgScore100, 1),
                detail = "${optical.participatedExamCount} sınav$trendPart"
            )
        }

        // 3b. KAZANILAN OKUMA & BAŞARI DÖNÜM NOKTASI ROZETLERİ
        y += kpiH + 8f
        if (data.milestoneBadges.isNotEmpty()) {
            val badgeStripH = 28f
            drawCardBox(canvas, MARGIN, y, PAGE_WIDTH - MARGIN, y + badgeStripH, 0xFFFFFBEB.toInt(), 0xFFFDE68A.toInt())
            val badgeHeadPaint = Paint().apply {
                color = 0xFF92400E.toInt()
                textSize = 8.4f
                typeface = Typeface.DEFAULT_BOLD
                isAntiAlias = true
            }
            canvas.drawText("ROZETLER:", MARGIN + 10f, y + 17.5f, badgeHeadPaint)
            var bx = MARGIN + 62f
            val pillTextPaint = Paint().apply {
                color = Color.WHITE
                textSize = 7.9f
                typeface = Typeface.DEFAULT_BOLD
                isAntiAlias = true
            }
            data.milestoneBadges.take(5).forEach { badge ->
                val pillText = "${badge.title} (${badge.subtitle})"
                val pillW = pillTextPaint.measureText(pillText) + 14f
                if (bx + pillW <= PAGE_WIDTH - MARGIN - 8f) {
                    val pillBg = Paint().apply {
                        color = badge.accentHex.toInt()
                        style = Paint.Style.FILL
                        isAntiAlias = true
                    }
                    canvas.drawRoundRect(RectF(bx, y + 6f, bx + pillW, y + 22f), 8f, 8f, pillBg)
                    canvas.drawText(pillText, bx + 7f, y + 17f, pillTextPaint)
                    bx += pillW + 6f
                }
            }
            y += badgeStripH + 8f
        } else {
            y += 4f
        }

        val rowStep = if (hasOptical) 18.5f else 22f
        val maxStarRows = if (hasOptical) 4 else 6
        val maxQuizRows = if (hasOptical) 4 else 6
        val footerGuardY = PAGE_HEIGHT - 142f

        // 4. BÖLÜM 1: YILDIZ DAĞILIMI
        y = drawSectionHeader(canvas, MARGIN, y, contentWidth, "1. YILDIZ DAĞILIMI (DAVRANIŞ & DERS KATILIMI)", amberColor)
        if (data.starDistribution.isEmpty()) {
            drawMutedLine(canvas, MARGIN + 8f, y + 12f, "Bu öğrenci için henüz detaylı kategori yıldız kaydı bulunmuyor.")
            y += 22f
        } else {
            val topStars = data.starDistribution.take(maxStarRows)
            val maxStarCount = topStars.maxOf { it.starCount }.coerceAtLeast(1)
            topStars.forEach { item ->
                drawProgressBarRow(
                    canvas = canvas,
                    x = MARGIN,
                    y = y,
                    width = contentWidth,
                    label = item.categoryName,
                    valueLabel = "${item.starCount} yıldız (%${item.sharePercent})",
                    fraction = item.starCount.toFloat() / maxStarCount.toFloat(),
                    barColor = item.colorInt
                )
                y += rowStep
            }
            y += 3f
        }

        // 5. BÖLÜM 2: KİTAP OKUMA GELİŞİMİ
        y += 5f
        y = drawSectionHeader(canvas, MARGIN, y, contentWidth, "2. KİTAP OKUMA GELİŞİMİ", emeraldColor)
        val readBoxTop = y
        val bookLines = mutableListOf<String>()
        if (data.completedBooksCount > 0) {
            val avgPart = if (data.avgPagesPerBook > 0) " • Kitap başı ort. ${data.avgPagesPerBook} sayfa" else ""
            bookLines.add("Tamamlanan Kitap: ${data.completedBooksCount} kitap • Toplam ${data.totalPagesRead} sayfa$avgPart")
        } else {
            bookLines.add("Henüz tamamlanmış kitap kaydı bulunmuyor.")
        }
        if (data.currentlyReadingBooks.isNotEmpty()) {
            bookLines.add("Şu An Okudukları: ${data.currentlyReadingBooks.joinToString(", ")}")
        }
        if (data.recentFinishedBooks.isNotEmpty()) {
            bookLines.add("Son Bitirdiği Kitaplar: ${data.recentFinishedBooks.joinToString(" • ")}")
        }

        val bodyPaint = Paint().apply { color = darkText; textSize = 9.2f; isAntiAlias = true }
        val maxBookLines = if (hasOptical) 3 else 5
        val wrappedBookLines = bookLines.flatMap { wrapText(it, bodyPaint, contentWidth - 20f) }.take(maxBookLines)
        val bookBoxHeight = (wrappedBookLines.size * 13.5f + 14f).coerceAtLeast(36f)
        drawCardBox(canvas, MARGIN, readBoxTop, PAGE_WIDTH - MARGIN, readBoxTop + bookBoxHeight, cardBg, borderColor)
        var by = readBoxTop + 15.5f
        wrappedBookLines.forEach { line ->
            canvas.drawText(line, MARGIN + 10f, by, bodyPaint)
            by += 13.5f
        }
        y = readBoxTop + bookBoxHeight + 8f

        // 6. BÖLÜM 3: GÜNÜN SORULARI KATEGORİ BAŞARISI
        y = drawSectionHeader(canvas, MARGIN, y, contentWidth, "3. GÜNÜN SORULARI KATEGORİ BAŞARISI", skyColor)
        val catStats = data.quizMastery.categoryStats.take(maxQuizRows)
        if (catStats.isEmpty()) {
            drawMutedLine(canvas, MARGIN + 8f, y + 12f, "Günün Soruları modülünde henüz tamamlanmış soru kaydı bulunmuyor.")
            y += 22f
        } else {
            catStats.forEach { stat ->
                val color = when (stat.level) {
                    DailyQuizAnalyticsHelper.MasteryLevel.STRONG -> emeraldColor
                    DailyQuizAnalyticsHelper.MasteryLevel.DEVELOPING -> amberColor
                    DailyQuizAnalyticsHelper.MasteryLevel.NEEDS_SUPPORT -> roseColor
                    DailyQuizAnalyticsHelper.MasteryLevel.NO_DATA -> mutedText
                }
                drawProgressBarRow(
                    canvas = canvas,
                    x = MARGIN,
                    y = y,
                    width = contentWidth,
                    label = stat.categoryName,
                    valueLabel = "%${stat.accuracyPercent} (${stat.correctCount}/${stat.totalQuestions}) • ${stat.level.label}",
                    fraction = (stat.accuracyPercent / 100f).coerceIn(0f, 1f),
                    barColor = color
                )
                y += rowStep
            }
            y += 3f
        }

        // 6b. BÖLÜM 4: OPTİK SINAVLAR GENEL BAŞARI VE DERS GELİŞİMİ
        if (optical != null && y + 48f < footerGuardY) {
            y += 5f
            y = drawSectionHeader(canvas, MARGIN, y, contentWidth, "4. OPTİK SINAVLAR GENEL GELİŞİMİ", tealColor)
            val bestScore = optical.bestExamPoint?.evaluation?.score100 ?: 0.0
            val optSummaryLine = buildString {
                append("${optical.participatedExamCount} sınav • Ort: ${OpticalExamAnalyticsEngine.formatDecimalTr(optical.overallAvgScore100, 1)}/100")
                append(" • Ort. Net: ${OpticalExamAnalyticsEngine.formatDecimalTr(optical.overallAvgNet, 2)}")
                append(" • En Yüksek: ${OpticalExamAnalyticsEngine.formatDecimalTr(bestScore, 1)}")
                optical.avgDeltaFromClass?.let { diff ->
                    val sign = if (diff >= 0.0) "+" else ""
                    append(" • Snf Farkı: $sign${OpticalExamAnalyticsEngine.formatDecimalTr(diff, 1)}")
                }
            }
            val optMetaPaint = Paint().apply {
                color = navyColor
                textSize = 8.8f
                typeface = Typeface.DEFAULT_BOLD
                isAntiAlias = true
            }
            canvas.drawText(ellipsize(optSummaryLine, optMetaPaint, contentWidth - 8f), MARGIN + 4f, y + 9f, optMetaPaint)
            y += 16f

            optical.subjectProgressList.take(5).forEach { subj ->
                if (y + rowStep > footerGuardY) return@forEach
                val barCol = when {
                    subj.avgScorePercent >= 80.0 -> emeraldColor
                    subj.avgScorePercent >= 65.0 -> skyColor
                    subj.avgScorePercent >= 50.0 -> amberColor
                    else -> roseColor
                }
                val deltaSuffix = subj.trendDeltaPercent?.let { d ->
                    val sign = if (d >= 0.0) "+" else ""
                    " • $sign${OpticalExamAnalyticsEngine.formatDecimalTr(d, 1)}%"
                }.orEmpty()
                drawProgressBarRow(
                    canvas = canvas,
                    x = MARGIN,
                    y = y,
                    width = contentWidth,
                    label = subj.displayName,
                    valueLabel = "%${OpticalExamAnalyticsEngine.formatDecimalTr(subj.avgScorePercent, 1)} (${subj.examCount} sınav)$deltaSuffix",
                    fraction = (subj.avgScorePercent.toFloat() / 100f).coerceIn(0f, 1f),
                    barColor = barCol
                )
                y += rowStep
            }
        }

        // 7. DÖNEM DEĞERLENDİRME ÖZETİ & ÖĞRETMEN İMZA ALANI (Alt sabit blok)
        val footerTop = (PAGE_HEIGHT - 134f).coerceAtLeast(y + 6f)
        val evalPaint = Paint().apply { color = darkText; textSize = 9.3f; isAntiAlias = true }
        val evalLines = wrapText(data.summaryEvaluationNote, evalPaint, contentWidth - 24f).take(4)
        val evalBoxH = (evalLines.size * 13.5f + 30f).coerceAtMost(84f)
        drawCardBox(canvas, MARGIN, footerTop, PAGE_WIDTH - MARGIN, footerTop + evalBoxH, 0xFFF0F9FF.toInt(), 0xFFBAE6FD.toInt())

        val evalTitlePaint = Paint().apply {
            color = navyColor
            textSize = 9.5f
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
        }
        canvas.drawText("DÖNEM DEĞERLENDİRME ÖZETİ", MARGIN + 12f, footerTop + 16f, evalTitlePaint)
        var ey = footerTop + 31f
        evalLines.forEach { line ->
            canvas.drawText(line, MARGIN + 12f, ey, evalPaint)
            ey += 13.5f
        }

        // İmza satırı & alt bilgi
        val sigY = PAGE_HEIGHT - 36f
        val linePaint = Paint().apply { color = borderColor; strokeWidth = 0.8f }
        canvas.drawLine(PAGE_WIDTH - MARGIN - 150f, sigY - 12f, PAGE_WIDTH - MARGIN, sigY - 12f, linePaint)
        val sigPaint = Paint().apply {
            color = mutedText
            textSize = 8.5f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val teacherSig = classRoom.teacherName.ifBlank { "Sınıf Öğretmeni" }
        canvas.drawText("$teacherSig (Sınıf Öğretmeni)", PAGE_WIDTH - MARGIN - 75f, sigY, sigPaint)

        val footerPaint = Paint().apply { color = mutedText; textSize = 8f; isAntiAlias = true }
        canvas.drawText("BİRİZ Akıllı Sınıf ve Veli Yönetim Sistemi • Sayfa $pageNum / $totalPages", MARGIN, sigY, footerPaint)
    }

    private fun drawCardBox(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        fillColor: Int,
        strokeColor: Int
    ) {
        val fillPaint = Paint().apply { color = fillColor; style = Paint.Style.FILL; isAntiAlias = true }
        val strokePaint = Paint().apply { color = strokeColor; style = Paint.Style.STROKE; strokeWidth = 0.9f; isAntiAlias = true }
        val rect = RectF(left, top, right, bottom)
        canvas.drawRoundRect(rect, 10f, 10f, fillPaint)
        canvas.drawRoundRect(rect, 10f, 10f, strokePaint)
    }

    private fun drawKpiTile(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        accent: Int,
        label: String,
        value: String,
        detail: String
    ) {
        drawCardBox(canvas, left, top, left + width, top + height, Color.WHITE, borderColor)
        val topStrip = Paint().apply { color = accent; style = Paint.Style.FILL; isAntiAlias = true }
        canvas.drawRoundRect(RectF(left, top, left + width, top + 5f), 4f, 4f, topStrip)

        val labelPaint = Paint().apply {
            color = mutedText
            textSize = 8f
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
        }
        val valuePaint = Paint().apply {
            color = accent
            textSize = 16.5f
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
        }
        val detailPaint = Paint().apply { color = darkText; textSize = 8.2f; isAntiAlias = true }

        canvas.drawText(label, left + 10f, top + 19f, labelPaint)
        canvas.drawText(value, left + 10f, top + 39f, valuePaint)
        canvas.drawText(ellipsize(detail, detailPaint, width - 20f), left + 10f, top + 53f, detailPaint)
    }

    private fun drawSectionHeader(
        canvas: Canvas,
        x: Float,
        y: Float,
        width: Float,
        title: String,
        accent: Int
    ): Float {
        val dotPaint = Paint().apply { color = accent; style = Paint.Style.FILL; isAntiAlias = true }
        canvas.drawRoundRect(RectF(x, y, x + 5f, y + 13f), 2.5f, 2.5f, dotPaint)
        val titlePaint = Paint().apply {
            color = navyColor
            textSize = 10.5f
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
        }
        canvas.drawText(title, x + 11f, y + 10.5f, titlePaint)
        val sepPaint = Paint().apply { color = 0xFFE2E8F0.toInt(); strokeWidth = 0.8f }
        canvas.drawLine(x, y + 17f, x + width, y + 17f, sepPaint)
        return y + 24f
    }

    private fun drawProgressBarRow(
        canvas: Canvas,
        x: Float,
        y: Float,
        width: Float,
        label: String,
        valueLabel: String,
        fraction: Float,
        barColor: Int
    ) {
        val labelPaint = Paint().apply { color = darkText; textSize = 9.2f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val valuePaint = Paint().apply {
            color = mutedText
            textSize = 8.8f
            textAlign = Paint.Align.RIGHT
            isAntiAlias = true
        }
        canvas.drawText(ellipsize(label, labelPaint, width * 0.45f), x + 4f, y + 9f, labelPaint)
        canvas.drawText(valueLabel, x + width - 4f, y + 9f, valuePaint)

        val barTop = y + 12.5f
        val barH = 6f
        val trackPaint = Paint().apply { color = 0xFFE2E8F0.toInt(); style = Paint.Style.FILL; isAntiAlias = true }
        val fillPaint = Paint().apply { color = barColor; style = Paint.Style.FILL; isAntiAlias = true }
        canvas.drawRoundRect(RectF(x + 4f, barTop, x + width - 4f, barTop + barH), 3f, 3f, trackPaint)
        val fillWidth = ((width - 8f) * fraction.coerceIn(0f, 1f)).coerceAtLeast(if (fraction > 0f) 6f else 0f)
        if (fillWidth > 0f) {
            canvas.drawRoundRect(RectF(x + 4f, barTop, x + 4f + fillWidth, barTop + barH), 3f, 3f, fillPaint)
        }
    }

    private fun drawMutedLine(canvas: Canvas, x: Float, y: Float, text: String) {
        val paint = Paint().apply { color = mutedText; textSize = 9.2f; isAntiAlias = true }
        canvas.drawText(text, x, y, paint)
    }

    private fun renderEmblemBitmap(context: Context, sizePx: Int): Bitmap? {
        return runCatching {
            val drawable = ContextCompat.getDrawable(context, R.drawable.ic_biriz_emblem) ?: return null
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
            bitmap
        }.getOrNull()
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.trim().replace(" ", "_").filter { it.isLetterOrDigit() || it == '_' }
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var trimmed = text
        while (trimmed.length > 3 && paint.measureText("$trimmed…") > maxWidth) {
            trimmed = trimmed.dropLast(1)
        }
        return "$trimmed…"
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        words.forEach { word ->
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                if (current.isNotEmpty()) current.append(' ')
                current.append(word)
            } else {
                if (current.isNotEmpty()) lines.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
    }
}
