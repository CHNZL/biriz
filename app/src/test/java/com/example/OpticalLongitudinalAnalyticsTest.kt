package com.example

import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalLongitudinalAnalyticsEngine
import com.example.data.model.OpticalSheetLayoutType
import com.example.data.model.OpticalStudentScanResult
import com.example.data.model.OpticalSubjectConfig
import com.example.data.model.Student
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OpticalLongitudinalAnalyticsTest {

    private fun makeExam(
        id: String,
        title: String,
        dateYmd: String,
        createdAt: Long,
        subjects: List<OpticalSubjectConfig>,
        keyMap: Map<String, List<String>>,
        mini: Boolean = false
    ): OpticalExamDefinition {
        return OpticalExamDefinition(
            id = id,
            classId = "cls_1",
            title = title,
            examDateYmd = dateYmd,
            subjects = subjects,
            choiceCount = 4,
            bookletCount = 1,
            layoutType = if (mini) OpticalSheetLayoutType.HALF_A5_TWO_UP else OpticalSheetLayoutType.FULL_A4,
            answerKeysByBooklet = mapOf("A" to keyMap),
            isPublishedToParents = true,
            publishedAt = createdAt,
            createdAt = createdAt,
            updatedAt = createdAt
        )
    }

    private fun makeScan(
        examId: String,
        studentId: String,
        name: String,
        number: String,
        answers: Map<String, List<String>>
    ): OpticalStudentScanResult {
        return OpticalStudentScanResult(
            id = "${examId}_$studentId",
            examId = examId,
            classId = "cls_1",
            studentId = studentId,
            studentName = name,
            studentNumber = number,
            booklet = "A",
            answersBySubject = answers
        )
    }

    @Test
    fun sortExamsNewestFirst_ordersDozensOfExamsByDateThenTimestamp() {
        val exams = (1..25).map { idx ->
            val day = ((idx - 1) % 28) + 1
            val month = if (idx <= 12) 10 else 11
            val ymd = String.format("2026-%02d-%02d", month, day)
            makeExam(
                id = "ex_$idx",
                title = "Deneme $idx",
                dateYmd = ymd,
                createdAt = idx * 1000L,
                subjects = listOf(OpticalSubjectConfig("mat", "Matematik", 4)),
                keyMap = mapOf("mat" to listOf("A", "B", "C", "D"))
            )
        }.shuffled()

        val sorted = OpticalLongitudinalAnalyticsEngine.sortExamsNewestFirst(exams)
        assertEquals(25, sorted.size)
        // En yeni tarih 2026-11-25 en başta, 2026-10-01 en sonda olmalı
        assertEquals("2026-11-25", sorted.first().examDateYmd)
        assertEquals("2026-10-01", sorted.last().examDateYmd)
        for (i in 0 until sorted.lastIndex) {
            assertTrue(sorted[i].examDateYmd >= sorted[i + 1].examDateYmd)
        }
    }

    @Test
    fun canonicalSubjectKey_mergesTurkishVariantsAcrossMiniAndFullExams() {
        assertEquals("turkce", OpticalLongitudinalAnalyticsEngine.canonicalSubjectKey("TÜRKÇE", "s1"))
        assertEquals("turkce", OpticalLongitudinalAnalyticsEngine.canonicalSubjectKey("Türkçe", "custom_99"))
        assertEquals("matematik", OpticalLongitudinalAnalyticsEngine.canonicalSubjectKey("Matematik", "m1"))
        assertEquals("matematik", OpticalLongitudinalAnalyticsEngine.canonicalSubjectKey("MATEMATİK", "m2"))
        assertEquals("fen", OpticalLongitudinalAnalyticsEngine.canonicalSubjectKey("Fen Bilimleri", "f1"))
        assertEquals("fen", OpticalLongitudinalAnalyticsEngine.canonicalSubjectKey("FEN", "f2"))
        assertEquals("sosyal", OpticalLongitudinalAnalyticsEngine.canonicalSubjectKey("Sosyal Bilgiler", "so1"))
    }

    @Test
    fun studentLongitudinalReport_computesHolisticAndSubjectGrowthAcrossExams() {
        val ex1 = makeExam(
            id = "ex1",
            title = "1. Deneme",
            dateYmd = "2026-10-01",
            createdAt = 1000L,
            subjects = listOf(
                OpticalSubjectConfig("tr_1", "TÜRKÇE", 4),
                OpticalSubjectConfig("mat_1", "MATEMATİK", 4)
            ),
            keyMap = mapOf(
                "tr_1" to listOf("A", "B", "C", "D"),
                "mat_1" to listOf("A", "B", "C", "D")
            )
        )
        val ex2 = makeExam(
            id = "ex2",
            title = "2. Mini Sınav",
            dateYmd = "2026-10-15",
            createdAt = 2000L,
            subjects = listOf(
                OpticalSubjectConfig("custom_tr", "Türkçe", 4),
                OpticalSubjectConfig("custom_mat", "Matematik", 4)
            ),
            keyMap = mapOf(
                "custom_tr" to listOf("A", "B", "C", "D"),
                "custom_mat" to listOf("A", "B", "C", "D")
            ),
            mini = true
        )

        // Öğrenci 1: Sınav 1'de Türkçe 4/4 (%100), Mat 1/4 (%25) -> Genel 62.5
        //            Sınav 2'de Türkçe 4/4 (%100), Mat 3/4 (%75) -> Genel 87.5 (+25 puan yükseliş!)
        val s1Ex1 = makeScan("ex1", "stu1", "Ali Yılmaz", "101", mapOf(
            "tr_1" to listOf("A", "B", "C", "D"),
            "mat_1" to listOf("A", "A", "A", "A")
        ))
        val s1Ex2 = makeScan("ex2", "stu1", "Ali Yılmaz", "101", mapOf(
            "custom_tr" to listOf("A", "B", "C", "D"),
            "custom_mat" to listOf("A", "B", "C", "A")
        ))
        // Sınıf arkadaşı (sınıf ortalaması için)
        val s2Ex1 = makeScan("ex1", "stu2", "Ayşe Demir", "102", mapOf(
            "tr_1" to listOf("A", "B", "A", "A"),
            "mat_1" to listOf("A", "B", "A", "A")
        ))
        val s2Ex2 = makeScan("ex2", "stu2", "Ayşe Demir", "102", mapOf(
            "custom_tr" to listOf("A", "B", "A", "A"),
            "custom_mat" to listOf("A", "B", "A", "A")
        ))

        val ex1WithStats = ex1.copy(publishedClassStats = OpticalExamAnalyticsEngine.buildPublishedClassStats(ex1, listOf(s1Ex1, s2Ex1)))
        val ex2WithStats = ex2.copy(publishedClassStats = OpticalExamAnalyticsEngine.buildPublishedClassStats(ex2, listOf(s1Ex2, s2Ex2)))

        val report = OpticalLongitudinalAnalyticsEngine.buildStudentLongitudinalReport(
            studentId = "stu1",
            studentName = "Ali Yılmaz",
            studentNumber = "101",
            exams = listOf(ex1WithStats, ex2WithStats),
            studentResultsByExamId = mapOf("ex1" to s1Ex1, "ex2" to s1Ex2)
        )

        assertEquals(2, report.participatedExamCount)
        assertEquals(75.0, report.overallAvgScore100, 0.01)
        assertEquals(25.0, report.lastExamDelta ?: 0.0, 0.01)
        // Geçmiş listesi en güncel (ex2) en başta olmalı
        assertEquals("ex2", report.examHistoryNewestFirst.first().exam.id)
        assertEquals("ex1", report.examTimelineChronological.first().exam.id)

        // Dersler farklı ID'lere rağmen 2 kanonik derste birleşmiş olmalı
        assertEquals(2, report.subjectProgressList.size)
        val turkce = report.subjectProgressList.firstOrNull { it.canonicalKey == "turkce" }
        val mat = report.subjectProgressList.firstOrNull { it.canonicalKey == "matematik" }
        assertNotNull(turkce)
        assertNotNull(mat)
        assertEquals(2, turkce!!.examCount)
        assertEquals(100.0, turkce.avgScorePercent, 0.01)
        assertEquals(50.0, mat!!.avgScorePercent, 0.01)
        assertEquals(50.0, mat.trendDeltaPercent ?: 0.0, 0.01)
        assertEquals("turkce", report.strongestSubject?.canonicalKey)
        assertEquals("matematik", report.focusSubject?.canonicalKey)
        assertEquals("matematik", report.mostImprovedSubject?.canonicalKey)
    }

    @Test
    fun classLongitudinalReport_aggregatesClassTrendAndStudentSummaries() {
        val ex1 = makeExam(
            id = "ex1",
            title = "Ekim Deneme",
            dateYmd = "2026-10-10",
            createdAt = 1000L,
            subjects = listOf(OpticalSubjectConfig("mat", "Matematik", 4)),
            keyMap = mapOf("mat" to listOf("A", "B", "C", "D"))
        )
        val ex2 = makeExam(
            id = "ex2",
            title = "Kasım Deneme",
            dateYmd = "2026-11-10",
            createdAt = 2000L,
            subjects = listOf(OpticalSubjectConfig("mat2", "MATEMATİK", 4)),
            keyMap = mapOf("mat2" to listOf("A", "B", "C", "D"))
        )
        val roster = listOf(
            Student(id = "stu1", fullName = "Ali Yılmaz", studentNumber = "101", gender = "ERKEK"),
            Student(id = "stu2", fullName = "Zeynep Kaya", studentNumber = "102", gender = "KIZ"),
            Student(id = "stu3", fullName = "Mert Can", studentNumber = "103", gender = "ERKEK")
        )
        val resultsByExam = mapOf(
            "ex1" to listOf(
                makeScan("ex1", "stu1", "Ali Yılmaz", "101", mapOf("mat" to listOf("A", "B", "A", "A"))), // 50
                makeScan("ex1", "stu2", "Zeynep Kaya", "102", mapOf("mat" to listOf("A", "B", "C", "D"))) // 100
            ),
            "ex2" to listOf(
                makeScan("ex2", "stu1", "Ali Yılmaz", "101", mapOf("mat2" to listOf("A", "B", "C", "D"))), // 100
                makeScan("ex2", "stu2", "Zeynep Kaya", "102", mapOf("mat2" to listOf("A", "B", "C", "D")))  // 100
            )
        )

        val classReport = OpticalLongitudinalAnalyticsEngine.buildClassLongitudinalReport(
            exams = listOf(ex1, ex2),
            resultsByExamId = resultsByExam,
            rosterStudents = roster
        )

        assertEquals(2, classReport.evaluatedExamCount)
        assertEquals(4, classReport.totalScannedSheets)
        assertEquals(87.5, classReport.overallClassAvgScore100, 0.01) // (75 + 100)/2
        assertEquals(25.0, classReport.classTrendDelta ?: 0.0, 0.01) // 100 - 75
        assertEquals("ex2", classReport.examHistoryNewestFirst.first().exam.id)
        assertEquals(3, classReport.studentSummaries.size)
        val ali = classReport.studentSummaries.first { it.studentId == "stu1" }
        assertEquals(75.0, ali.avgScore100, 0.01)
        assertEquals(50.0, ali.trendDelta ?: 0.0, 0.01)
        val mert = classReport.studentSummaries.first { it.studentId == "stu3" }
        assertEquals(0, mert.participatedCount)
    }
}
