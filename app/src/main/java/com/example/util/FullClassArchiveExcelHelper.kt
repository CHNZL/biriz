package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.model.Book
import com.example.data.model.ClassRoom
import com.example.data.model.DailyQuestionType
import com.example.data.model.DailyQuiz
import com.example.data.model.DailyQuizSubmission
import com.example.data.model.ReadingRecord
import com.example.data.model.StarCategory
import com.example.data.model.StarRewardRecord
import com.example.data.model.Student
import com.example.data.model.StudentReadingSummary
import com.example.data.repository.StarRewardPersistenceHelper
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Kurumsal Güvence & Uzun Ömürlülük: Tam Sınıf Excel (.xlsx) Arşiv Yedeği.
 *
 * Tek dokunuşla 5 düzenli sekmeden oluşan standart OOXML (.xlsx) çalışma kitabı üretir:
 * 1) Sınıf Özeti
 * 2) Öğrenci Listesi (yıldız, okunan kitap/sayfa, Günün Soruları başarısı ve rozetler dahil)
 * 3) Sınıf Kitaplığı (envanter + aktif ödünç takibi)
 * 4) Yıldız Dağılımı (öğrenci × kategori matrisi)
 * 5) Soru Bankası (Günün Soruları 11 sütunlu şablonla birebir uyumlu)
 *
 * Tamamen yerel verilerden üretilir (sıfır Firestore kotası), depolama izni istemez.
 */
object FullClassArchiveExcelHelper {

    const val XLSX_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    private val TR_LOCALE = Locale("tr", "TR")

    data class FullClassArchiveSnapshot(
        val classRoom: ClassRoom,
        val students: List<Student>,
        val books: List<Book>,
        val readingRecords: List<ReadingRecord>,
        val readingSummaries: Map<String, StudentReadingSummary>,
        val starRecords: List<StarRewardRecord>,
        val starTotals: Map<String, Int>,
        val quizzes: List<DailyQuiz>,
        val submissions: List<DailyQuizSubmission>,
        val questionBank: List<DailyQuizQuestionBankHelper.QuestionBankItem>,
        val exportedAtMillis: Long = System.currentTimeMillis()
    )

    data class ArchiveExportResult(
        val shareUri: Uri,
        val fileName: String,
        val savedToDownloads: Boolean,
        val studentCount: Int,
        val bookCount: Int,
        val questionBankCount: Int
    )

    fun collectClassArchiveSnapshot(
        context: Context,
        classRoom: ClassRoom,
        students: List<Student>
    ): FullClassArchiveSnapshot {
        val classId = classRoom.id
        val books = LibraryPersistenceHelper.loadBooks(context, classId)
        val readingRecords = LibraryPersistenceHelper.loadReadingRecords(context, classId)
        val readingSummaries: Map<String, StudentReadingSummary> = buildMap {
            students.forEach { s ->
                LibraryPersistenceHelper.loadStudentReadingSummary(context, classId, s.id)?.let { sum ->
                    put(s.id, sum)
                }
            }
        }
        val starRecords = StarRewardPersistenceHelper.loadStarRecords(context, classId)
        val starSummary: Map<String, Int> = StarRewardPersistenceHelper.loadClassStarTotalsSummary(context, classId)
        val starTotals: Map<String, Int> = buildMap {
            students.forEach { s ->
                val fromSummary = starSummary[s.id] ?: 0
                val fromRecords = starRecords.filter { it.studentId == s.id }.sumOf { it.starCount }
                put(s.id, maxOf(fromSummary, fromRecords))
            }
        }
        val quizzes = DailyQuizPersistenceHelper.loadQuizzes(context, classId)
        val submissions = DailyQuizPersistenceHelper.loadSubmissions(context, classId)
        val questionBank = DailyQuizQuestionBankHelper.loadBank(context)

        return FullClassArchiveSnapshot(
            classRoom = classRoom,
            students = students,
            books = books,
            readingRecords = readingRecords,
            readingSummaries = readingSummaries,
            starRecords = starRecords,
            starTotals = starTotals,
            quizzes = quizzes,
            submissions = submissions,
            questionBank = questionBank
        )
    }

