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
import com.example.data.model.ReadingRecord
import com.example.data.model.Student
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * BİRİZ Gelişmiş Kitaplık & Okuma Takip PDF Raporları Oluşturucu
 * 9 Farklı Resmi ve Kullanışlı A4 PDF Belgesi Üretir
 */
object LibraryPdfReportsHelper {

    private const val PAGE_WIDTH = 595  // A4 Dikey Genişlik (pt)
    private const val PAGE_HEIGHT = 842 // A4 Dikey Yükseklik (pt)

    private val tealTheme = 0xFF007A78.toInt()
    private val navyTheme = 0xFF13294B.toInt()
    private val darkText = 0xFF0F172A.toInt()
    private val mutedText = 0xFF64748B.toInt()
    private val tableBorderColor = 0xFF94A3B8.toInt()
    private val zebraColor = 0xFFF8FAFC.toInt()

    private fun renderEmblemBitmap(context: Context, sizePx: Int = 100): Bitmap? {
        return runCatching {
            val drawable = ContextCompat.getDrawable(context, R.drawable.ic_biriz_emblem) ?: return null
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
            bitmap
        }.getOrNull()
    }

    private fun sanitizeFileName(name: String): String {
        return name.replace(" ", "_").filter { it.isLetterOrDigit() || it == '_' }
    }

    private fun createPdfFile(context: Context, prefix: String, classRoom: ClassRoom): File {
        val safeSchool = sanitizeFileName(classRoom.schoolName)
        val fileName = "${prefix}_${safeSchool}_${classRoom.gradeLevel}${classRoom.section}_${System.currentTimeMillis()}.pdf"
        return File(context.cacheDir, fileName)
    }

