package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.data.model.DailyQuestionType
import com.example.data.model.DailyQuizOption
import com.example.data.model.DailyQuizQuestion
import com.example.data.model.StarCategory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Günün Soruları Excel (.xlsx) şablon indirme ve Excel/CSV toplu soru içe aktarma yardımcısı.
 * Mevcut üç soru türünün tamamını destekler:
 * 1) Çoktan Seçmeli (2–4 şık)
 * 2) Doğru / Yanlış
 * 3) Kısa Cevap
 */
object DailyQuizExcelHelper {

    const val XLSX_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    const val TEMPLATE_FILE_NAME = "biriz_gunun_sorulari_sablonu.xlsx"
    private val TR_LOCALE = Locale("tr", "TR")

    data class ExcelTemplateExportResult(
        val uri: Uri,
        val fileName: String,
        val savedToDownloads: Boolean
    )

    data class ParsedExcelQuestionItem(
        val rowNumber: Int,
        val question: DailyQuizQuestion,
        val warningNote: String? = null,
        val topicTag: String = ""
    )

    data class DailyQuizExcelParseResult(
        val items: List<ParsedExcelQuestionItem>,
        val skippedRows: List<String>,
        val sourceFileName: String = ""
    )

    private data class ColumnMap(
        val typeIdx: Int = 0,
        val promptIdx: Int = 1,
        val optAIdx: Int = 2,
        val optBIdx: Int = 3,
        val optCIdx: Int = 4,
        val optDIdx: Int = 5,
        val answerIdx: Int = 6,
        val categoryIdx: Int = 7,
        val starIdx: Int = 8,
        val explanationIdx: Int = 9,
        val topicIdx: Int = -1
    )

    private val TEMPLATE_HEADERS = listOf(
        "Soru Türü",
        "Soru Metni",
        "A Şıkkı",
        "B Şıkkı",
        "C Şıkkı",
        "D Şıkkı",
        "Doğru Cevap",
        "Ders / Kategori",
        "Yıldız",
        "Açıklama"
    )

    /**
     * Şablonda üç soru türünü de örnekleyen gerçekçi ilkokul örnek satırları.
     */
    private val TEMPLATE_SAMPLE_ROWS: List<List<String>> = listOf(
        listOf(
            "Çoktan Seçmeli",
            "Bir haftada kaç gün vardır?",
            "5",
            "6",
            "7",
            "8",
            "C",
            "Hayat Bilgisi",
            "1",
            "Bir hafta Pazartesi'den Pazar'a 7 gündür."
        ),
        listOf(
            "Çoktan Seçmeli",
            "24 + 18 işleminin sonucu kaçtır?",
            "32",
            "42",
            "52",
            "",
            "B",
            "Matematik",
            "2",
            "20 + 10 = 30 ve 4 + 8 = 12; toplam 42 eder."
        ),
        listOf(
            "Doğru / Yanlış",
            "Dünya kendi ekseni etrafında dönerek gece ve gündüzü oluşturur.",
            "",
            "",
            "",
            "",
            "Doğru",
            "Fen Bilimleri",
            "1",
            "Dünya kendi ekseni etrafındaki dönüşünü 24 saatte tamamlar."
        ),
        listOf(
            "Kısa Cevap",
            "Türkiye Cumhuriyeti'nin başkenti neresidir?",
            "",
            "",
            "",
            "",
            "Ankara",
            "Sosyal Bilgiler",
            "2",
            "Ankara, 13 Ekim 1923'te başkent ilan edilmiştir."
        )
    )

    private fun buildGuideRows(): List<List<String>> {
        val academicNames = StarCategory.ALL_CATEGORIES.filter { it.isAcademic }.joinToString(", ") { it.name }
        val valueNames = StarCategory.ALL_CATEGORIES.filterNot { it.isAcademic }.joinToString(", ") { it.name }
        return listOf(
            listOf("BİRİZ — Günün Soruları Excel Şablonu Kullanım Kılavuzu", ""),
            listOf("Sütun", "Nasıl Doldurulur?"),
            listOf("1. Soru Türü", "Şu üç değerden birini yazın: 'Çoktan Seçmeli', 'Doğru / Yanlış' veya 'Kısa Cevap' (kısaltmalar da kabul edilir: ÇS, D/Y, KC)."),
            listOf("2. Soru Metni", "Öğrenciye gösterilecek soru cümlesini yazın (zorunlu alan)."),
            listOf("3–6. A, B, C, D Şıkları", "Yalnızca 'Çoktan Seçmeli' sorular için doldurulur. En az 2 şık (A ve B) gereklidir; 3 şıklı sorularda D şıkkı boş bırakılabilir. Doğru/Yanlış ve Kısa Cevap sorularında boş bırakın."),
            listOf("7. Doğru Cevap", "• Çoktan Seçmeli: A, B, C veya D yazın (ya da doğru şık metnini aynen yazın).\n• Doğru / Yanlış: 'Doğru' veya 'Yanlış' (ya da D / Y) yazın.\n• Kısa Cevap: Beklenen kısa yanıtı yazın. Birden fazla geçerli yazım için virgül kullanabilirsiniz (örn: Ankara, ANKARA)."),
            listOf("8. Ders / Kategori", "İsteğe bağlıdır; boş bırakılırsa paketin varsayılan dersi atanır.\nDersler: $academicNames\nDeğerler: $valueNames"),
            listOf("9. Yıldız", "1 ile 10 arasında sayı yazın (boş bırakılırsa paketin varsayılan yıldız ödülü kullanılır)."),
            listOf("10. Açıklama", "İsteğe bağlıdır. Öğrenci soruyu yanıtladıktan sonra gösterilecek kısa açıklama veya ipucu."),
            listOf("İpucu", "Sorularınızı ilk sekmedeki ('Sorular') 2. satırdan itibaren yazın. Örnek satırları silip kendi sorularınızı ekleyebilirsiniz. Dosyayı .xlsx veya .csv olarak kaydedip uygulamadan yükleyin.")
        )
    }

