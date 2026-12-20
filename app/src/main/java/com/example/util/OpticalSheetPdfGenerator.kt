package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.model.ClassRoom
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalFormPrintMode
import com.example.data.model.Student
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.Locale

/**
 * Klasik Türk Optik Cevap Formu (bordo-kırmızı optik mürekkep, 4 konsantrik köşe hizalama işareti,
 * zamanlama çizgileri ve tanımlayıcı QR kodlu) vektörel A4 PDF üreticisi ve canlı önizleme motoru.
 *
 * Google Play uyumludur: Geniş depolama izni gerektirmez (API 29+ MediaStore.Downloads,
 * API 24-28 FileProvider paylaşım akışı).
 */
object OpticalSheetPdfGenerator {

    // Klasik optik form renk paleti (kırmızı kanal reddi için ideal bordo-kırmızı mürekkep!)
    private const val INK_CRIMSON = 0xFFB81D4D.toInt()
    private const val INK_CRIMSON_DARK = 0xFF881337.toInt()
    private const val BG_BLUSH_ROW = 0xFFFDF2F6.toInt()
    private const val BG_HEADER_TINT = 0xFFFCE7F0.toInt()
    private const val INK_BORDER_SOFT = 0xFFE5A4BC.toInt()
    private const val INK_BLACK = 0xFF111827.toInt()
    private const val INK_PENCIL_PREFILL = 0xFF1F2937.toInt()
    private const val INK_MUTED = 0xFF6B7280.toInt()

    data class PdfExportResult(
        val uri: Uri,
        val fileName: String,
        val pageCount: Int,
        val savedToDownloads: Boolean
    )

    /**
     * Uygulama içi canlı form önizlemesi için tam çözünürlüklü Bitmap üretir.
     */
    fun renderPreviewBitmap(
        exam: OpticalExamDefinition,
        classRoom: ClassRoom,
        sampleStudent: Student?,
        printMode: OpticalFormPrintMode,
        widthPx: Int = 900
    ): Bitmap {
        val scale = widthPx / OpticalSheetGeometry.PAGE_W
        val heightPx = (OpticalSheetGeometry.PAGE_H * scale).toInt().coerceAtLeast(100)
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.scale(scale, scale)
        val layout = OpticalSheetGeometry.computeLayout(exam)
        val studentForPage = if (printMode == OpticalFormPrintMode.BLANK) null else sampleStudent
        drawOpticalPageOnCanvas(
            canvas = canvas,
            layout = layout,
            classRoom = classRoom,
            student = studentForPage,
            printMode = printMode,
            pageNumber = 1,
            totalPages = 1
        )
        return bmp
    }

    /**
     * Optik form PDF belgesini İndirilenler/BIRIZ klasörüne kaydeder veya FileProvider ile paylaşır.
     */
    fun exportOpticalSheetsPdf(
        context: Context,
        exam: OpticalExamDefinition,
        classRoom: ClassRoom,
        students: List<Student>,
        printMode: OpticalFormPrintMode,
        forShareOnly: Boolean = false
    ): PdfExportResult {
        val layout = OpticalSheetGeometry.computeLayout(exam)
        val targetList: List<Student?> = when (printMode) {
            OpticalFormPrintMode.BLANK -> listOf(null)
            OpticalFormPrintMode.PREFILLED_BUBBLED,
            OpticalFormPrintMode.PREFILLED_TEXT_ONLY -> {
                if (students.isEmpty()) listOf(null) else students
            }
        }
        val pdf = PdfDocument()
        try {
            targetList.forEachIndexed { idx, st ->
                val pageInfo = PdfDocument.PageInfo.Builder(
                    OpticalSheetGeometry.PAGE_W.toInt(),
                    OpticalSheetGeometry.PAGE_H.toInt(),
                    idx + 1
                ).create()
                val page = pdf.startPage(pageInfo)
                drawOpticalPageOnCanvas(
                    canvas = page.canvas,
                    layout = layout,
                    classRoom = classRoom,
                    student = st,
                    printMode = printMode,
                    pageNumber = idx + 1,
                    totalPages = targetList.size
                )
                pdf.finishPage(page)
            }

            val safeTitle = exam.title
                .replace(Regex("[^A-Za-z0-9ÇĞİÖŞÜçğıöşü _-]"), "")
                .trim()
                .replace(Regex("\\s+"), "_")
                .take(36)
                .ifBlank { "Optik_Form" }
            val modeTag = when (printMode) {
                OpticalFormPrintMode.BLANK -> "Bos"
                OpticalFormPrintMode.PREFILLED_BUBBLED -> "Kodlu_Sinif"
                OpticalFormPrintMode.PREFILLED_TEXT_ONLY -> "Yazili_Sinif"
            }
            val fileName = "BIRIZ_${safeTitle}_${modeTag}.pdf"
            return saveOrCachePdf(context, pdf, fileName, targetList.size, forShareOnly)
        } finally {
            pdf.close()
        }
    }