    fun exportFullClassArchive(
        context: Context,
        classRoom: ClassRoom,
        students: List<Student>
    ): ArchiveExportResult {
        val snapshot = collectClassArchiveSnapshot(context, classRoom, students)
        val bytes = writeFullClassArchiveXlsxBytes(snapshot)

        val dateStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date(snapshot.exportedAtMillis))
        val safeGrade = "${classRoom.gradeLevel}${classRoom.section}"
            .replace(Regex("[^A-Za-z0-9]"), "")
            .ifBlank { "Sinif" }
        val fileName = "Biriz_Tam_Sinif_Yedegi_${safeGrade}_$dateStamp.xlsx"

        var savedToDownloads = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, XLSX_MIME)
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/BIRIZ")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val dlUri = runCatching { resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) }.getOrNull()
            if (dlUri != null) {
                try {
                    resolver.openOutputStream(dlUri)?.use { out ->
                        out.write(bytes)
                        out.flush()
                    }
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(dlUri, values, null, null)
                    savedToDownloads = true
                } catch (_: Exception) {
                    runCatching { resolver.delete(dlUri, null, null) }
                }
            }
        }

        // Her Android sürümünde Google Drive / WhatsApp / E-posta paylaşımı için FileProvider kopyası
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val outFile = File(exportDir, fileName)
        FileOutputStream(outFile).use { out ->
            out.write(bytes)
            out.flush()
        }
        val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)

        return ArchiveExportResult(
            shareUri = shareUri,
            fileName = fileName,
            savedToDownloads = savedToDownloads,
            studentCount = snapshot.students.size,
            bookCount = snapshot.books.size,
            questionBankCount = snapshot.questionBank.size
        )
    }

    fun shareArchiveExcel(context: Context, result: ArchiveExportResult, classLabel: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = XLSX_MIME
            putExtra(Intent.EXTRA_STREAM, result.shareUri)
            putExtra(Intent.EXTRA_SUBJECT, "BİRİZ — $classLabel Tam Sınıf Excel Yedeği")
            putExtra(
                Intent.EXTRA_TEXT,
                "$classLabel sınıfı tam Excel arşivi (${result.studentCount} öğrenci, ${result.bookCount} kitap, ${result.questionBankCount} soru bankası kaydı)."
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, "Tam Sınıf Yedeğini Paylaş / Drive'a Kaydet").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    /**
     * 5 sekmeli standart OOXML (.xlsx) bayt dizisi üretir (saf JVM fonksiyonu, birim testlerine hazır).
     */
    fun writeFullClassArchiveXlsxBytes(snapshot: FullClassArchiveSnapshot): ByteArray {
        val dateFormat = SimpleDateFormat("dd.MM.yyyy HH:mm", TR_LOCALE)
        val shortDateFormat = SimpleDateFormat("dd.MM.yyyy", TR_LOCALE)
        val sortedStudents = snapshot.students.sortedWith(
            compareBy<Student> { it.studentNumber.toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.fullName.lowercase(TR_LOCALE) }
        )

        val linkedParentsCount = sortedStudents.count { it.isParentLinked }
        val totalStars = sortedStudents.sumOf { snapshot.starTotals[it.id] ?: 0 }
        val totalBooksFinished = sortedStudents.sumOf { s ->
            val sumBooks = snapshot.readingSummaries[s.id]?.totalBooksRead ?: 0
            val recBooks = snapshot.readingRecords.count { it.studentId == s.id }
            maxOf(sumBooks, recBooks)
        }
        val totalPagesRead = sortedStudents.sumOf { s ->
            val sumPages = snapshot.readingSummaries[s.id]?.totalPagesRead ?: 0
            val recPages = snapshot.readingRecords.filter { it.studentId == s.id }.sumOf { it.pageCount }
            maxOf(sumPages, recPages)
        }

        // --- SEKME 1: SINIF ÖZETİ ---
        val summaryHeaders = listOf("Bilgi Alanı", "Değer")
        val summaryRows = listOf(
            listOf("Uygulama", "BİRİZ — Tam Sınıf Arşiv Yedeği"),
            listOf("Yedekleme Tarihi", dateFormat.format(Date(snapshot.exportedAtMillis))),
            listOf("Okul Adı", snapshot.classRoom.schoolName.ifBlank { "-" }),
            listOf("İl / İlçe", "${snapshot.classRoom.cityName} / ${snapshot.classRoom.districtName}"),
            listOf("Sınıf / Şube", "${snapshot.classRoom.gradeLevel}/${snapshot.classRoom.section}"),
            listOf("Sınıf Öğretmeni", snapshot.classRoom.teacherName.ifBlank { "-" }),
            listOf("Öğretmen E-posta", snapshot.classRoom.teacherEmail.ifBlank { "-" }),
            listOf("Kayıtlı Öğrenci Sayısı", sortedStudents.size.toString()),
            listOf("Bağlı Veli Sayısı", "$linkedParentsCount / ${sortedStudents.size}"),
            listOf("Sınıf Kitaplığı Envanteri", "${snapshot.books.size} kitap"),
            listOf("Toplam Tamamlanan Okuma", "$totalBooksFinished kitap ($totalPagesRead sayfa)"),
            listOf("Toplam Kazanılan Yıldız", totalStars.toString()),
            listOf("Günün Soruları Paket Sayısı", snapshot.quizzes.size.toString()),
            listOf("Kişisel Soru Bankası", "${snapshot.questionBank.size} soru")
        )

        // --- SEKME 2: ÖĞRENCİ LİSTESİ ---
        val studentHeaders = listOf(
            "Okul No",
            "Ad Soyad",
            "Cinsiyet",
            "Veli Durumu",
            "Toplam Yıldız",
            "Okunan Kitap",
            "Okunan Sayfa",
            "Günün Soruları %",
            "Kazanılan Rozetler"
        )
        val studentRows = sortedStudents.map { student ->
            val stStars = snapshot.starTotals[student.id] ?: 0
            val stSummary = snapshot.readingSummaries[student.id]
            val stRecords = snapshot.readingRecords.filter { it.studentId == student.id }
            val booksRead = maxOf(stSummary?.totalBooksRead ?: 0, stRecords.size)
            val pagesRead = maxOf(stSummary?.totalPagesRead ?: 0, stRecords.sumOf { it.pageCount })
            val stSubs = snapshot.submissions.filter { it.studentId == student.id }
            val totalQ = stSubs.sumOf { it.totalQuestions }
            val correctQ = stSubs.sumOf { it.correctCount }
            val quizAcc = if (totalQ > 0) ((correctQ * 100) / totalQ) else 0

            val milestones = StudentMilestoneBadgesHelper.computeMilestones(
                completedBooksCount = booksRead,
                totalStars = stStars,
                quizSubmissions = stSubs,
                studentId = student.id
            )
            val badgesText = if (milestones.earnedBadges.isEmpty()) {
                "—"
            } else {
                milestones.earnedBadges.joinToString(", ") { "${it.emoji} ${it.title}" }
            }

            listOf(
                student.studentNumber,
                student.fullName,
                student.gender,
                if (student.isParentLinked) "Bağlı (${student.parentName?.ifBlank { "Veli" } ?: "Veli"})" else "Bekliyor",
                stStars.toString(),
                booksRead.toString(),
                pagesRead.toString(),
                if (totalQ > 0) "%$quizAcc (${stSubs.size} paket)" else "—",
                badgesText
            )
        }

        // --- SEKME 3: SINIF KİTAPLIĞI ---
        val bookHeaders = listOf(
            "Demirbaş No",
            "Kitap Adı",
            "Yazar",
            "Sayfa",
            "Durum",
            "Şu An Okuyan",
            "Veriliş Tarihi"
        )
        val bookRows = snapshot.books
            .sortedBy { it.registrationNo }
            .map { book ->
                val activeHolders = when {
                    book.activeAssignments.isNotEmpty() -> book.activeAssignments.joinToString(", ") { it.studentName }
                    !book.currentStudentName.isNullOrBlank() -> book.currentStudentName
                    else -> "—"
                }
                val assignTime = book.activeAssignments.minOfOrNull { it.assignmentDate }
                    ?: book.assignmentDate
                val assignDateStr = if (assignTime != null && assignTime > 0L) {
                    shortDateFormat.format(Date(assignTime))
                } else {
                    "—"
                }
                listOf(
                    book.registrationNo.toString(),
                    book.name,
                    book.author.ifBlank { "—" },
                    book.pageCount.toString(),
                    book.status,
                    activeHolders,
                    assignDateStr
                )
            }

        // --- SEKME 4: YILDIZ DAĞILIMI ---
        val categories = StarCategory.ALL_CATEGORIES
        val starHeaders = listOf("Okul No", "Ad Soyad", "Toplam Yıldız") + categories.map { it.name }
        val recordsByStudent = snapshot.starRecords.groupBy { it.studentId }
        val starRows = sortedStudents.map { student ->
            val stRecs = recordsByStudent[student.id].orEmpty()
            val byCat = stRecs.groupBy { StarCategory.findById(it.categoryId).id }
                .mapValues { (_, list) -> list.sumOf { it.starCount } }
            val total = snapshot.starTotals[student.id] ?: stRecs.sumOf { it.starCount }
            listOf(student.studentNumber, student.fullName, total.toString()) +
                categories.map { cat -> (byCat[cat.id] ?: 0).toString() }
        }

        // --- SEKME 5: SORU BANKASI (11 sütunlu şablonla birebir uyumlu) ---
        val bankHeaders = listOf(
            "Soru Türü",
            "Soru Metni",
            "A Şıkkı",
            "B Şıkkı",
            "C Şıkkı",
            "D Şıkkı",
            "Doğru Cevap",
            "Ders / Kategori",
            "Yıldız",
            "Açıklama",
            "Konu Etiketi"
        )
        val bankRows = snapshot.questionBank.map { item ->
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
                    when (q.options.indexOfFirst { it.id == q.correctOptionId }) {
                        0 -> "A"
                        1 -> "B"
                        2 -> "C"
                        3 -> "D"
                        else -> ""
                    }
                }
                DailyQuestionType.TRUE_FALSE -> {
                    val idx = q.options.indexOfFirst { it.id == q.correctOptionId }
                    q.options.getOrNull(idx)?.text?.takeIf { it.isNotBlank() }
                        ?: if (idx == 0) "Doğru" else "Yanlış"
                }
                DailyQuestionType.SHORT_ANSWER -> q.correctTextAnswer.trim()
            }
            listOf(
                typeLabel,
                q.prompt.trim(),
                optA.trim(),
                optB.trim(),
                optC.trim(),
                optD.trim(),
                answerCell,
                StarCategory.findById(item.categoryId.ifBlank { q.categoryId }).name,
                q.starReward.coerceIn(1, 10).toString(),
                q.explanation.trim(),
                item.topicTag.trim()
            )
        }

        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zip ->
            zip.addEntry(
                "[Content_Types].xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/worksheets/sheet2.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/worksheets/sheet3.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/worksheets/sheet4.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/worksheets/sheet5.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
            )
            zip.addEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""
            )
            zip.addEntry(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheets>
<sheet name="Sınıf Özeti" sheetId="1" r:id="rId1"/>
<sheet name="Öğrenci Listesi" sheetId="2" r:id="rId2"/>
<sheet name="Sınıf Kitaplığı" sheetId="3" r:id="rId3"/>
<sheet name="Yıldız Dağılımı" sheetId="4" r:id="rId4"/>
<sheet name="Soru Bankası" sheetId="5" r:id="rId5"/>
</sheets>
</workbook>"""
            )
            zip.addEntry(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet2.xml"/>
<Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet3.xml"/>
<Relationship Id="rId4" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet4.xml"/>
<Relationship Id="rId5" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet5.xml"/>
<Relationship Id="rId6" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""
            )
            zip.addEntry("xl/styles.xml", buildStylesXml())
            zip.addEntry(
                "xl/worksheets/sheet1.xml",
                buildWorksheetXml(
                    headers = summaryHeaders,
                    rows = summaryRows,
                    colWidths = listOf(30, 52),
                    numericColumnIndices = emptySet()
                )
            )
            zip.addEntry(
                "xl/worksheets/sheet2.xml",
                buildWorksheetXml(
                    headers = studentHeaders,
                    rows = studentRows,
                    colWidths = listOf(12, 26, 12, 22, 14, 14, 14, 18, 42),
                    numericColumnIndices = setOf(4, 5, 6)
                )
            )
            zip.addEntry(
                "xl/worksheets/sheet3.xml",
                buildWorksheetXml(
                    headers = bookHeaders,
                    rows = bookRows,
                    colWidths = listOf(14, 34, 24, 10, 14, 26, 16),
                    numericColumnIndices = setOf(0, 3)
                )
            )
            zip.addEntry(
                "xl/worksheets/sheet4.xml",
                buildWorksheetXml(
                    headers = starHeaders,
                    rows = starRows,
                    colWidths = listOf(12, 26, 14) + List(categories.size) { 15 },
                    numericColumnIndices = (2 until starHeaders.size).toSet()
                )
            )
            zip.addEntry(
                "xl/worksheets/sheet5.xml",
                buildWorksheetXml(
                    headers = bankHeaders,
                    rows = bankRows,
                    colWidths = listOf(18, 44, 18, 18, 18, 18, 18, 18, 10, 34, 22),
                    numericColumnIndices = setOf(8)
                )
            )
        }
        return baos.toByteArray()
    }

    private fun ZipOutputStream.addEntry(name: String, content: String) {
        putNextEntry(ZipEntry(name))
        write(content.toByteArray(Charsets.UTF_8))
        closeEntry()
    }

    private fun buildStylesXml(): String = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<fonts count="2">
  <font><sz val="11"/><name val="Calibri"/></font>
  <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font>
</fonts>
<fills count="4">
  <fill><patternFill patternType="none"/></fill>
  <fill><patternFill patternType="gray125"/></fill>
  <fill><patternFill patternType="solid"><fgColor rgb="FF1A365D"/><bgColor indexed="64"/></patternFill></fill>
  <fill><patternFill patternType="solid"><fgColor rgb="FFF1F5F9"/><bgColor indexed="64"/></patternFill></fill>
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
<cellXfs count="3">
  <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
  <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center" wrapText="1"/></xf>
  <xf numFmtId="0" fontId="0" fillId="3" borderId="1" xfId="0" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
</cellXfs>
</styleSheet>"""

    private fun buildWorksheetXml(
        headers: List<String>,
        rows: List<List<String>>,
        colWidths: List<Int>,
        numericColumnIndices: Set<Int>
    ): String {
        val sb = StringBuilder(4096)
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append("<sheetViews><sheetView workbookViewId=\"0\"><pane ySplit=\"1\" topLeftCell=\"A2\" activePane=\"bottomLeft\" state=\"frozen\"/></sheetView></sheetViews>")
        sb.append("<cols>")
        colWidths.forEachIndexed { index, width ->
            val colNum = index + 1
            sb.append("""<col min="$colNum" max="$colNum" width="$width" customWidth="1"/>""")
        }
        sb.append("</cols>")
        sb.append("<sheetData>")

        // Header Row (row 1, style 1)
        sb.append("""<row r="1" ht="26" customHeight="1">""")
        headers.forEachIndexed { colIdx, text ->
            val ref = "${columnIndexToLetters(colIdx)}1"
            sb.append("""<c r="$ref" t="inlineStr" s="1"><is><t>${escapeXml(text)}</t></is></c>""")
        }
        sb.append("</row>")

        // Data Rows
        rows.forEachIndexed { rowIdx, row ->
            val excelRow = rowIdx + 2
            val styleId = if (rowIdx % 2 == 1) 2 else 0
            sb.append("""<row r="$excelRow">""")
            for (colIdx in headers.indices) {
                val value = row.getOrNull(colIdx).orEmpty()
                val ref = "${columnIndexToLetters(colIdx)}$excelRow"
                if (colIdx in numericColumnIndices && value.isNotBlank() && value.toDoubleOrNull() != null) {
                    sb.append("""<c r="$ref" s="$styleId"><v>$value</v></c>""")
                } else {
                    sb.append("""<c r="$ref" t="inlineStr" s="$styleId"><is><t>${escapeXml(value)}</t></is></c>""")
                }
            }
            sb.append("</row>")
        }

        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }

    private fun columnIndexToLetters(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n >= 0) {
            sb.append(('A'.code + (n % 26)).toChar())
            n = (n / 26) - 1
        }
        return sb.reverse().toString()
    }

    private fun escapeXml(input: String): String {
        val sb = StringBuilder(input.length + 16)
        for (ch in input) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                else -> {
                    if (ch.code >= 0x20 || ch == '\n' || ch == '\r' || ch == '\t') {
                        sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }
}
