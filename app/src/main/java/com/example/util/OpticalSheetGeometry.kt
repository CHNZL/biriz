package com.example.util

import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalSubjectConfig

/**
 * Tek Merkezli Optik Form Geometri Motoru (Single Source of Truth).
 *
 * Hem PDF vektör üreticisi (`OpticalSheetPdfGenerator`) hem de Kamera/Fotoğraf OMR okuyucusu
 * (`OpticalOmrScannerEngine`) bütün baloncukların merkez ve yarıçaplarını birebir bu sınıftan alır.
 * 4 köşedeki konsantrik hizalama işaretleri (fiducials) normalize koordinat sistemini tanımlar:
 *   u ∈ [0, 1] -> TL.x .. TR.x
 *   v ∈ [0, 1] -> TL.y .. BL.y
 * Bu sayede çizim ile okuma arasında 0 piksel kayma garantisi sağlanır.
 */
object OpticalSheetGeometry {

    const val PAGE_W = 595f
    const val PAGE_H = 842f

    // 4 köşedeki konsantrik kare hizalama işaretlerinin merkezleri (A4 pt)
    const val FIDUCIAL_MARGIN_X = 24f
    const val FIDUCIAL_MARGIN_Y = 24f
    const val FIDUCIAL_OUTER_HALF = 7.5f
    const val FIDUCIAL_MID_HALF = 4.8f
    const val FIDUCIAL_INNER_HALF = 2.4f

    const val FRAME_LEFT = FIDUCIAL_MARGIN_X
    const val FRAME_TOP = FIDUCIAL_MARGIN_Y
    const val FRAME_RIGHT = PAGE_W - FIDUCIAL_MARGIN_X
    const val FRAME_BOTTOM = PAGE_H - FIDUCIAL_MARGIN_Y
    const val FRAME_W = FRAME_RIGHT - FRAME_LEFT // 547f
    const val FRAME_H = FRAME_BOTTOM - FRAME_TOP // 794f

    // İçerik güvenli alanı (köşe işaretleriyle 10+ pt boşluk)
    const val CONTENT_LEFT = 42f
    const val CONTENT_RIGHT = PAGE_W - 42f // 553f
    const val CONTENT_W = CONTENT_RIGHT - CONTENT_LEFT // 511f

    // Yatay bölümler (A4 pt)
    const val HEADER_TOP = 24f
    const val HEADER_BOTTOM = 76f
    const val QR_SIZE = 46f
    const val QR_LEFT = CONTENT_RIGHT - QR_SIZE // 507f
    const val QR_TOP = 26f

    const val UPPER_TOP = 82f
    const val UPPER_BOTTOM = 456f

    const val NAME_LEFT = CONTENT_LEFT // 42f
    const val NAME_RIGHT = 348f
    const val NAME_W = NAME_RIGHT - NAME_LEFT // 306f
    const val NAME_COLS = 20

    const val RIGHT_COL_LEFT = 356f
    const val RIGHT_COL_RIGHT = CONTENT_RIGHT // 553f
    const val RIGHT_COL_W = RIGHT_COL_RIGHT - RIGHT_COL_LEFT // 197f

    const val ANSWER_TOP = 464f
    const val ANSWER_BOTTOM = 798f

    const val OKUL_NO_DIGITS = 4
    val SECTION_LETTERS = listOf("A", "B", "C", "D", "E", "F", "G", "H", "I", "K")

    data class RectBox(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float
    ) {
        val width: Float get() = right - left
        val height: Float get() = bottom - top
        val centerX: Float get() = (left + right) * 0.5f
        val centerY: Float get() = (top + bottom) * 0.5f
    }

    data class BubbleSpec(
        val x: Float,
        val y: Float,
        val radius: Float,
        val label: String
    ) {
        val u: Float get() = (x - FRAME_LEFT) / FRAME_W
        val v: Float get() = (y - FRAME_TOP) / FRAME_H
        val radiusU: Float get() = radius / FRAME_W
        val radiusV: Float get() = radius / FRAME_H
    }

