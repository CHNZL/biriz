package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.DailyQuestionAnswerRecord
import com.example.data.model.DailyQuestionType
import com.example.data.model.DailyQuiz
import com.example.data.model.DailyQuizOption
import com.example.data.model.DailyQuizQuestion
import com.example.data.model.DailyQuizSubmission
import com.example.data.model.LibraryBookRequest
import com.example.data.model.LibraryRequestStatus
import com.example.data.model.LibraryRequestType
import com.example.data.model.Student
import com.example.util.DailyQuizAnalyticsHelper
import com.example.util.DailyQuizPersistenceHelper
import com.example.util.LibraryRequestPersistenceHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DailyQuizAndLibraryHistoryPersistenceTest {

    @Test
    fun `mergeQuizzesPreservingHistory keeps older quizzes when 8-item window arrives and honors delete tombstones`() {
        val classId = "cls_quiz_history"
        val allQuizzes = (1..20).map { idx ->
            val day = idx.toString().padStart(2, '0')
            DailyQuiz(
                id = "quiz_$idx",
                classId = classId,
                title = "Günlük Görev $idx",
                publishDateKey = "2026-11-$day",
                createdAt = idx * 10_000L,
                updatedAt = idx * 10_000L
            )
        }
        // Canlı pencere yalnızca en yeni 8 paketi döndürür (13..20)
        val recentCloudWindow = allQuizzes.takeLast(8).map { quiz ->
            if (quiz.id == "quiz_20") quiz.copy(title = "Güncellenmiş Görev 20") else quiz
        }
        val deletedIds = setOf("quiz_3", "quiz_15")

        val merged = DailyQuizPersistenceHelper.mergeQuizzesPreservingHistory(
            recentCloud = recentCloudWindow,
            cachedLocal = allQuizzes,
            deletedQuizIds = deletedIds
        )

        assertEquals(18, merged.size)
        assertTrue(merged.any { it.id == "quiz_1" })
        assertTrue(merged.any { it.id == "quiz_12" })
        assertEquals("Güncellenmiş Görev 20", merged.first { it.id == "quiz_20" }.title)
        assertFalse(merged.any { it.id == "quiz_3" || it.id == "quiz_15" })
    }

    @Test
    fun `deleteQuiz records tombstone and removes quiz from local cache`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val classId = "default"
        val q1 = DailyQuiz(
            id = "quiz_keep_1",
            classId = classId,
            title = "Kalacak Görev",
            publishDateKey = "2026-11-01",
            createdAt = 1_000L
        )
        val q2 = DailyQuiz(
            id = "quiz_delete_2",
            classId = classId,
            title = "Silinecek Görev",
            publishDateKey = "2026-11-02",
            createdAt = 2_000L
        )

        DailyQuizPersistenceHelper.saveQuiz(context, classId, q1)
        DailyQuizPersistenceHelper.saveQuiz(context, classId, q2)
        assertEquals(2, DailyQuizPersistenceHelper.loadQuizzes(context, classId).size)

        DailyQuizPersistenceHelper.deleteQuiz(context, classId, q2.id)
        val remaining = DailyQuizPersistenceHelper.loadQuizzes(context, classId)
        assertEquals(listOf("quiz_keep_1"), remaining.map { it.id })
        assertTrue(DailyQuizPersistenceHelper.loadDeletedQuizIds(context, classId).contains("quiz_delete_2"))
    }

    @Test
    fun `mergeSubmissionsPreservingHistory keeps all 120 historical submissions across 45-item window and preserves analytics`() {
        val classId = "cls_sub_history"
        val student = Student(
            id = "st_1",
            studentNumber = "10",
            fullName = "Elif Yazıcı",
            gender = "Kız"
        )
        val quizzes = (1..12).map { idx ->
            val day = idx.toString().padStart(2, '0')
            DailyQuiz(
                id = "quiz_$idx",
                classId = classId,
                title = "Görev $idx",
                publishDateKey = "2026-11-$day",
                questions = listOf(
                    DailyQuizQuestion(
                        id = "q_${idx}_1",
                        type = DailyQuestionType.MULTIPLE_CHOICE,
                        prompt = "Soru $idx",
                        options = listOf(DailyQuizOption("o1", "A"), DailyQuizOption("o2", "B")),
                        correctOptionId = "o1",
                        categoryId = "matematik",
                        starReward = 2
                    )
                ),
                createdAt = idx * 1000L
            )
        }

        val allSubmissions = (1..120).map { idx ->
            val quizNum = ((idx - 1) % 12) + 1
            val studentNum = ((idx - 1) / 12) + 1
            val sid = "st_$studentNum"
            DailyQuizSubmission(
                id = "quiz_${quizNum}_$sid",
                quizId = "quiz_$quizNum",
                classId = classId,
                publishDateKey = "2026-11-${quizNum.toString().padStart(2, '0')}",
                studentId = sid,
                studentName = "Öğrenci $studentNum",
                studentNumber = "$studentNum",
                answers = listOf(
                    DailyQuestionAnswerRecord(
                        questionId = "q_${quizNum}_1",
                        categoryId = "matematik",
                        selectedOptionId = "o1",
                        isCorrect = true,
                        earnedStars = 2
                    )
                ),
                correctCount = 1,
                wrongCount = 0,
                totalQuestions = 1,
                questionStarsEarned = 2,
                totalStarsEarned = 2,
                completedAt = idx * 5_000L
            )
        }

        // Yalnızca son 45 çözüm canlı pencereden gelsin
        val recent45 = allSubmissions.takeLast(45)
        val merged = DailyQuizPersistenceHelper.mergeSubmissionsPreservingHistory(
            recentCloud = recent45,
            cachedLocal = allSubmissions
        )

        assertEquals(120, merged.size)

        // Genel Başarı analitiğinde 12 görevin tamamı ve 120 çözüm korunmalı
        val mastery = DailyQuizAnalyticsHelper.computeClassMastery(
            students = listOf(student),
            allSubmissions = merged
        ).first()
        assertEquals(12, mastery.completedQuizCount)
        assertEquals(12, mastery.correctCount)
        assertEquals(24, mastery.totalStarsEarned)
    }

    @Test
    fun `v2 backfill flags ignore legacy dq_sub_full_sync_done flags so affected devices recover full history`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val classId = "cls_legacy_migrated"
        val studentKey = "$classId:st_1"

        // Eski hatalı sürümün yazmış olabileceği v1 bayraklarını simüle et
        context.getSharedPreferences("biriz_daily_quiz_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("dq_sub_full_sync_done_$classId", true)
            .putBoolean("dq_sub_student_full_sync_done_$studentKey", true)
            .commit()

        assertFalse(DailyQuizPersistenceHelper.hasCompletedQuizFullBackfillV2(context, classId))
        assertFalse(DailyQuizPersistenceHelper.hasCompletedSubmissionFullBackfillV2(context, classId))
        assertFalse(DailyQuizPersistenceHelper.hasCompletedStudentSubmissionFullBackfillV2(context, studentKey))
        assertFalse(LibraryRequestPersistenceHelper.hasCompletedFullHistorySync(context, classId))
    }

    @Test
    fun `mergeCloudRequestsWithLocalState preserves older approved and rejected requests beyond 25 limit and protects outbox`() {
        val classId = "cls_lib_history"
        val localHistory = (1..40).map { idx ->
            val status = when {
                idx <= 30 -> LibraryRequestStatus.APPROVED
                idx <= 35 -> LibraryRequestStatus.REJECTED
                else -> LibraryRequestStatus.PENDING
            }
            LibraryBookRequest(
                id = "lreq_$idx",
                classId = classId,
                studentId = "st_${(idx % 5) + 1}",
                studentName = "Öğrenci ${(idx % 5) + 1}",
                requestType = LibraryRequestType.START_BOOK,
                status = status,
                bookName = "Kitap $idx",
                pageCount = 100 + idx,
                createdAt = idx * 10_000L,
                reviewedAt = if (status == LibraryRequestStatus.PENDING) null else idx * 10_000L + 500L
            )
        }

        // Öğretmen lreq_38'i yerel olarak onayladı ama kota nedeniyle henüz outbox'ta bekliyor
        val outboxDecision = localHistory.first { it.id == "lreq_38" }.copy(
            status = LibraryRequestStatus.APPROVED,
            reviewedAt = 999_999L
        )
        // Sunucudan yalnızca en yeni 25 talep (16..40) ve güncel PENDING listesi geliyor; lreq_38 sunucuda hala PENDING görünüyor
        val recent25Cloud = localHistory.takeLast(25)

        val (mergedWindow, confirmedWindow) = LibraryRequestPersistenceHelper.mergeCloudRequestsWithLocalState(
            localRequests = localHistory,
            outboxRequests = listOf(outboxDecision),
            cloudRequests = recent25Cloud,
            queryLimit = 25,
            isFromCache = false,
            includesDedicatedPendingQuery = true,
            forceAuthoritativeFullReplace = false
        )

        assertEquals(40, mergedWindow.size)
        assertEquals(31, mergedWindow.count { it.status == LibraryRequestStatus.APPROVED })
        assertEquals(5, mergedWindow.count { it.status == LibraryRequestStatus.REJECTED })
        assertEquals(4, mergedWindow.count { it.status == LibraryRequestStatus.PENDING })
        assertEquals(LibraryRequestStatus.APPROVED, mergedWindow.first { it.id == "lreq_38" }.status)
        assertFalse(confirmedWindow.contains("lreq_38"))

        // Tam otoritatif geri yükleme (tüm koleksiyon sunucudan okundu ve silinen 1..2 hariç hepsi geldi)
        val cloudAuthoritative = localHistory.drop(2) // lreq_1 ve lreq_2 sunucuda gerçekten silinmiş
        val (mergedFull, _) = LibraryRequestPersistenceHelper.mergeCloudRequestsWithLocalState(
            localRequests = localHistory,
            outboxRequests = listOf(outboxDecision),
            cloudRequests = cloudAuthoritative,
            queryLimit = Int.MAX_VALUE,
            isFromCache = false,
            includesDedicatedPendingQuery = true,
            forceAuthoritativeFullReplace = true
        )

        assertEquals(38, mergedFull.size)
        assertFalse(mergedFull.any { it.id == "lreq_1" || it.id == "lreq_2" })
        assertEquals(LibraryRequestStatus.APPROVED, mergedFull.first { it.id == "lreq_38" }.status)
    }
}