    fun openSharePdfIntent(context: Context, uri: Uri, chooserTitle: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun openViewPdfIntent(context: Context, uri: Uri) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            openSharePdfIntent(context, uri, "PDF Belgesini Aç / Paylaş")
        }
    }

    internal fun saveOrCachePdf(
        context: Context,
        pdf: PdfDocument,
        fileName: String,
        pageCount: Int,
        forShareOnly: Boolean
    ): PdfExportResult {
        if (!forShareOnly && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/BIRIZ")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                try {
                    resolver.openOutputStream(uri)?.use { out: OutputStream ->
                        pdf.writeTo(out)
                    } ?: throw IllegalStateException("Dosya akışı açılamadı")
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    return PdfExportResult(uri, fileName, pageCount, savedToDownloads = true)
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
            }
        }
        val outFile = File(context.cacheDir, fileName)
        FileOutputStream(outFile).use { out -> pdf.writeTo(out) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        return PdfExportResult(uri, fileName, pageCount, savedToDownloads = false)
    }

    /**
     * Tek bir optik cevap formunu doğrudan Canvas üzerine çizer (PDF ve Önizleme için ortak motor).
     */
    fun drawOpticalPageOnCanvas(
        canvas: Canvas,
        layout: OpticalSheetGeometry.OpticalSheetLayout,
        classRoom: ClassRoom,
        student: Student?,
        printMode: OpticalFormPrintMode,
        pageNumber: Int,
        totalPages: Int
    ) {
        val exam = layout.exam
        val prefillBubbles = student != null && printMode == OpticalFormPrintMode.PREFILLED_BUBBLED
        val prefillText = student != null && printMode != OpticalFormPrintMode.BLANK

        // Saf beyaz sayfa zemini
        canvas.drawColor(Color.WHITE)

        val crimsonFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_CRIMSON
            style = Paint.Style.FILL
        }
        val crimsonStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_CRIMSON
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
        }
        val softStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_BORDER_SOFT
            style = Paint.Style.STROKE
            strokeWidth = 0.55f
        }
        val blushFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = BG_BLUSH_ROW
            style = Paint.Style.FILL
        }
        val blackFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_BLACK
            style = Paint.Style.FILL
        }
        val whiteFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val prefillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_PENCIL_PREFILL
            style = Paint.Style.FILL
        }

        // 1. 4 KÖŞE KONSANTRİK HİZALAMA İŞARETLERİ (FIDUCIAL MARKERS)
        layout.fiducials.forEach { (fx, fy) ->
            val o = OpticalSheetGeometry.FIDUCIAL_OUTER_HALF
            val m = OpticalSheetGeometry.FIDUCIAL_MID_HALF
            val inn = OpticalSheetGeometry.FIDUCIAL_INNER_HALF
            canvas.drawRect(fx - o, fy - o, fx + o, fy + o, blackFill)
            canvas.drawRect(fx - m, fy - m, fx + m, fy + m, whiteFill)
            canvas.drawRect(fx - inn, fy - inn, fx + inn, fy + inn, blackFill)
        }

        // 2. ÜST BAŞLIK + SINIF ROZETİ + KAREKOD (QR)
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_CRIMSON_DARK
            textSize = 14.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_CRIMSON
            textSize = 7.6f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_MUTED
            textSize = 6.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        val badgeRect = RectF(428f, 27f, 501f, 71f)
        val titleMaxW = badgeRect.left - OpticalSheetGeometry.CONTENT_LEFT - 8f
        val displayTitle = ellipsizeText(exam.title.uppercase(Locale("tr", "TR")), titlePaint, titleMaxW)
        canvas.drawText(displayTitle, OpticalSheetGeometry.CONTENT_LEFT, 41f, titlePaint)

        val displaySub = ellipsizeText(exam.effectiveSubjectsSubtitle, subPaint, titleMaxW)
        canvas.drawText(displaySub, OpticalSheetGeometry.CONTENT_LEFT, 54f, subPaint)

        val schoolMeta = buildString {
            if (classRoom.schoolName.isNotBlank()) append(classRoom.schoolName.uppercase(Locale("tr", "TR")))
            if (exam.examDateYmd.isNotBlank()) {
                if (isNotEmpty()) append("  •  ")
                append(OpticalExamAnalyticsEngine.formatYmdTr(exam.examDateYmd))
            }
            if (isEmpty()) append("BİRİZ Optik Sınav Sistemi")
        }
        canvas.drawText(ellipsizeText(schoolMeta, metaPaint, titleMaxW), OpticalSheetGeometry.CONTENT_LEFT, 66f, metaPaint)

        // Alt başlık ayırıcı çizgi
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_CRIMSON
            strokeWidth = 1.6f
        }
        canvas.drawLine(OpticalSheetGeometry.CONTENT_LEFT, 75f, badgeRect.left - 6f, 75f, dividerPaint)

        // Sınıf / Optik Form rozeti
        canvas.drawRoundRect(badgeRect, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BG_HEADER_TINT })
        canvas.drawRoundRect(badgeRect, 4f, 4f, crimsonStroke)
        val badgeTextTop = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_CRIMSON_DARK
            textSize = 9.5f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val badgeTextBottom = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_CRIMSON
            textSize = 7.5f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(exam.gradeBadge.take(12), badgeRect.centerX(), badgeRect.top + 19f, badgeTextTop)
        canvas.drawText("OPTİK FORM", badgeRect.centerX(), badgeRect.top + 33f, badgeTextBottom)

        // Tanımlayıcı QR Kod (Sınav + Öğrenci Kimliği)
        val qrPayload = OpticalSheetGeometry.encodeFormQrPayload(
            examId = exam.id,
            studentId = student?.id.orEmpty(),
            studentNumber = student?.studentNumber.orEmpty()
        )
        drawQrCode(canvas, qrPayload, layout.qrRect)

        // 3. SOL ÜST: ADI SOYADI (20 SÜTUN × 29 TÜRKÇE HARF)
        drawBoxWithCrimsonHeader(
            canvas = canvas,
            rect = layout.nameBoxRect,
            headerBottom = layout.nameHeaderBottom,
            title = "ADI SOYADI (ARADA BİR BOŞLUK BIRAKARAK KODLAYINIZ)",
            crimsonFill = crimsonFill,
            crimsonStroke = crimsonStroke
        )

        val normalizedName = if (student != null && prefillText) {
            OpticalExamAnalyticsEngine.normalizeForTurkishBubbleName(student.fullName, OpticalSheetGeometry.NAME_COLS)
        } else {
            ""
        }

        // Üst harf yazım kutucukları (20 adet)
        val letterBoxW = (layout.nameBoxRect.width - 6f) / OpticalSheetGeometry.NAME_COLS.toFloat()
        val letterTopPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_BLACK
            textSize = 8.0f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        for (c in 0 until OpticalSheetGeometry.NAME_COLS) {
            val x1 = layout.nameBoxRect.left + 3f + c * letterBoxW
            val x2 = x1 + letterBoxW
            canvas.drawRect(x1, layout.nameHeaderBottom, x2, layout.nameLetterBoxesBottom, softStroke)
            if (c < normalizedName.length && normalizedName[c] != ' ') {
                val baseline = (layout.nameHeaderBottom + layout.nameLetterBoxesBottom) * 0.5f + 2.8f
                canvas.drawText(normalizedName[c].toString(), (x1 + x2) * 0.5f, baseline, letterTopPaint)
            }
        }

        // 29 Harf satırı için sol zamanlama çubukları & baloncuklar
        val bubbleTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_CRIMSON
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val firstCol = layout.nameBubblesByCol.firstOrNull().orEmpty()
        firstCol.forEachIndexed { rowIdx, b ->
            // Her 5 satırda ince pembe zemin
            if ((rowIdx / 5) % 2 == 1) {
                val halfH = b.radius * 1.25f
                canvas.drawRect(
                    layout.nameBoxRect.left + 0.8f,
                    b.y - halfH,
                    layout.nameBoxRect.right - 0.8f,
                    b.y + halfH,
                    blushFill
                )
            }
            // Klasik sol zamanlama işareti
            canvas.drawRect(31.5f, b.y - 1.3f, 37.5f, b.y + 1.3f, blackFill)
        }

        layout.nameBubblesByCol.forEachIndexed { colIdx, colBubbles ->
            val targetChar = if (prefillBubbles && colIdx < normalizedName.length) normalizedName[colIdx] else null
            colBubbles.forEach { b ->
                val isFilled = targetChar != null && targetChar != ' ' && b.label == targetChar.toString()
                drawBubble(canvas, b, isFilled, crimsonStroke, prefillPaint, bubbleTextPaint)
            }
        }

        // 4. SAĞ ÜST: ÖĞRENCİ BİLGİLERİ (YAZIYLA DOLDURUNUZ)
        val infoHeaderBottom = layout.studentInfoRect.top + 16f
        drawBoxWithCrimsonHeader(
            canvas = canvas,
            rect = layout.studentInfoRect,
            headerBottom = infoHeaderBottom,
            title = "ÖĞRENCİ BİLGİLERİ (YAZIYLA DOLDURUNUZ)",
            crimsonFill = crimsonFill,
            crimsonStroke = crimsonStroke
        )
        val infoRows = listOf(
            "OKUL ADI" to if (prefillText) classRoom.schoolName else "",
            "ADI SOYADI" to if (prefillText) student?.fullName.orEmpty() else "",
            "SINIFI / ŞUBESİ" to "${classRoom.gradeLevel} / ${if (prefillText) classRoom.section else classRoom.section}",
            "OKUL NO" to if (prefillText) student?.studentNumber.orEmpty() else "",
            "TARİH" to OpticalExamAnalyticsEngine.formatYmdTr(exam.examDateYmd),
            "İMZA" to ""
        )
        val infoRowH = (layout.studentInfoRect.bottom - infoHeaderBottom) / infoRows.size.toFloat()
        val infoLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_CRIMSON_DARK
            textSize = 6.3f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val infoValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_BLACK
            textSize = 7.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        infoRows.forEachIndexed { idx, (lbl, value) ->
            val top = infoHeaderBottom + idx * infoRowH
            val bottom = top + infoRowH
            if (idx > 0) {
                canvas.drawLine(layout.studentInfoRect.left, top, layout.studentInfoRect.right, top, softStroke)
            }
            val splitX = layout.studentInfoRect.left + 64f
            canvas.drawLine(splitX, top, splitX, bottom, softStroke)
            val baseline = (top + bottom) * 0.5f + 2.4f
            canvas.drawText(lbl, layout.studentInfoRect.left + 4f, baseline, infoLabelPaint)
            if (value.isNotBlank()) {
                val maxValW = layout.studentInfoRect.right - splitX - 6f
                val rowPaint = Paint(infoValuePaint)
                while (rowPaint.measureText(value) > maxValW && rowPaint.textSize > 5.0f) {
                    rowPaint.textSize -= 0.35f
                }
                val fittedBaseline = (top + bottom) * 0.5f + rowPaint.textSize * 0.34f
                canvas.drawText(ellipsizeText(value, rowPaint, maxValW), splitX + 4f, fittedBaseline, rowPaint)
            }
        }

        // 5. OKUL NO (4 HANE × 0..9)
        drawBoxWithCrimsonHeader(
            canvas = canvas,
            rect = layout.okulNoRect,
            headerBottom = layout.okulNoHeaderBottom,
            title = "OKUL NO",
            crimsonFill = crimsonFill,
            crimsonStroke = crimsonStroke
        )
        val digitsPadded = if (prefillBubbles) {
            val digitsOnly = student?.studentNumber.orEmpty().filter { it.isDigit() }
            if (digitsOnly.isNotEmpty()) digitsOnly.takeLast(OpticalSheetGeometry.OKUL_NO_DIGITS).padStart(OpticalSheetGeometry.OKUL_NO_DIGITS, '0')
            else ""
        } else {
            ""
        }
        layout.okulNoBubblesByDigit.forEachIndexed { dIdx, col ->
            val expectedDigit = digitsPadded.getOrNull(dIdx)?.toString()
            col.forEach { b ->
                val isFilled = prefillBubbles && expectedDigit != null && b.label == expectedDigit
                drawBubble(canvas, b, isFilled, crimsonStroke, prefillPaint, bubbleTextPaint)
            }
        }

        // 6. SINIF / ŞUBE
        drawBoxWithCrimsonHeader(
            canvas = canvas,
            rect = layout.classSectionRect,
            headerBottom = layout.classSectionHeaderBottom,
            title = "SINIF/ŞUBE",
            crimsonFill = crimsonFill,
            crimsonStroke = crimsonStroke
        )
        val subHdrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_CRIMSON_DARK
            textSize = 6.2f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val csMidX = layout.classSectionRect.centerX
        val subHdrBottom = layout.classSectionHeaderBottom + 11f
        canvas.drawLine(layout.classSectionRect.left, subHdrBottom, layout.classSectionRect.right, subHdrBottom, softStroke)
        canvas.drawLine(csMidX, layout.classSectionHeaderBottom, csMidX, layout.classSectionRect.bottom, softStroke)
        canvas.drawText("SNF", (layout.classSectionRect.left + csMidX) * 0.5f, layout.classSectionHeaderBottom + 8.5f, subHdrPaint)
        canvas.drawText("ŞB", (csMidX + layout.classSectionRect.right) * 0.5f, layout.classSectionHeaderBottom + 8.5f, subHdrPaint)

        val gradeStr = classRoom.gradeLevel.toString()
        val sectionStr = classRoom.section.trim().uppercase(Locale("tr", "TR"))
        layout.gradeBubbles.forEach { b ->
            drawBubble(canvas, b, prefillBubbles && b.label == gradeStr, crimsonStroke, prefillPaint, bubbleTextPaint)
        }
        layout.sectionBubbles.forEach { b ->
            drawBubble(canvas, b, prefillBubbles && b.label == sectionStr, crimsonStroke, prefillPaint, bubbleTextPaint)
        }

        // 7. CİNSİYET
        drawBoxWithCrimsonHeader(
            canvas = canvas,
            rect = layout.genderRect,
            headerBottom = layout.genderHeaderBottom,
            title = "CİNSİYET",
            crimsonFill = crimsonFill,
            crimsonStroke = crimsonStroke
        )
        val genderTarget = when {
            !prefillBubbles -> null
            student?.gender?.startsWith("K", ignoreCase = true) == true -> "K"
            student?.gender?.startsWith("E", ignoreCase = true) == true -> "E"
            else -> null
        }
        layout.genderBubbles.forEach { b ->
            drawBubble(canvas, b, genderTarget != null && b.label == genderTarget, crimsonStroke, prefillPaint, bubbleTextPaint)
        }

        // 8. KİTAPÇIK TÜRÜ (Her zaman öğrencinin kodlaması için boş bırakılır!)
        drawBoxWithCrimsonHeader(
            canvas = canvas,
            rect = layout.bookletRect,
            headerBottom = layout.bookletHeaderBottom,
            title = "KİTAPÇIK",
            crimsonFill = crimsonFill,
            crimsonStroke = crimsonStroke
        )
        val bookletLblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_CRIMSON_DARK
            textSize = 8.8f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        layout.bookletBubbles.forEach { b ->
            canvas.drawText(b.label, layout.bookletRect.left + 13f, b.y + 3.2f, bookletLblPaint)
            drawBubble(canvas, b, false, crimsonStroke, prefillPaint, bubbleTextPaint)
        }

        // 9. KODLAMA YÖNERGESİ (DOĞRU: ● YANLIŞ: ⊗ ✓ /)
        canvas.drawRect(
            layout.instructionRect.left,
            layout.instructionRect.top,
            layout.instructionRect.right,
            layout.instructionRect.bottom,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BG_BLUSH_ROW }
        )
        canvas.drawRect(
            layout.instructionRect.left,
            layout.instructionRect.top,
            layout.instructionRect.right,
            layout.instructionRect.bottom,
            crimsonStroke
        )
        val guideTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_CRIMSON_DARK
            textSize = 6.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val guideBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_BLACK
            textSize = 6.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val gx = layout.instructionRect.left + 6f
        val gy = layout.instructionRect.top + 13f
        canvas.drawText("DOĞRU:", gx, gy, guideTitlePaint)
        canvas.drawCircle(gx + 34f, gy - 2.3f, 4.2f, prefillPaint)
        canvas.drawText("YANLIŞ:", gx + 54f, gy, guideTitlePaint)
        // Yanlış örnek 1: çarpı
        val w1x = gx + 88f
        canvas.drawCircle(w1x, gy - 2.3f, 4.2f, crimsonStroke)
        canvas.drawLine(w1x - 2.5f, gy - 4.8f, w1x + 2.5f, gy + 0.2f, prefillPaint.apply { strokeWidth = 1f })
        canvas.drawLine(w1x + 2.5f, gy - 4.8f, w1x - 2.5f, gy + 0.2f, prefillPaint)
        // Yanlış örnek 2: tik
        val w2x = gx + 100f
        canvas.drawCircle(w2x, gy - 2.3f, 4.2f, crimsonStroke)
        canvas.drawLine(w2x - 2.2f, gy - 2.0f, w2x - 0.5f, gy - 0.2f, prefillPaint)
        canvas.drawLine(w2x - 0.5f, gy - 0.2f, w2x + 2.6f, gy - 4.5f, prefillPaint)
        // Yanlış örnek 3: eğik çizgi
        val w3x = gx + 112f
        canvas.drawCircle(w3x, gy - 2.3f, 4.2f, crimsonStroke)
        canvas.drawLine(w3x - 2.2f, gy + 0.2f, w3x + 2.2f, gy - 4.6f, prefillPaint)

        canvas.drawText("• Dairenin içini yumuşak kurşun kalemle tam doldurunuz.", gx, gy + 13f, guideBodyPaint)
        canvas.drawText("• Kitapçık türünü mutlaka kodlayınız; çift işaretleme yapmayınız.", gx, gy + 24f, guideBodyPaint)
        canvas.drawText("• Optik formu katlamayınız ve köşe işaretlerini karalamayınız.", gx, gy + 35f, guideBodyPaint)

        // 10. ALT BÖLÜM: DİNAMİK DERS & CEVAP SÜTUNLARI
        // Önce sol kenar zamanlama çizgileri (ilk sütunun satırlarına hizalı)
        val firstAnsCol = layout.answerColumns.firstOrNull()
        firstAnsCol?.rows?.forEach { r ->
            val cy = (r.rowTop + r.rowBottom) * 0.5f
            canvas.drawRect(31.5f, cy - 1.5f, 37.5f, cy + 1.5f, blackFill)
        }

        val qNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_CRIMSON_DARK
            textSize = if (layout.answerColumns.size >= 5) 7.0f else 8.2f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        layout.answerColumns.forEach { col ->
            drawBoxWithCrimsonHeader(
                canvas = canvas,
                rect = col.rect,
                headerBottom = col.headerBottom,
                title = col.titleText,
                crimsonFill = crimsonFill,
                crimsonStroke = crimsonStroke
            )
            col.rows.forEachIndexed { rIdx, row ->
                // 5'li gruplu klasik optik zemin tonlaması
                if ((rIdx / 5) % 2 == 1) {
                    canvas.drawRect(
                        col.rect.left + 0.6f,
                        row.rowTop,
                        col.rect.right - 0.6f,
                        row.rowBottom,
                        blushFill
                    )
                }
                if (rIdx > 0 && rIdx % 5 == 0) {
                    canvas.drawLine(col.rect.left, row.rowTop, col.rect.right, row.rowTop, softStroke)
                }
                val cy = (row.rowTop + row.rowBottom) * 0.5f
                canvas.drawText(row.questionNumber.toString(), row.numberX, cy + 2.8f, qNumPaint)
                row.bubbles.forEach { b ->
                    drawBubble(canvas, b, false, crimsonStroke, prefillPaint, bubbleTextPaint)
                }
            }
        }

        // 11. ALT BİLGİ (köşe işaretleriyle çakışmaz)
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_MUTED
            textSize = 6.8f
        }
        val footerRightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = INK_MUTED
            textSize = 6.8f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(
            "BİRİZ Optik Sınav Sistemi • Sadece yumuşak uçlu kurşun kalem kullanınız.",
            OpticalSheetGeometry.CONTENT_LEFT,
            814f,
            footerPaint
        )
        canvas.drawText(
            "Sayfa $pageNumber / $totalPages",
            OpticalSheetGeometry.CONTENT_RIGHT,
            814f,
            footerRightPaint
        )
    }

    private fun drawBoxWithCrimsonHeader(
        canvas: Canvas,
        rect: OpticalSheetGeometry.RectBox,
        headerBottom: Float,
        title: String,
        crimsonFill: Paint,
        crimsonStroke: Paint
    ) {
        canvas.drawRect(rect.left, rect.top, rect.right, headerBottom, crimsonFill)
        canvas.drawRect(rect.left, rect.top, rect.right, rect.bottom, crimsonStroke)
        val hdrText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7.4f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val safeTitle = ellipsizeText(title, hdrText, rect.width - 6f)
        val baseline = (rect.top + headerBottom) * 0.5f + 2.7f
        canvas.drawText(safeTitle, rect.centerX, baseline, hdrText)
    }

    private fun drawBubble(
        canvas: Canvas,
        bubble: OpticalSheetGeometry.BubbleSpec,
        filled: Boolean,
        strokePaint: Paint,
        fillPaint: Paint,
        textPaint: Paint
    ) {
        if (filled) {
            canvas.drawCircle(bubble.x, bubble.y, bubble.radius, fillPaint)
        } else {
            canvas.drawCircle(bubble.x, bubble.y, bubble.radius, strokePaint)
            textPaint.textSize = (bubble.radius * 1.18f).coerceIn(4.6f, 7.2f)
            val fm = textPaint.fontMetrics
            val baseline = bubble.y - (fm.ascent + fm.descent) * 0.5f
            canvas.drawText(bubble.label, bubble.x, baseline, textPaint)
        }
    }

    private fun drawQrCode(
        canvas: Canvas,
        payload: String,
        rect: OpticalSheetGeometry.RectBox
    ) {
        try {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 96, 96, hints)
            val w = matrix.width
            val h = matrix.height
            val pixels = IntArray(w * h)
            for (y in 0 until h) {
                for (x in 0 until w) {
                    pixels[y * w + x] = if (matrix.get(x, y)) Color.BLACK else Color.WHITE
                }
            }
            val bmp = Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
            val dst = RectF(rect.left, rect.top, rect.right, rect.bottom)
            canvas.drawRect(dst, Paint().apply { color = Color.WHITE })
            canvas.drawBitmap(bmp, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.drawRect(dst, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = INK_BORDER_SOFT
                style = Paint.Style.STROKE
                strokeWidth = 0.6f
            })
            bmp.recycle()
        } catch (_: Exception) {
            // QR oluşturulamazsa sessizce çerçeve bırak
        }
    }

    private fun ellipsizeText(text: String, paint: Paint, maxWidth: Float): String {
        if (maxWidth <= 0f || paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "…"
    }
}
