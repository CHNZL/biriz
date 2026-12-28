package com.example

import com.example.data.model.LinkedParentAccount
import com.example.data.model.OpticalExamAnalyticsEngine
import com.example.data.model.OpticalExamDefinition
import com.example.data.model.OpticalLongitudinalAnalyticsEngine
import com.example.data.model.OpticalRemediationBridgeHelper
import com.example.data.model.OpticalSheetLayoutType
import com.example.data.model.OpticalStudentScanResult
import com.example.data.model.OpticalSubjectConfig
import com.example.data.model.Student
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

    @Test
    fun teacherLongitudinalSyncPlan_skipsWhenFreshAndSelectsOnlyUpdatedExams() {
        val baseSubjects = listOf(OpticalSubjectConfig("mat", "Matematik", 4))
        val key = mapOf("mat" to listOf("A", "B", "C", "D"))
        val syncTs = 10_000_000L
        val exams = (1..10).map { idx ->
            makeExam(
                id = "ex_$idx",
                title = "Deneme $idx",
                dateYmd = "2026-10-${idx.toString().padStart(2, '0')}",
                createdAt = syncTs - 100_000L + idx * 1000L,
                subjects = baseSubjects,
                keyMap = key
            ).copy(updatedAt = syncTs - 50_000L)
        }
        val localMap = exams.associate { ex ->
            ex.id to listOf(makeScan(ex.id, "stu1", "Ali", "101", mapOf("mat" to listOf("A", "B", "C", "D"))))
        }

        // 1) Değişiklik yok + nabız değişmedi -> 0 okuma (SKIP_CACHE_FRESH)
        val freshPlan = com.example.data.repository.OpticalExamPersistenceHelper.selectTeacherLongitudinalSyncPlan(
            exams = exams,
            localResultsByExamId = localMap,
            lastPersistedSyncMs = syncTs,
            nowMs = syncTs + 2L * 60L * 60_000L,
            pulseChanged = false,
            force = false
        )
        assertEquals(
            com.example.data.repository.OpticalExamPersistenceHelper.TeacherLongitudinalSyncMode.SKIP_CACHE_FRESH,
            freshPlan.mode
        )

        // 2) 6 saat geçmiş olsa bile nabız kesin olarak değişmedi diyorsa -> 0 okuma
        val quietLongPlan = com.example.data.repository.OpticalExamPersistenceHelper.selectTeacherLongitudinalSyncPlan(
            exams = exams,
            localResultsByExamId = localMap,
            lastPersistedSyncMs = syncTs,
            nowMs = syncTs + 48L * 60L * 60_000L,
            pulseChanged = false,
            force = false
        )
        assertEquals(
            com.example.data.repository.OpticalExamPersistenceHelper.TeacherLongitudinalSyncMode.SKIP_CACHE_FRESH,
            quietLongPlan.mode
        )

        // 3) Yalnızca 1 yeni sınav eklendi -> tüm 11 sınav yerine sadece yeni sınav çekilir (SELECTIVE_EXAMS)
        val newExam = makeExam(
            id = "ex_11",
            title = "Deneme 11",
            dateYmd = "2026-10-20",
            createdAt = syncTs + 5_000L,
            subjects = baseSubjects,
            keyMap = key
        ).copy(updatedAt = syncTs + 5_000L)
        val selectivePlan = com.example.data.repository.OpticalExamPersistenceHelper.selectTeacherLongitudinalSyncPlan(
            exams = listOf(newExam) + exams,
            localResultsByExamId = localMap,
            lastPersistedSyncMs = syncTs,
            nowMs = syncTs + 60_000L,
            pulseChanged = true,
            force = false
        )
        assertEquals(
            com.example.data.repository.OpticalExamPersistenceHelper.TeacherLongitudinalSyncMode.SELECTIVE_EXAMS,
            selectivePlan.mode
        )
        assertEquals(listOf("ex_11"), selectivePlan.targetExamIds)

        // 4) Manuel yenileme (force = true) -> tam toplu senkronizasyon
        val forcedPlan = com.example.data.repository.OpticalExamPersistenceHelper.selectTeacherLongitudinalSyncPlan(
            exams = exams,
            localResultsByExamId = localMap,
            lastPersistedSyncMs = syncTs,
            nowMs = syncTs + 10_000L,
            pulseChanged = false,
            force = true
        )
        assertEquals(
            com.example.data.repository.OpticalExamPersistenceHelper.TeacherLongitudinalSyncMode.FULL_BULK_SYNC,
            forcedPlan.mode
        )
    }

    @Test
    fun remediationBridge_buildsAnnouncementAndPhotoReadyDailyQuizDraft() {
        val exam = makeExam(
            id = "ex_rem_1",
            title = "3. Deneme Sınavı",
            dateYmd = "2026-11-20",
            createdAt = 5000L,
            subjects = listOf(
                OpticalSubjectConfig("mat_1", "Matematik", 3),
                OpticalSubjectConfig("fen_1", "Fen Bilimleri", 2)
            ),
            keyMap = mapOf(
                "mat_1" to listOf("A", "C", "D"),
                "fen_1" to listOf("B", "A")
            )
        )
        // Mat S2 (C) ve Fen S1 (B) kimse bilememiş (%0), Mat S1 (%100) herkes bilmiş
        val scans = listOf(
            makeScan("ex_rem_1", "stu1", "Ali", "101", mapOf("mat_1" to listOf("A", "B", "D"), "fen_1" to listOf("C", "A"))),
            makeScan("ex_rem_1", "stu2", "Ayşe", "102", mapOf("mat_1" to listOf("A", "A", "B"), "fen_1" to listOf("D", "A")))
        )
        val report = OpticalExamAnalyticsEngine.evaluateClass(exam, scans)

        // Seçenek A: Tekrar Ödevi Duyurusu taslağı
        val annDraft = OpticalRemediationBridgeHelper.buildRemediationAnnouncementDraft(exam, report)
        assertNotNull(annDraft)
        assertTrue(annDraft!!.title.contains("3. Deneme Sınavı"))
        assertTrue(annDraft.body.contains("Matematik"))
        assertTrue(annDraft.body.contains("2. Soru"))
        assertTrue(annDraft.body.contains("Fen Bilimleri"))

        // Seçenek B: Kitapçıktan Fotoğrafla Günün Sorusu taslağı
        val hardest = OpticalRemediationBridgeHelper.selectHardestQuestionsForRemediation(
            report = report,
            maxPerSubject = 2,
            maxTotal = 3
        )
        assertTrue(hardest.isNotEmpty())
        assertEquals(2, hardest.first { it.subjectId == "mat_1" }.questionNumber)

        val quizDraft = OpticalRemediationBridgeHelper.buildDailyQuizDraftFromOpticalQuestions(
            classId = "cls_1",
            teacherName = "Cihan Öğretmen",
            exam = exam,
            selectedItems = hardest,
            publishDateKey = "2026-11-21"
        )
        assertNotNull(quizDraft)
        assertTrue(quizDraft!!.id.startsWith("opt_quiz_"))
        assertEquals(hardest.size, quizDraft.questions.size)

        // İlk matematik sorusunun kategorisi "matematik", 4 şıklı (A-D) ve doğru şıkkı C seçili olmalı
        val matQ = quizDraft.questions.first { it.categoryId == "matematik" }
        assertEquals(4, matQ.options.size)
        assertEquals(listOf("A", "B", "C", "D"), matQ.options.map { it.text })
        val correctOpt = matQ.options.firstOrNull { it.id == matQ.correctOptionId }
        assertEquals("C", correctOpt?.text)

        // Ders -> StarCategory ID eşleştirme doğrulaması
        assertEquals("turkce", OpticalRemediationBridgeHelper.mapSubjectNameToStarCategoryId("TÜRKÇE"))
        assertEquals("fen_bilimleri", OpticalRemediationBridgeHelper.mapSubjectNameToStarCategoryId("Fen Bilimleri"))
        assertEquals("sosyal_bilgiler", OpticalRemediationBridgeHelper.mapSubjectNameToStarCategoryId("Sosyal"))
        assertEquals("hayat_bilgisi", OpticalRemediationBridgeHelper.mapSubjectNameToStarCategoryId("Hayat Bilgisi"))
        assertEquals("ingilizce", OpticalRemediationBridgeHelper.mapSubjectNameToStarCategoryId("İngilizce"))
        assertEquals("ogretmen_ozel", OpticalRemediationBridgeHelper.mapSubjectNameToStarCategoryId("Bilinmeyen Ders"))
    }

    @Test
    fun studentResolvedParentAppVersion_returnsHighestRecordedVersion() {
        val noVersion = Student(id = "s1", studentNumber = "1", fullName = "TEST", gender = "KIZ")
        assertNull(noVersion.resolvedParentAppVersion())

        val singleTop = noVersion.copy(parentAppVersionName = "1.0.210", parentAppVersionCode = 1210)
        assertEquals("1.0.210" to 1210, singleTop.resolvedParentAppVersion())

        val multiParent = singleTop.copy(
            linkedParents = listOf(
                LinkedParentAccount(email = "anne@x.com", name = "Anne", appVersionName = "1.0.205", appVersionCode = 1205),
                LinkedParentAccount(email = "baba@x.com", name = "Baba", appVersionName = "1.0.220", appVersionCode = 1220)
            )
        )
        assertEquals("1.0.220" to 1220, multiParent.resolvedParentAppVersion())
    }

    @Test
    fun studentReportCardPdfHelper_includesOpticalSummaryInPedagogicalNote() {
        val exam = makeExam(
            id = "ex_pdf_1",
            title = "1. Deneme",
            dateYmd = "2026-11-10",
            createdAt = 1000L,
            subjects = listOf(
                OpticalSubjectConfig("tr_1", "Türkçe", 4),
                OpticalSubjectConfig("mat_1", "Matematik", 4)
            ),
            keyMap = mapOf(
                "tr_1" to listOf("A", "B", "C", "D"),
                "mat_1" to listOf("A", "B", "C", "D")
            )
        )
        val scan = makeScan(
            "ex_pdf_1", "s1", "ZEYNEP KAYA", "105",
            mapOf("tr_1" to listOf("A", "B", "C", "D"), "mat_1" to listOf("A", "B", "A", "A"))
        )
        val optReport = OpticalLongitudinalAnalyticsEngine.buildStudentLongitudinalReport(
            studentId = "s1",
            studentName = "ZEYNEP KAYA",
            studentNumber = "105",
            exams = listOf(exam),
            studentResultsByExamId = mapOf("ex_pdf_1" to scan)
        )
        val student = Student(id = "s1", studentNumber = "105", fullName = "ZEYNEP KAYA", gender = "KIZ")
        val data = com.example.util.StudentReportCardPdfHelper.buildStudentReportData(
            student = student,
            starRecords = emptyList(),
            books = emptyList(),
            readingRecords = emptyList(),
            quizSubmissions = emptyList(),
            opticalSummary = optReport
        )
        assertNotNull(data.opticalSummary)
        assertEquals(1, data.opticalSummary!!.participatedExamCount)
        assertTrue(data.summaryEvaluationNote.contains("Optik sınavlarda 1 denemede"))
        assertTrue(data.summaryEvaluationNote.contains("TÜRKÇE"))
        assertTrue(data.summaryEvaluationNote.contains("MATEMATİK"))
    }
}