    data class QuestionRowSpec(
        val subjectId: String,
        val subjectName: String,
        val questionIndex: Int, // 0-based
        val questionNumber: Int, // 1-based
        val rowTop: Float,
        val rowBottom: Float,
        val numberX: Float,
        val bubbles: List<BubbleSpec>
    )

    data class AnswerColumnSpec(
        val columnIndex: Int,
        val subjectId: String,
        val subjectName: String,
        val titleText: String,
        val rect: RectBox,
        val headerBottom: Float,
        val rows: List<QuestionRowSpec>
    )

    data class OpticalSheetLayout(
        val exam: OpticalExamDefinition,
        val fiducials: List<Pair<Float, Float>>, // TL, TR, BL, BR
        val qrRect: RectBox,
        val nameBoxRect: RectBox,
        val nameHeaderBottom: Float,
        val nameLetterBoxesBottom: Float,
        val nameBubblesByCol: List<List<BubbleSpec>>, // 20 cols x 29 letters
        val studentInfoRect: RectBox,
        val okulNoRect: RectBox,
        val okulNoHeaderBottom: Float,
        val okulNoBubblesByDigit: List<List<BubbleSpec>>, // 4 digits x 10 (0..9)
        val classSectionRect: RectBox,
        val classSectionHeaderBottom: Float,
        val gradeBubbles: List<BubbleSpec>, // 1..4 (or 1..8)
        val sectionBubbles: List<BubbleSpec>, // A..K
        val genderRect: RectBox,
        val genderHeaderBottom: Float,
        val genderBubbles: List<BubbleSpec>, // K, E
        val bookletRect: RectBox,
        val bookletHeaderBottom: Float,
        val bookletBubbles: List<BubbleSpec>, // A..D (based on exam.bookletCount)
        val instructionRect: RectBox,
        val answerAreaRect: RectBox,
        val answerColumns: List<AnswerColumnSpec>
    ) {
        fun allQuestionRowsBySubject(): Map<String, List<QuestionRowSpec>> {
            val map = linkedMapOf<String, MutableList<QuestionRowSpec>>()
            answerColumns.forEach { col ->
                col.rows.forEach { row ->
                    map.getOrPut(row.subjectId) { mutableListOf() }.add(row)
                }
            }
            return map.mapValues { (_, list) -> list.sortedBy { it.questionIndex } }
        }
    }

