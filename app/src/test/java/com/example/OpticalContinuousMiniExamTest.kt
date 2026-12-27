package com.example

import com.example.data.model.OpticalAnswerKeyShareHelper
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalExamPreset
import com.example.data.model.OpticalPenaltyRule
import com.example.data.model.OpticalSheetLayoutType
import com.example.data.model.OpticalStudentScanResult
import com.example.data.model.OpticalSubjectConfig
import com.example.ui.screens.OpticalExamEditorSnapshot
import com.example.ui.screens.hasOpticalExamEditorChanges
import com.example.util.OpticalSheetGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpticalContinuousMiniExamTest {

    private fun buildUserMixed12MiniExam(
        layoutType: OpticalSheetLayoutType = OpticalSheetLayoutType.HALF_A5_TWO_UP,
        continuousNumbering: Boolean = true
    ): OpticalExamDefinition {
        return OpticalExamDefinition(
            id = "mini_cont_12",
            classId = "class_1",
            title = "Karma Mini Sınav",
            gradeBadge = "4. SINIF",
            subjects = listOf(
                OpticalSubjectConfig("turkce", "TÜRKÇE", 5),
                OpticalSubjectConfig("matematik", "MATEMATİK", 3),
                OpticalSubjectConfig("sosyal", "SOSYAL BİLGİLER", 2),
                OpticalSubjectConfig("fen", "FEN BİLİMLERİ", 2)
            ),
            choiceCount = 4,
            bookletCount = 1,
            layoutType = layoutType,
            continuousNumbering = continuousNumbering,
            answerKeysByBooklet = mapOf(
                "A" to mapOf(
                    "turkce" to listOf("A", "B", "C", "D", "A"),
                    "matematik" to listOf("B", "C", "D"),
                    "sosyal" to listOf("A", "D"),
                    "fen" to listOf("C", "B")
                )
            )
        )
    }

    @Test
    fun continuousMiniExam_numberingHelpersAndSubtitle_matchUserScenario() {
        val exam = buildUserMixed12MiniExam()

        assertTrue(exam.isHalfSheetTwoUp)
        assertTrue(exam.isContinuousMiniExam)
        assertEquals(12, exam.totalQuestions)

        assertEquals(1, exam.subjectStartQuestionNumber("turkce"))
        assertEquals(6, exam.subjectStartQuestionNumber("matematik"))
        assertEquals(9, exam.subjectStartQuestionNumber("sosyal"))
        assertEquals(11, exam.subjectStartQuestionNumber("fen"))

        assertEquals("1-5", exam.subjectQuestionRangeLabel("turkce"))
        assertEquals("6-8", exam.subjectQuestionRangeLabel("matematik"))
        assertEquals("9-10", exam.subjectQuestionRangeLabel("sosyal"))
        assertEquals("11-12", exam.subjectQuestionRangeLabel("fen"))

        assertEquals(1, exam.displayQuestionNumber("turkce", 0))
        assertEquals(5, exam.displayQuestionNumber("turkce", 4))
        assertEquals(6, exam.displayQuestionNumber("matematik", 0))
        assertEquals(8, exam.displayQuestionNumber("matematik", 2))
        assertEquals(9, exam.displayQuestionNumber("sosyal", 0))
        assertEquals(10, exam.displayQuestionNumber("sosyal", 1))
        assertEquals(11, exam.displayQuestionNumber("fen", 0))
        assertEquals(12, exam.displayQuestionNumber("fen", 1))

        assertEquals(
            "TÜRKÇE (1-5) • MATEMATİK (6-8) • SOSYAL BİLGİLER (9-10) • FEN BİLİMLERİ (11-12)",
            exam.effectiveSubjectsSubtitle
        )

        val resolved6 = exam.resolveGlobalQuestion(5) // 0-based index 5 -> 6. soru (Matematik 1. soru)
        assertNotNull(resolved6)
        assertEquals("matematik", resolved6!!.first.id)
        assertEquals(0, resolved6.second)

        val resolved12 = exam.resolveGlobalQuestion(11) // 0-based index 11 -> 12. soru (Fen 2. soru)
        assertNotNull(resolved12)
        assertEquals("fen", resolved12!!.first.id)
        assertEquals(1, resolved12.second)
        assertNull(exam.resolveGlobalQuestion(12))
    }

    @Test
    fun continuousMiniExam_singleQuestionSubjectRangeLabel_showsSingleNumber() {
        val exam = OpticalExamDefinition(
            id = "mini_single_q",
            classId = "c1",
            title = "Kısa Karma",
            subjects = listOf(
                OpticalSubjectConfig("turkce", "TÜRKÇE", 3),
                OpticalSubjectConfig("matematik", "MATEMATİK", 1),
                OpticalSubjectConfig("fen", "FEN BİLİMLERİ", 2)
            ),
            layoutType = OpticalSheetLayoutType.HALF_A5_TWO_UP,
            continuousNumbering = true
        )

        assertEquals("1-3", exam.subjectQuestionRangeLabel("turkce"))
        assertEquals("4", exam.subjectQuestionRangeLabel("matematik"))
        assertEquals("5-6", exam.subjectQuestionRangeLabel("fen"))
    }

    @Test
    fun fullA4Exam_ignoresContinuousNumberingFlag_staysSubjectSeparated() {
        val exam = buildUserMixed12MiniExam(
            layoutType = OpticalSheetLayoutType.FULL_A4,
            continuousNumbering = true
        )

        assertFalse(exam.isHalfSheetTwoUp)
        assertFalse(exam.isContinuousMiniExam)
        assertEquals(1, exam.displayQuestionNumber("turkce", 0))
        assertEquals(1, exam.displayQuestionNumber("matematik", 0))
        assertEquals(1, exam.displayQuestionNumber("sosyal", 0))
        assertEquals(1, exam.displayQuestionNumber("fen", 0))
        assertEquals("3 soru", exam.subjectQuestionRangeLabel("matematik"))
        assertEquals(
            "TÜRKÇE (5) • MATEMATİK (3) • SOSYAL BİLGİLER (2) • FEN BİLİMLERİ (2)",
            exam.effectiveSubjectsSubtitle
        )

        val layout = OpticalSheetGeometry.computeLayout(exam)
        assertFalse(layout.isHalfSheet)
        assertNull(layout.continuousLegendRect)
        assertEquals(4, layout.answerColumns.size)
        assertEquals(1, layout.answerColumns[1].rows.first().questionNumber)
    }

    @Test
    fun continuousMiniExam_12QuestionsGeometry_usesSingleErgonomicColumnWithLegendAndExactSubjectMapping() {
        val exam = buildUserMixed12MiniExam()
        val layout = OpticalSheetGeometry.computeLayout(exam)

        assertTrue(layout.isHalfSheet)
        assertEquals(1, layout.answerColumns.size)
        assertNotNull(layout.continuousLegendRect)

        val col = layout.answerColumns.first()
        assertEquals("CEVAPLAR (1-12)", col.titleText)
        assertEquals(12, col.rows.size)
        assertEquals((1..12).toList(), col.rows.map { it.questionNumber })

        // Verify each row maps back to exact subject and 0-based local index for OMR scanning
        assertEquals("turkce", col.rows[0].subjectId)
        assertEquals(0, col.rows[0].questionIndex)
        assertEquals("turkce", col.rows[4].subjectId)
        assertEquals(4, col.rows[4].questionIndex)

        assertEquals("matematik", col.rows[5].subjectId)
        assertEquals(0, col.rows[5].questionIndex)
        assertEquals("matematik", col.rows[7].subjectId)
        assertEquals(2, col.rows[7].questionIndex)

        assertEquals("sosyal", col.rows[8].subjectId)
        assertEquals(0, col.rows[8].questionIndex)
        assertEquals("sosyal", col.rows[9].subjectId)
        assertEquals(1, col.rows[9].questionIndex)

        assertEquals("fen", col.rows[10].subjectId)
        assertEquals(0, col.rows[10].questionIndex)
        assertEquals("fen", col.rows[11].subjectId)
        assertEquals(1, col.rows[11].questionIndex)

        val grouped = layout.allQuestionRowsBySubject()
        assertEquals(5, grouped["turkce"]?.size)
        assertEquals(3, grouped["matematik"]?.size)
        assertEquals(2, grouped["sosyal"]?.size)
        assertEquals(2, grouped["fen"]?.size)

        // Ensure bubbles and legend stay strictly inside inner optical frame
        val legend = layout.continuousLegendRect!!
        assertTrue(legend.left > col.rect.right)
        assertTrue(legend.right <= layout.frameLeft + layout.frameW)
        col.rows.forEach { row ->
            row.bubbles.forEach { b ->
                assertTrue(b.x - b.radius >= layout.frameLeft)
                assertTrue(b.x + b.radius <= layout.frameLeft + layout.frameW)
                assertTrue(b.y - b.radius >= layout.frameTop)
                assertTrue(b.y + b.radius <= layout.frameTop + layout.frameH)
            }
        }
    }

    @Test
    fun continuousMiniExam_preset20QuestionsGeometry_splitsIntoTwoBalancedColumns() {
        val exam = OpticalExamDefinition.fromPreset("c1", null, OpticalExamPreset.MINI_CONTINUOUS_MIXED)
        assertTrue(exam.isContinuousMiniExam)
        assertEquals(20, exam.totalQuestions)

        val layout = OpticalSheetGeometry.computeLayout(exam)
        assertTrue(layout.isHalfSheet)
        assertNull(layout.continuousLegendRect)
        assertEquals(2, layout.answerColumns.size)
        assertEquals("CEVAPLAR (1-10)", layout.answerColumns[0].titleText)
        assertEquals("CEVAPLAR (11-20)", layout.answerColumns[1].titleText)

        val allRows = layout.answerColumns.flatMap { it.rows }
        assertEquals((1..20).toList(), allRows.map { it.questionNumber })
        assertEquals("turkce", allRows[0].subjectId)
        assertEquals("matematik", allRows[5].subjectId)
        assertEquals("sosyal", allRows[10].subjectId)
        assertEquals("fen", allRows[15].subjectId)
    }

    @Test
    fun continuousMiniExam_analyticsAndShareText_useContinuousNumbersWithSubjectBreakdown() {
        val exam = buildUserMixed12MiniExam()
        val scan = OpticalStudentScanResult(
            id = "s1",
            examId = exam.id,
            classId = exam.classId,
            studentId = "stu_1",
            studentNumber = "101",
            studentName = "Ali Yılmaz",
            booklet = "A",
            answersBySubject = mapOf(
                "turkce" to listOf("A", "B", "C", "D", "A"),     // 5/5 correct
                "matematik" to listOf("B", "A", "D"),            // 2/3 correct, 1 wrong (Q7)
                "sosyal" to listOf("A", ""),                     // 1/2 correct, 1 blank (Q10)
                "fen" to listOf("C", "B")                        // 2/2 correct
            )
        )

        val eval = OpticalExamAnalyticsEngine.evaluateClass(exam, listOf(scan))
        assertEquals(1, eval.evaluations.size)
        val stuEval = eval.evaluations.first()
        assertEquals(10, stuEval.totalCorrect)
        assertEquals(1, stuEval.totalWrong)
        assertEquals(1, stuEval.totalBlank)

        val matScore = stuEval.subjectScores.first { it.subjectId == "matematik" }
        assertEquals(2, matScore.correct)
        assertEquals(1, matScore.wrong)
        assertEquals(0, matScore.blank)

        // Item analyses preserve global continuous questionNumber 1..12 across subjects
        assertEquals((1..12).toList(), eval.itemAnalyses.map { it.questionNumber })
        val q7 = eval.itemAnalyses.first { it.questionNumber == 7 }
        assertEquals("matematik", q7.subjectId)
        assertEquals("C", q7.correctChoice)
        assertEquals(1, q7.wrongCount)

        // Share text includes ranges and continuous question numbers
        val shareText = OpticalAnswerKeyShareHelper.buildShareText(
            exam = exam,
            classRoomName = "4-A",
            booklets = listOf("A")
        )
        assertTrue(shareText.contains("TÜRKÇE (1-5 • 5 Soru)"))
        assertTrue(shareText.contains("MATEMATİK (6-8 • 3 Soru)"))
        assertTrue(shareText.contains("6-B"))
        assertTrue(shareText.contains("8-D"))
        assertTrue(shareText.contains("SOSYAL BİLGİLER (9-10 • 2 Soru)"))
        assertTrue(shareText.contains("9-A"))
        assertTrue(shareText.contains("FEN BİLİMLERİ (11-12 • 2 Soru)"))
        assertTrue(shareText.contains("11-C"))
        assertTrue(shareText.contains("12-B"))
    }

    @Test
    fun editorChangesDetection_detectsContinuousToggleAndSubjectReordering() {
        val subjects = listOf(
            OpticalSubjectConfig("turkce", "TÜRKÇE", 5),
            OpticalSubjectConfig("matematik", "MATEMATİK", 3)
        )
        val base = OpticalExamEditorSnapshot(
            title = "Mini Karma",
            gradeBadge = "4. SINIF",
            examDateYmd = "2026-12-27",
            choiceCount = 4,
            bookletCount = 1,
            penaltyRule = OpticalPenaltyRule.NONE,
            layoutType = OpticalSheetLayoutType.HALF_A5_TWO_UP,
            continuousNumbering = false,
            subjects = subjects
        )

        assertFalse(hasOpticalExamEditorChanges(base, base.copy()))
        assertTrue(hasOpticalExamEditorChanges(base, base.copy(continuousNumbering = true)))
        assertTrue(hasOpticalExamEditorChanges(base, base.copy(subjects = subjects.reversed())))
    }
}