    /**
     * İki sekmeli ('Sorular' + 'Kılavuz') standart OOXML .xlsx şablon baytlarını üretir.
     * Birim testlerinde doğrudan çağrılabilir.
     */
    fun writeTemplateXlsxBytes(): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.addTextEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
            )
            zip.addTextEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            zip.addTextEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheets>
<sheet name="Sorular" sheetId="1" r:id="rId1"/>
<sheet name="Kılavuz" sheetId="2" r:id="rId2"/>
</sheets>
</workbook>"""
            )
            zip.addTextEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
<Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )
            zip.addTextEntry("xl/styles.xml", buildStylesXml())
            zip.addTextEntry(
                "xl/worksheets/sheet1.xml",
                buildWorksheetXml(
                    headers = TEMPLATE_HEADERS,
                    rows = TEMPLATE_SAMPLE_ROWS,
                    colWidths = listOf(18, 44, 18, 18, 18, 18, 18, 18, 10, 34),
                    rowStyleResolver = { rowIdx ->
                        when (rowIdx) {
                            0, 1 -> 2 // Çoktan Seçmeli
                            2 -> 3    // Doğru / Yanlış
                            else -> 4 // Kısa Cevap
                        }
                    },
                    numericColumnIndices = setOf(8)
                )
            )
            val guideRows = buildGuideRows()
            zip.addTextEntry(
                "xl/worksheets/sheet2.xml",
                buildWorksheetXml(
                    headers = guideRows.first(),
                    rows = guideRows.drop(1),
                    colWidths = listOf(26, 78),
                    rowStyleResolver = { idx -> if (idx == 0) 1 else 0 },
                    numericColumnIndices = emptySet()
                )
            )
        }
        return baos.toByteArray()
    }

    /**
     * Kişisel Soru Bankası sorularını mevcut Günün Soruları Excel şablonuyla (%100 aynı 10 sütun +
     * isteğe bağlı 11. 'Konu Etiketi' sütunu) tam uyumlu .xlsx çalışma kitabı olarak üretir.
     * Hem Soru Bankam'a hem de doğrudan Günün Soruları → Excel'den Soru Yükle ekranına yüklenebilir.
     */
    fun writeQuestionBankXlsxBytes(
        items: List<DailyQuizQuestionBankHelper.QuestionBankItem>
    ): ByteArray {
        val headers = TEMPLATE_HEADERS + "Konu Etiketi"
        val dataRows = items.map { item ->
            val q = item.question
            val typeLabel = when (q.type) {
                DailyQuestionType.MULTIPLE_CHOICE -> "Çoktan Seçmeli"
                DailyQuestionType.TRUE_FALSE -> "Doğru / Yanlış"
                DailyQuestionType.SHORT_ANSWER -> "Kısa Cevap"
            }
            val optA = if (q.type == DailyQuestionType.MULTIPLE_CHOICE) q.options.getOrNull(0)?.text.orEmpty() else ""
            val optB = if (q.type == DailyQuestionType.MULTIPLE_CHOICE) q.options.getOrNull(1)?.text.orEmpty() else ""
            val optC = if (q.type == DailyQuestionType.MULTIPLE_CHOICE) q.options.getOrNull(2)?.text.orEmpty() else ""
            val optD = if (q.type == DailyQuestionType.MULTIPLE_CHOICE) q.options.getOrNull(3)?.text.orEmpty() else ""
            val answerCell = when (q.type) {
                DailyQuestionType.MULTIPLE_CHOICE -> {
                    val idx = q.options.indexOfFirst { it.id == q.correctOptionId }
                    when (idx) {
                        0 -> "A"
                        1 -> "B"
                        2 -> "C"
                        3 -> "D"
                        else -> ""
                    }
                }
                DailyQuestionType.TRUE_FALSE -> {
                    val idx = q.options.indexOfFirst { it.id == q.correctOptionId }
                    val optText = q.options.getOrNull(idx)?.text?.trim().orEmpty()
                    when {
                        optText.isNotBlank() -> optText
                        idx == 0 -> "Doğru"
                        idx == 1 -> "Yanlış"
                        else -> ""
                    }
                }
                DailyQuestionType.SHORT_ANSWER -> q.correctTextAnswer.trim()
            }
            val categoryName = StarCategory.findById(item.categoryId.ifBlank { q.categoryId }).name
            val starStr = q.starReward.coerceIn(1, 10).toString()
            listOf(
                typeLabel,
                q.prompt.trim(),
                optA.trim(),
                optB.trim(),
                optC.trim(),
                optD.trim(),
                answerCell,
                categoryName,
                starStr,
                q.explanation.trim(),
                item.topicTag.trim()
            )
        }
        val guideRows = buildGuideRows() + listOf(
            listOf(
                "11. Konu Etiketi",
                "İsteğe bağlıdır (Soru Bankası için). Boş bırakılırsa 'Genel Tekrar' atanır. Bu Excel dosyası hem Soru Bankam hem de Günün Soruları yükleme ekranıyla birebir uyumludur."
            )
        )

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.addTextEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
            )
            zip.addTextEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            zip.addTextEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheets>
<sheet name="Sorular" sheetId="1" r:id="rId1"/>
<sheet name="Kılavuz" sheetId="2" r:id="rId2"/>
</sheets>
</workbook>"""
            )
            zip.addTextEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
<Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )
            zip.addTextEntry("xl/styles.xml", buildStylesXml())
            zip.addTextEntry(
                "xl/worksheets/sheet1.xml",
                buildWorksheetXml(
                    headers = headers,
                    rows = dataRows,
                    colWidths = listOf(18, 44, 18, 18, 18, 18, 18, 18, 10, 34, 22),
                    rowStyleResolver = { rowIdx ->
                        when (items.getOrNull(rowIdx)?.question?.type) {
                            DailyQuestionType.MULTIPLE_CHOICE -> 2
                            DailyQuestionType.TRUE_FALSE -> 3
                            DailyQuestionType.SHORT_ANSWER -> 4
                            null -> 0
                        }
                    },
                    numericColumnIndices = setOf(8)
                )
            )
            zip.addTextEntry(
                "xl/worksheets/sheet2.xml",
                buildWorksheetXml(
                    headers = guideRows.first(),
                    rows = guideRows.drop(1),
                    colWidths = listOf(26, 78),
                    rowStyleResolver = { idx -> if (idx == 0) 1 else 0 },
                    numericColumnIndices = emptySet()
                )
            )
        }
        return baos.toByteArray()
    }

    /**
     * Şablonu cihazın İndirilenler/BIRIZ klasörüne indirir (API 29+), eski sürümlerde FileProvider URI döner.
     */
    fun downloadTemplateExcel(context: Context): ExcelTemplateExportResult {
        val bytes = writeTemplateXlsxBytes()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, TEMPLATE_FILE_NAME)
                put(MediaStore.MediaColumns.MIME_TYPE, XLSX_MIME)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/BIRIZ")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        out.write(bytes)
                        out.flush()
                    } ?: throw IllegalStateException("Dosya akışı açılamadı.")
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    return ExcelTemplateExportResult(uri = uri, fileName = TEMPLATE_FILE_NAME, savedToDownloads = true)
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
            }
        }

        val outFile = File(context.cacheDir, TEMPLATE_FILE_NAME)
        FileOutputStream(outFile).use { out ->
            out.write(bytes)
            out.flush()
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        return ExcelTemplateExportResult(uri = uri, fileName = TEMPLATE_FILE_NAME, savedToDownloads = false)
    }

    fun generateShareableTemplateExcel(context: Context): Pair<Uri, String> {
        val bytes = writeTemplateXlsxBytes()
        val outFile = File(context.cacheDir, TEMPLATE_FILE_NAME)
        FileOutputStream(outFile).use { out ->
            out.write(bytes)
            out.flush()
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        return uri to TEMPLATE_FILE_NAME
    }

    fun openExcelUri(context: Context, uri: Uri): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, XLSX_MIME)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            shareExcelUri(context, uri)
            false
        }
    }

    fun shareExcelUri(context: Context, uri: Uri) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = XLSX_MIME
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "BİRİZ — Günün Soruları Excel Şablonu")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Excel Şablonunu Paylaş / Aç").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    /**
     * Seçilen .xlsx veya .csv dosyasını okuyup tüm soru türleriyle ayrıştırır.
     */
    fun parseExcelFile(
        context: Context,
        uri: Uri,
        defaultCategoryId: String,
        defaultStarReward: Int
    ): Result<DailyQuizExcelParseResult> {
        return try {
            val fileName = resolveDisplayName(context, uri)
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return Result.failure(IllegalStateException("Dosya okunamadı."))
            if (bytes.isEmpty()) {
                return Result.failure(IllegalArgumentException("Seçilen dosya boş görünüyor."))
            }

            // Eski ikili .xls (OLE2: D0 CF 11 E0) kontrolü
            if (bytes.size >= 4 &&
                bytes[0] == 0xD0.toByte() &&
                bytes[1] == 0xCF.toByte() &&
                bytes[2] == 0x11.toByte() &&
                bytes[3] == 0xE0.toByte()
            ) {
                return Result.failure(
                    IllegalArgumentException("Eski .xls biçimi desteklenmiyor. Lütfen dosyayı Excel'de '.xlsx' olarak kaydedip tekrar yükleyin.")
                )
            }

            val isZip = bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()
            val rawRows = if (isZip) parseXlsxBytes(bytes) else parseCsvBytes(bytes)
            val parsed = parseSpreadsheetRows(
                rows = rawRows,
                defaultCategoryId = defaultCategoryId,
                defaultStarReward = defaultStarReward,
                sourceFileName = fileName
            )
            if (parsed.items.isEmpty()) {
                val detail = parsed.skippedRows.take(2).joinToString(" ")
                val msg = if (detail.isNotBlank()) {
                    "Geçerli soru bulunamadı. $detail"
                } else {
                    "Dosyada içe aktarılacak soru satırı bulunamadı. Lütfen şablondaki 'Sorular' sekmesini kullandığınızdan emin olun."
                }
                return Result.failure(IllegalArgumentException(msg))
            }
            Result.success(parsed)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Sütun referansını (r="G4") dikkate alan, boş ara hücrelerde kayma yapmayan OOXML .xlsx okuyucu.
     * Yalnızca ilk sekmeyi ('Sorular') okur; 'Kılavuz' sekmesini atlar.
     */
    fun parseXlsxBytes(bytes: ByteArray): List<List<String>> {
        val sharedStrings = mutableListOf<String>()
        val sheets = mutableMapOf<String, String>()
        var workbookXml: String? = null
        var workbookRelsXml: String? = null

        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                val lowerName = entry.name.lowercase(Locale.ROOT)
                when {
                    lowerName == "xl/sharedstrings.xml" -> {
                        val xml = zis.readBytes().toString(Charsets.UTF_8)
                        sharedStrings.addAll(parseSharedStringsXml(xml))
                    }
                    lowerName == "xl/workbook.xml" -> {
                        workbookXml = zis.readBytes().toString(Charsets.UTF_8)
                    }
                    lowerName == "xl/_rels/workbook.xml.rels" -> {
                        workbookRelsXml = zis.readBytes().toString(Charsets.UTF_8)
                    }
                    lowerName.startsWith("xl/worksheets/sheet") && lowerName.endsWith(".xml") -> {
                        sheets[lowerName] = zis.readBytes().toString(Charsets.UTF_8)
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val firstSheetXml = resolveFirstSheetXml(sheets, workbookXml, workbookRelsXml) ?: return emptyList()
        return parseWorksheetXml(firstSheetXml, sharedStrings)
    }

    fun parseCsvBytes(bytes: ByteArray): List<List<String>> {
        val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
        val lines = text.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val sampleLine = lines.firstOrNull { it.isNotBlank() } ?: return emptyList()
        val delimiter = when {
            sampleLine.count { it == ';' } >= sampleLine.count { it == ',' } && sampleLine.contains(';') -> ';'
            sampleLine.count { it == '\t' } > sampleLine.count { it == ',' } -> '\t'
            else -> ','
        }

        val rows = mutableListOf<List<String>>()
        for (line in lines) {
            if (line.isBlank()) continue
            rows.add(splitCsvLine(line, delimiter))
        }
        return rows
    }

    /**
     * Ayrıştırılmış tablo satırlarını DailyQuizQuestion listesine dönüştürür (saf birim test fonksiyonu).
     */
    fun parseSpreadsheetRows(
        rows: List<List<String>>,
        defaultCategoryId: String,
        defaultStarReward: Int,
        sourceFileName: String = ""
    ): DailyQuizExcelParseResult {
        if (rows.isEmpty()) {
            return DailyQuizExcelParseResult(emptyList(), emptyList(), sourceFileName)
        }

        val firstNonEmptyIdx = rows.indexOfFirst { r -> r.any { it.isNotBlank() } }
        if (firstNonEmptyIdx < 0) {
            return DailyQuizExcelParseResult(emptyList(), emptyList(), sourceFileName)
        }

        val firstRow = rows[firstNonEmptyIdx]
        val detectedHeader = detectHeaderRowAndColumns(firstRow)
        val colMap = detectedHeader ?: ColumnMap()
        val dataStartIdx = if (detectedHeader != null) firstNonEmptyIdx + 1 else firstNonEmptyIdx

        val items = mutableListOf<ParsedExcelQuestionItem>()
        val skipped = mutableListOf<String>()

        for (i in dataStartIdx until rows.size) {
            val row = rows[i]
            val excelRowNumber = i + 1
            if (row.all { it.isBlank() }) continue

            val rawType = row.cellAt(colMap.typeIdx)
            val prompt = row.cellAt(colMap.promptIdx)
            val rawA = row.cellAt(colMap.optAIdx)
            val rawB = row.cellAt(colMap.optBIdx)
            val rawC = row.cellAt(colMap.optCIdx)
            val rawD = row.cellAt(colMap.optDIdx)
            val rawAnswer = row.cellAt(colMap.answerIdx)
            val rawCategory = row.cellAt(colMap.categoryIdx)
            val rawStars = row.cellAt(colMap.starIdx)
            val explanation = row.cellAt(colMap.explanationIdx)
            val rawTopic = if (colMap.topicIdx >= 0) row.cellAt(colMap.topicIdx) else ""

            if (prompt.isBlank()) {
                skipped.add("Satır $excelRowNumber: Soru metni boş olduğu için atlandı.")
                continue
            }

            val nonBlankRawOptions = listOf(rawA, rawB, rawC, rawD).count { it.isNotBlank() }
            val questionType = resolveQuestionType(
                rawType = rawType,
                nonBlankOptionCount = nonBlankRawOptions,
                rawAnswer = rawAnswer
            )

            val categoryId = resolveCategoryIdFlexible(rawCategory, defaultCategoryId)
            val starReward = parseStarReward(rawStars, defaultStarReward)
            val qId = "q_${UUID.randomUUID().toString().take(8)}"

            when (questionType) {
                DailyQuestionType.MULTIPLE_CHOICE -> {
                    val labeledRaw = listOf(
                        'A' to DailyQuizAiParser.cleanOptionText(rawA),
                        'B' to DailyQuizAiParser.cleanOptionText(rawB),
                        'C' to DailyQuizAiParser.cleanOptionText(rawC),
                        'D' to DailyQuizAiParser.cleanOptionText(rawD)
                    ).filter { it.second.isNotBlank() }

                    if (labeledRaw.size < 2) {
                        skipped.add("Satır $excelRowNumber: Çoktan seçmeli soru için en az 2 şık (A ve B) gerekli.")
                        continue
                    }

                    val options = labeledRaw.mapIndexed { idx, (letter, text) ->
                        DailyQuizOption(
                            id = "opt_${letter.lowercaseChar()}_${qId}_$idx",
                            text = text
                        )
                    }
                    val correctId = matchMultipleChoiceAnswer(rawAnswer, labeledRaw, options)
                    val warning = if (correctId == null) {
                        "Doğru şık belirtilmemiş; kart üzerinden seçebilirsiniz."
                    } else null

                    items.add(
                        ParsedExcelQuestionItem(
                            rowNumber = excelRowNumber,
                            question = DailyQuizQuestion(
                                id = qId,
                                type = DailyQuestionType.MULTIPLE_CHOICE,
                                prompt = prompt,
                                options = options,
                                correctOptionId = correctId,
                                correctTextAnswer = "",
                                explanation = explanation,
                                categoryId = categoryId,
                                starReward = starReward
                            ),
                            warningNote = warning,
                            topicTag = rawTopic
                        )
                    )
                }

                DailyQuestionType.TRUE_FALSE -> {
                    val optTrue = DailyQuizOption("tf_true_$qId", "Doğru")
                    val optFalse = DailyQuizOption("tf_false_$qId", "Yanlış")
                    val tfAnswer = parseTrueFalseAnswer(rawAnswer)
                    val correctId = when (tfAnswer) {
                        true -> optTrue.id
                        false -> optFalse.id
                        null -> null
                    }
                    val warning = if (correctId == null) {
                        "Doğru / Yanlış cevabı belirtilmemiş; kartta işaretleyebilirsiniz."
                    } else null

                    items.add(
                        ParsedExcelQuestionItem(
                            rowNumber = excelRowNumber,
                            question = DailyQuizQuestion(
                                id = qId,
                                type = DailyQuestionType.TRUE_FALSE,
                                prompt = prompt,
                                options = listOf(optTrue, optFalse),
                                correctOptionId = correctId,
                                correctTextAnswer = "",
                                explanation = explanation,
                                categoryId = categoryId,
                                starReward = starReward
                            ),
                            warningNote = warning,
                            topicTag = rawTopic
                        )
                    )
                }

                DailyQuestionType.SHORT_ANSWER -> {
                    val cleanedAnswer = rawAnswer.trim()
                    val warning = if (cleanedAnswer.isBlank()) {
                        "Kısa cevap alanı boş; kart üzerinden girebilirsiniz."
                    } else null

                    items.add(
                        ParsedExcelQuestionItem(
                            rowNumber = excelRowNumber,
                            question = DailyQuizQuestion(
                                id = qId,
                                type = DailyQuestionType.SHORT_ANSWER,
                                prompt = prompt,
                                options = emptyList(),
                                correctOptionId = null,
                                correctTextAnswer = cleanedAnswer,
                                explanation = explanation,
                                categoryId = categoryId,
                                starReward = starReward
                            ),
                            warningNote = warning,
                            topicTag = rawTopic
                        )
                    )
                }
            }
        }

        return DailyQuizExcelParseResult(
            items = items,
            skippedRows = skipped,
            sourceFileName = sourceFileName
        )
    }

    // ---- İç Yardımcılar ----

    private fun detectHeaderRowAndColumns(row: List<String>): ColumnMap? {
        val normalized = row.map { normalizeTr(it) }
        val looksLikeHeader = normalized.any { cell ->
            cell.contains("soru metni") ||
                cell.contains("soru turu") ||
                cell == "soru" ||
                cell.contains("dogru cevap") ||
                cell.contains("a sikki")
        }
        if (!looksLikeHeader) return null

        fun findCol(defaultIdx: Int, predicate: (String) -> Boolean): Int {
            val found = normalized.indexOfFirst(predicate)
            return if (found >= 0) found else defaultIdx
        }

        fun findOptionalCol(predicate: (String) -> Boolean): Int {
            return normalized.indexOfFirst(predicate)
        }

        return ColumnMap(
            typeIdx = findCol(0) { it.contains("tur") || it.contains("tip") || it == "type" },
            promptIdx = findCol(1) { it.contains("soru metni") || it == "soru" || it.contains("metin") || it == "prompt" },
            optAIdx = findCol(2) { it.startsWith("a ") || it == "a" || it.contains("a sik") || it.contains("secenek a") },
            optBIdx = findCol(3) { it.startsWith("b ") || it == "b" || it.contains("b sik") || it.contains("secenek b") },
            optCIdx = findCol(4) { it.startsWith("c ") || it == "c" || it.contains("c sik") || it.contains("secenek c") },
            optDIdx = findCol(5) { it.startsWith("d ") || it == "d" || it.contains("d sik") || it.contains("secenek d") },
            answerIdx = findCol(6) { it.contains("cevap") || it.contains("yanit") || it == "answer" },
            categoryIdx = findCol(7) { it.contains("ders") || it.contains("kategori") || it == "category" },
            starIdx = findCol(8) { it.contains("yildiz") || it.contains("puan") || it == "star" },
            explanationIdx = findCol(9) { it.contains("aciklama") || it.contains("ipucu") || it.contains("not") },
            topicIdx = findOptionalCol { it.contains("konu") || it.contains("etiket") || it == "topic" }
        )
    }

    private fun resolveQuestionType(
        rawType: String,
        nonBlankOptionCount: Int,
        rawAnswer: String
    ): DailyQuestionType {
        val norm = normalizeTr(rawType)
        if (norm.isNotBlank()) {
            when {
                norm.contains("coktan") || norm.contains("secmeli") || norm == "test" ||
                    norm == "cs" || norm == "mc" || norm.contains("multiple") -> {
                    return DailyQuestionType.MULTIPLE_CHOICE
                }
                norm.contains("dogru") || norm.contains("yanlis") || norm == "dy" ||
                    norm == "d/y" || norm == "tf" || norm.contains("true") -> {
                    return DailyQuestionType.TRUE_FALSE
                }
                norm.contains("kisa") || norm.contains("acik") || norm.contains("bosluk") ||
                    norm == "kc" || norm == "sa" || norm.contains("short") -> {
                    return DailyQuestionType.SHORT_ANSWER
                }
            }
        }
        // Tür sütunu boşsa akıllı çıkarım yap
        return when {
            nonBlankOptionCount >= 2 -> DailyQuestionType.MULTIPLE_CHOICE
            parseTrueFalseAnswer(rawAnswer) != null -> DailyQuestionType.TRUE_FALSE
            else -> DailyQuestionType.SHORT_ANSWER
        }
    }

    private fun matchMultipleChoiceAnswer(
        rawAnswer: String,
        labeledRaw: List<Pair<Char, String>>,
        options: List<DailyQuizOption>
    ): String? {
        val trimmed = rawAnswer.trim()
        if (trimmed.isBlank()) return null

        // 1) Harf eşleşmesi: "A", "B)", "C.", "D Şıkkı"
        val letterMatch = Regex("^\\s*\\(?([A-Da-d])\\)?(?:\\s*[).:\\-]|\\s+ş[ıi]kk[ıi]|\\s*$)", RegexOption.IGNORE_CASE)
            .find(trimmed)
        if (letterMatch != null) {
            val letter = letterMatch.groupValues[1].uppercase(Locale.ROOT).first()
            val idxByLetter = labeledRaw.indexOfFirst { it.first == letter }
            if (idxByLetter in options.indices) return options[idxByLetter].id
        }

        // 2) Sayısal sıra eşleşmesi: "1".."4"
        val numericIdx = trimmed.toIntOrNull()?.minus(1)
        if (numericIdx != null && numericIdx in options.indices) {
            return options[numericIdx].id
        }

        // 3) Şık metniyle birebir eşleşme
        val normAns = normalizeTr(DailyQuizAiParser.cleanOptionText(trimmed))
        val byText = options.firstOrNull { normalizeTr(it.text) == normAns }
        return byText?.id
    }

    private fun parseTrueFalseAnswer(rawAnswer: String): Boolean? {
        val norm = normalizeTr(rawAnswer)
        return when (norm) {
            "dogru", "d", "true", "t", "1", "evet", "a" -> true
            "yanlis", "y", "false", "f", "0", "2", "hayir", "b" -> false
            else -> null
        }
    }

    private fun resolveCategoryIdFlexible(rawCategory: String, fallbackCategoryId: String): String {
        val trimmed = rawCategory.trim()
        if (trimmed.isBlank()) return StarCategory.findById(fallbackCategoryId).id

        val norm = normalizeTr(trimmed)
        val exact = StarCategory.ALL_CATEGORIES.firstOrNull {
            normalizeTr(it.id) == norm || normalizeTr(it.name) == norm
        }
        if (exact != null) return exact.id

        // Kısmi eşleşme (örn. "Fen" -> "Fen Bilimleri", "Mat" -> "Matematik", "Sosyal" -> "Sosyal Bilgiler")
        val partial = StarCategory.ALL_CATEGORIES.firstOrNull {
            val catNorm = normalizeTr(it.name)
            catNorm.startsWith(norm) || (norm.length >= 3 && catNorm.contains(norm))
        }
        if (partial != null) return partial.id

        return DailyQuizAiParser.resolveValidCategoryId(trimmed, fallbackCategoryId)
    }

    private fun parseStarReward(rawStars: String, fallbackStarReward: Int): Int {
        val cleaned = rawStars.trim().removePrefix("+")
        val parsed = cleaned.toDoubleOrNull()?.toInt()
        return (parsed ?: fallbackStarReward).coerceIn(1, 10)
    }

    private fun normalizeTr(input: String): String {
        return input.trim()
            .lowercase(TR_LOCALE)
            .replace('ı', 'i')
            .replace('İ', 'i')
            .replace('ğ', 'g')
            .replace('ü', 'u')
            .replace('ş', 's')
            .replace('ö', 'o')
            .replace('ç', 'c')
            .replace(Regex("\\s+"), " ")
    }

    private fun List<String>.cellAt(idx: Int): String {
        return if (idx in indices) this[idx].trim() else ""
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment ?: "sorular.xlsx"
    }

    // ---- OOXML Yazıcı Yardımcıları ----

    private fun ZipOutputStream.addTextEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun buildStylesXml(): String {
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<fonts count="2">
  <font><sz val="11"/><color rgb="FF0F172A"/><name val="Calibri"/></font>
  <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
</fonts>
<fills count="6">
  <fill><patternFill patternType="none"/></fill>
  <fill><patternFill patternType="gray125"/></fill>
  <fill><patternFill patternType="solid"><fgColor rgb="FF1E3A8A"/><bgColor indexed="64"/></patternFill></fill>
  <fill><patternFill patternType="solid"><fgColor rgb="FFEFF6FF"/><bgColor indexed="64"/></patternFill></fill>
  <fill><patternFill patternType="solid"><fgColor rgb="FFECFDF5"/><bgColor indexed="64"/></patternFill></fill>
  <fill><patternFill patternType="solid"><fgColor rgb="FFFFFBEB"/><bgColor indexed="64"/></patternFill></fill>
</fills>
<borders count="2">
  <border><left/><right/><top/><bottom/><diagonal/></border>
  <border>
    <left style="thin"><color rgb="FFCBD5E1"/></left>
    <right style="thin"><color rgb="FFCBD5E1"/></right>
    <top style="thin"><color rgb="FFCBD5E1"/></top>
    <bottom style="thin"><color rgb="FFCBD5E1"/></bottom>
    <diagonal/>
  </border>
</borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="5">
  <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
  <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
  <xf numFmtId="0" fontId="0" fillId="3" borderId="1" xfId="0" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
  <xf numFmtId="0" fontId="0" fillId="4" borderId="1" xfId="0" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
  <xf numFmtId="0" fontId="0" fillId="5" borderId="1" xfId="0" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
</cellXfs>
</styleSheet>"""
    }

    private fun buildWorksheetXml(
        headers: List<String>,
        rows: List<List<String>>,
        colWidths: List<Int>,
        rowStyleResolver: (Int) -> Int,
        numericColumnIndices: Set<Int>
    ): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        if (colWidths.isNotEmpty()) {
            sb.append("<cols>")
            colWidths.forEachIndexed { idx, width ->
                val c = idx + 1
                sb.append("""<col min="$c" max="$c" width="$width" customWidth="1"/>""")
            }
            sb.append("</cols>")
        }
        sb.append("<sheetData>")

        // Başlık satırı (Satır 1)
        sb.append("""<row r="1" ht="26" customHeight="1">""")
        headers.forEachIndexed { colIdx, text ->
            val ref = "${colIndexToLetters(colIdx)}1"
            sb.append("""<c r="$ref" s="1" t="inlineStr"><is><t xml:space="preserve">${escapeXml(text)}</t></is></c>""")
        }
        sb.append("</row>")

        // Veri satırları (Satır 2..)
        rows.forEachIndexed { rowIdx, cells ->
            val excelRow = rowIdx + 2
            val styleId = rowStyleResolver(rowIdx)
            sb.append("""<row r="$excelRow">""")
            cells.forEachIndexed { colIdx, value ->
                val ref = "${colIndexToLetters(colIdx)}$excelRow"
                val numVal = if (colIdx in numericColumnIndices) value.trim().toIntOrNull() else null
                if (numVal != null) {
                    sb.append("""<c r="$ref" s="$styleId"><v>$numVal</v></c>""")
                } else {
                    sb.append("""<c r="$ref" s="$styleId" t="inlineStr"><is><t xml:space="preserve">${escapeXml(value)}</t></is></c>""")
                }
            }
            sb.append("</row>")
        }

        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    // ---- OOXML & CSV Okuyucu Yardımcıları ----

    private fun parseSharedStringsXml(xml: String): List<String> {
        val result = mutableListOf<String>()
        val siRegex = Regex("<si\\b[^>]*>(.*?)</si>", RegexOption.DOT_MATCHES_ALL)
        val tRegex = Regex("<t\\b[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)
        for (siMatch in siRegex.findAll(xml)) {
            val inner = siMatch.groupValues[1]
            val combined = buildString {
                for (tMatch in tRegex.findAll(inner)) {
                    append(unescapeXml(tMatch.groupValues[1]))
                }
            }
            result.add(combined)
        }
        return result
    }

    private fun resolveFirstSheetXml(
        sheets: Map<String, String>,
        workbookXml: String?,
        workbookRelsXml: String?
    ): String? {
        if (sheets.isEmpty()) return null
        if (!workbookXml.isNullOrBlank() && !workbookRelsXml.isNullOrBlank()) {
            val firstSheetRid = Regex("""<sheet\b[^>]*r:id="([^"]+)"""")
                .find(workbookXml)?.groupValues?.get(1)
            if (firstSheetRid != null) {
                val relMatch = Regex("""<Relationship\b[^>]*Id="$firstSheetRid"[^>]*Target="([^"]+)"""")
                    .find(workbookRelsXml)
                    ?: Regex("""<Relationship\b[^>]*Target="([^"]+)"[^>]*Id="$firstSheetRid"""")
                        .find(workbookRelsXml)
                val target = relMatch?.groupValues?.get(1)?.trimStart('/')?.lowercase(Locale.ROOT)
                if (target != null) {
                    val fullTarget = if (target.startsWith("xl/")) target else "xl/$target"
                    sheets[fullTarget]?.let { return it }
                }
            }
        }
        return sheets["xl/worksheets/sheet1.xml"]
            ?: sheets.entries.minByOrNull { it.key }?.value
    }

    private fun parseWorksheetXml(sheetXml: String, sharedStrings: List<String>): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val rowRegex = Regex("<row\\b[^>]*>(.*?)</row>", RegexOption.DOT_MATCHES_ALL)
        val cellRegex = Regex("<c\\b([^>]*)(?:>(.*?)</c>|/>)", RegexOption.DOT_MATCHES_ALL)
        val refAttrRegex = Regex("""r="([A-Za-z]+)\d+"""")
        val typeAttrRegex = Regex("""t="([^"]+)"""")
        val vRegex = Regex("<v\\b[^>]*>(.*?)</v>", RegexOption.DOT_MATCHES_ALL)
        val tRegex = Regex("<t\\b[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)

        for (rowMatch in rowRegex.findAll(sheetXml)) {
            val rowBody = rowMatch.groupValues[1]
            val cells = mutableListOf<String>()
            var fallbackColIdx = 0

            for (cellMatch in cellRegex.findAll(rowBody)) {
                val attrs = cellMatch.groupValues[1]
                val body = cellMatch.groupValues[2]

                val colLetters = refAttrRegex.find(attrs)?.groupValues?.get(1)
                val colIdx = if (colLetters != null) lettersToColIndex(colLetters) else fallbackColIdx
                fallbackColIdx = colIdx + 1

                while (cells.size <= colIdx) cells.add("")

                val cellType = typeAttrRegex.find(attrs)?.groupValues?.get(1).orEmpty()
                val value = when (cellType) {
                    "s" -> {
                        val idx = vRegex.find(body)?.groupValues?.get(1)?.trim()?.toIntOrNull()
                        if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                    }
                    "inlineStr" -> {
                        buildString {
                            for (tMatch in tRegex.findAll(body)) {
                                append(unescapeXml(tMatch.groupValues[1]))
                            }
                        }
                    }
                    "b" -> {
                        when (vRegex.find(body)?.groupValues?.get(1)?.trim()) {
                            "1" -> "Doğru"
                            "0" -> "Yanlış"
                            else -> ""
                        }
                    }
                    "str", "e" -> {
                        unescapeXml(vRegex.find(body)?.groupValues?.get(1).orEmpty())
                    }
                    else -> {
                        val rawNum = unescapeXml(vRegex.find(body)?.groupValues?.get(1).orEmpty()).trim()
                        if (rawNum.matches(Regex("^-?\\d+\\.0+$"))) rawNum.substringBefore('.') else rawNum
                    }
                }
                cells[colIdx] = value
            }

            if (cells.any { it.isNotBlank() }) {
                rows.add(cells)
            }
        }
        return rows
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == delimiter && !inQuotes -> {
                    result.add(current.toString().trim())
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result.add(current.toString().trim())
        return result
    }

    private fun colIndexToLetters(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append(('A'.code + rem).toChar())
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    private fun lettersToColIndex(letters: String): Int {
        var idx = 0
        for (ch in letters.uppercase(Locale.ROOT)) {
            if (ch in 'A'..'Z') {
                idx = idx * 26 + (ch - 'A' + 1)
            }
        }
        return (idx - 1).coerceAtLeast(0)
    }

    private fun escapeXml(input: String): String {
        return input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&apos;")
    }

    private fun unescapeXml(input: String): String {
        val numericDecoded = Regex("&#(?:x([0-9a-fA-F]+)|(\\d+));").replace(input) { m ->
            val code = if (m.groupValues[1].isNotEmpty()) {
                m.groupValues[1].toIntOrNull(16)
            } else {
                m.groupValues[2].toIntOrNull()
            }
            if (code != null) code.toChar().toString() else m.value
        }
        return numericDecoded
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
    }
}