    fun computeLayout(exam: OpticalExamDefinition): OpticalSheetLayout {
        val fiducials = listOf(
            FRAME_LEFT to FRAME_TOP,
            FRAME_RIGHT to FRAME_TOP,
            FRAME_LEFT to FRAME_BOTTOM,
            FRAME_RIGHT to FRAME_BOTTOM
        )
        val qrRect = RectBox(QR_LEFT, QR_TOP, QR_LEFT + QR_SIZE, QR_TOP + QR_SIZE)

        // 1. Sol Üst: ADI SOYADI (20 sütun x 29 Türkçe harf)
        val nameRect = RectBox(NAME_LEFT, UPPER_TOP, NAME_RIGHT, UPPER_BOTTOM)
        val nameHeaderBottom = UPPER_TOP + 16f
        val nameLetterBoxesBottom = nameHeaderBottom + 13f
        val nameGridTop = nameLetterBoxesBottom + 2f
        val nameGridH = (UPPER_BOTTOM - 3f) - nameGridTop
        val letterCount = OpticalExamAnalyticsEngine.TURKISH_ALPHABET.size // 29
        val nameRowH = nameGridH / letterCount.toFloat()
        val nameColW = (NAME_W - 6f) / NAME_COLS.toFloat()
        val nameRadius = minOf(nameRowH * 0.40f, nameColW * 0.36f).coerceIn(3.8f, 4.7f)

        val nameBubblesByCol = List(NAME_COLS) { col ->
            val cx = NAME_LEFT + 3f + (col + 0.5f) * nameColW
            List(letterCount) { row ->
                val cy = nameGridTop + (row + 0.5f) * nameRowH
                BubbleSpec(
                    x = cx,
                    y = cy,
                    radius = nameRadius,
                    label = OpticalExamAnalyticsEngine.TURKISH_ALPHABET[row].toString()
                )
            }
        }

        // 2. Sağ Üst: ÖĞRENCİ BİLGİLERİ kutusu
        val studentInfoRect = RectBox(RIGHT_COL_LEFT, UPPER_TOP, RIGHT_COL_RIGHT, 200f)

        // 3. Sağ Orta: OKUL NO (4 sütun x 10 rakam) | SINIF/ŞUBE | CİNSİYET & KİTAPÇIK
        val midTop = 206f
        val midBottom = 386f

        val okulNoRect = RectBox(RIGHT_COL_LEFT, midTop, RIGHT_COL_LEFT + 78f, midBottom)
        val okulNoHeaderBottom = midTop + 16f
        val okulNoGridTop = okulNoHeaderBottom + 4f
        val okulNoRowH = (midBottom - 4f - okulNoGridTop) / 10f
        val okulNoColW = (okulNoRect.width - 6f) / OKUL_NO_DIGITS.toFloat()
        val okulNoRadius = minOf(okulNoRowH * 0.40f, okulNoColW * 0.36f).coerceIn(4.6f, 5.6f)
        val okulNoBubblesByDigit = List(OKUL_NO_DIGITS) { d ->
            val cx = okulNoRect.left + 3f + (d + 0.5f) * okulNoColW
            List(10) { digit ->
                val cy = okulNoGridTop + (digit + 0.5f) * okulNoRowH
                BubbleSpec(cx, cy, okulNoRadius, digit.toString())
            }
        }

        val csLeft = okulNoRect.right + 5f
        val classSectionRect = RectBox(csLeft, midTop, csLeft + 56f, midBottom)
        val csHeaderBottom = midTop + 16f
        val csSubHeaderBottom = csHeaderBottom + 11f
        val csGridTop = csSubHeaderBottom + 3f
        val csRowH = (midBottom - 4f - csGridTop) / 10f
        val csRadius = minOf(csRowH * 0.40f, 5.1f)
        val gradeColX = classSectionRect.left + classSectionRect.width * 0.27f
        val sectionColX = classSectionRect.left + classSectionRect.width * 0.73f
        val gradeBubbles = (1..8).mapIndexed { idx, g ->
            BubbleSpec(gradeColX, csGridTop + (idx + 0.5f) * csRowH, csRadius, g.toString())
        }
        val sectionBubbles = SECTION_LETTERS.mapIndexed { idx, sec ->
            BubbleSpec(sectionColX, csGridTop + (idx + 0.5f) * csRowH, csRadius, sec)
        }

        val gkLeft = classSectionRect.right + 5f
        val genderRect = RectBox(gkLeft, midTop, RIGHT_COL_RIGHT, midTop + 50f)
        val genderHeaderBottom = midTop + 16f
        val genderCy = (genderHeaderBottom + genderRect.bottom) * 0.5f
        val genderBubbles = listOf(
            BubbleSpec(genderRect.left + genderRect.width * 0.30f, genderCy, 6.2f, "K"),
            BubbleSpec(genderRect.left + genderRect.width * 0.70f, genderCy, 6.2f, "E")
        )

        val bookletRect = RectBox(gkLeft, genderRect.bottom + 6f, RIGHT_COL_RIGHT, midBottom)
        val bookletHeaderBottom = bookletRect.top + 16f
        val booklets = exam.bookletLetters
        val bookletGridTop = bookletHeaderBottom + 6f
        val bookletSlotH = (bookletRect.bottom - 6f - bookletGridTop) / booklets.size.coerceAtLeast(1).toFloat()
        val bookletRadius = minOf(bookletSlotH * 0.34f, 6.6f).coerceIn(5.2f, 6.6f)
        val bookletBubbles = booklets.mapIndexed { idx, letter ->
            val cy = bookletGridTop + (idx + 0.5f) * bookletSlotH
            BubbleSpec(bookletRect.left + bookletRect.width * 0.64f, cy, bookletRadius, letter)
        }

        // 4. Sağ Alt: DOĞRU / YANLIŞ Kodlama Yönergesi
        val instructionRect = RectBox(RIGHT_COL_LEFT, midBottom + 6f, RIGHT_COL_RIGHT, UPPER_BOTTOM)

        // 5. Alt Bölüm: DİNAMİK DERS & CEVAP ALANI
        val answerAreaRect = RectBox(CONTENT_LEFT, ANSWER_TOP, CONTENT_RIGHT, ANSWER_BOTTOM)
        val answerColumns = buildAnswerColumns(exam, answerAreaRect)

        return OpticalSheetLayout(
            exam = exam,
            fiducials = fiducials,
            qrRect = qrRect,
            nameBoxRect = nameRect,
            nameHeaderBottom = nameHeaderBottom,
            nameLetterBoxesBottom = nameLetterBoxesBottom,
            nameBubblesByCol = nameBubblesByCol,
            studentInfoRect = studentInfoRect,
            okulNoRect = okulNoRect,
            okulNoHeaderBottom = okulNoHeaderBottom,
            okulNoBubblesByDigit = okulNoBubblesByDigit,
            classSectionRect = classSectionRect,
            classSectionHeaderBottom = csHeaderBottom,
            gradeBubbles = gradeBubbles,
            sectionBubbles = sectionBubbles,
            genderRect = genderRect,
            genderHeaderBottom = genderHeaderBottom,
            genderBubbles = genderBubbles,
            bookletRect = bookletRect,
            bookletHeaderBottom = bookletHeaderBottom,
            bookletBubbles = bookletBubbles,
            instructionRect = instructionRect,
            answerAreaRect = answerAreaRect,
            answerColumns = answerColumns
        )
    }

