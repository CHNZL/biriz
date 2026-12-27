package com.example

import com.example.data.model.DailyQuestionAnswerRecord
import com.example.data.model.DailyQuiz
import com.example.data.model.DailyQuizSubmission
import com.example.util.ActivityPulseDomain
import com.example.util.ClassActivityPulse
import com.example.util.DailyQuizPersistenceHelper
import com.example.util.NotificationLifecycleHelper
import com.example.util.NotificationReadSyncState
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Adim2QuizAndNotifQuotaTest {

    private fun sampleQuiz(
        id: String,
        publishDateKey: String,
        createdAt: Long,
        updatedAt: Long = createdAt
    ): DailyQuiz = DailyQuiz(
        id = id,
        classId = "cls_test",
        title = "Soru $id",
        publishDateKey = publishDateKey,
        endDateKey = publishDateKey,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    @Test
    fun decideQuizFetchStrategy_skipsUnmodifiedEvenWithClockSkew() {
        val now = 2_000_000_000L
        val cached = listOf(sampleQuiz("q1", "2026-12-26", createdAt = now - 100_000L))
        // Öğretmen saati veli saatinden 5 dakika ileride olsa bile exact domainTs eşleşmesi SkipUnmodified dönmeli
        val pulse = ClassActivityPulse(
            initialized = true,
            updatedAt = now + 300_000L,
            domainTimestamps = mapOf(
                ActivityPulseDomain.DAILY_QUIZZES to (now + 300_000L),
                ActivityPulseDomain.DAILY_QUIZZES_DELETED to 1_500_000_000L
            )
        )
        val strategy = DailyQuizPersistenceHelper.decideQuizFetchStrategy(
            cachedQuizzes = cached,
            lastFullSyncAtMs = now - 1_000_000L,
            lastSyncMs = now - 60_000L,
            pulse = pulse,
            force = false,
            nowMs = now,
            lastSyncedQuizDomainTs = now + 300_000L,
            lastSyncedDeletedDomainTs = 1_500_000_000L
        )
        assertTrue(strategy is DailyQuizPersistenceHelper.QuizFetchStrategy.SkipUnmodified)
    }

    @Test
    fun decideQuizFetchStrategy_usesDeltaUpdatedOnlyOnNewOrEditedQuizAndFullWindowOnDelete() {
        val now = 2_000_000_000L
        val cached = listOf(
            sampleQuiz("q1", "2026-12-25", createdAt = now - 200_000L, updatedAt = now - 150_000L),
            sampleQuiz("q2", "2026-12-26", createdAt = now - 100_000L, updatedAt = now - 50_000L)
        )
        // Yeni soru eklendi veya tarih düzenlendi -> sadece updatedAt > watermark delta okuma (1 belge)
        val pulseAfterEdit = ClassActivityPulse(
            initialized = true,
            updatedAt = now,
            domainTimestamps = mapOf(
                ActivityPulseDomain.DAILY_QUIZZES to now,
                ActivityPulseDomain.DAILY_QUIZZES_DELETED to 1_500_000_000L
            )
        )
        val editStrategy = DailyQuizPersistenceHelper.decideQuizFetchStrategy(
            cachedQuizzes = cached,
            lastFullSyncAtMs = now - 1_000_000L,
            lastSyncMs = now - 60_000L,
            pulse = pulseAfterEdit,
            force = false,
            nowMs = now,
            lastSyncedQuizDomainTs = now - 50_000L,
            lastSyncedDeletedDomainTs = 1_500_000_000L
        )
        assertTrue(editStrategy is DailyQuizPersistenceHelper.QuizFetchStrategy.DeltaUpdatedOnly)
        val expectedWatermark = (now - 50_000L) - DailyQuizPersistenceHelper.INCREMENTAL_WATERMARK_OVERLAP_MS
        assertEquals(expectedWatermark, (editStrategy as DailyQuizPersistenceHelper.QuizFetchStrategy.DeltaUpdatedOnly).updatedAfterMs)

        // Öğretmen bir soruyu sildiyse -> silineni temizlemek için FullWindow dönmeli
        val pulseAfterDelete = ClassActivityPulse(
            initialized = true,
            updatedAt = now + 10_000L,
            domainTimestamps = mapOf(
                ActivityPulseDomain.DAILY_QUIZZES to (now + 10_000L),
                ActivityPulseDomain.DAILY_QUIZZES_DELETED to (now + 10_000L)
            )
        )
        val deleteStrategy = DailyQuizPersistenceHelper.decideQuizFetchStrategy(
            cachedQuizzes = cached,
            lastFullSyncAtMs = now - 1_000_000L,
            lastSyncMs = now - 60_000L,
            pulse = pulseAfterDelete,
            force = false,
            nowMs = now + 10_000L,
            lastSyncedQuizDomainTs = now,
            lastSyncedDeletedDomainTs = 1_500_000_000L
        )
        assertTrue(deleteStrategy is DailyQuizPersistenceHelper.QuizFetchStrategy.FullWindow)
    }

    @Test
    fun selectUnsolvedRecentQuizStudentPairs_returnsOnlyRecentUnsolvedPairs() {
        val now = 2_000_000_000_000L
        val oneDayMs = 24L * 60L * 60_000L
        val quizzes = (1..23).map { i ->
            sampleQuiz("old_$i", "2026-11-01", createdAt = now - (30 + i) * oneDayMs)
        } + listOf(
            sampleQuiz("recent_solved", "2026-12-25", createdAt = now - oneDayMs),
            sampleQuiz("today_unsolved", "2026-12-26", createdAt = now - 1_000L)
        )
        val subs = listOf(
            DailyQuizSubmission(
                id = "recent_solved_s1",
                quizId = "recent_solved",
                classId = "cls_test",
                publishDateKey = "2026-12-25",
                studentId = "s1",
                studentName = "Ali",
                studentNumber = "1",
                completedAt = now - 500L
            )
        )

        val unsolved = DailyQuizPersistenceHelper.selectUnsolvedRecentQuizStudentPairs(
            quizzes = quizzes,
            submissions = subs,
            studentIds = listOf("s1"),
            todayKey = "2026-12-26",
            nowMs = now
        )
        assertEquals(listOf("today_unsolved" to "s1"), unsolved)

        // Bugünün sorusu da çözülünce artık 0 okuma yapılmalı (boş liste)
        val allSolved = DailyQuizPersistenceHelper.selectUnsolvedRecentQuizStudentPairs(
            quizzes = quizzes,
            submissions = subs + DailyQuizSubmission(
                id = "today_unsolved_s1",
                quizId = "today_unsolved",
                classId = "cls_test",
                publishDateKey = "2026-12-26",
                studentId = "s1",
                studentName = "Ali",
                studentNumber = "1",
                completedAt = now
            ),
            studentIds = listOf("s1"),
            todayKey = "2026-12-26",
            nowMs = now
        )
        assertTrue(allSolved.isEmpty())
    }

    @Test
    fun compactSubmissionSerialization_omitsDefaultFieldsWithoutLosingData() {
        val answers = listOf(
            DailyQuestionAnswerRecord(
                questionId = "q1",
                categoryId = "matematik",
                selectedOptionId = "opt_a",
                typedAnswer = "",
                isCorrect = true,
                earnedStars = 1,
                answeredAt = 1_700_000_000_000L
            ),
            DailyQuestionAnswerRecord(
                questionId = "q2",
                categoryId = "turkce",
                selectedOptionId = "opt_b",
                typedAnswer = "",
                isCorrect = false,
                earnedStars = 0,
                answeredAt = 1_700_000_010_000L
            )
        )
        val arr = DailyQuizPersistenceHelper.serializeAnswers(answers)
        val firstObj = arr.getJSONObject(0)
        val secondObj = arr.getJSONObject(1)

        assertFalse(firstObj.has("typedAnswer"))
        assertTrue(firstObj.optBoolean("isCorrect", false))
        assertEquals(1, firstObj.optInt("earnedStars", 0))

        assertFalse(secondObj.has("typedAnswer"))
        assertFalse(secondObj.has("isCorrect"))
        assertFalse(secondObj.has("earnedStars"))

        val sub = DailyQuizSubmission(
            id = "quiz1_s1",
            quizId = "quiz1",
            classId = "cls_test",
            publishDateKey = "2026-12-26",
            studentId = "s1",
            studentName = "Ali",
            studentNumber = "",
            submittedByParentEmail = "",
            submittedByParentName = "",
            answers = answers,
            correctCount = 1,
            wrongCount = 1,
            totalQuestions = 2,
            questionStarsEarned = 1,
            bonusStarsEarned = 0,
            totalStarsEarned = 1,
            completedAt = 1_700_000_020_000L
        )
        val map = DailyQuizPersistenceHelper.buildSubmissionFirestoreMap("cls_test", sub)
        assertFalse(map.containsKey("studentNumber"))
        assertFalse(map.containsKey("submittedByParentEmail"))
        assertFalse(map.containsKey("submittedByParentName"))
        assertEquals(arr.toString(), map["answersJson"])
    }

    @Test
    fun notificationReadStateCompaction_shrinksBloatedPayloadBelow2KB() {
        val bloated = NotificationReadSyncState(
            readAllBeforeMs = 1_700_000_000_000L,
            baselineMs = 1_700_000_000_000L,
            readNotificationIds = (1..300).map { "notif_item_$it" }.toSet() +
                setOf("app_update_102", "huge_" + "x".repeat(400)),
            seenEventKeys = (1..350).map { "seen_event_key_$it" }.toSet() +
                setOf("bad_huge_key_" + "y".repeat(500)),
            dismissedMessageIds = (1..250).map { "msg_$it" }.toSet()
        )
        val compact = NotificationLifecycleHelper.compactForCloudStorage(bloated)

        assertTrue(compact.readNotificationIds.size <= NotificationLifecycleHelper.MAX_SYNCED_READ_IDS)
        assertTrue(compact.seenEventKeys.size <= NotificationLifecycleHelper.MAX_SYNCED_SEEN_KEYS)
        assertTrue(compact.dismissedMessageIds.size <= NotificationLifecycleHelper.MAX_SYNCED_MESSAGE_IDS)
        assertTrue("app_update_102" in compact.readNotificationIds)
        assertTrue(compact.readNotificationIds.all { it.length <= NotificationLifecycleHelper.MAX_SYNCED_KEY_LENGTH })
        assertTrue(compact.seenEventKeys.all { it.length <= NotificationLifecycleHelper.MAX_SYNCED_KEY_LENGTH })

        val serializedBytes = JSONObject().apply {
            put("readAllBeforeMs", compact.readAllBeforeMs)
            put("baselineMs", compact.baselineMs)
            put("readNotificationIds", JSONArray(compact.readNotificationIds.toList()))
            put("seenEventKeys", JSONArray(compact.seenEventKeys.toList()))
            put("dismissedMessageIds", JSONArray(compact.dismissedMessageIds.toList()))
        }.toString().toByteArray(Charsets.UTF_8).size

        assertTrue("Compact payload should stay well under 2048 bytes, was $serializedBytes", serializedBytes < 1800)
    }
}
