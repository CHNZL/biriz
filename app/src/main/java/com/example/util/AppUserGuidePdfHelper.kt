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
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/**
 * [AppUserGuideContent] kaynağından çok sayfalı, A4 boyutunda, temiz tipografiye sahip
 * "BİRİZ — Tanıtım ve Kullanım Kılavuzu" PDF belgesi üretir.
 *
 * Google Play uyumludur: Geniş depolama izni gerektirmez.
 * - Android 10+ (API 29+): MediaStore.Downloads üzerinden doğrudan İndirilenler klasörüne kaydeder.
 * - Android 7-9 (API 24-28): Uygulama cache klasörüne üretip FileProvider ile paylaşma/kaydetme ekranı açar.
 */
object AppUserGuidePdfHelper {

    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN_X = 36f
    private const val CONTENT_W = PAGE_W - (MARGIN_X * 2)
    private const val FOOTER_SAFE_Y = PAGE_H - 42f

    private const val COLOR_NAVY = 0xFF13294B.toInt()
    private const val COLOR_NAVY_LIGHT = 0xFF1E3A63.toInt()
    private const val COLOR_TURQUOISE = 0xFF0EA5E9.toInt()
    private const val COLOR_AMBER = 0xFFF59E0B.toInt()
    private const val COLOR_TEXT_PRIMARY = 0xFF0F172A.toInt()
    private const val COLOR_TEXT_SECONDARY = 0xFF334155.toInt()
    private const val COLOR_TEXT_MUTED = 0xFF64748B.toInt()
    private const val COLOR_BORDER = 0xFFCBD5E1.toInt()
    private const val COLOR_SOFT_BG = 0xFFF8FAFC.toInt()
    private const val COLOR_TIP_BG = 0xFFFFFBEB.toInt()
    private const val COLOR_TIP_BORDER = 0xFFFCD34D.toInt()
    private const val COLOR_TIP_TEXT = 0xFF92400E.toInt()

    data class PdfExportResult(
        val uri: Uri,
        val fileName: String,
        val savedToDownloads: Boolean
    )

    private fun buildFileName(): String {
        val safeVersion = AppUserGuideContent.appVersionLabel.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return "BIRIZ_Tanitim_ve_Kullanim_Kilavuzu_${safeVersion}.pdf"
    }

    /**
     * Kılavuz PDF'ini doğrudan cihazın İndirilenler (Downloads) klasörüne indirir (API 29+).
     * Eski sürümlerde FileProvider URI döner ve paylaş/kaydet akışına hazırdır.
     */
    fun downloadGuidePdf(context: Context): PdfExportResult {
        val fileName = buildFileName()
        val pdfDocument = renderGuidePdfDocument(context)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/BIRIZ")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
                val uri = resolver.insert(collection, values)
                if (uri != null) {
                    try {
                        resolver.openOutputStream(uri)?.use { out ->
                            writeDocument(pdfDocument, out)
                        } ?: throw IllegalStateException("Dosya akışı açılamadı")
                        values.clear()
                        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                        resolver.update(uri, values, null, null)
                        return PdfExportResult(uri = uri, fileName = fileName, savedToDownloads = true)
                    } catch (e: Exception) {
                        runCatching { resolver.delete(uri, null, null) }
                        throw e
                    }
                }
            }