    /**
     * Dersleri ve soru sayılarını en okunaklı, taşmasız sütunlara böler:
     * - 1 ders > 20 soru ise otomatik 2 sütuna (1-20, 21-40) böler ki baloncuklar iri kalsın!
     * - 2..6 ders olduğunda her dersi düzenli yan yana sütunlara yerleştirir.
     */
    private fun buildAnswerColumns(
        exam: OpticalExamDefinition,
        area: RectBox
    ): List<AnswerColumnSpec> {
        data class ColumnChunk(
            val subject: OpticalSubjectConfig,
            val startIndex: Int,
            val count: Int,
            val title: String
        )

        val chunks = mutableListOf<ColumnChunk>()
        val safeSubjects = exam.subjects.ifEmpty {
            listOf(OpticalSubjectConfig("genel", "GENEL TEST", 20))
        }

        // Tek ders ve >20 soru varsa 2 veya 3 sütuna dengeli böl
        if (safeSubjects.size == 1 && safeSubjects[0].questionCount > 20) {
            val s = safeSubjects[0]
            val perCol = if (s.questionCount <= 40) (s.questionCount + 1) / 2 else 20
            var offset = 0
            while (offset < s.questionCount) {
                val cnt = minOf(perCol, s.questionCount - offset)
                val endNum = offset + cnt
                chunks.add(
                    ColumnChunk(
                        subject = s,
                        startIndex = offset,
                        count = cnt,
                        title = "${s.name.uppercase()} (${offset + 1}-$endNum)"
                    )
                )
                offset += cnt
            }
        } else {
            // Çoklu ders: Her ders 25 soruya kadar tek sütun; >25 ise 2 sütuna böl (toplam max 6 sütun)
            safeSubjects.forEach { s ->
                val qCount = s.questionCount.coerceIn(1, 50)
                if (qCount > 25 && safeSubjects.size <= 3) {
                    val first = (qCount + 1) / 2
                    val second = qCount - first
                    chunks.add(ColumnChunk(s, 0, first, "${s.name.uppercase()} (1-$first)"))
                    chunks.add(ColumnChunk(s, first, second, "${s.name.uppercase()} (${first + 1}-$qCount)"))
                } else {
                    chunks.add(ColumnChunk(s, 0, qCount, s.name.uppercase()))
                }
            }
        }

        val colCount = chunks.size.coerceAtLeast(1)
        val colW = area.width / colCount.toFloat()
        val headerH = 18f
        val maxRows = chunks.maxOf { it.count }.coerceAtLeast(10)
        val gridH = (area.height - headerH - 4f)
        val rowH = (gridH / maxRows.toFloat()).coerceAtMost(22f)
        val choices = exam.choiceLetters

        return chunks.mapIndexed { colIdx, chunk ->
            val left = area.left + colIdx * colW
            val right = left + colW
            val rect = RectBox(left, area.top, right, area.bottom)
            val headerBottom = area.top + headerH
            val numAreaW = if (colCount >= 5) 17f else 24f
            val bubblesLeft = left + numAreaW + 4f
            val bubblesRight = right - 6f
            val bubbleSpanW = (bubblesRight - bubblesLeft).coerceAtLeast(36f)
            val bubbleStep = bubbleSpanW / choices.size.toFloat()
            val radius = minOf(rowH * 0.39f, bubbleStep * 0.38f).coerceIn(3.9f, 6.0f)

            val rows = List(chunk.count) { localRow ->
                val rTop = headerBottom + 2f + localRow * rowH
                val rBottom = rTop + rowH
                val cy = (rTop + rBottom) * 0.5f
                val qIdx = chunk.startIndex + localRow
                val bubbles = choices.mapIndexed { cIdx, letter ->
                    val cx = bubblesLeft + (cIdx + 0.5f) * bubbleStep
                    BubbleSpec(x = cx, y = cy, radius = radius, label = letter)
                }
                QuestionRowSpec(
                    subjectId = chunk.subject.id,
                    subjectName = chunk.subject.name,
                    questionIndex = qIdx,
                    questionNumber = qIdx + 1,
                    rowTop = rTop,
                    rowBottom = rBottom,
                    numberX = left + numAreaW * 0.55f,
                    bubbles = bubbles
                )
            }

            AnswerColumnSpec(
                columnIndex = colIdx,
                subjectId = chunk.subject.id,
                subjectName = chunk.subject.name,
                titleText = chunk.title,
                rect = rect,
                headerBottom = headerBottom,
                rows = rows
            )
        }
    }

    /**
     * Form üzerindeki QR kod metnini üretir ve geri ayrıştırır.
     * Format: `BIRIZ_OMR|1|<examId>|<studentId>|<studentNumber>`
     */
    fun encodeFormQrPayload(
        examId: String,
        studentId: String = "",
        studentNumber: String = ""
    ): String {
        val cleanExam = examId.replace("|", "").trim()
        val cleanSt = studentId.replace("|", "").trim()
        val cleanNo = studentNumber.replace("|", "").trim()
        return "BIRIZ_OMR|1|$cleanExam|$cleanSt|$cleanNo"
    }

    data class DecodedFormQr(
        val examId: String,
        val studentId: String,
        val studentNumber: String
    )

    fun decodeFormQrPayload(raw: String?): DecodedFormQr? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.trim().split("|")
        if (parts.size < 3 || parts[0] != "BIRIZ_OMR") return null
        val examId = parts.getOrNull(2)?.trim().orEmpty()
        if (examId.isBlank()) return null
        return DecodedFormQr(
            examId = examId,
            studentId = parts.getOrNull(3)?.trim().orEmpty(),
            studentNumber = parts.getOrNull(4)?.trim().orEmpty()
        )
    }
}
