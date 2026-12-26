package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.GiftEventEngine
import com.example.data.model.StarRewardRecord
import com.example.data.repository.BirthdayGiftPersistenceHelper
import com.example.data.repository.StarRewardPersistenceHelper
import com.example.util.ActivityPulseDomain
import com.example.util.AuthSessionRoutingHelper
import com.example.util.ClassActivityPulse
import com.example.util.ClassActivityPulseHelper
import com.example.util.FirestoreListenerHub
import com.google.firebase.firestore.ListenerRegistration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Adim1QuotaAndStarStabilityTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private fun sampleStar(
        id: String,
        studentId: String = "stu_1",
        stars: Int = 5,
        ts: Long = 1_750_000_000_000L,
        categoryId: String = "cat_genel",
        categoryName: String = "Genel"
    ) = StarRewardRecord(
        id = id,
        classId = "cls_adim1",
        studentId = studentId,
        studentName = "Ali Yılmaz",
        studentNumber = "101",
        categoryId = categoryId,
        categoryName = categoryName,
        starCount = stars,
        note = "Test $id",
        timestamp = ts
    )

    @Test
    fun cachedVerifiedSession_fastPathsWithinTtlAndRespectsForceRetryAndUidChange() {
        val now = 1_800_000_000_000L
        val verifiedTwoHoursAgo = now - (2L * 60L * 60_000L)
        val verifiedSevenHoursAgo = now - (7L * 60L * 60_000L)

        assertTrue(
            AuthSessionRoutingHelper.shouldUseCachedVerifiedSession(
                forceRetry = false,
                localSessionMatchesUser = true,
                hasCompleteLocalSession = true,
                verifiedUid = "uid_1",
                currentUid = "uid_1",
                lastVerifiedAtMs = verifiedTwoHoursAgo,
                nowMs = now
            )
        )

        // forceRetry = true her zaman bulut doğrulamasına gider
        assertFalse(
            AuthSessionRoutingHelper.shouldUseCachedVerifiedSession(
                forceRetry = true,
                localSessionMatchesUser = true,
                hasCompleteLocalSession = true,
                verifiedUid = "uid_1",
                currentUid = "uid_1",
                lastVerifiedAtMs = verifiedTwoHoursAgo,
                nowMs = now
            )
        )

        // Farklı kullanıcı UID'sinde yerel oturum kullanılmaz
        assertFalse(
            AuthSessionRoutingHelper.shouldUseCachedVerifiedSession(
                forceRetry = false,
                localSessionMatchesUser = true,
                hasCompleteLocalSession = true,
                verifiedUid = "uid_1",
                currentUid = "uid_2",
                lastVerifiedAtMs = verifiedTwoHoursAgo,
                nowMs = now
            )
        )

        // 6 saatlik TTL dolunca bulut doğrulaması tekrar çalışır
        assertFalse(
            AuthSessionRoutingHelper.shouldUseCachedVerifiedSession(
                forceRetry = false,
                localSessionMatchesUser = true,
                hasCompleteLocalSession = true,
                verifiedUid = "uid_1",
                currentUid = "uid_1",
                lastVerifiedAtMs = verifiedSevenHoursAgo,
                nowMs = now
            )
        )
    }

    @Test
    fun pulseAndTtlDecision_skipsWhenUnchangedFetchesImmediatelyOnChangeAndFallsBackForLegacy() {
        val now = 1_800_000_000_000L
        val pulse = ClassActivityPulse(
            initialized = true,
            updatedAt = now - 5_000L,
            domainTimestamps = mapOf(
                ActivityPulseDomain.SCHEDULE to 1_799_999_000_000L,
                ActivityPulseDomain.GIFT_EVENT to 1_799_999_500_000L
            )
        )

        // Damga aynıysa saatler/günler geçse bile 0 okuma ile atla
        assertFalse(
            ClassActivityPulseHelper.shouldFetchWithPulseAndTtl(
                pulse = pulse,
                domain = ActivityPulseDomain.SCHEDULE,
                lastSyncedDomainTs = 1_799_999_000_000L,
                lastLocalSyncAtMs = now - (48L * 60L * 60_000L),
                hasLocalData = true,
                nowMs = now
            )
        )

        // Öğretmen yeni kaydettiğinde (damga değiştiğinde) TTL dolmasa bile HEMEN oku
        assertTrue(
            ClassActivityPulseHelper.shouldFetchWithPulseAndTtl(
                pulse = pulse,
                domain = ActivityPulseDomain.GIFT_EVENT,
                lastSyncedDomainTs = 1_799_999_100_000L,
                lastLocalSyncAtMs = now - 1_000L,
                hasLocalData = true,
                nowMs = now
            )
        )

        // Eski APK uyumluluğu: modül damgası henüz 0 ise standart TTL'ye düşer
        assertFalse(
            ClassActivityPulseHelper.shouldFetchWithPulseAndTtl(
                pulse = pulse,
                domain = ActivityPulseDomain.BIRTHDAY_GIFT,
                lastSyncedDomainTs = 0L,
                lastLocalSyncAtMs = now - (10L * 60_000L),
                hasLocalData = true,
                nowMs = now,
                fallbackTtlMs = 30L * 60_000L
            )
        )
        assertTrue(
            ClassActivityPulseHelper.shouldFetchWithPulseAndTtl(
                pulse = pulse,
                domain = ActivityPulseDomain.BIRTHDAY_GIFT,
                lastSyncedDomainTs = 0L,
                lastLocalSyncAtMs = now - (35L * 60_000L),
                hasLocalData = true,
                nowMs = now,
                fallbackTtlMs = 30L * 60_000L
            )
        )
    }

    @Test
    fun listenerHub_closesIdleSubScreenChannelEvenInForegroundAfterGracePeriod() {
        val key = "test_fg_idle_${System.nanoTime()}"
        val removedCount = AtomicInteger(0)
        FirestoreListenerHub.onAppForegroundChanged(true)

        val reg = FirestoreListenerHub.subscribe<String>(
            key = key,
            keepAliveMs = 80L,
            createUpstream = {
                ListenerRegistration { removedCount.incrementAndGet() }
            },
            onUpdate = {}
        )
        assertEquals(0, removedCount.get())

        reg!!.remove()
        // Kısa grace süresi bitince ön planda dahi olsa abonesiz alt ekran dinleyicisi kapanmalı
        val deadline = System.currentTimeMillis() + 1_500L
        while (removedCount.get() == 0 && System.currentTimeMillis() < deadline) {
            Thread.sleep(25L)
        }
        assertEquals(
            "Ön planda abonesiz kalan alt ekran dinleyicisi grace süresi sonunda kapanmalı",
            1,
            removedCount.get()
        )
    }

    @Test
    fun reconcileTeacherSummaryWithServerSummary_preservesUnseenParentStarAndRespectsManualDelete() {
        val baseTs = 1_750_000_000_000L
        val oldTeacherStar = sampleStar("teacher_1", stars = 50, ts = baseTs)
        val newTeacherStar = sampleStar("teacher_2", stars = 2, ts = baseTs + 2_000L)
        val concurrentParentQuizStar = sampleStar(
            id = "dq_quiz1_stu_1",
            stars = 5,
            ts = baseTs + 1_000L,
            categoryId = "cat_daily_quiz",
            categoryName = "Günün Soruları"
        )
        val deletedOldStar = sampleStar("teacher_deleted_1", stars = 3, ts = baseTs + 500L)

        // Sunucu özeti: 50 + 5 (veli) + 3 (silinmiş) = 58
        val serverSummary = StarRewardPersistenceHelper.buildStudentStarSummary(
            classId = "cls_adim1",
            studentId = "stu_1",
            recordsForStudent = listOf(oldTeacherStar, concurrentParentQuizStar, deletedOldStar),
            nowMs = baseTs + 5_000L,
            initializedByTeacher = true
        )

        // Öğretmenin yerel özeti: 50 + 2 = 52 (henüz dq_quiz1_stu_1 gelmedi, teacher_deleted_1 ise bilerek silindi)
        val teacherRecords = listOf(oldTeacherStar, newTeacherStar)
        val teacherSummary = StarRewardPersistenceHelper.buildStudentStarSummary(
            classId = "cls_adim1",
            studentId = "stu_1",
            recordsForStudent = teacherRecords,
            nowMs = baseTs + 5_000L,
            initializedByTeacher = true
        )

        val (reconciled, unseen) = StarRewardPersistenceHelper.reconcileTeacherSummaryWithServerSummary(
            teacherSummary = teacherSummary,
            teacherRecordIdsForStudent = teacherRecords.map { it.id }.toSet(),
            serverSummary = serverSummary,
            manuallyDeletedIds = setOf("teacher_deleted_1"),
            nowMs = baseTs + 5_000L
        )

        // Sonuç 50 + 2 + 5 = 57 olmalı (veli yıldızı korunur, öğretmenin sildiği 3 yıldız geri gelmez!)
        assertEquals(57, reconciled.totalStars)
        assertEquals(1, unseen.size)
        assertEquals("dq_quiz1_stu_1", unseen.first().id)
        assertTrue(reconciled.recentStars.any { it.id == "dq_quiz1_stu_1" })
        assertFalse(reconciled.recentStars.any { it.id == "teacher_deleted_1" })
    }

    @Test
    fun birthdayExistingStarValidation_acceptsValidExistingDocEvenAfterRewardAmountEdit() {
        val starId = GiftEventEngine.birthdayStarRecordId("stu_1", "2026-12-20")
        val candidate = sampleStar(
            id = starId,
            studentId = "stu_1",
            stars = 25,
            categoryId = GiftEventEngine.GIFT_CATEGORY_ID,
            categoryName = "Doğum Günü Hediyesi"
        )

        // Sunucuda 20 yıldızla önceden kaydedilmiş geçerli belge, ayar sonradan 25 olsa da bozuk sayılmamalı
        assertTrue(
            BirthdayGiftPersistenceHelper.isExistingStarDocValidForCandidate(
                docId = starId,
                studentId = "stu_1",
                categoryId = GiftEventEngine.GIFT_CATEGORY_ID,
                starCount = 20,
                timestampMs = 1_750_000_000_000L,
                candidate = candidate
            )
        )

        // Yanlış öğrenci veya zıt işaretli kayıt geçersiz sayılmalı
        assertFalse(
            BirthdayGiftPersistenceHelper.isExistingStarDocValidForCandidate(
                docId = starId,
                studentId = "stu_other",
                categoryId = GiftEventEngine.GIFT_CATEGORY_ID,
                starCount = 20,
                timestampMs = 1_750_000_000_000L,
                candidate = candidate
            )
        )
        assertFalse(
            BirthdayGiftPersistenceHelper.isExistingStarDocValidForCandidate(
                docId = starId,
                studentId = "stu_1",
                categoryId = GiftEventEngine.GIFT_CATEGORY_ID,
                starCount = -20,
                timestampMs = 1_750_000_000_000L,
                candidate = candidate
            )
        )
    }
}
