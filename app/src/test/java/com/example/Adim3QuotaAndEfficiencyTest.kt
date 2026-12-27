package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.GiftEventClaim
import com.example.data.model.StarRewardRecord
import com.example.data.repository.GiftEventPersistenceHelper
import com.example.data.repository.StarRewardPersistenceHelper
import com.example.util.CommunicationPersistenceHelper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Adim3QuotaAndEfficiencyTest {

    @Test
    fun studentStarSummary_payloadIsCompactAndPreservesIdempotentProtection() {
        val now = 1_750_000_000_000L
        val longNote = "Çok güzel bir gün geçirdik ve tüm soruları eksiksiz tamamladı"
        val records = (1..25).map { idx ->
            StarRewardRecord(
                id = "dqstar_quiz_2026_12_26_stu_12_item_$idx",
                classId = "cls_compact",
                studentId = "stu_12",
                studentName = "Ayşe Yılmaz",
                studentNumber = "12",
                categoryId = "cat_gunun_sorusu",
                categoryName = "Günün Sorusu",
                starCount = 2,
                note = longNote,
                isLuckyBonus = false,
                timestamp = now - idx * 60_000L
            )
        }

        val summary = StarRewardPersistenceHelper.buildStudentStarSummary(
            classId = "cls_compact",
            studentId = "stu_12",
            recordsForStudent = records,
            nowMs = now,
            initializedByTeacher = true
        )

        assertEquals(10, StarRewardPersistenceHelper.MAX_EXTRA_APPLIED_STAR_IDS)
        assertEquals(5, summary.recentStars.size)
        assertEquals(10, summary.recentAppliedIds.size)
        assertEquals(50, summary.totalStars)
        assertEquals(25, summary.totalRecords)

        val compactRecord = StarRewardPersistenceHelper.buildCompactStarRecordMapForSummary(records.first())
        val compactNote = compactRecord["note"] as String
        assertTrue(compactNote.length <= 32)
        assertFalse(compactRecord.containsKey("classId"))
        assertFalse(compactRecord.containsKey("studentName"))
        assertFalse(compactRecord.containsKey("studentNumber"))

        val firestoreMap = StarRewardPersistenceHelper.buildStudentStarSummaryFirestoreMap("cls_compact", summary)
        val extraIds = firestoreMap["recentAppliedIds"] as? List<*>
        assertNotNull(extraIds)
        assertEquals(10, extraIds!!.size)
        val recentJson = firestoreMap["recentStarsJson"] as? String
        assertNotNull(recentJson)

        // Boş/sıfır alanlı özetlerde gereksiz boş anahtarlar yazılmamalı
        val emptySummary = StarRewardPersistenceHelper.buildStudentStarSummary(
            classId = "cls_compact",
            studentId = "stu_empty",
            recordsForStudent = emptyList(),
            nowMs = now,
            initializedByTeacher = true
        )
        val emptyMap = StarRewardPersistenceHelper.buildStudentStarSummaryFirestoreMap("cls_compact", emptySummary)
        assertFalse(emptyMap.containsKey("recentStarsJson"))
        assertFalse(emptyMap.containsKey("recentAppliedIds"))
        assertFalse(emptyMap.containsKey("weekKey"))
        assertFalse(emptyMap.containsKey("monthKey"))
        assertFalse(emptyMap.containsKey("categoryTotals"))
    }

    @Test
    fun confirmedStarSummarySignatures_persistAcrossColdRestart() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val classId = "cls_sig_persist"
        val studentId = "stu_sig_1"

        StarRewardPersistenceHelper.saveConfirmedStudentSummarySignature(
            context = context,
            classId = classId,
            studentId = studentId,
            signature = "sig_student_v1"
        )
        StarRewardPersistenceHelper.saveConfirmedClassStarSummarySignature(
            context = context,
            classId = classId,
            signature = "sig_class_v1"
        )

        assertEquals(
            "sig_student_v1",
            StarRewardPersistenceHelper.getConfirmedStudentSummarySignature(context, classId, studentId)
        )
        assertEquals(
            "sig_class_v1",
            StarRewardPersistenceHelper.getConfirmedClassStarSummarySignature(context, classId)
        )
    }

    @Test
    fun chatClearTimestamps_persistedTtlSkipsFetchAcrossColdRestarts() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val classId = "cls_chat_clear_ttl"
        val viewerDocKey = "parent_veli_example_com"
        val expectedMap = mapOf("stu_1" to 1_750_000_000_000L)

        CommunicationPersistenceHelper.saveChatClearTimestampsLocal(
            context = context,
            classId = classId,
            viewerDocKey = viewerDocKey,
            clearMap = expectedMap
        )

        val now = System.currentTimeMillis()
        context.getSharedPreferences("biriz_communication_storage", Context.MODE_PRIVATE)
            .edit()
            .putLong("chat_clear_fetch_at_$classId|$viewerDocKey", now - 60_000L)
            .apply()

        val result = CommunicationPersistenceHelper.fetchChatClearTimestampsFromFirestoreIfStale(
            context = context,
            classId = classId,
            viewerDocKey = viewerDocKey,
            ttlMs = CommunicationPersistenceHelper.CHAT_CLEAR_SYNC_TTL_MS,
            force = false
        )
        assertEquals(expectedMap, result)
    }

    @Test
    fun giftEventClaim_openedClaimPersistsTimestampAndRespectsLongTtl() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val classId = "cls_gift_ttl"
        val campaignId = "camp_winter"
        val studentId = "stu_gift_1"

        val openedClaim = GiftEventClaim(
            id = "${campaignId}_$studentId",
            campaignId = campaignId,
            studentId = studentId,
            studentName = "Ali",
            selectedBoxIndex = 2,
            shuffledBoxValues = listOf(2, 3, 5, 4),
            wonStars = 5,
            openedAt = System.currentTimeMillis() - 3_600_000L
        )
        GiftEventPersistenceHelper.saveStudentClaimLocal(context, classId, openedClaim)

        // Açılmış kutu 6 saatlik TTL içinde yerelden hemen dönmeli (0 bulut okuması)
        val cached = GiftEventPersistenceHelper.fetchStudentClaimIfStale(
            context = context,
            classId = classId,
            campaignId = campaignId,
            studentId = studentId,
            force = false
        )
        assertEquals(openedClaim, cached)
        assertEquals(6L * 60L * 60_000L, GiftEventPersistenceHelper.OPENED_CLAIM_SYNC_TTL_MS)
    }

    @Test
    fun notificationReadSyncState_persistedTtlPreservesRemoteExistenceAcrossColdRestart() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val classId = "cls_notif_read_ttl"
        val viewerDocKey = "parent_veli_example_com"
        val cacheKey = "$classId|$viewerDocKey"
        val expectedState = com.example.util.NotificationReadSyncState(
            readAllBeforeMs = 1_750_000_123_000L,
            baselineMs = 1_750_000_000_000L,
            readNotificationIds = setOf("notif_a"),
            seenEventKeys = setOf("ev_1"),
            dismissedMessageIds = setOf("msg_1")
        )

        CommunicationPersistenceHelper.saveNotificationReadSyncStateLocal(
            context = context,
            classId = classId,
            viewerDocKey = viewerDocKey,
            state = expectedState
        )

        val now = System.currentTimeMillis()
        context.getSharedPreferences("biriz_communication_storage", Context.MODE_PRIVATE)
            .edit()
            .putLong("notif_read_sync_fetch_at_$cacheKey", now - 60_000L)
            .putBoolean("notif_read_sync_remote_exists_$cacheKey", true)
            .apply()

        val (fetchedFromCloud, existsInCloud, resolvedState) =
            CommunicationPersistenceHelper.fetchNotificationReadSyncStateIfStale(
                context = context,
                classId = classId,
                viewerDocKey = viewerDocKey,
                ttlMs = CommunicationPersistenceHelper.NOTIF_READ_SYNC_TTL_MS,
                force = false
            )

        assertFalse(fetchedFromCloud)
        assertTrue(existsInCloud)
        assertEquals(expectedState, resolvedState)
    }
}