            // Yedek / API 24-28 yolu: cacheDir + FileProvider
            val outFile = File(context.cacheDir, fileName)
            FileOutputStream(outFile).use { out ->
                writeDocument(pdfDocument, out)
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            return PdfExportResult(uri = uri, fileName = fileName, savedToDownloads = false)
        } finally {
            pdfDocument.close()
        }
    }

    /**
     * Paylaşma / PDF görüntüleyici ile açmak için cacheDir üzerinde PDF üretir.
     */
    fun generateShareableGuidePdf(context: Context): Pair<Uri, String> {
        val fileName = buildFileName()
        val outFile = File(context.cacheDir, fileName)
        val pdfDocument = renderGuidePdfDocument(context)
        try {
            FileOutputStream(outFile).use { out ->
                writeDocument(pdfDocument, out)
            }
        } finally {
            pdfDocument.close()
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        return uri to fileName
    }

    fun openPdfUri(context: Context, uri: Uri): Boolean {
        return try {
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/pdf")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(viewIntent)
            true
        } catch (_: Exception) {
            sharePdfUri(context, uri)
            false
        }
    }

    fun sharePdfUri(context: Context, uri: Uri) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "BİRİZ — Tanıtım ve Kullanım Kılavuzu")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "BİRİZ Kılavuzunu Paylaş / Kaydet").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun writeDocument(pdfDocument: PdfDocument, out: OutputStream) {
        pdfDocument.writeTo(out)
        out.flush()
    }

    private fun renderGuidePdfDocument(context: Context): PdfDocument {
        val pdf = PdfDocument()
        val writer = GuidePdfWriter(pdf, context)
        writer.startCoverPage()

        // 1. Hoş Geldiniz & Genel Tanıtım Kartı
        writer.drawIntroBox()

        // 2. Son Güncellemeler / Yenilikler Kutusu
        writer.drawUpdatesBox()

        // 3. İçindekiler (Hızlı Bakış)
        writer.drawTableOfContentsBox()

        // 4. Tüm Bölümler
        AppUserGuideContent.sections.forEach { section ->
            writer.drawSection(section)
        }

        writer.finishCurrentPage()
        return pdf
    }

    private class GuidePdfWriter(
        private val pdf: PdfDocument,
        private val context: Context
    ) {
        private var currentPage: PdfDocument.Page? = null
        private lateinit var canvas: Canvas
        private var pageNumber = 0
        private var y = 36f

        private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        private val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE0F2FE.toInt()
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        private val sectionTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        private val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_PRIMARY
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_SECONDARY
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        private val summaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
        }

        private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 8.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        private val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TEXT_MUTED
            textSize = 8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        private val tipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_TIP_TEXT
            textSize = 9f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

        fun startCoverPage() {
            pageNumber++
            val info = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create()
            currentPage = pdf.startPage(info)
            canvas = currentPage!!.canvas

            // Üst Lacivert Kapak Bannerı
            val headerRect = RectF(0f, 0f, PAGE_W.toFloat(), 126f)
            val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_NAVY }
            canvas.drawRect(headerRect, headerBg)

            // Alt İnce Turkuaz-Kehribar Şerit
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_TURQUOISE }
            canvas.drawRect(0f, 122f, PAGE_W * 0.65f, 126f, accentPaint)
            accentPaint.color = COLOR_AMBER
            canvas.drawRect(PAGE_W * 0.65f, 122f, PAGE_W.toFloat(), 126f, accentPaint)

            // Logo Çizimi (Varsa)
            var textStartX = MARGIN_X
            val emblem = loadEmblemBitmap(56)
            if (emblem != null) {
                val circleBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
                canvas.drawCircle(MARGIN_X + 30f, 60f, 30f, circleBg)
                canvas.drawBitmap(emblem, MARGIN_X + 2f, 32f, null)
                emblem.recycle()
                textStartX = MARGIN_X + 74f
            }

            // Marka ve Başlık
            canvas.drawText(
                "${AppUserGuideContent.BRAND_TITLE} — ${AppUserGuideContent.GUIDE_TITLE}",
                textStartX,
                50f,
                titlePaint
            )
            canvas.drawText(
                AppUserGuideContent.GUIDE_SUBTITLE,
                textStartX,
                69f,
                subtitlePaint
            )

            // Tarih ve Sürüm Rozetleri (İlk Sayfada Belirgin)
            val pillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_NAVY_LIGHT }
            val pillStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_TURQUOISE
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            val metaText = "Güncelleme Tarihi: ${AppUserGuideContent.LAST_UPDATED_DATE}   •   Sürüm: ${AppUserGuideContent.appVersionLabel}"
            val metaWidth = badgePaint.measureText(metaText) + 22f
            val pillRect = RectF(textStartX, 82f, (textStartX + metaWidth).coerceAtMost(PAGE_W - MARGIN_X), 104f)
            canvas.drawRoundRect(pillRect, 11f, 11f, pillBg)
            canvas.drawRoundRect(pillRect, 11f, 11f, pillStroke)
            canvas.drawText(metaText, pillRect.left + 11f, pillRect.top + 14.5f, badgePaint)

            y = 144f
        }

        private fun startContinuationPage(sectionHint: String? = null) {
            finishCurrentPage()
            pageNumber++
            val info = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNumber).create()
            currentPage = pdf.startPage(info)
            canvas = currentPage!!.canvas

            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_NAVY }
            canvas.drawRect(0f, 0f, PAGE_W.toFloat(), 34f, barPaint)
            val barAccent = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_TURQUOISE }
            canvas.drawRect(0f, 32f, PAGE_W.toFloat(), 34f, barAccent)

            val leftLabel = "${AppUserGuideContent.BRAND_TITLE} • ${AppUserGuideContent.GUIDE_TITLE}"
            canvas.drawText(leftLabel, MARGIN_X, 21f, badgePaint)

            val rightLabel = sectionHint ?: "Güncelleme: ${AppUserGuideContent.LAST_UPDATED_DATE}"
            val rightW = badgePaint.measureText(rightLabel)
            canvas.drawText(rightLabel, PAGE_W - MARGIN_X - rightW, 21f, badgePaint)

            y = 50f
        }

        private fun ensureSpace(neededHeight: Float, sectionHint: String? = null) {
            if (y + neededHeight > FOOTER_SAFE_Y) {
                startContinuationPage(sectionHint)
            }
        }

        fun finishCurrentPage() {
            val page = currentPage ?: return
            val divider = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BORDER
                strokeWidth = 0.7f
            }
            canvas.drawLine(MARGIN_X, PAGE_H - 30f, PAGE_W - MARGIN_X, PAGE_H - 30f, divider)

            val leftFooter = "BİRİZ Tanıtım ve Kullanım Kılavuzu • Son Güncelleme: ${AppUserGuideContent.LAST_UPDATED_DATE} (${AppUserGuideContent.appVersionLabel})"
            canvas.drawText(leftFooter, MARGIN_X, PAGE_H - 16f, footerPaint)

            val pageLabel = "Sayfa $pageNumber"
            val pageLabelW = footerPaint.measureText(pageLabel)
            canvas.drawText(pageLabel, PAGE_W - MARGIN_X - pageLabelW, PAGE_H - 16f, footerPaint)

            pdf.finishPage(page)
            currentPage = null
        }

        fun drawIntroBox() {
            val lines = wrapText(AppUserGuideContent.WELCOME_INTRO, bodyPaint, CONTENT_W - 24f)
            val boxH = 28f + (lines.size * 13.5f) + 12f
            ensureSpace(boxH)

            val rect = RectF(MARGIN_X, y, PAGE_W - MARGIN_X, y + boxH)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SOFT_BG }
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = 0.9f
            }
            canvas.drawRoundRect(rect, 10f, 10f, fill)
            canvas.drawRoundRect(rect, 10f, 10f, stroke)

            // Sol dikey vurgu çizgisi
            val bar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_TURQUOISE }
            canvas.drawRoundRect(RectF(rect.left, rect.top, rect.left + 4f, rect.bottom), 2f, 2f, bar)

            var curY = y + 19f
            canvas.drawText("BİRİZ Nedir?", MARGIN_X + 14f, curY, headingPaint)
            curY += 15f
            lines.forEach { line ->
                canvas.drawText(line, MARGIN_X + 14f, curY, bodyPaint)
                curY += 13.5f
            }
            y += boxH + 12f
        }

        fun drawUpdatesBox() {
            val wrappedBullets = AppUserGuideContent.LATEST_HIGHLIGHTS.map {
                wrapText(it, bodyPaint, CONTENT_W - 34f)
            }
            val totalLines = wrappedBullets.sumOf { it.size }
            val boxH = 28f + (totalLines * 13f) + (wrappedBullets.size * 3f) + 10f
            ensureSpace(boxH)

            val rect = RectF(MARGIN_X, y, PAGE_W - MARGIN_X, y + boxH)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF0F9FF.toInt() }
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFFBAE6FD.toInt()
                style = Paint.Style.STROKE
                strokeWidth = 0.9f
            }
            canvas.drawRoundRect(rect, 10f, 10f, fill)
            canvas.drawRoundRect(rect, 10f, 10f, stroke)

            var curY = y + 19f
            val updateTitlePaint = Paint(headingPaint).apply { color = 0xFF0369A1.toInt() }
            canvas.drawText(
                "Kılavuzdaki Son Güncellemeler (${AppUserGuideContent.LAST_UPDATED_DATE})",
                MARGIN_X + 12f,
                curY,
                updateTitlePaint
            )
            curY += 15f

            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_TURQUOISE }
            wrappedBullets.forEach { bulletLines ->
                canvas.drawCircle(MARGIN_X + 16f, curY - 3.2f, 2.3f, dotPaint)
                bulletLines.forEach { line ->
                    canvas.drawText(line, MARGIN_X + 24f, curY, bodyPaint)
                    curY += 13f
                }
                curY += 3f
            }
            y += boxH + 12f
        }

        fun drawTableOfContentsBox() {
            val sections = AppUserGuideContent.sections
            val rows = (sections.size + 1) / 2
            val boxH = 28f + (rows * 16f) + 10f
            ensureSpace(boxH)

            val rect = RectF(MARGIN_X, y, PAGE_W - MARGIN_X, y + boxH)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = 0.9f
            }
            canvas.drawRoundRect(rect, 10f, 10f, fill)
            canvas.drawRoundRect(rect, 10f, 10f, stroke)

            canvas.drawText("Kılavuz İçeriği (${sections.size} Bölüm)", MARGIN_X + 12f, y + 19f, headingPaint)

            val colWidth = (CONTENT_W - 24f) / 2f
            val baseY = y + 36f
            sections.forEachIndexed { idx, sec ->
                val col = idx % 2
                val row = idx / 2
                val itemX = MARGIN_X + 12f + (col * colWidth)
                val itemY = baseY + (row * 16f)
                val label = "${sec.order}. ${sec.title}"
                val clipped = clipText(label, bodyPaint, colWidth - 10f)
                canvas.drawText(clipped, itemX, itemY, bodyPaint)
            }
            y += boxH + 16f
        }

        fun drawSection(section: AppUserGuideContent.GuideSection) {
            val accentInt = section.accentColorHex.toInt()
            val summaryLines = wrapText(section.summary, summaryPaint, CONTENT_W - 16f)

            // Bölüm başlığı + özet + en az ilk maddenin başlığı aynı sayfada kalsın
            val firstItemEst = section.items.firstOrNull()?.let { item ->
                16f + (wrapText(item.description, bodyPaint, CONTENT_W - 28f).size * 13f)
            } ?: 24f
            val headerBlockH = 30f + (summaryLines.size * 13f) + 10f + firstItemEst
            ensureSpace(headerBlockH.coerceAtMost(210f), sectionHint = "${section.order}. ${section.shortLabel}")

            // Bölüm Başlık Şeridi
            val headerRect = RectF(MARGIN_X, y, PAGE_W - MARGIN_X, y + 26f)
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentInt }
            canvas.drawRoundRect(headerRect, 8f, 8f, headerPaint)

            val headerTitle = "${section.order}. ${section.title}"
            canvas.drawText(
                clipText(headerTitle, sectionTitlePaint, CONTENT_W - 105f),
                MARGIN_X + 12f,
                y + 17f,
                sectionTitlePaint
            )

            // Sağda Hedef Kitle Rozeti
            val audienceText = section.audienceBadge
            val audienceW = badgePaint.measureText(audienceText) + 14f
            val badgeRect = RectF(
                PAGE_W - MARGIN_X - audienceW - 8f,
                y + 5f,
                PAGE_W - MARGIN_X - 8f,
                y + 21f
            )
            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x38000000 }
            canvas.drawRoundRect(badgeRect, 8f, 8f, badgeBg)
            canvas.drawText(audienceText, badgeRect.left + 7f, badgeRect.top + 11.2f, badgePaint)

            y += 34f

            // Özet
            summaryLines.forEach { line ->
                ensureSpace(15f, sectionHint = "${section.order}. ${section.shortLabel}")
                canvas.drawText(line, MARGIN_X + 4f, y, summaryPaint)
                y += 13f
            }
            y += 5f

            // Maddeler
            val bulletDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentInt }
            section.items.forEach { item ->
                val descLines = wrapText(item.description, bodyPaint, CONTENT_W - 24f)
                val itemHeight = 15f + (descLines.size * 13f) + 7f
                ensureSpace(itemHeight, sectionHint = "${section.order}. ${section.shortLabel}")

                canvas.drawCircle(MARGIN_X + 8f, y - 3.3f, 2.8f, bulletDotPaint)
                canvas.drawText(
                    clipText(item.heading, headingPaint, CONTENT_W - 22f),
                    MARGIN_X + 18f,
                    y,
                    headingPaint
                )
                y += 14f

                descLines.forEach { line ->
                    canvas.drawText(line, MARGIN_X + 18f, y, bodyPaint)
                    y += 13f
                }
                y += 6f
            }

            // İpuçları Kutusu
            section.tips.forEach { tip ->
                val tipLines = wrapText("İpucu: $tip", tipPaint, CONTENT_W - 24f)
                val tipH = (tipLines.size * 12.5f) + 14f
                ensureSpace(tipH + 6f, sectionHint = "${section.order}. ${section.shortLabel}")

                val tipRect = RectF(MARGIN_X + 4f, y, PAGE_W - MARGIN_X, y + tipH)
                val tipFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_TIP_BG }
                val tipStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_TIP_BORDER
                    style = Paint.Style.STROKE
                    strokeWidth = 0.8f
                }
                canvas.drawRoundRect(tipRect, 7f, 7f, tipFill)
                canvas.drawRoundRect(tipRect, 7f, 7f, tipStroke)

                var tipY = y + 14.5f
                tipLines.forEach { line ->
                    canvas.drawText(line, tipRect.left + 10f, tipY, tipPaint)
                    tipY += 12.5f
                }
                y += tipH + 8f
            }

            y += 8f
        }

        private fun loadEmblemBitmap(sizePx: Int): Bitmap? {
            return try {
                val drawable = ContextCompat.getDrawable(context, R.drawable.ic_biriz_emblem) ?: return null
                val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                val c = Canvas(bitmap)
                drawable.setBounds(0, 0, sizePx, sizePx)
                drawable.draw(c)
                bitmap
            } catch (_: Exception) {
                null
            }
        }

        private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
            val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (words.isEmpty()) return emptyList()
            val lines = mutableListOf<String>()
            var current = StringBuilder()

            for (word in words) {
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    current = StringBuilder(candidate)
                } else {
                    if (current.isNotEmpty()) {
                        lines.add(current.toString())
                        current = StringBuilder(word)
                    } else {
                        // Tek kelime satırdan uzunsa böl
                        var rem = word
                        while (rem.isNotEmpty()) {
                            val count = paint.breakText(rem, true, maxWidth, null).coerceAtLeast(1)
                            lines.add(rem.substring(0, count))
                            rem = rem.substring(count)
                        }
                        current = StringBuilder()
                    }
                }
            }
            if (current.isNotEmpty()) {
                lines.add(current.toString())
            }
            return lines
        }

        private fun clipText(text: String, paint: Paint, maxWidth: Float): String {
            if (paint.measureText(text) <= maxWidth) return text
            val ellipsis = "…"
            val count = paint.breakText(text, true, (maxWidth - paint.measureText(ellipsis)).coerceAtLeast(10f), null)
            return text.take(count.coerceAtLeast(1)) + ellipsis
        }
    }
}