    private fun getFileUri(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun calculateDateDiffDays(startDate: Long, endDate: Long): Int {
        if (startDate <= 0L || endDate <= 0L) return 1
        val diffMs = endDate - startDate
        return ((diffMs / (1000 * 60 * 60 * 24)).toInt()).coerceAtLeast(1)
    }

    private fun drawDocumentHeader(
        canvas: Canvas,
        context: Context,
        classRoom: ClassRoom,
        docTitle: String,
        subTitle: String? = null
    ): Float {
        val emblemSize = 48f
        val emblem = renderEmblemBitmap(context, emblemSize.toInt())
        emblem?.let {
            canvas.drawBitmap(it, 36f, 32f, null)
        }

        val textStartX = if (emblem != null) 36f + emblemSize + 14f else 36f
        val schoolPaint = Paint().apply {
            color = navyTheme
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val titlePaint = Paint().apply {
            color = tealTheme
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val metaPaint = Paint().apply {
            color = mutedText
            textSize = 8.5f
            typeface = Typeface.DEFAULT
            isAntiAlias = true
        }

        val schoolHeader = "${classRoom.schoolName.uppercase(Locale("tr"))} - ${classRoom.gradeLevel}/${classRoom.section} SINIFI"
        val maxHeaderWidth = (PAGE_WIDTH - 36).toFloat() - textStartX
        while (schoolPaint.measureText(schoolHeader) > maxHeaderWidth && schoolPaint.textSize > 9f) {
            schoolPaint.textSize -= 0.5f
        }

        canvas.drawText(schoolHeader, textStartX, 46f, schoolPaint)
        canvas.drawText(docTitle.uppercase(Locale("tr")), textStartX, 63f, titlePaint)

        val dateStr = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale("tr")).format(Date())
        val teacherStr = if (classRoom.teacherName.isNotBlank()) "Öğretmen: ${classRoom.teacherName} | " else ""
        canvas.drawText("$teacherStr$dateStr ${subTitle?.let { " | $it" } ?: ""}", textStartX, 78f, metaPaint)

        val linePaint = Paint().apply {
            color = 0xFFCBD5E1.toInt()
            strokeWidth = 1f
        }
        canvas.drawLine(36f, 90f, (PAGE_WIDTH - 36).toFloat(), 90f, linePaint)
        return 104f
    }

    private fun drawFooter(canvas: Canvas, pageNum: Int, totalPages: Int = 1) {
        val footerPaint = Paint().apply {
            color = mutedText
            textSize = 8f
            isAntiAlias = true
        }
        val leftText = "BİRİZ Akıllı Sınıf & Okuma Takip Sistemi"
        val rightText = "Sayfa $pageNum / $totalPages"
        canvas.drawText(leftText, 36f, (PAGE_HEIGHT - 22).toFloat(), footerPaint)

        val rightWidth = footerPaint.measureText(rightText)
        canvas.drawText(rightText, PAGE_WIDTH - 36f - rightWidth, (PAGE_HEIGHT - 22).toFloat(), footerPaint)
    }

    private fun drawDefterFooter(canvas: Canvas, outerMargin: Float = 32f) {
        val footerPaint = Paint().apply {
            color = mutedText
            textSize = 8.5f
            typeface = Typeface.DEFAULT
            isAntiAlias = true
        }
        val leftText = "BİRİZ Akıllı Sınıf & Okuma Takip Sistemi"
        val yPos = (PAGE_HEIGHT - 22).toFloat()
        canvas.drawText(leftText, outerMargin, yPos, footerPaint)

        // Sağ Kısım: "Sayfa " + İçi Boş Daire (Öğretmenin sayfa no yazabilmesi için)
        val rightLabel = "Sayfa "
        val labelWidth = footerPaint.measureText(rightLabel)
        val circleRadius = 7f
        val circleMargin = 4f
        val totalBlockWidth = labelWidth + circleMargin + circleRadius * 2

        val startX = PAGE_WIDTH - outerMargin - totalBlockWidth
        canvas.drawText(rightLabel, startX, yPos, footerPaint)

        val circlePaint = Paint().apply {
            color = mutedText
            style = Paint.Style.STROKE
            strokeWidth = 1f
            isAntiAlias = true
        }
        val circleCenterX = startX + labelWidth + circleMargin + circleRadius
        val circleCenterY = yPos - 3.5f
        canvas.drawCircle(circleCenterX, circleCenterY, circleRadius, circlePaint)
    }

    // ---------------------------------------------------------------------------------------------
    // 1. KİTAPLIK LİSTESİ (PDF ve Kitap No Sıralı)
    // ---------------------------------------------------------------------------------------------
    fun exportBooksListPdf(context: Context, classRoom: ClassRoom, books: List<Book>): Uri {
        val file = createPdfFile(context, "Kitaplik_Listesi", classRoom)
        val pdf = PdfDocument()
        val sortedBooks = books.sortedBy { it.registrationNo }
        val itemsPerPage = 32
        val totalPages = ((sortedBooks.size + itemsPerPage - 1) / itemsPerPage).coerceAtLeast(1)

        val thBgPaint = Paint().apply { color = navyTheme; style = Paint.Style.FILL }
        val thTextPaint = Paint().apply { color = Color.WHITE; textSize = 9f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val tdTextPaint = Paint().apply { color = darkText; textSize = 8.5f; isAntiAlias = true }
        val zebraPaint = Paint().apply { color = zebraColor; style = Paint.Style.FILL }
        val linePaint = Paint().apply { color = 0xFFE2E8F0.toInt(); strokeWidth = 0.6f }

        for (p in 0 until totalPages) {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, p + 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            var y = drawDocumentHeader(canvas, context, classRoom, "Sınıf Kitaplığı Demirbaş Listesi", "Toplam ${books.size} Kitap")

            // Table Header (Demirbaş No, Kitap Adı, Yazar, Sayfa Sayısı)
            canvas.drawRect(36f, y, (PAGE_WIDTH - 36).toFloat(), y + 20f, thBgPaint)
            canvas.drawText("No", 42f, y + 14f, thTextPaint)
            canvas.drawText("Kitap Adı", 88f, y + 14f, thTextPaint)
            canvas.drawText("Yazar", 345f, y + 14f, thTextPaint)
            canvas.drawText("Sayfa", 495f, y + 14f, thTextPaint)
            y += 20f

            val startIndex = p * itemsPerPage
            val endIndex = (startIndex + itemsPerPage).coerceAtMost(sortedBooks.size)

            for (i in startIndex until endIndex) {
                val b = sortedBooks[i]
                if (i % 2 == 1) {
                    canvas.drawRect(36f, y, (PAGE_WIDTH - 36).toFloat(), y + 18f, zebraPaint)
                }
                canvas.drawLine(36f, y + 18f, (PAGE_WIDTH - 36).toFloat(), y + 18f, linePaint)

                canvas.drawText("#${b.registrationNo}", 42f, y + 13f, tdTextPaint)
                val titleCasedName = TurkishTextHelper.toTurkishTitleCase(b.name)
                val nameCut = if (titleCasedName.length > 50) titleCasedName.take(48) + ".." else titleCasedName
                canvas.drawText(nameCut, 88f, y + 13f, tdTextPaint)

                val authorName = if (b.author.isNotBlank()) TurkishTextHelper.toTurkishTitleCase(b.author) else "-"
                val authorCut = if (authorName.length > 30) authorName.take(28) + ".." else authorName
                canvas.drawText(authorCut, 345f, y + 13f, tdTextPaint)

                canvas.drawText(if (b.pageCount > 0) "${b.pageCount} s." else "-", 495f, y + 13f, tdTextPaint)

                y += 18f
            }

            drawFooter(canvas, p + 1, totalPages)
            pdf.finishPage(page)
        }

        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return getFileUri(context, file)
    }

    // ---------------------------------------------------------------------------------------------
    // 2. SINIF KİTAP OKUMA TAKİP DEFTERİ (PDF - Şablon Birebir Uyarlandı)
    // Öğrenci isimleri yazılmaz, boş bırakılır; her öğrenci kendi adını yazar.
    // ---------------------------------------------------------------------------------------------
    fun exportClassroomReadingTrackerSheetPdf(context: Context, classRoom: ClassRoom): Uri {
        val file = createPdfFile(context, "Sinif_Kitap_Okuma_Takip_Defteri", classRoom)
        val pdf = PdfDocument()

        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        drawCustomDefterSheet(
            canvas = canvas,
            context = context,
            classRoom = classRoom,
            isIndividual = false,
            studentNameTitle = null,
            pageNumber = 1,
            totalPages = 1
        )

        pdf.finishPage(page)
        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return getFileUri(context, file)
    }

    // ---------------------------------------------------------------------------------------------
    // 3. BİREYSEL KİTAP OKUMA TAKİP DEFTERİ (PDF - Her Öğrenciye Özel Sayfa)
    // ---------------------------------------------------------------------------------------------
    fun exportIndividualReadingTrackerDefterPdf(
        context: Context,
        classRoom: ClassRoom,
        students: List<Student>
    ): Uri {
        val file = createPdfFile(context, "Bireysel_Kitap_Okuma_Takip_Defteri", classRoom)
        val pdf = PdfDocument()
        val sortedStudents = students.sortedWith(
            compareBy<Student>(
                { it.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE },
                { it.studentNumber.trim() },
                { it.fullName.lowercase(Locale("tr")) }
            )
        )
        val totalPages = sortedStudents.size.coerceAtLeast(1)

        sortedStudents.forEachIndexed { idx, st ->
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, idx + 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            val stLabel = "${st.fullName} (${st.studentNumber})"
            drawCustomDefterSheet(
                canvas = canvas,
                context = context,
                classRoom = classRoom,
                isIndividual = true,
                studentNameTitle = stLabel,
                pageNumber = idx + 1,
                totalPages = totalPages
            )

            pdf.finishPage(page)
        }

        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return getFileUri(context, file)
    }

    /**
     * Kullanıcının eklediği PDF şablonuna birebir sadık kalarak A4 tablosu çizen çekirdek motor.
     */
    private fun drawCustomDefterSheet(
        canvas: Canvas,
        context: Context,
        classRoom: ClassRoom,
        isIndividual: Boolean,
        studentNameTitle: String?,
        pageNumber: Int,
        totalPages: Int
    ) {
        val outerMargin = 32f
        val tableRight = PAGE_WIDTH - outerMargin
        val headerTop = 32f
        val headerBottom = 96f
        val headerHeight = headerBottom - headerTop

        val borderPaint = Paint().apply {
            color = tealTheme
            style = Paint.Style.STROKE
            strokeWidth = 1.6f
            isAntiAlias = true
        }
        val gridLinePaint = Paint().apply {
            color = tableBorderColor
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
            isAntiAlias = true
        }

        // 1. Üst Başlık Kutusu (Header Box)
        canvas.drawRect(outerMargin, headerTop, tableRight, headerBottom, borderPaint)

        // Dikey bölücüler: Bireysel defterde Ay/Yıl kutusu yok (kullanıcı talebi)
        val col1Divider: Float
        val col2Divider: Float?

        if (isIndividual) {
            // Sadece Sınıf / Şube kutusu var (Genişlik: 90 pt)
            col1Divider = tableRight - 90f
            col2Divider = null
            canvas.drawLine(col1Divider, headerTop, col1Divider, headerBottom, borderPaint)
        } else {
            // Sınıf / Şube kutusu + Ay / Yıl kutusu
            col1Divider = tableRight - 150f
            col2Divider = tableRight - 75f
            canvas.drawLine(col1Divider, headerTop, col1Divider, headerBottom, borderPaint)
            canvas.drawLine(col2Divider, headerTop, col2Divider, headerBottom, borderPaint)
        }

        // Sol Kısım: Amblem + Okul Adı + Başlık (+ Öğrenci)
        val emblemSize = 48f
        val emblemX = outerMargin + 10f
        val emblemY = headerTop + (headerHeight - emblemSize) / 2f
        val emblem = renderEmblemBitmap(context, emblemSize.toInt())
        emblem?.let {
            canvas.drawBitmap(it, emblemX, emblemY, null)
        }

        // Amblem ile metin arasında net ve ferah boşluk (asla üst üste binmez)
        val textStartX = if (emblem != null) emblemX + emblemSize + 12f else outerMargin + 14f

        val schoolPaint = Paint().apply {
            color = tealTheme
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val docTitlePaint = Paint().apply {
            color = navyTheme
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val studentPaint = Paint().apply {
            color = 0xFFD97706.toInt()
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        val schoolName = classRoom.schoolName.ifBlank { "T.C. MİLLİ EĞİTİM BAKANLIĞI" }.uppercase(Locale("tr"))
        // Okul ismi çok uzunsa bölücüye taşmaması için font boyutunu dinamik sığdır
        val maxSchoolWidth = col1Divider - textStartX - 10f
        while (schoolPaint.measureText(schoolName) > maxSchoolWidth && schoolPaint.textSize > 8f) {
            schoolPaint.textSize -= 0.5f
        }

        if (isIndividual) {
            canvas.drawText(schoolName, textStartX, headerTop + 22f, schoolPaint)
            canvas.drawText("BİREYSEL KİTAP OKUMA TAKİP DEFTERİ", textStartX, headerTop + 39f, docTitlePaint)
            if (!studentNameTitle.isNullOrBlank()) {
                canvas.drawText("ÖĞRENCİ: $studentNameTitle", textStartX, headerTop + 55f, studentPaint)
            }
        } else {
            canvas.drawText(schoolName, textStartX, headerTop + 28f, schoolPaint)
            canvas.drawText("KİTAP OKUMA TAKİP DEFTERİ", textStartX, headerTop + 48f, docTitlePaint)
        }

        val metaLabelPaint = Paint().apply {
            color = mutedText
            textSize = 7.5f
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
        }
        val metaValPaint = Paint().apply {
            color = navyTheme
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }

        if (isIndividual) {
            // Sınıf / Şube (Orta-Sağ)
            canvas.drawText("SINIF / ŞUBE", col1Divider + 14f, headerTop + 22f, metaLabelPaint)
            canvas.drawText("${classRoom.gradeLevel} / ${classRoom.section}", col1Divider + 22f, headerTop + 48f, metaValPaint)
        } else {
            // Sınıf / Şube (Orta)
            canvas.drawText("SINIF /", col1Divider + 14f, headerTop + 18f, metaLabelPaint)
            canvas.drawText("ŞUBE", col1Divider + 16f, headerTop + 28f, metaLabelPaint)
            canvas.drawText("${classRoom.gradeLevel} / ${classRoom.section}", col1Divider + 16f, headerTop + 52f, metaValPaint)

            // Ay / Yıl (Sağ) - İçeriği boş bırakılır, öğretmen doldurur
            col2Divider?.let { div ->
                canvas.drawText("AY / YIL", div + 14f, headerTop + 22f, metaLabelPaint)
                // İçerik boş bırakıldı (öğretmen dolduracak)
            }
        }

        // 2. Tablo Başlıkları (Column Headers)
        val tableTop = 112f
        val tableHeaderHeight = 36f
        val tableHeaderBottom = tableTop + tableHeaderHeight

        val thPaint = Paint().apply {
            color = navyTheme
            textSize = 8.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        val subDatePaint = Paint().apply {
            color = mutedText
            textSize = 6.8f
            typeface = Typeface.DEFAULT
            isAntiAlias = true
        }

        val c0 = outerMargin
        val cEnd = tableRight

        if (isIndividual) {
            // Bireysel Defter Sütunları:
            // "Öğrenci / İmza" sütunu kaldırıldı, alanı "Kitabın Adı" sütununa aktarıldı (306 pt!)
            val c1 = c0 + 35f   // Sıra No (35 pt)
            val c2 = c1 + 306f  // Kitabın Adı (306 pt geniş alan!)
            val c3 = c2 + 46f   // Sayfa Sayısı (46 pt)
            val c4 = c3 + 52f   // Başlama Tarihi (52 pt)
            val c5 = c4 + 52f   // Bitiş Tarihi (52 pt)
            val c6 = cEnd       // Sisteme İşlendi mi? (40 pt)

            // Dış çerçeve ve dikey çizgiler
            canvas.drawRect(c0, tableTop, c6, tableHeaderBottom, borderPaint)
            listOf(c1, c2, c3, c4, c5).forEach { x ->
                canvas.drawLine(x, tableTop, x, tableHeaderBottom, borderPaint)
            }

            canvas.drawText("Sıra", c0 + 8f, tableTop + 16f, thPaint)
            canvas.drawText("No", c0 + 10f, tableTop + 27f, thPaint)

            canvas.drawText("Kitabın Adı", c1 + 115f, tableTop + 22f, thPaint)

            canvas.drawText("Sayfa", c2 + 9f, tableTop + 16f, thPaint)
            canvas.drawText("Sayısı", c2 + 8f, tableTop + 27f, thPaint)

            canvas.drawText("Başlama", c3 + 7f, tableTop + 13f, thPaint)
            canvas.drawText("Tarihi", c3 + 11f, tableTop + 23f, thPaint)
            canvas.drawText("(Gün / Ay)", c3 + 4f, tableTop + 32f, subDatePaint)

            canvas.drawText("Bitiş", c4 + 13f, tableTop + 13f, thPaint)
            canvas.drawText("Tarihi", c4 + 11f, tableTop + 23f, thPaint)
            canvas.drawText("(Gün / Ay)", c4 + 4f, tableTop + 32f, subDatePaint)

            canvas.drawText("Sisteme", c5 + 4f, tableTop + 13f, thPaint)
            canvas.drawText("İşlendi", c5 + 5f, tableTop + 23f, thPaint)
            canvas.drawText("mi?", c5 + 12f, tableTop + 32f, thPaint)

            // 3. Tablo Satırları (Tam 20 Satır)
            val rowCount = 20
            val rowHeight = 31f
            var curY = tableHeaderBottom

            val noPaint = Paint().apply {
                color = 0xFF007A78.toInt()
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val checkboxPaint = Paint().apply {
                color = 0xFF94A3B8.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 1f
                isAntiAlias = true
            }

            for (r in 1..rowCount) {
                val nextY = curY + rowHeight

                canvas.drawLine(c0, nextY, c6, nextY, if (r == rowCount) borderPaint else gridLinePaint)
                listOf(c0, c1, c2, c3, c4, c5, c6).forEach { x ->
                    canvas.drawLine(x, curY, x, nextY, if (x == c0 || x == c6) borderPaint else gridLinePaint)
                }

                val noStr = if (r < 10) "0$r" else "$r"
                canvas.drawText(noStr, c0 + 10f, curY + 20f, noPaint)

                val boxSize = 11f
                val boxX = c5 + (c6 - c5 - boxSize) / 2f
                val boxY = curY + (rowHeight - boxSize) / 2f
                canvas.drawRect(boxX, boxY, boxX + boxSize, boxY + boxSize, checkboxPaint)

                curY = nextY
            }

            canvas.drawRect(c0, tableTop, c6, curY, borderPaint)

        } else {
            // Sınıf Defteri Sütunları (7 Sütun)
            val c1 = c0 + 35f   // Sıra No (35 pt)
            val c2 = c1 + 130f  // Öğrenci Adı Soyadı (130 pt)
            val c3 = c2 + 176f  // Kitabın Adı (176 pt)
            val c4 = c3 + 46f   // Sayfa Sayısı (46 pt)
            val c5 = c4 + 52f   // Başlama Tarihi (52 pt)
            val c6 = c5 + 52f   // Bitiş Tarihi (52 pt)
            val c7 = cEnd       // Sisteme İşlendi mi? (40 pt)

            // Dış çerçeve ve dikey çizgiler
            canvas.drawRect(c0, tableTop, c7, tableHeaderBottom, borderPaint)
            listOf(c1, c2, c3, c4, c5, c6).forEach { x ->
                canvas.drawLine(x, tableTop, x, tableHeaderBottom, borderPaint)
            }

            canvas.drawText("Sıra", c0 + 8f, tableTop + 16f, thPaint)
            canvas.drawText("No", c0 + 10f, tableTop + 27f, thPaint)

            canvas.drawText("Öğrenci Adı Soyadı", c1 + 14f, tableTop + 22f, thPaint)

            canvas.drawText("Kitabın Adı", c2 + 45f, tableTop + 22f, thPaint)

            canvas.drawText("Sayfa", c3 + 9f, tableTop + 16f, thPaint)
            canvas.drawText("Sayısı", c3 + 8f, tableTop + 27f, thPaint)

            canvas.drawText("Başlama", c4 + 7f, tableTop + 13f, thPaint)
            canvas.drawText("Tarihi", c4 + 11f, tableTop + 23f, thPaint)
            canvas.drawText("(Gün / Ay)", c4 + 4f, tableTop + 32f, subDatePaint)

            canvas.drawText("Bitiş", c5 + 13f, tableTop + 13f, thPaint)
            canvas.drawText("Tarihi", c5 + 11f, tableTop + 23f, thPaint)
            canvas.drawText("(Gün / Ay)", c5 + 4f, tableTop + 32f, subDatePaint)

            canvas.drawText("Sisteme", c6 + 4f, tableTop + 13f, thPaint)
            canvas.drawText("İşlendi", c6 + 5f, tableTop + 23f, thPaint)
            canvas.drawText("mi?", c6 + 12f, tableTop + 32f, thPaint)

            // 3. Tablo Satırları (Tam 20 Satır)
            val rowCount = 20
            val rowHeight = 31f
            var curY = tableHeaderBottom

            val noPaint = Paint().apply {
                color = 0xFF007A78.toInt()
                textSize = 9.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                isAntiAlias = true
            }
            val checkboxPaint = Paint().apply {
                color = 0xFF94A3B8.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 1f
                isAntiAlias = true
            }

            for (r in 1..rowCount) {
                val nextY = curY + rowHeight

                canvas.drawLine(c0, nextY, c7, nextY, if (r == rowCount) borderPaint else gridLinePaint)
                listOf(c0, c1, c2, c3, c4, c5, c6, c7).forEach { x ->
                    canvas.drawLine(x, curY, x, nextY, if (x == c0 || x == c7) borderPaint else gridLinePaint)
                }

                val noStr = if (r < 10) "0$r" else "$r"
                canvas.drawText(noStr, c0 + 10f, curY + 20f, noPaint)

                val boxSize = 11f
                val boxX = c6 + (c7 - c6 - boxSize) / 2f
                val boxY = curY + (rowHeight - boxSize) / 2f
                canvas.drawRect(boxX, boxY, boxX + boxSize, boxY + boxSize, checkboxPaint)

                curY = nextY
            }

            canvas.drawRect(c0, tableTop, c7, curY, borderPaint)
        }

        // Alt Bilgi: Sayfa yazısı ve öğretmenin sayfa numarası yazabilmesi için içi boş daire
        drawDefterFooter(canvas, outerMargin)
    }

    // ---------------------------------------------------------------------------------------------
    // 4. OKUMA & İADE LİSTESİ (PDF ve Tarihsel Olarak Eskiden Yeniye Sıralı)
    // ---------------------------------------------------------------------------------------------
    fun exportReadAndReturnHistoryPdf(
        context: Context,
        classRoom: ClassRoom,
        records: List<ReadingRecord>
    ): Uri {
        val file = createPdfFile(context, "Okuma_ve_Iade_Gecmisi", classRoom)
        val pdf = PdfDocument()
        val sortedRecords = records.sortedBy { it.endDate } // Eskiden yeniye doğru kronolojik
        val itemsPerPage = 30
        val totalPages = ((sortedRecords.size + itemsPerPage - 1) / itemsPerPage).coerceAtLeast(1)

        val thBgPaint = Paint().apply { color = navyTheme; style = Paint.Style.FILL }
        val thTextPaint = Paint().apply { color = Color.WHITE; textSize = 9f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val tdTextPaint = Paint().apply { color = darkText; textSize = 8.5f; isAntiAlias = true }
        val zebraPaint = Paint().apply { color = zebraColor; style = Paint.Style.FILL }
        val linePaint = Paint().apply { color = 0xFFE2E8F0.toInt(); strokeWidth = 0.6f }

        for (p in 0 until totalPages) {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, p + 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            var y = drawDocumentHeader(canvas, context, classRoom, "Kitap Okuma ve İade Hareketleri Listesi", "Tarihe Göre Eskiden Yeniye Sıralı")

            canvas.drawRect(36f, y, (PAGE_WIDTH - 36).toFloat(), y + 20f, thBgPaint)
            canvas.drawText("Sıra", 42f, y + 14f, thTextPaint)
            canvas.drawText("Öğrenci Adı Soyadı", 75f, y + 14f, thTextPaint)
            canvas.drawText("Okuduğu Kitap", 230f, y + 14f, thTextPaint)
            canvas.drawText("Sayfa", 380f, y + 14f, thTextPaint)
            canvas.drawText("Başlama", 425f, y + 14f, thTextPaint)
            canvas.drawText("İade Tarihi", 480f, y + 14f, thTextPaint)
            canvas.drawText("Yıldız", 535f, y + 14f, thTextPaint)
            y += 20f

            val startIndex = p * itemsPerPage
            val endIndex = (startIndex + itemsPerPage).coerceAtMost(sortedRecords.size)

            for (i in startIndex until endIndex) {
                val r = sortedRecords[i]
                if (i % 2 == 1) {
                    canvas.drawRect(36f, y, (PAGE_WIDTH - 36).toFloat(), y + 18f, zebraPaint)
                }
                canvas.drawLine(36f, y + 18f, (PAGE_WIDTH - 36).toFloat(), y + 18f, linePaint)

                canvas.drawText("${i + 1}", 42f, y + 13f, tdTextPaint)
                val stCut = if (r.studentName.length > 22) r.studentName.take(20) + ".." else r.studentName
                canvas.drawText(stCut, 75f, y + 13f, tdTextPaint)

                val bookCut = if (r.bookName.length > 26) r.bookName.take(24) + ".." else r.bookName
                canvas.drawText(bookCut, 230f, y + 13f, tdTextPaint)

                canvas.drawText("${r.pageCount} s.", 380f, y + 13f, tdTextPaint)

                val startStr = SimpleDateFormat("dd.MM.yy", Locale("tr")).format(Date(r.startDate))
                val endStr = SimpleDateFormat("dd.MM.yy", Locale("tr")).format(Date(r.endDate))
                canvas.drawText(startStr, 425f, y + 13f, tdTextPaint)
                canvas.drawText(endStr, 480f, y + 13f, tdTextPaint)

                canvas.drawText("+${r.earnedStars} ⭐", 535f, y + 13f, tdTextPaint)
                y += 18f
            }

            drawFooter(canvas, p + 1, totalPages)
            pdf.finishPage(page)
        }

        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return getFileUri(context, file)
    }

    // ---------------------------------------------------------------------------------------------
    // 5. ÖĞRENCİNİN OKUDUĞU KİTAPLAR LİSTESİ (PDF ve Öğrenci Bazında Eskiden Yeniye + Okumakta Oldukları)
    // ---------------------------------------------------------------------------------------------
    internal const val OVERDUE_READING_DAYS_THRESHOLD = 14

    internal data class ActiveStudentBookEntry(
        val bookId: String,
        val registrationNo: Int,
        val bookName: String,
        val author: String,
        val pageCount: Int,
        val assignmentDate: Long,
        val elapsedDays: Int,
        val isOverdue: Boolean
    )

    internal fun calculateElapsedReadingDays(startDate: Long, nowMs: Long = System.currentTimeMillis()): Int {
        if (startDate <= 0L || nowMs <= startDate) return 0
        return ((nowMs - startDate) / (1000L * 60L * 60L * 24L)).toInt().coerceAtLeast(0)
    }

    internal fun extractCurrentlyReadingBooksForStudent(
        studentId: String,
        books: List<Book>,
        nowMs: Long = System.currentTimeMillis()
    ): List<ActiveStudentBookEntry> {
        if (studentId.isBlank() || books.isEmpty()) return emptyList()
        val results = mutableListOf<ActiveStudentBookEntry>()
        val seenKeys = mutableSetOf<String>()

        books.forEach { book ->
            val matchedDates = mutableListOf<Long>()
            if (book.activeAssignments.isNotEmpty()) {
                book.activeAssignments
                    .filter { it.studentId == studentId }
                    .forEach { matchedDates.add(it.assignmentDate) }
            } else if (book.currentStudentId == studentId) {
                matchedDates.add(book.assignmentDate ?: 0L)
            }

            matchedDates.forEach { assignedAt ->
                val dedupeKey = "${book.id.ifBlank { book.name.trim().lowercase(Locale("tr")) }}|$assignedAt"
                if (seenKeys.add(dedupeKey)) {
                    val elapsed = calculateElapsedReadingDays(assignedAt, nowMs)
                    results.add(
                        ActiveStudentBookEntry(
                            bookId = book.id,
                            registrationNo = book.registrationNo,
                            bookName = book.name.trim(),
                            author = book.author.trim(),
                            pageCount = book.pageCount.coerceAtLeast(0),
                            assignmentDate = assignedAt,
                            elapsedDays = elapsed,
                            isOverdue = assignedAt > 0L && elapsed >= OVERDUE_READING_DAYS_THRESHOLD
                        )
                    )
                }
            }
        }

        return results.sortedWith(
            compareBy<ActiveStudentBookEntry>(
                { if (it.assignmentDate <= 0L) Long.MAX_VALUE else it.assignmentDate },
                { it.registrationNo },
                { it.bookName.lowercase(Locale("tr")) }
            )
        )
    }

    private fun truncateTextToWidth(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + ellipsis) > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + ellipsis
    }

    private data class StudentReadingReportPageSpec(
        val student: Student,
        val activeBooks: List<ActiveStudentBookEntry>,
        val allCompletedCount: Int,
        val allCompletedPages: Int,
        val allCompletedStars: Int,
        val pageRecords: List<ReadingRecord>,
        val startIndex: Int,
        val isContinuation: Boolean
    )

    fun exportStudentReadingLogsPdf(
        context: Context,
        classRoom: ClassRoom,
        records: List<ReadingRecord>,
        students: List<Student>,
        books: List<Book> = emptyList()
    ): Uri {
        val file = createPdfFile(context, "Ogrencinin_Okudugu_Kitaplar_Listesi", classRoom)
        val pdf = PdfDocument()

        val nowMs = System.currentTimeMillis()
        val dateFmt = SimpleDateFormat("dd.MM.yyyy", Locale("tr"))
        val recordsByStudent = records.groupBy { it.studentId }
        val sortedStudents = students.sortedWith(
            compareBy<Student>(
                { it.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE },
                { it.studentNumber.trim() },
                { it.fullName.lowercase(Locale("tr")) }
            )
        )

        val leftX = 36f
        val rightX = (PAGE_WIDTH - 36).toFloat()
        val usableWidth = rightX - leftX
        val bottomLimitY = (PAGE_HEIGHT - 40).toFloat()
        val completedRowHeight = 18f
        val activeRowHeight = 18f
        val activeHeaderHeight = 20f
        val activeCardBottomPad = 4f
        val maxActiveDisplayCount = 12

        val thBgPaint = Paint().apply { color = navyTheme; style = Paint.Style.FILL }
        val thTextPaint = Paint().apply { color = Color.WHITE; textSize = 9f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val tdTextPaint = Paint().apply { color = darkText; textSize = 8.5f; isAntiAlias = true }
        val tdBoldPaint = Paint().apply { color = darkText; textSize = 8.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val zebraPaint = Paint().apply { color = zebraColor; style = Paint.Style.FILL }
        val completedSectionPaint = Paint().apply { color = navyTheme; textSize = 9.2f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }

        // Okumakta olduğu kitaplar kutusu boyaları
        val activeCardBgPaint = Paint().apply { color = 0xFFFFFBEB.toInt(); style = Paint.Style.FILL }
        val activeCardHeaderBgPaint = Paint().apply { color = 0xFFFEF3C7.toInt(); style = Paint.Style.FILL }
        val activeCardBorderPaint = Paint().apply { color = 0xFFF59E0B.toInt(); style = Paint.Style.STROKE; strokeWidth = 0.9f; isAntiAlias = true }
        val activeAccentPaint = Paint().apply { color = 0xFFD97706.toInt(); style = Paint.Style.FILL }
        val activeDividerPaint = Paint().apply { color = 0xFFFDE68A.toInt(); strokeWidth = 0.6f }
        val activeHeaderTitlePaint = Paint().apply { color = 0xFF92400E.toInt(); textSize = 8.8f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val activeHeaderColPaint = Paint().apply { color = 0xFF92400E.toInt(); textSize = 8f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val activeIndexPaint = Paint().apply { color = 0xFFB45309.toInt(); textSize = 8.3f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val activeStatusNormalPaint = Paint().apply { color = 0xFFB45309.toInt(); textSize = 8.2f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val activeStatusTodayPaint = Paint().apply { color = 0xFF0F766E.toInt(); textSize = 8.2f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val activeStatusOverduePaint = Paint().apply { color = 0xFFDC2626.toInt(); textSize = 8.2f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }

        val emptyActiveBgPaint = Paint().apply { color = 0xFFF8FAFC.toInt(); style = Paint.Style.FILL }
        val emptyActiveBorderPaint = Paint().apply { color = 0xFFCBD5E1.toInt(); style = Paint.Style.STROKE; strokeWidth = 0.75f; isAntiAlias = true }
        val emptyActiveAccentPaint = Paint().apply { color = 0xFF94A3B8.toInt(); style = Paint.Style.FILL }
        val emptyActiveLabelPaint = Paint().apply { color = 0xFF475569.toInt(); textSize = 8.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val emptyActiveTextPaint = Paint().apply { color = mutedText; textSize = 8.3f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC); isAntiAlias = true }

        // Tüm sayfaları önceden planla ki altbilgideki "Sayfa X / Y" her zaman doğru olsun
        val pageSpecs = mutableListOf<StudentReadingReportPageSpec>()
        val contPageCapacity = ((bottomLimitY - (104f + 14f + 20f)) / completedRowHeight).toInt().coerceAtLeast(1)

        sortedStudents.forEach { st ->
            val stRecords = recordsByStudent[st.id]?.sortedBy { it.endDate } ?: emptyList()
            val activeBooks = extractCurrentlyReadingBooksForStudent(st.id, books, nowMs)
            val totalBooks = stRecords.size
            val totalPages = stRecords.sumOf { it.pageCount }
            val totalStars = stRecords.sumOf { it.earnedStars }

            val visibleActiveCount = activeBooks.size.coerceAtMost(maxActiveDisplayCount)
            val hasOverflowActiveNote = activeBooks.size > maxActiveDisplayCount
            val activeSectionHeight = if (activeBooks.isEmpty()) {
                22f + 12f
            } else {
                val extraNoteH = if (hasOverflowActiveNote) 15f else 0f
                activeHeaderHeight + (visibleActiveCount * activeRowHeight) + extraNoteH + activeCardBottomPad + 12f
            }
            val firstPageTableStartY = 104f + 10f + activeSectionHeight + 14f + 20f
            val firstPageCapacity = ((bottomLimitY - firstPageTableStartY) / completedRowHeight).toInt().coerceAtLeast(1)

            if (stRecords.isEmpty()) {
                pageSpecs.add(
                    StudentReadingReportPageSpec(
                        student = st,
                        activeBooks = activeBooks,
                        allCompletedCount = totalBooks,
                        allCompletedPages = totalPages,
                        allCompletedStars = totalStars,
                        pageRecords = emptyList(),
                        startIndex = 0,
                        isContinuation = false
                    )
                )
            } else {
                val firstSlice = stRecords.take(firstPageCapacity)
                pageSpecs.add(
                    StudentReadingReportPageSpec(
                        student = st,
                        activeBooks = activeBooks,
                        allCompletedCount = totalBooks,
                        allCompletedPages = totalPages,
                        allCompletedStars = totalStars,
                        pageRecords = firstSlice,
                        startIndex = 0,
                        isContinuation = false
                    )
                )
                var offset = firstSlice.size
                while (offset < stRecords.size) {
                    val nextSlice = stRecords.subList(offset, (offset + contPageCapacity).coerceAtMost(stRecords.size))
                    pageSpecs.add(
                        StudentReadingReportPageSpec(
                            student = st,
                            activeBooks = activeBooks,
                            allCompletedCount = totalBooks,
                            allCompletedPages = totalPages,
                            allCompletedStars = totalStars,
                            pageRecords = nextSlice,
                            startIndex = offset,
                            isContinuation = true
                        )
                    )
                    offset += nextSlice.size
                }
            }
        }

        val totalDocPages = pageSpecs.size.coerceAtLeast(1)

        if (pageSpecs.isEmpty()) {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas
            val y = drawDocumentHeader(canvas, context, classRoom, "Öğrenci Kitap Okuma Geçmişi")
            canvas.drawText("Sınıfta kayıtlı öğrenci bulunmamaktadır.", leftX, y + 16f, tdTextPaint)
            drawFooter(canvas, 1, 1)
            pdf.finishPage(page)
        } else {
            pageSpecs.forEachIndexed { pageIdx, spec ->
                val pageNum = pageIdx + 1
                val st = spec.student
                val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
                val page = pdf.startPage(pageInfo)
                val canvas = page.canvas

                val subHeader = if (spec.isContinuation) {
                    "${st.fullName} (${st.studentNumber}) • Devamı"
                } else {
                    "${st.fullName} (${st.studentNumber})"
                }
                var y = drawDocumentHeader(canvas, context, classRoom, "Öğrenci Kitap Okuma Geçmişi", subHeader)

                if (!spec.isContinuation) {
                    // Öğrenci Özet Satırı (uzun öğrenci adlarında taşmayı önleyecek şekilde sığdırılır)
                    val summaryPaint = Paint().apply {
                        color = tealTheme
                        textSize = 10.5f
                        typeface = Typeface.DEFAULT_BOLD
                        isAntiAlias = true
                    }
                    val summaryText = if (spec.activeBooks.isNotEmpty()) {
                        "👤 Öğrenci: ${st.fullName}  |  Okuyor: ${spec.activeBooks.size}  |  Okunan Kitap: ${spec.allCompletedCount} Adet  |  Toplam: ${spec.allCompletedPages} Sayfa  |  +${spec.allCompletedStars} ⭐"
                    } else {
                        "👤 Öğrenci: ${st.fullName}  |  Okunan Kitap: ${spec.allCompletedCount} Adet  |  Toplam: ${spec.allCompletedPages} Sayfa  |  Kazanılan: +${spec.allCompletedStars} ⭐"
                    }
                    while (summaryPaint.measureText(summaryText) > usableWidth && summaryPaint.textSize > 7.8f) {
                        summaryPaint.textSize -= 0.4f
                    }
                    canvas.drawText(summaryText, leftX, y, summaryPaint)
                    y += 10f

                    // OKUMAKTA OLDUĞU KİTAPLAR BLOĞU (Öğrenci özet satırı ile tamamlanan kitaplar tablosunun arasında)
                    if (spec.activeBooks.isEmpty()) {
                        val barTop = y
                        val barBottom = y + 22f
                        canvas.drawRoundRect(RectF(leftX, barTop, rightX, barBottom), 5f, 5f, emptyActiveBgPaint)
                        canvas.drawRoundRect(RectF(leftX, barTop, rightX, barBottom), 5f, 5f, emptyActiveBorderPaint)
                        canvas.drawRoundRect(RectF(leftX, barTop, leftX + 3.5f, barBottom), 2f, 2f, emptyActiveAccentPaint)

                        val label = "📖 Okumakta Olduğu Kitaplar:"
                        canvas.drawText(label, leftX + 10f, barTop + 14f, emptyActiveLabelPaint)
                        val labelW = emptyActiveLabelPaint.measureText(label)
                        canvas.drawText(
                            "Şu an öğrencide ödünç kitap bulunmamaktadır.",
                            leftX + 10f + labelW + 6f,
                            barTop + 14f,
                            emptyActiveTextPaint
                        )
                        y = barBottom + 12f
                    } else {
                        val visibleActive = spec.activeBooks.take(maxActiveDisplayCount)
                        val overflowCount = (spec.activeBooks.size - visibleActive.size).coerceAtLeast(0)
                        val extraNoteH = if (overflowCount > 0) 15f else 0f
                        val cardTop = y
                        val cardBottom = cardTop + activeHeaderHeight + (visibleActive.size * activeRowHeight) + extraNoteH + activeCardBottomPad

                        // Arka plan ve başlık şeridi
                        canvas.drawRoundRect(RectF(leftX, cardTop, rightX, cardBottom), 5f, 5f, activeCardBgPaint)
                        canvas.drawRect(leftX + 3f, cardTop + 0.5f, rightX - 0.5f, cardTop + activeHeaderHeight, activeCardHeaderBgPaint)
                        canvas.drawLine(leftX, cardTop + activeHeaderHeight, rightX, cardTop + activeHeaderHeight, activeDividerPaint)
                        canvas.drawRoundRect(RectF(leftX, cardTop, rightX, cardBottom), 5f, 5f, activeCardBorderPaint)
                        canvas.drawRoundRect(RectF(leftX, cardTop, leftX + 4f, cardBottom), 2f, 2f, activeAccentPaint)

                        // Aktif kitaplar başlık satırı (aşağıdaki tablo sütunlarıyla aynı dikey ızgarada)
                        val headerBaseY = cardTop + 13.5f
                        canvas.drawText("📖 OKUMAKTA OLDUĞU KİTAPLAR (${spec.activeBooks.size})", leftX + 10f, headerBaseY, activeHeaderTitlePaint)
                        canvas.drawText("Sayfa", 330f, headerBaseY, activeHeaderColPaint)
                        canvas.drawText("Başlama", 380f, headerBaseY, activeHeaderColPaint)
                        canvas.drawText("Durum / Süre", 440f, headerBaseY, activeHeaderColPaint)

                        var rowY = cardTop + activeHeaderHeight
                        visibleActive.forEachIndexed { idx, entry ->
                            if (idx > 0) {
                                canvas.drawLine(leftX + 6f, rowY, rightX - 4f, rowY, activeDividerPaint)
                            }
                            val baseY = rowY + 12.5f
                            canvas.drawText("${idx + 1}", leftX + 10f, baseY, activeIndexPaint)

                            val fittedBookName = truncateTextToWidth(entry.bookName, tdBoldPaint, 324f - 80f)
                            canvas.drawText(fittedBookName, 80f, baseY, tdBoldPaint)

                            val pageText = if (entry.pageCount > 0) "${entry.pageCount} s." else "-"
                            canvas.drawText(pageText, 330f, baseY, tdTextPaint)

                            val assignedText = if (entry.assignmentDate > 0L) {
                                dateFmt.format(Date(entry.assignmentDate))
                            } else {
                                "-"
                            }
                            canvas.drawText(assignedText, 380f, baseY, tdTextPaint)

                            val (statusText, statusPaint) = when {
                                entry.isOverdue -> "⚠ ${entry.elapsedDays} gün (Gecikti)" to activeStatusOverduePaint
                                entry.assignmentDate <= 0L -> "Okunuyor" to activeStatusNormalPaint
                                entry.elapsedDays == 0 -> "Bugün alındı" to activeStatusTodayPaint
                                else -> "${entry.elapsedDays} gündür okuyor" to activeStatusNormalPaint
                            }
                            val fittedStatus = truncateTextToWidth(statusText, statusPaint, rightX - 6f - 440f)
                            canvas.drawText(fittedStatus, 440f, baseY, statusPaint)

                            rowY += activeRowHeight
                        }

                        if (overflowCount > 0) {
                            canvas.drawText(
                                "+$overflowCount diğer ödünç kitap daha öğrencide görünmektedir.",
                                80f,
                                rowY + 11f,
                                emptyActiveTextPaint
                            )
                        }

                        y = cardBottom + 12f
                    }
                }

                // TAMAMLADIĞI KİTAPLAR BÖLÜM BAŞLIĞI VE TABLOSU
                val completedTitle = if (spec.isContinuation) {
                    "✓ TAMAMLADIĞI KİTAPLAR (Devamı)"
                } else {
                    "✓ TAMAMLADIĞI KİTAPLAR (${spec.allCompletedCount} Kitap)"
                }
                canvas.drawText(completedTitle, leftX, y + 8f, completedSectionPaint)
                y += 14f

                if (spec.pageRecords.isEmpty()) {
                    canvas.drawText("Henüz tamamlanmış kitap okuma kaydı bulunmamaktadır.", leftX, y + 14f, emptyActiveTextPaint)
                } else {
                    canvas.drawRect(leftX, y, rightX, y + 20f, thBgPaint)
                    canvas.drawText("Sıra", 42f, y + 14f, thTextPaint)
                    canvas.drawText("Kitabın Adı", 80f, y + 14f, thTextPaint)
                    canvas.drawText("Sayfa", 330f, y + 14f, thTextPaint)
                    canvas.drawText("Başlama", 380f, y + 14f, thTextPaint)
                    canvas.drawText("Bitiş / İade", 440f, y + 14f, thTextPaint)
                    canvas.drawText("Yıldız", 515f, y + 14f, thTextPaint)
                    y += 20f

                    spec.pageRecords.forEachIndexed { i, r ->
                        if (i % 2 == 1) {
                            canvas.drawRect(leftX, y, rightX, y + completedRowHeight, zebraPaint)
                        }
                        val globalRowNum = spec.startIndex + i + 1
                        canvas.drawText("$globalRowNum", 42f, y + 13f, tdTextPaint)
                        val fittedCompletedBook = truncateTextToWidth(r.bookName, tdTextPaint, 324f - 80f)
                        canvas.drawText(fittedCompletedBook, 80f, y + 13f, tdTextPaint)
                        canvas.drawText("${r.pageCount} s.", 330f, y + 13f, tdTextPaint)

                        val startStr = dateFmt.format(Date(r.startDate))
                        val endStr = dateFmt.format(Date(r.endDate))
                        canvas.drawText(startStr, 380f, y + 13f, tdTextPaint)
                        canvas.drawText(endStr, 440f, y + 13f, tdTextPaint)
                        canvas.drawText("+${r.earnedStars} ⭐", 515f, y + 13f, tdTextPaint)
                        y += completedRowHeight
                    }
                }

                drawFooter(canvas, pageNum, totalDocPages)
                pdf.finishPage(page)
            }
        }

        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return getFileUri(context, file)
    }

    // ---------------------------------------------------------------------------------------------
    // 6. KİTABI OKUYAN ÖĞRENCİLER LİSTESİ (PDF - Kitap Bazında Detaylı ve Şık Tablo Dökümü)
    // ---------------------------------------------------------------------------------------------
    fun exportBookReadersLogPdf(
        context: Context,
        classRoom: ClassRoom,
        books: List<Book>,
        records: List<ReadingRecord>,
        students: List<Student> = emptyList()
    ): Uri {
        val file = createPdfFile(context, "Kitabi_Okuyan_Ogrenciler_Listesi", classRoom)
        val pdf = PdfDocument()

        val recordsByBook = records.groupBy { it.bookId.ifBlank { it.bookName.trim().lowercase(Locale("tr")) } }
        val sortedBooks = books.sortedBy { it.registrationNo }
        val studentMap = students.associateBy { it.id }

        val studentSubThBg = 0xFF334E68.toInt()
        val studentSubThTextPaint = Paint().apply {
            color = Color.WHITE
            textSize = 7.8f
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
        }
        val studentTdTextPaint = Paint().apply {
            color = darkText
            textSize = 8f
            isAntiAlias = true
        }
        val zebraSubPaint = Paint().apply {
            color = zebraColor
            style = Paint.Style.FILL
        }
        val linePaint = Paint().apply {
            color = 0xFFE2E8F0.toInt()
            strokeWidth = 0.5f
        }
        val noReaderPaint = Paint().apply {
            color = mutedText
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
            isAntiAlias = true
        }

        val bookBannerBg = Paint().apply {
            color = 0xFFF1F5F9.toInt()
            style = Paint.Style.FILL
        }
        val bookBannerBorder = Paint().apply {
            color = 0xFFCBD5E1.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val bookRegBadgeBg = Paint().apply {
            color = navyTheme
            style = Paint.Style.FILL
        }
        val bookRegBadgeText = Paint().apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
        }
        val bookTitlePaint = Paint().apply {
            color = navyTheme
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
        }
        val bookMetaPaint = Paint().apply {
            color = 0xFF475569.toInt()
            textSize = 8.5f
            isAntiAlias = true
        }
        val bookCountBadgeBg = Paint().apply {
            color = 0xFFE0F2FE.toInt()
            style = Paint.Style.FILL
        }
        val bookCountBadgeText = Paint().apply {
            color = 0xFF0284C7.toInt()
            textSize = 8f
            typeface = Typeface.DEFAULT_BOLD
            isAntiAlias = true
        }

        val maxContentY = (PAGE_HEIGHT - 38).toFloat()

        // Sayfa yönetim değişkenleri
        var currentPageNum = 1
        var currentPageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, currentPageNum).create()
        var currentPage = pdf.startPage(currentPageInfo)
        var canvas = currentPage.canvas

        var y = drawDocumentHeader(canvas, context, classRoom, "Kitabı Okuyan Öğrenciler Listesi", "Kitap Bazında Okuma Geçmişi ve Detay Dökümü")

        fun startNewPage() {
            drawFooter(canvas, currentPageNum)
            pdf.finishPage(currentPage)
            currentPageNum++
            currentPageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, currentPageNum).create()
            currentPage = pdf.startPage(currentPageInfo)
            canvas = currentPage.canvas
            y = drawDocumentHeader(canvas, context, classRoom, "Kitabı Okuyan Öğrenciler Listesi", "Kitap Bazında Okuma Geçmişi (Devamı)")
        }

        val leftMargin = 36f
        val rightMargin = (PAGE_WIDTH - 36).toFloat()
        val totalWidth = rightMargin - leftMargin

        for (book in sortedBooks) {
            val key = book.id.ifBlank { book.name.trim().lowercase(Locale("tr")) }
            // Öğrencileri öğrenci numarasına göre (varsa), yoksa bitiş tarihine göre sıralayalım
            val readList = (recordsByBook[key] ?: emptyList()).sortedWith(
                compareBy<ReadingRecord> { rec ->
                    val stNum = rec.studentNumber.toIntOrNull()
                        ?: studentMap[rec.studentId]?.studentNumber?.toIntOrNull()
                        ?: 999
                    stNum
                }.thenBy { it.endDate }
            )

            val studentCount = readList.size
            val bannerHeight = 22f
            val tableThHeight = 16f
            val rowHeight = 16f
            val emptyNoticeHeight = 17f

            val blockHeight = if (studentCount == 0) {
                bannerHeight + emptyNoticeHeight + 8f
            } else {
                bannerHeight + tableThHeight + (studentCount * rowHeight) + 8f
            }

            // Sayfada yer yoksa ve bu sayfanın ilk öğesi değilsek yeni sayfaya geç
            if (y + blockHeight > maxContentY && y > 140f) {
                startNewPage()
            }

            // 1. Kitap Başlık Şeridi (Banner)
            val bannerRect = RectF(leftMargin, y, rightMargin, y + bannerHeight)
            canvas.drawRoundRect(bannerRect, 4f, 4f, bookBannerBg)
            canvas.drawRoundRect(bannerRect, 4f, 4f, bookBannerBorder)

            // Kitap No Rozeti
            val badgeWidth = 32f
            val badgeRect = RectF(leftMargin + 4f, y + 3f, leftMargin + 4f + badgeWidth, y + bannerHeight - 3f)
            canvas.drawRoundRect(badgeRect, 3f, 3f, bookRegBadgeBg)
            val regText = "#${book.registrationNo}"
            val regTextWidth = bookRegBadgeText.measureText(regText)
            canvas.drawText(regText, badgeRect.left + (badgeWidth - regTextWidth) / 2f, y + 14.5f, bookRegBadgeText)

            // Kitap Adı
            val bookTitle = TurkishTextHelper.toTurkishTitleCase(book.name)
            val titleCut = if (bookTitle.length > 38) bookTitle.take(36) + ".." else bookTitle
            canvas.drawText(titleCut, leftMargin + 42f, y + 14.5f, bookTitlePaint)

            // Yazar & Sayfa Bilgisi
            val authorStr = if (book.author.isNotBlank()) " • Yazar: ${TurkishTextHelper.toTurkishTitleCase(book.author)}" else ""
            val pageStr = if (book.pageCount > 0) " • ${book.pageCount} Sayfa" else ""
            val metaInfo = "$pageStr$authorStr"
            val metaCut = if (metaInfo.length > 32) metaInfo.take(30) + ".." else metaInfo
            canvas.drawText(metaCut, leftMargin + 245f, y + 14.5f, bookMetaPaint)

            // Toplam Okuma Rozeti (Sağda)
            val countStr = if (studentCount > 0) "$studentCount Öğrenci Okudu" else "Henüz Okunmadı"
            val countWidth = bookCountBadgeText.measureText(countStr) + 12f
            val countRect = RectF(rightMargin - countWidth - 4f, y + 3.5f, rightMargin - 4f, y + bannerHeight - 3.5f)
            canvas.drawRoundRect(countRect, 3f, 3f, bookCountBadgeBg)
            canvas.drawText(countStr, countRect.left + 6f, y + 14.5f, bookCountBadgeText)

            y += bannerHeight

            if (studentCount == 0) {
                // Henüz okuyan yok uyarısı
                canvas.drawRect(leftMargin, y, rightMargin, y + emptyNoticeHeight, zebraSubPaint)
                canvas.drawLine(leftMargin, y + emptyNoticeHeight, rightMargin, y + emptyNoticeHeight, linePaint)
                canvas.drawLine(leftMargin, y, leftMargin, y + emptyNoticeHeight, bookBannerBorder)
                canvas.drawLine(rightMargin, y, rightMargin, y + emptyNoticeHeight, bookBannerBorder)
                canvas.drawText("Bu kitap henüz sınıftaki öğrenciler tarafından ödünç alınıp okunmamıştır.", leftMargin + 14f, y + 11.5f, noReaderPaint)
                y += emptyNoticeHeight + 8f
            } else {
                // Öğrenci Tablo Başlığı
                val c0 = leftMargin
                val c1 = c0 + 26f   // Sıra
                val c2 = c1 + 42f   // Okul No
                val c3 = c2 + 160f  // Öğrenci Adı Soyadı
                val c4 = c3 + 70f   // Başlama Tarihi
                val c5 = c4 + 70f   // Bitiş / İade
                val c6 = c5 + 65f   // Süre (Gün)
                val c7 = rightMargin // Yıldız

                val thSubRect = RectF(c0, y, c7, y + tableThHeight)
                val thPaint = Paint().apply { color = studentSubThBg; style = Paint.Style.FILL }
                canvas.drawRect(thSubRect, thPaint)

                canvas.drawText("Sıra", c0 + 6f, y + 11.5f, studentSubThTextPaint)
                canvas.drawText("No", c1 + 8f, y + 11.5f, studentSubThTextPaint)
                canvas.drawText("Öğrenci Adı Soyadı", c2 + 8f, y + 11.5f, studentSubThTextPaint)
                canvas.drawText("Başlama", c3 + 8f, y + 11.5f, studentSubThTextPaint)
                canvas.drawText("İade Tarihi", c4 + 8f, y + 11.5f, studentSubThTextPaint)
                canvas.drawText("Okuma Süresi", c5 + 6f, y + 11.5f, studentSubThTextPaint)
                canvas.drawText("Yıldız", c6 + 12f, y + 11.5f, studentSubThTextPaint)
                y += tableThHeight

                readList.forEachIndexed { sIdx, rec ->
                    if (y + rowHeight > maxContentY) {
                        startNewPage()
                        // Sayfa başında tablo başlığını tekrar çiz
                        canvas.drawRect(c0, y, c7, y + tableThHeight, thPaint)
                        canvas.drawText("Sıra", c0 + 6f, y + 11.5f, studentSubThTextPaint)
                        canvas.drawText("No", c1 + 8f, y + 11.5f, studentSubThTextPaint)
                        canvas.drawText("Öğrenci Adı Soyadı ($titleCut)", c2 + 8f, y + 11.5f, studentSubThTextPaint)
                        canvas.drawText("Başlama", c3 + 8f, y + 11.5f, studentSubThTextPaint)
                        canvas.drawText("İade Tarihi", c4 + 8f, y + 11.5f, studentSubThTextPaint)
                        canvas.drawText("Okuma Süresi", c5 + 6f, y + 11.5f, studentSubThTextPaint)
                        canvas.drawText("Yıldız", c6 + 12f, y + 11.5f, studentSubThTextPaint)
                        y += tableThHeight
                    }

                    if (sIdx % 2 == 1) {
                        canvas.drawRect(c0, y, c7, y + rowHeight, zebraSubPaint)
                    }
                    canvas.drawLine(c0, y + rowHeight, c7, y + rowHeight, linePaint)
                    // Dış yan kenarlıklar
                    canvas.drawLine(c0, y, c0, y + rowHeight, linePaint)
                    canvas.drawLine(c7, y, c7, y + rowHeight, linePaint)

                    // 1. Sıra No
                    canvas.drawText("${sIdx + 1}", c0 + 8f, y + 11.5f, studentTdTextPaint)

                    // 2. Okul No
                    val stNo = rec.studentNumber.ifBlank { studentMap[rec.studentId]?.studentNumber ?: "-" }
                    canvas.drawText(stNo, c1 + 8f, y + 11.5f, studentTdTextPaint)

                    // 3. Öğrenci Adı Soyadı
                    val stName = TurkishTextHelper.toTurkishTitleCase(rec.studentName)
                    val stNameCut = if (stName.length > 28) stName.take(26) + ".." else stName
                    canvas.drawText(stNameCut, c2 + 8f, y + 11.5f, studentTdTextPaint)

                    // 4. Başlama Tarihi
                    val startStr = if (rec.startDate > 0) SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(Date(rec.startDate)) else "-"
                    canvas.drawText(startStr, c3 + 8f, y + 11.5f, studentTdTextPaint)

                    // 5. İade Tarihi
                    val endStr = if (rec.endDate > 0) SimpleDateFormat("dd.MM.yyyy", Locale("tr")).format(Date(rec.endDate)) else "-"
                    canvas.drawText(endStr, c4 + 8f, y + 11.5f, studentTdTextPaint)

                    // 6. Okuma Süresi (Gün)
                    val days = calculateDateDiffDays(rec.startDate, rec.endDate)
                    val durationStr = if (rec.startDate > 0 && rec.endDate > 0) "$days gün" else "-"
                    canvas.drawText(durationStr, c5 + 8f, y + 11.5f, studentTdTextPaint)

                    // 7. Yıldız
                    val starsStr = "+${rec.earnedStars} ⭐"
                    canvas.drawText(starsStr, c6 + 12f, y + 11.5f, studentTdTextPaint)

                    y += rowHeight
                }
                y += 8f // Her kitap bloğu sonrası boşluk
            }
        }

        drawFooter(canvas, currentPageNum)
        pdf.finishPage(currentPage)

        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return getFileUri(context, file)
    }

    // ---------------------------------------------------------------------------------------------
    // 7. EN ÇOK KİTAP OKUYAN ÖĞRENCİLER LİSTESİ (PDF)
    // ---------------------------------------------------------------------------------------------
    fun exportTopBookReadersPdf(
        context: Context,
        classRoom: ClassRoom,
        records: List<ReadingRecord>,
        students: List<Student>
    ): Uri {
        val file = createPdfFile(context, "En_Cok_Kitap_Okuyan_Ogrenciler", classRoom)
        val pdf = PdfDocument()

        val ranking = students.map { st ->
            val stRecords = records.filter { it.studentId == st.id }
            Triple(st, stRecords.size, stRecords.sumOf { it.pageCount })
        }.sortedWith(
            compareByDescending<Triple<Student, Int, Int>> { it.second }
                .thenByDescending { it.third }
                .thenBy { it.first.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.first.studentNumber.trim() }
        ) // Okunan kitap sayısına göre azalan, eşitlikte sayfa ve öğrenci no

        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        var y = drawDocumentHeader(canvas, context, classRoom, "En Çok Kitap Okuyan Öğrenciler Listesi", "Kitap Adedine Göre Başarı Sıralaması")

        val thBgPaint = Paint().apply { color = navyTheme; style = Paint.Style.FILL }
        val thTextPaint = Paint().apply { color = Color.WHITE; textSize = 9f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val tdTextPaint = Paint().apply { color = darkText; textSize = 8.5f; isAntiAlias = true }
        val zebraPaint = Paint().apply { color = zebraColor; style = Paint.Style.FILL }
        val medalPaint = Paint().apply { color = 0xFFD97706.toInt(); textSize = 9.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }

        canvas.drawRect(36f, y, (PAGE_WIDTH - 36).toFloat(), y + 20f, thBgPaint)
        canvas.drawText("Derece", 42f, y + 14f, thTextPaint)
        canvas.drawText("Öğrenci Adı Soyadı", 100f, y + 14f, thTextPaint)
        canvas.drawText("Okul No", 280f, y + 14f, thTextPaint)
        canvas.drawText("Okunan Kitap", 370f, y + 14f, thTextPaint)
        canvas.drawText("Toplam Sayfa", 480f, y + 14f, thTextPaint)
        y += 20f

        ranking.forEachIndexed { i, (st, bookCount, pageCount) ->
            if (i % 2 == 1) {
                canvas.drawRect(36f, y, (PAGE_WIDTH - 36).toFloat(), y + 18f, zebraPaint)
            }
            val medal = when (i) {
                0 -> "🥇 1."
                1 -> "🥈 2."
                2 -> "🥉 3."
                else -> "${i + 1}."
            }
            canvas.drawText(medal, 42f, y + 13f, if (i < 3) medalPaint else tdTextPaint)
            canvas.drawText(st.fullName, 100f, y + 13f, tdTextPaint)
            canvas.drawText(st.studentNumber, 280f, y + 13f, tdTextPaint)
            canvas.drawText("$bookCount Kitap", 370f, y + 13f, tdTextPaint)
            canvas.drawText("$pageCount Sayfa", 480f, y + 13f, tdTextPaint)
            y += 18f
        }

        drawFooter(canvas, 1, 1)
        pdf.finishPage(page)

        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return getFileUri(context, file)
    }

    // ---------------------------------------------------------------------------------------------
    // 8. EN ÇOK SAYFA OKUYAN ÖĞRENCİLER LİSTESİ (PDF)
    // ---------------------------------------------------------------------------------------------
    fun exportTopPageReadersPdf(
        context: Context,
        classRoom: ClassRoom,
        records: List<ReadingRecord>,
        students: List<Student>
    ): Uri {
        val file = createPdfFile(context, "En_Cok_Sayfa_Okuyan_Ogrenciler", classRoom)
        val pdf = PdfDocument()

        val ranking = students.map { st ->
            val stRecords = records.filter { it.studentId == st.id }
            Triple(st, stRecords.sumOf { it.pageCount }, stRecords.size)
        }.sortedWith(
            compareByDescending<Triple<Student, Int, Int>> { it.second }
                .thenByDescending { it.third }
                .thenBy { it.first.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.first.studentNumber.trim() }
        ) // Toplam okunan sayfaya göre azalan, eşitlikte kitap sayısı ve öğrenci no

        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        var y = drawDocumentHeader(canvas, context, classRoom, "En Çok Sayfa Okuyan Öğrenciler Listesi", "Toplam Sayfa Hacmine Göre Sıralama")

        val thBgPaint = Paint().apply { color = navyTheme; style = Paint.Style.FILL }
        val thTextPaint = Paint().apply { color = Color.WHITE; textSize = 9f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val tdTextPaint = Paint().apply { color = darkText; textSize = 8.5f; isAntiAlias = true }
        val zebraPaint = Paint().apply { color = zebraColor; style = Paint.Style.FILL }
        val medalPaint = Paint().apply { color = 0xFFD97706.toInt(); textSize = 9.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }

        canvas.drawRect(36f, y, (PAGE_WIDTH - 36).toFloat(), y + 20f, thBgPaint)
        canvas.drawText("Derece", 42f, y + 14f, thTextPaint)
        canvas.drawText("Öğrenci Adı Soyadı", 100f, y + 14f, thTextPaint)
        canvas.drawText("Okul No", 280f, y + 14f, thTextPaint)
        canvas.drawText("Toplam Okunan Sayfa", 370f, y + 14f, thTextPaint)
        canvas.drawText("Okunan Kitap", 490f, y + 14f, thTextPaint)
        y += 20f

        ranking.forEachIndexed { i, (st, pageCount, bookCount) ->
            if (i % 2 == 1) {
                canvas.drawRect(36f, y, (PAGE_WIDTH - 36).toFloat(), y + 18f, zebraPaint)
            }
            val medal = when (i) {
                0 -> "🥇 1."
                1 -> "🥈 2."
                2 -> "🥉 3."
                else -> "${i + 1}."
            }
            canvas.drawText(medal, 42f, y + 13f, if (i < 3) medalPaint else tdTextPaint)
            canvas.drawText(st.fullName, 100f, y + 13f, tdTextPaint)
            canvas.drawText(st.studentNumber, 280f, y + 13f, tdTextPaint)
            canvas.drawText("$pageCount Sayfa", 370f, y + 13f, tdTextPaint)
            canvas.drawText("$bookCount Kitap", 490f, y + 13f, tdTextPaint)
            y += 18f
        }

        drawFooter(canvas, 1, 1)
        pdf.finishPage(page)

        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return getFileUri(context, file)
    }

    // ---------------------------------------------------------------------------------------------
    // 9. GÜNLÜK ORTALAMA OKUNAN SAYFA SAYISI LİSTESİ (PDF)
    // Bir öğrencinin okuduğu kitapların günlük ortalama kaç sayfa olduğuna dair liste (En yüksekten en düşüğe)
    // ---------------------------------------------------------------------------------------------
    fun exportDailyAveragePagesPdf(
        context: Context,
        classRoom: ClassRoom,
        records: List<ReadingRecord>,
        students: List<Student>
    ): Uri {
        val file = createPdfFile(context, "Gunluk_Ortalama_Okunan_Sayfa_Listesi", classRoom)
        val pdf = PdfDocument()

        val ranking = students.map { st ->
            val stRecords = records.filter { it.studentId == st.id }
            val totalPages = stRecords.sumOf { it.pageCount }
            val totalDays = stRecords.sumOf { r ->
                val days = ((r.endDate - r.startDate) / (1000 * 60 * 60 * 24)).toInt()
                days.coerceAtLeast(1)
            }.coerceAtLeast(1)

            val dailyAvg = if (stRecords.isNotEmpty()) totalPages.toDouble() / totalDays.toDouble() else 0.0
            DailyAvgItem(st, dailyAvg, totalPages, totalDays, stRecords.size)
        }.sortedWith(
            compareByDescending<DailyAvgItem> { it.dailyAverage }
                .thenByDescending { it.totalPages }
                .thenBy { it.student.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.student.studentNumber.trim() }
        )

        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        var y = drawDocumentHeader(canvas, context, classRoom, "Günlük Ortalama Okunan Sayfa Sayısı Listesi", "En Yüksek Ortalamadan En Düşük Ortalamaya Sıralı")

        val thBgPaint = Paint().apply { color = navyTheme; style = Paint.Style.FILL }
        val thTextPaint = Paint().apply { color = Color.WHITE; textSize = 9f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val tdTextPaint = Paint().apply { color = darkText; textSize = 8.5f; isAntiAlias = true }
        val zebraPaint = Paint().apply { color = zebraColor; style = Paint.Style.FILL }
        val avgPaint = Paint().apply { color = tealTheme; textSize = 9.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }

        canvas.drawRect(36f, y, (PAGE_WIDTH - 36).toFloat(), y + 20f, thBgPaint)
        canvas.drawText("Sıra", 42f, y + 14f, thTextPaint)
        canvas.drawText("Öğrenci Adı Soyadı", 85f, y + 14f, thTextPaint)
        canvas.drawText("Okul No", 250f, y + 14f, thTextPaint)
        canvas.drawText("Günlük Ortalama", 320f, y + 14f, thTextPaint)
        canvas.drawText("Toplam Sayfa", 430f, y + 14f, thTextPaint)
        canvas.drawText("Okuma Günü", 505f, y + 14f, thTextPaint)
        y += 20f

        ranking.forEachIndexed { i, item ->
            if (i % 2 == 1) {
                canvas.drawRect(36f, y, (PAGE_WIDTH - 36).toFloat(), y + 18f, zebraPaint)
            }
            canvas.drawText("${i + 1}.", 42f, y + 13f, tdTextPaint)
            canvas.drawText(item.student.fullName, 85f, y + 13f, tdTextPaint)
            canvas.drawText(item.student.studentNumber, 250f, y + 13f, tdTextPaint)

            val avgStr = String.format(Locale("tr"), "%.1f sayfa/gün", item.dailyAverage)
            canvas.drawText(avgStr, 320f, y + 13f, avgPaint)

            canvas.drawText("${item.totalPages} s.", 430f, y + 13f, tdTextPaint)
            canvas.drawText("${item.totalDays} gün (${item.bookCount} ktp)", 505f, y + 13f, tdTextPaint)
            y += 18f
        }

        drawFooter(canvas, 1, 1)
        pdf.finishPage(page)

        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return getFileUri(context, file)
    }

    private data class DailyAvgItem(
        val student: Student,
        val dailyAverage: Double,
        val totalPages: Int,
        val totalDays: Int,
        val bookCount: Int
    )

    // ---------------------------------------------------------------------------------------------
    // 10. OKUMA HIZLARI & DOĞRULUK ANALİZİ RAPORU (PDF - Çakışmalı Günlük Sayfa Yükü)
    // Aynı tarih aralığında okunan kitapların günlük ortalama sayfalarını o günlere toplayarak
    // kişi bazlı gerçek okuma hızını ve olağandışı/sahte okuma kayıtlarını raporlar.
    // ---------------------------------------------------------------------------------------------
    private sealed class PacePdfBlock(val height: Float) {
        data object SummaryBannerAndLegend : PacePdfBlock(86f)
        data object SummaryTableHeader : PacePdfBlock(22f)
        data class SummaryStudentRow(
            val report: ReadingPaceAnalysisHelper.StudentReadingPaceReport,
            val zebra: Boolean
        ) : PacePdfBlock(19f)

        data object DetailSectionIntro : PacePdfBlock(28f)
        data class StudentDetailHeader(
            val report: ReadingPaceAnalysisHelper.StudentReadingPaceReport,
            val isContinuation: Boolean
        ) : PacePdfBlock(
            if (!isContinuation && (report.flagReasons.isNotEmpty() || report.approvalNote != null)) 58f else 44f
        )

        data class StudentIntervalRow(
            val interval: ReadingPaceAnalysisHelper.ReadingLoadInterval,
            val zebra: Boolean
        ) : PacePdfBlock(20f)

        data object StudentBlockSpacer : PacePdfBlock(10f)
    }

    fun exportReadingSpeedAnalysisPdf(
        context: Context,
        classRoom: ClassRoom,
        records: List<ReadingRecord>,
        students: List<Student>,
        books: List<Book> = emptyList(),
        suspiciousThresholdPagesPerDay: Int = ReadingPaceAnalysisHelper.DEFAULT_SUSPICIOUS_PAGES_PER_DAY,
        onlyFlaggedStudents: Boolean = false,
        approvedDayKeys: Set<String> = ReadingPaceAnalysisHelper.getApprovedDayKeys(context, classRoom.id)
    ): Uri {
        val file = createPdfFile(context, "Okuma_Hizlari_ve_Dogruluk_Analizi", classRoom)
        val pdf = PdfDocument()

        val summary = ReadingPaceAnalysisHelper.analyzeClass(
            students = students,
            records = records,
            books = books,
            suspiciousThresholdPagesPerDay = suspiciousThresholdPagesPerDay,
            approvedDayKeys = approvedDayKeys
        )

        val visibleReports = if (onlyFlaggedStudents) {
            summary.studentReports.filter {
                it.overallRisk == ReadingPaceAnalysisHelper.PaceAnomalyLevel.SUSPICIOUS ||
                    it.overallRisk == ReadingPaceAnalysisHelper.PaceAnomalyLevel.ELEVATED
            }
        } else {
            summary.studentReports
        }

        val leftX = 36f
        val rightX = (PAGE_WIDTH - 36).toFloat()
        val usableWidth = rightX - leftX
        val headerBottomY = 104f
        val maxContentBottomY = (PAGE_HEIGHT - 42).toFloat()

        // 1) Blok listesini oluştur
        val allBlocks = mutableListOf<PacePdfBlock>()
        allBlocks.add(PacePdfBlock.SummaryBannerAndLegend)
        if (visibleReports.isNotEmpty()) {
            allBlocks.add(PacePdfBlock.SummaryTableHeader)
            visibleReports.forEachIndexed { idx, rep ->
                allBlocks.add(PacePdfBlock.SummaryStudentRow(rep, idx % 2 == 1))
            }
        }

        val detailReports = visibleReports.filter { it.intervals.isNotEmpty() }
        if (detailReports.isNotEmpty()) {
            allBlocks.add(PacePdfBlock.DetailSectionIntro)
            detailReports.forEach { rep ->
                allBlocks.add(PacePdfBlock.StudentDetailHeader(rep, isContinuation = false))
                rep.intervals.forEachIndexed { idx, interval ->
                    allBlocks.add(PacePdfBlock.StudentIntervalRow(interval, idx % 2 == 1))
                }
                allBlocks.add(PacePdfBlock.StudentBlockSpacer)
            }
        }

        // 2) Sayfalara böl (yetim başlık olmadan temiz sayfalama)
        val pages = mutableListOf<MutableList<PacePdfBlock>>()
        var currentPage = mutableListOf<PacePdfBlock>()
        var cursorY = headerBottomY
        var activeStudentForContinuation: ReadingPaceAnalysisHelper.StudentReadingPaceReport? = null

        fun startNewPage(repeatSummaryHeader: Boolean = false, continueStudent: ReadingPaceAnalysisHelper.StudentReadingPaceReport? = null) {
            if (currentPage.isNotEmpty()) {
                pages.add(currentPage)
            }
            currentPage = mutableListOf()
            cursorY = headerBottomY
            if (repeatSummaryHeader) {
                currentPage.add(PacePdfBlock.SummaryTableHeader)
                cursorY += PacePdfBlock.SummaryTableHeader.height
            } else if (continueStudent != null) {
                val contHeader = PacePdfBlock.StudentDetailHeader(continueStudent, isContinuation = true)
                currentPage.add(contHeader)
                cursorY += contHeader.height
            }
        }

        allBlocks.forEachIndexed { idx, block ->
            // Yeni öğrenci başlığı + ilk satır aynı sayfaya sığsın
            val requiredHeight = when (block) {
                is PacePdfBlock.StudentDetailHeader -> block.height + 24f
                is PacePdfBlock.SummaryTableHeader -> block.height + 22f
                is PacePdfBlock.DetailSectionIntro -> block.height + 70f
                else -> block.height
            }

            if (block is PacePdfBlock.StudentBlockSpacer) {
                activeStudentForContinuation = null
                if (cursorY + block.height <= maxContentBottomY) {
                    currentPage.add(block)
                    cursorY += block.height
                }
                return@forEachIndexed
            }

            if (cursorY + requiredHeight > maxContentBottomY && currentPage.isNotEmpty()) {
                when (block) {
                    is PacePdfBlock.SummaryStudentRow -> startNewPage(repeatSummaryHeader = true)
                    is PacePdfBlock.StudentIntervalRow -> startNewPage(continueStudent = activeStudentForContinuation)
                    else -> startNewPage()
                }
            }

            if (block is PacePdfBlock.StudentDetailHeader) {
                activeStudentForContinuation = block.report
            } else if (block is PacePdfBlock.SummaryStudentRow || block is PacePdfBlock.DetailSectionIntro) {
                activeStudentForContinuation = null
            }

            currentPage.add(block)
            cursorY += block.height
        }
        if (currentPage.isNotEmpty()) {
            pages.add(currentPage)
        }
        if (pages.isEmpty()) {
            pages.add(mutableListOf(PacePdfBlock.SummaryBannerAndLegend))
        }

        // Paint tanımları
        val kpiBgPaint = Paint().apply { color = 0xFFF8FAFC.toInt(); style = Paint.Style.FILL }
        val kpiBorderPaint = Paint().apply { color = 0xFFCBD5E1.toInt(); style = Paint.Style.STROKE; strokeWidth = 0.8f }
        val kpiLabelPaint = Paint().apply { color = mutedText; textSize = 7.4f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val kpiValuePaint = Paint().apply { color = navyTheme; textSize = 11.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val kpiSubPaint = Paint().apply { color = mutedText; textSize = 7.0f; isAntiAlias = true }

        val infoBgPaint = Paint().apply { color = 0xFFEFF6FF.toInt(); style = Paint.Style.FILL }
        val infoBorderPaint = Paint().apply { color = 0xFFBFDBFE.toInt(); style = Paint.Style.STROKE; strokeWidth = 0.8f }
        val infoTextPaint = Paint().apply { color = 0xFF1E3A8A.toInt(); textSize = 7.5f; isAntiAlias = true }

        val thBgPaint = Paint().apply { color = navyTheme; style = Paint.Style.FILL }
        val thTextPaint = Paint().apply { color = Color.WHITE; textSize = 8.0f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val subThBgPaint = Paint().apply { color = 0xFF334E68.toInt(); style = Paint.Style.FILL }
        val tdTextPaint = Paint().apply { color = darkText; textSize = 8.0f; isAntiAlias = true }
        val tdBoldPaint = Paint().apply { color = darkText; textSize = 8.0f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val tdMutedPaint = Paint().apply { color = mutedText; textSize = 7.5f; isAntiAlias = true }
        val zebraPaint = Paint().apply { color = zebraColor; style = Paint.Style.FILL }
        val rowDividerPaint = Paint().apply { color = 0xFFE2E8F0.toInt(); strokeWidth = 0.5f }

        val suspiciousBgPaint = Paint().apply { color = 0xFFFEF2F2.toInt(); style = Paint.Style.FILL }
        val suspiciousTextPaint = Paint().apply { color = 0xFFDC2626.toInt(); textSize = 8.0f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val elevatedBgPaint = Paint().apply { color = 0xFFFFFBEB.toInt(); style = Paint.Style.FILL }
        val elevatedTextPaint = Paint().apply { color = 0xFFD97706.toInt(); textSize = 8.0f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val approvedBgPaint = Paint().apply { color = 0xFFECFDF5.toInt(); style = Paint.Style.FILL }
        val approvedTextPaint = Paint().apply { color = 0xFF0D9488.toInt(); textSize = 7.8f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val approvedNotePaint = Paint().apply { color = 0xFF0F766E.toInt(); textSize = 7.4f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val normalTextPaint = Paint().apply { color = 0xFF059669.toInt(); textSize = 8.0f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }

        val sectionTitlePaint = Paint().apply { color = navyTheme; textSize = 10.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val studentBannerBgPaint = Paint().apply { color = 0xFFF1F5F9.toInt(); style = Paint.Style.FILL }
        val studentBannerBorderPaint = Paint().apply { color = 0xFFCBD5E1.toInt(); style = Paint.Style.STROKE; strokeWidth = 0.8f }
        val studentTitlePaint = Paint().apply { color = navyTheme; textSize = 9.2f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val studentMetaPaint = Paint().apply { color = 0xFF334155.toInt(); textSize = 7.6f; isAntiAlias = true }
        val flagReasonPaint = Paint().apply { color = 0xFFB91C1C.toInt(); textSize = 7.4f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }

        fun statusPaintFor(level: ReadingPaceAnalysisHelper.PaceAnomalyLevel, isApproved: Boolean = false): Paint =
            if (isApproved) approvedTextPaint
            else when (level) {
                ReadingPaceAnalysisHelper.PaceAnomalyLevel.SUSPICIOUS -> suspiciousTextPaint
                ReadingPaceAnalysisHelper.PaceAnomalyLevel.ELEVATED -> elevatedTextPaint
                ReadingPaceAnalysisHelper.PaceAnomalyLevel.NORMAL -> normalTextPaint
                ReadingPaceAnalysisHelper.PaceAnomalyLevel.NO_DATA -> tdMutedPaint
            }

        val totalPagesCount = pages.size
        val filterNote = if (onlyFlaggedStudents) "Sadece Şüpheli/Dikkat • " else ""
        val subHeader = "${filterNote}Şüphe Eşiği: ≥${summary.suspiciousThresholdPagesPerDay} sf/gün • Çakışmalı Günlük Hesap"

        pages.forEachIndexed { pageIndex, blocks ->
            val pageNum = pageIndex + 1
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            var y = drawDocumentHeader(
                canvas = canvas,
                context = context,
                classRoom = classRoom,
                docTitle = "Okuma Hızları ve Doğruluk Analizi Raporu",
                subTitle = subHeader
            )

            blocks.forEach { block ->
                when (block) {
                    PacePdfBlock.SummaryBannerAndLegend -> {
                        val gap = 8f
                        val cardW = (usableWidth - gap * 3) / 4f
                        val cardH = 44f

                        data class KpiBox(val label: String, val value: String, val sub: String, val valueColor: Int)
                        val kpis = listOf(
                            KpiBox(
                                label = "SINIF GÜNLÜK ORT.",
                                value = "${ReadingPaceAnalysisHelper.formatPages(summary.classAverageDailyPages)} sf/g",
                                sub = "${summary.activeStudentsCount}/${summary.totalStudents} aktif öğrenci",
                                valueColor = tealTheme
                            ),
                            KpiBox(
                                label = "EN YÜKSEK PİK GÜN",
                                value = if (summary.highestPeakDailyPages > 0.0) {
                                    "${ReadingPaceAnalysisHelper.formatPages(summary.highestPeakDailyPages)} sf"
                                } else "-",
                                sub = if (summary.highestPeakStudentName.isNotBlank()) {
                                    "${summary.highestPeakStudentName} (${summary.highestPeakDateLabel})"
                                } else "Kayıt yok",
                                valueColor = if (summary.highestPeakDailyPages >= summary.suspiciousThresholdPagesPerDay) 0xFFDC2626.toInt() else navyTheme
                            ),
                            KpiBox(
                                label = "ŞÜPHELİ / DİKKAT",
                                value = "${summary.suspiciousStudentsCount} / ${summary.elevatedStudentsCount}",
                                sub = "Eşik: ≥${summary.suspiciousThresholdPagesPerDay} / ≥${summary.elevatedThresholdPagesPerDay} sf",
                                valueColor = if (summary.suspiciousStudentsCount > 0) 0xFFDC2626.toInt() else 0xFF059669.toInt()
                            ),
                            KpiBox(
                                label = "ÇAKIŞMALI OKUMA",
                                value = "${summary.totalOverlapDaysAcrossClass} gün",
                                sub = "${summary.totalAnalyzedRecords} kitap incelendi",
                                valueColor = 0xFF4F46E5.toInt()
                            )
                        )

                        kpis.forEachIndexed { idx, box ->
                            val bx = leftX + idx * (cardW + gap)
                            val rect = RectF(bx, y, bx + cardW, y + cardH)
                            canvas.drawRoundRect(rect, 5f, 5f, kpiBgPaint)
                            canvas.drawRoundRect(rect, 5f, 5f, kpiBorderPaint)
                            canvas.drawText(box.label, bx + 7f, y + 12f, kpiLabelPaint)
                            kpiValuePaint.color = box.valueColor
                            canvas.drawText(truncateTextToWidth(box.value, kpiValuePaint, cardW - 14f), bx + 7f, y + 27f, kpiValuePaint)
                            canvas.drawText(truncateTextToWidth(box.sub, kpiSubPaint, cardW - 14f), bx + 7f, y + 38f, kpiSubPaint)
                        }

                        // Yöntem açıklama bandı
                        val noteTop = y + cardH + 6f
                        val noteRect = RectF(leftX, noteTop, rightX, noteTop + 26f)
                        canvas.drawRoundRect(noteRect, 4f, 4f, infoBgPaint)
                        canvas.drawRoundRect(noteRect, 4f, 4f, infoBorderPaint)
                        canvas.drawText(
                            "Hesaplama: Her kitabın sayfa sayısı okunduğu günlere (başlangıç–bitiş dahil) bölünür; aynı güne denk gelen kitapların günlük ortalamaları toplanır.",
                            leftX + 7f,
                            noteTop + 11f,
                            infoTextPaint
                        )
                        canvas.drawText(
                            "Örnek: Kitap A (17–20 Eyl, 20 sf/g) + Kitap B (18–25 Eyl, 20 sf/g) -> 18–20 Eyl arası 40,0 sf/gün olarak hesaplanır.",
                            leftX + 7f,
                            noteTop + 21f,
                            infoTextPaint
                        )
                    }

                    PacePdfBlock.SummaryTableHeader -> {
                        canvas.drawRect(leftX, y, rightX, y + 20f, thBgPaint)
                        canvas.drawText("No", 42f, y + 13.5f, thTextPaint)
                        canvas.drawText("Öğrenci Adı Soyadı", 76f, y + 13.5f, thTextPaint)
                        canvas.drawText("Kitap", 214f, y + 13.5f, thTextPaint)
                        canvas.drawText("Aktif Gün", 248f, y + 13.5f, thTextPaint)
                        canvas.drawText("Günlük Ort.", 296f, y + 13.5f, thTextPaint)
                        canvas.drawText("En Yoğun Gün (Pik)", 358f, y + 13.5f, thTextPaint)
                        canvas.drawText("Çakışma", 456f, y + 13.5f, thTextPaint)
                        canvas.drawText("Durum", 504f, y + 13.5f, thTextPaint)
                    }

                    is PacePdfBlock.SummaryStudentRow -> {
                        val rep = block.report
                        val rowBg = when {
                            rep.isFullyTeacherApproved -> approvedBgPaint
                            rep.overallRisk == ReadingPaceAnalysisHelper.PaceAnomalyLevel.SUSPICIOUS -> suspiciousBgPaint
                            rep.overallRisk == ReadingPaceAnalysisHelper.PaceAnomalyLevel.ELEVATED -> elevatedBgPaint
                            block.zebra -> zebraPaint
                            else -> null
                        }
                        rowBg?.let { canvas.drawRect(leftX, y, rightX, y + block.height, it) }

                        val baseY = y + 13f
                        canvas.drawText(rep.student.studentNumber, 42f, baseY, tdTextPaint)
                        canvas.drawText(truncateTextToWidth(rep.student.fullName, tdBoldPaint, 132f), 76f, baseY, tdBoldPaint)
                        canvas.drawText("${rep.totalBooks}", 220f, baseY, tdTextPaint)
                        canvas.drawText(if (rep.activeDaysCount > 0) "${rep.activeDaysCount} g" else "-", 254f, baseY, tdTextPaint)

                        val avgText = if (rep.activeDaysCount > 0) {
                            "${ReadingPaceAnalysisHelper.formatPages(rep.averageDailyPages)} sf/g"
                        } else "-"
                        canvas.drawText(avgText, 296f, baseY, tdBoldPaint)

                        val peakText = if (rep.activeDaysCount > 0) {
                            "${ReadingPaceAnalysisHelper.formatPages(rep.peakDailyPages)} sf (${rep.peakDayLabel})"
                        } else "-"
                        val peakPaint = statusPaintFor(rep.overallRisk, rep.isFullyTeacherApproved)
                        canvas.drawText(truncateTextToWidth(peakText, peakPaint, 93f), 358f, baseY, peakPaint)

                        val concText = if (rep.maxConcurrentBooks > 1) "${rep.maxConcurrentBooks} kitap" else if (rep.maxConcurrentBooks == 1) "1 kitap" else "-"
                        canvas.drawText(concText, 456f, baseY, tdTextPaint)
                        canvas.drawText(
                            truncateTextToWidth(ReadingPaceAnalysisHelper.studentStatusLabel(rep), peakPaint, rightX - 504f),
                            504f,
                            baseY,
                            peakPaint
                        )
                        canvas.drawLine(leftX, y + block.height, rightX, y + block.height, rowDividerPaint)
                    }

                    PacePdfBlock.DetailSectionIntro -> {
                        canvas.drawText(
                            "KİŞİ BAZLI ÇAKIŞMALI TARİH ARALIKLARI VE GÜNLÜK OKUMA HIZI DÖKÜMÜ",
                            leftX,
                            y + 18f,
                            sectionTitlePaint
                        )
                        canvas.drawLine(leftX, y + 23f, rightX, y + 23f, kpiBorderPaint)
                    }

                    is PacePdfBlock.StudentDetailHeader -> {
                        val rep = block.report
                        val hasNoteLine = !block.isContinuation && (rep.flagReasons.isNotEmpty() || rep.approvalNote != null)
                        val bannerH = if (hasNoteLine) 38f else 24f
                        val rect = RectF(leftX, y, rightX, y + bannerH)
                        val bannerBg = when {
                            rep.isFullyTeacherApproved -> approvedBgPaint
                            rep.overallRisk == ReadingPaceAnalysisHelper.PaceAnomalyLevel.SUSPICIOUS -> suspiciousBgPaint
                            rep.overallRisk == ReadingPaceAnalysisHelper.PaceAnomalyLevel.ELEVATED -> elevatedBgPaint
                            else -> studentBannerBgPaint
                        }
                        canvas.drawRoundRect(rect, 4f, 4f, bannerBg)
                        canvas.drawRoundRect(rect, 4f, 4f, studentBannerBorderPaint)

                        val contSuffix = if (block.isContinuation) " (Devamı)" else ""
                        val titleStr = "#${rep.student.studentNumber} ${rep.student.fullName}$contSuffix"
                        canvas.drawText(truncateTextToWidth(titleStr, studentTitlePaint, 220f), leftX + 7f, y + 15f, studentTitlePaint)

                        val metricsStr = "${rep.totalBooks} kitap • ${rep.totalPages} sf • ${rep.activeDaysCount} gün • Ort: ${ReadingPaceAnalysisHelper.formatPages(rep.averageDailyPages)} sf/g • Pik: ${ReadingPaceAnalysisHelper.formatPages(rep.peakDailyPages)} sf"
                        canvas.drawText(truncateTextToWidth(metricsStr, studentMetaPaint, 222f), 262f, y + 15f, studentMetaPaint)

                        val riskStr = ReadingPaceAnalysisHelper.studentStatusLabel(rep).uppercase(Locale("tr"))
                        val rPaint = statusPaintFor(rep.overallRisk, rep.isFullyTeacherApproved)
                        val rW = rPaint.measureText(riskStr)
                        canvas.drawText(riskStr, rightX - 7f - rW, y + 15f, rPaint)

                        if (hasNoteLine) {
                            if (rep.flagReasons.isNotEmpty()) {
                                val warnText = "⚠ İnceleme Notu: ${rep.flagReasons.joinToString(" • ")}"
                                canvas.drawText(truncateTextToWidth(warnText, flagReasonPaint, usableWidth - 14f), leftX + 7f, y + 30f, flagReasonPaint)
                            } else if (rep.approvalNote != null) {
                                val okText = "✓ Açıklama: ${rep.approvalNote}"
                                canvas.drawText(truncateTextToWidth(okText, approvedNotePaint, usableWidth - 14f), leftX + 7f, y + 30f, approvedNotePaint)
                            }
                        }

                        // Alt tablo başlık şeridi
                        val subTop = y + bannerH + 2f
                        canvas.drawRect(leftX, subTop, rightX, subTop + 18f, subThBgPaint)
                        canvas.drawText("Tarih Aralığı", 42f, subTop + 12.5f, thTextPaint)
                        canvas.drawText("Gün", 140f, subTop + 12.5f, thTextPaint)
                        canvas.drawText("Günlük Hız", 174f, subTop + 12.5f, thTextPaint)
                        canvas.drawText("Bu Aralıkta Okunan Kitaplar ve Günlük Sayfa Payları", 242f, subTop + 12.5f, thTextPaint)
                        canvas.drawText("Durum", 504f, subTop + 12.5f, thTextPaint)
                    }

                    is PacePdfBlock.StudentIntervalRow -> {
                        val iv = block.interval
                        val bg = when {
                            iv.isTeacherApproved -> approvedBgPaint
                            iv.anomalyLevel == ReadingPaceAnalysisHelper.PaceAnomalyLevel.SUSPICIOUS -> suspiciousBgPaint
                            iv.anomalyLevel == ReadingPaceAnalysisHelper.PaceAnomalyLevel.ELEVATED -> elevatedBgPaint
                            block.zebra -> zebraPaint
                            else -> null
                        }
                        bg?.let { canvas.drawRect(leftX, y, rightX, y + block.height, it) }

                        val baseY = y + 13.5f
                        canvas.drawText(truncateTextToWidth(iv.rangeLabel, tdBoldPaint, 94f), 42f, baseY, tdBoldPaint)
                        canvas.drawText("${iv.dayCount} g", 142f, baseY, tdTextPaint)

                        val pacePaint = statusPaintFor(iv.anomalyLevel, iv.isTeacherApproved)
                        val paceStr = "${ReadingPaceAnalysisHelper.formatPages(iv.dailyPages)} sf/g"
                        canvas.drawText(paceStr, 174f, baseY, pacePaint)

                        val booksBreakdown = iv.books.joinToString(" + ") { share ->
                            "${share.bookName} (${ReadingPaceAnalysisHelper.formatPages(share.dailyPages)})"
                        }
                        val overlapPrefix = if (iv.isOverlapping) "[${iv.concurrentBooksCount} ktp] " else ""
                        val approvalPrefix = if (iv.isTeacherApproved) "(${ReadingPaceAnalysisHelper.TEACHER_APPROVED_NOTE}) " else ""
                        canvas.drawText(
                            truncateTextToWidth("$approvalPrefix$overlapPrefix$booksBreakdown", tdTextPaint, 256f),
                            242f,
                            baseY,
                            tdTextPaint
                        )
                        canvas.drawText(
                            truncateTextToWidth(ReadingPaceAnalysisHelper.intervalStatusLabel(iv), pacePaint, rightX - 504f),
                            504f,
                            baseY,
                            pacePaint
                        )
                        canvas.drawLine(leftX, y + block.height, rightX, y + block.height, rowDividerPaint)
                    }

                    PacePdfBlock.StudentBlockSpacer -> Unit
                }
                y += block.height
            }

            if (visibleReports.isEmpty()) {
                canvas.drawText(
                    if (onlyFlaggedStudents) "Seçilen eşik değerine göre şüpheli veya dikkat gerektiren okuma kaydı bulunmamaktadır."
                    else "Sınıfta analiz edilecek okuma kaydı bulunmamaktadır.",
                    leftX,
                    y + 18f,
                    tdMutedPaint
                )
            }

            drawFooter(canvas, pageNum, totalPagesCount)
            pdf.finishPage(page)
        }

        FileOutputStream(file).use { pdf.writeTo(it) }
        pdf.close()
        return getFileUri(context, file)
    }
}
