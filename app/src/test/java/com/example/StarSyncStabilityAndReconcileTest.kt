package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.BirthdayGiftClaim
import com.example.data.model.GiftEventEngine
import com.example.data.model.StarRewardRecord
import com.example.data.model.Student
import com.example.data.model.TeacherGiftTrackingSnapshot
import com.example.data.repository.BirthdayGiftPersistenceHelper
import com.example.data.repository.StarRewardPersistenceHelper
import com.example.data.repository.StudentStarSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StarSyncStabilityAndReconcileTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private fun sampleStar(
        id: String,
        studentId: String = "stu_1",
        stars: Int = 5,
        ts: Long = 1_700_000_000_000L,
        categoryId: String = "cat_genel",
        categoryName: String = "Genel"
    ) = StarRewardRecord(
        id = id,
        classId = "cls_stability",
        studentId = studentId,
        studentName = "Ali Yılmaz",
        studentNumber = "101",
        categoryId = categoryId,
        categoryName = categoryName,
        starCount = stars,
        note = "Test notu $id",
        timestamp = ts
    )

    @Test
    fun summarySignature_doesNotChangeOnWeekOrMonthRolloverWhenNoNewStars() {
        val lastWeekMs = Calendar.getInstance(Locale("tr", "TR")).apply {
            set(2026, Calendar.NOVEMBER, 25, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val nextMonthMs = Calendar.getInstance(Locale("tr", "TR")).apply {
            set(2026, Calendar.DECEMBER, 7, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val records = listOf(sampleStar("s1", stars = 10, ts = lastWeekMs))
        val prevSummary = StarRewardPersistenceHelper.buildStudentStarSummary(
            classId = "cls_stability",
            studentId = "stu_1",
            recordsForStudent = records,
            nowMs = lastWeekMs,
            initializedByTeacher = true
        )
        val rebuiltNextMonth = StarRewardPersistenceHelper.buildStudentStarSummary(
            classId = "cls_stability",
            studentId = "stu_1",
            recordsForStudent = records,
            nowMs = nextMonthMs,
            initializedByTeacher = true
        )

        assertEquals(10, prevSummary.thisWeekStars)
        assertEquals(0, rebuiltNextMonth.thisWeekStars)
        assertEquals(0, StarRewardPersistenceHelper.effectiveThisWeekStars(prevSummary, nextMonthMs))
        assertEquals(0, StarRewardPersistenceHelper.effectiveThisMonthStars(prevSummary, nextMonthMs))

        val prevSig = StarRewardPersistenceHelper.computeStudentSummarySignature(prevSummary, nextMonthMs)
        val nextSig = StarRewardPersistenceHelper.computeStudentSummarySignature(rebuiltNextMonth, nextMonthMs)
        assertEquals(
            "Hafta/ay devrinde yeni yıldız yoksa özet imzası değişmemeli ve gereksiz yazım yapılmamalı",
            prevSig,
            nextSig
        )
    }

    @Test
    fun applyIdempotentStarDelta_deduplicatesBeyondTopFiveRecentStars() {
        val baseTs = 1_750_000_000_000L
        val initialRecords = (1..8).map { i ->
            sampleStar(id = "star_$i", stars = 5, ts = baseTs + i * 1000L)
        }
        val summary = StarRewardPersistenceHelper.buildStudentStarSummary(
            classId = "cls_stability",
            studentId = "stu_1",
            recordsForStudent = initialRecords,
            nowMs = baseTs + 20_000L,
            initializedByTeacher = true
        )

        assertEquals(40, summary.totalStars)
        assertEquals(5, summary.recentStars.size)
        assertEquals(listOf("star_3", "star_2", "star_1"), summary.recentAppliedIds)

        // star_1 son 5 kaydın dışında olsa bile recentAppliedIds sayesinde çift sayılmamalı
        val afterDuplicate = StarRewardPersistenceHelper.applyIdempotentStarDeltaToSummary(
            existing = summary,
            newRecords = listOf(initialRecords.first()),
            nowMs = baseTs + 30_000L
        )
        assertEquals(40, afterDuplicate.totalStars)
        assertEquals(8, afterDuplicate.totalRecords)

        // Yeni 3 yıldız eklendiğinde hem toplam artmalı hem eski recentStars ID'leri recentAppliedIds'e kaymalı
        val freshRecords = (9..11).map { i ->
            sampleStar(id = "star_$i", stars = 2, ts = baseTs + i * 1000L)
        }
        val afterFresh = StarRewardPersistenceHelper.applyIdempotentStarDeltaToSummary(
            existing = summary,
            newRecords = freshRecords,
            nowMs = baseTs + 40_000L
        )
        assertEquals(46, afterFresh.totalStars)
        assertEquals(11, afterFresh.totalRecords)
        assertTrue(afterFresh.recentAppliedIds.contains("star_6"))
        assertTrue(afterFresh.recentAppliedIds.contains("star_1"))

        // Tekrar aynı eski star_6 gelirse yine çift sayılmamalı
        val afterOldRetry = StarRewardPersistenceHelper.applyIdempotentStarDeltaToSummary(
            existing = afterFresh,
            newRecords = listOf(initialRecords[5]),
            nowMs = baseTs + 50_000L
        )
        assertEquals(46, afterOldRetry.totalStars)
    }

    @Test
    fun studentStarSummaryJson_roundTripsRecentAppliedIdsAndSupportsLegacyJson() {
        val summary = StudentStarSummary(
            studentId = "stu_1",
            totalStars = 75,
            totalRecords = 12,
            categoryTotals = mapOf("Genel" to 75),
            recentStars = listOf(sampleStar("star_12", stars = 5)),
            recentAppliedIds = listOf("star_7", "star_6", "star_5"),
            weekKey = "2026-W50",
            thisWeekStars = 15,
            monthKey = "2026-12",
            thisMonthStars = 30,
            updatedAt = 1_750_000_000_000L,
            initializedByTeacher = true
        )

        val serialized = StarRewardPersistenceHelper.serializeStudentStarSummaryJson(summary)
        val parsed = StarRewardPersistenceHelper.parseStudentStarSummaryJson(serialized, "cls_stability")
        assertNotNull(parsed)
        assertEquals(75, parsed!!.totalStars)
        assertEquals(listOf("star_7", "star_6", "star_5"), parsed.recentAppliedIds)

        // Eski sürüm JSON (recentAppliedIds alanı olmadan) sorunsuz okunmalı
        val legacyJson = """{"studentId":"stu_1","totalStars":50,"totalRecords":5,"categoryTotals":{"Genel":50},"recentStars":[],"initializedByTeacher":true}"""
        val legacyParsed = StarRewardPersistenceHelper.parseStudentStarSummaryJson(legacyJson, "cls_stability")
        assertNotNull(legacyParsed)
        assertEquals(50, legacyParsed!!.totalStars)
        assertTrue(legacyParsed.recentAppliedIds.isEmpty())
    }

    @Test
    fun teacherWithoutActiveListener_isNotTreatedAsAuthoritativeFullStarCache() {
        val classId = "cls_no_active_listener"
        assertFalse(StarRewardPersistenceHelper.isLiveCloudStarsSynced(classId))
        assertFalse(StarRewardPersistenceHelper.hasAuthoritativeFullStarCacheForClass(context, classId))
    }

    @Test
    fun birthdayReconcileResult_actuallyRepairedOnServer_ignoresCloudHydrationOnly() {
        val cloudOnlySync = BirthdayGiftPersistenceHelper.BirthdayStarReconcileResult(
            recoveredCount = 0,
            syncedFromCloudCount = 3,
            alreadyPresentCount = 3,
            candidateCount = 3
        )
        assertEquals(3, cloudOnlySync.totalVisibleRestored)
        assertFalse(
            "Bulutta zaten var olan kayıtları yerele almak kullanıcıya 'eksik yıldız aktarıldı' bildirimi tetiklememeli",
            cloudOnlySync.actuallyRepairedOnServer
        )

        val realRepair = BirthdayGiftPersistenceHelper.BirthdayStarReconcileResult(
            recoveredCount = 1,
            syncedFromCloudCount = 2
        )
        assertTrue(realRepair.actuallyRepairedOnServer)
    }

    @Test
    fun birthdayVerifiedIds_persistAndPreventRepeatMissingCandidates() {
        val classId = "cls_bday_verified_test"
        val student = Student(id = "stu_b1", studentNumber = "12", fullName = "Ayşe Demir", gender = "Kız")
        val ymd = "2026-12-20"
        val expectedStarId = GiftEventEngine.birthdayStarRecordId(student.id, ymd)

        val tracking = TeacherGiftTrackingSnapshot(
            birthdayClaims = listOf(
                BirthdayGiftClaim(
                    id = GiftEventEngine.birthdayClaimDocId(student.id, ymd),
                    studentId = student.id,
                    studentName = student.fullName,
                    scheduledDateYmd = ymd,
                    awardedStars = 20,
                    openedAt = 1_750_000_000_000L
                )
            )
        )

        // Doğrulanmadan önce aday listesinde görünür
        val before = BirthdayGiftPersistenceHelper.computeMissingBirthdayGiftStarRecords(
            classId = classId,
            trackingSnapshot = tracking,
            existingStarIds = emptySet(),
            studentsById = mapOf(student.id to student)
        )
        assertEquals(1, before.size)
        assertEquals(expectedStarId, before.first().id)

        // Sunucuda doğrulanan ID kaydedilince sonraki kontrollerde tekrar aday üretilmez
        BirthdayGiftPersistenceHelper.recordVerifiedBirthdayStarIds(context, classId, listOf(expectedStarId))
        val verified = BirthdayGiftPersistenceHelper.loadVerifiedBirthdayStarIds(context, classId)
        assertTrue(expectedStarId in verified)

        val after = BirthdayGiftPersistenceHelper.computeMissingBirthdayGiftStarRecords(
            classId = classId,
            trackingSnapshot = tracking,
            existingStarIds = verified,
            studentsById = mapOf(student.id to student)
        )
        assertTrue(after.isEmpty())
    }

    @Test
    fun shouldUseBulkSummaryBatchIncrement_switchesToBatchForBulkOrExplicitGiftWrites() {
        assertFalse(StarRewardPersistenceHelper.shouldUseBulkSummaryBatchIncrement(targetStudentCount = 1, explicitBulkFlag = false))
        assertFalse(StarRewardPersistenceHelper.shouldUseBulkSummaryBatchIncrement(targetStudentCount = 3, explicitBulkFlag = false))
        assertTrue(StarRewardPersistenceHelper.shouldUseBulkSummaryBatchIncrement(targetStudentCount = 4, explicitBulkFlag = false))
        assertTrue(StarRewardPersistenceHelper.shouldUseBulkSummaryBatchIncrement(targetStudentCount = 29, explicitBulkFlag = false))
        assertTrue(StarRewardPersistenceHelper.shouldUseBulkSummaryBatchIncrement(targetStudentCount = 1, explicitBulkFlag = true))
    }
}
