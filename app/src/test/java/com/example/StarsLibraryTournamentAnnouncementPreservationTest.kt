package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.Announcement
import com.example.data.model.Book
import com.example.data.model.ReadingRecord
import com.example.data.model.StarRewardRecord
import com.example.data.model.Student
import com.example.data.model.StudentReadingSummary
import com.example.data.model.Tournament
import com.example.data.repository.StarRewardPersistenceHelper
import com.example.util.CommunicationPersistenceHelper
import com.example.util.LibraryPersistenceHelper
import com.example.util.TournamentPersistenceHelper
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
class StarsLibraryTournamentAnnouncementPreservationTest {

    @Test
    fun `deleteStarRecord on unsynced cache preserves bootstrapped class totals summary for other students`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val classId = "cls_star_summary_guard"
        val starPrefs = context.getSharedPreferences("biriz_star_rewards_prefs", Context.MODE_PRIVATE)
        starPrefs.edit().clear().commit()

        // Önceden meta/stars_summary belgesinden önbelleğe alınmış tüm sınıf yıldız toplamları
        val summaryJson = JSONObject().apply {
            put("st_1", 40)
            put("st_2", 85)
            put("st_3", 112)
        }.toString()
        starPrefs.edit()
            .putString("star_summary_$classId", summaryJson)
            .commit()

        // Yerel yıldız önbelleğinde yalnızca kısmi / tek bir kayıt var (canlı sunucu senkronizasyonu henüz yok)
        val singleStar = StarRewardRecord(
            id = "star_partial_1",
            classId = classId,
            studentId = "st_1",
            studentName = "Öğrenci 1",
            studentNumber = "1",
            categoryId = "cat_odev",
            categoryName = "Ödev",
            starCount = 5,
            note = "Ödev yıldızı",
            timestamp = 10_000L
        )
        StarRewardPersistenceHelper.saveStarRecords(context, classId, listOf(singleStar))

        assertFalse(
            StarRewardPersistenceHelper.hasAuthoritativeFullStarCache(
                isParentRole = false,
                isLiveCloudSynced = StarRewardPersistenceHelper.isLiveCloudStarsSynced(classId)
            )
        )

        // Silme işlemi tam sınıf önbelleği yokken st_2 ve st_3 toplamlarını asla sıfırlamamalı
        StarRewardPersistenceHelper.deleteStarRecord(context, classId, singleStar.id)
        val totalsAfterSingleDelete = StarRewardPersistenceHelper.loadClassStarTotalsSummary(context, classId)
        assertEquals(85, totalsAfterSingleDelete["st_2"])
        assertEquals(112, totalsAfterSingleDelete["st_3"])

        // Toplu silme de kısmi önbellekte özet haritayı sıfırlamamalı
        val anotherStar = singleStar.copy(id = "star_partial_2", studentId = "st_1")
        StarRewardPersistenceHelper.saveStarRecords(context, classId, listOf(anotherStar))
        StarRewardPersistenceHelper.deleteRecordsByIds(context, classId, setOf("star_partial_2"))
        val totalsAfterBatchDelete = StarRewardPersistenceHelper.loadClassStarTotalsSummary(context, classId)
        assertEquals(85, totalsAfterBatchDelete["st_2"])
        assertEquals(112, totalsAfterBatchDelete["st_3"])
    }

    @Test
    fun `mergeDeltaCloudStars preserves pre-window stars and respects manual deletes`() {
        val preWindowStar = StarRewardRecord(
            id = "star_old_1",
            classId = "cls_delta",
            studentId = "st_1",
            studentName = "Elif",
            studentNumber = "1",
            categoryId = "cat_katilim",
            categoryName = "Katılım",
            starCount = 3,
            note = "Katılım yıldızı",
            timestamp = 1_000L
        )
        val preWindowDeleted = preWindowStar.copy(id = "star_old_deleted", timestamp = 2_000L)
        val inWindowUpdated = preWindowStar.copy(id = "star_new_1", starCount = 4, timestamp = 50_000L)
        val pendingOutbox = preWindowStar.copy(id = "star_outbox_1", starCount = 2, timestamp = 60_000L)

        val (merged, confirmed) = StarRewardPersistenceHelper.mergeDeltaCloudStars(
            localRecords = listOf(preWindowStar, preWindowDeleted),
            outboxRecords = listOf(pendingOutbox, inWindowUpdated),
            deltaCloudRecords = listOf(inWindowUpdated),
            deltaSinceMs = 10_000L,
            isFromCache = false,
            manuallyDeletedIds = setOf("star_old_deleted")
        )

        assertTrue(merged.any { it.id == "star_old_1" })
        assertTrue(merged.any { it.id == "star_new_1" && it.starCount == 4 })
        assertTrue(merged.any { it.id == "star_outbox_1" })
        assertFalse(merged.any { it.id == "star_old_deleted" })
        assertEquals(setOf("star_new_1"), confirmed)
    }

    @Test
    fun `library cleanup on parent-scoped or unsynced reading cache does not prune other students Kitap Kurdu stars`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val classId = "cls_lib_scope_guard"
        val libPrefs = context.getSharedPreferences("biriz_library_prefs", Context.MODE_PRIVATE)
        val starPrefs = context.getSharedPreferences("biriz_star_rewards_prefs", Context.MODE_PRIVATE)
        val settingsPrefs = context.getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
        libPrefs.edit().clear().commit()
        starPrefs.edit().clear().commit()
        settingsPrefs.edit().putString("key_saved_role", "TEACHER").commit()

        val students = listOf(
            Student(id = "st_1", studentNumber = "1", fullName = "Ali Yılmaz", gender = "Erkek"),
            Student(id = "st_2", studentNumber = "2", fullName = "Ayşe Kaya", gender = "Kız")
        )
        val book = Book(
            id = "book_1",
            registrationNo = 1,
            name = "Küçük Prens",
            author = "Saint-Exupery",
            pageCount = 96,
            status = "Rafta"
        )
        LibraryPersistenceHelper.saveBooks(context, classId, listOf(book))

        // Veli yalnızca st_1 için okuma kaydı çekmiş gibi kapsamı daralt (st_2 önbellekte yok)
        val st1Record = ReadingRecord(
            id = "rec_st1",
            bookId = book.id,
            bookName = book.name,
            pageCount = book.pageCount,
            studentId = "st_1",
            studentName = "Ali Yılmaz",
            studentNumber = "1",
            startDate = 10_000L,
            endDate = 20_000L,
            earnedStars = 10
        )
        LibraryPersistenceHelper.saveReadingRecords(context, classId, listOf(st1Record))
        LibraryPersistenceHelper.invalidateTeacherReadingFullSyncState(context, classId)

        assertFalse(LibraryPersistenceHelper.isTeacherFullReadingScope(context, classId))
        assertFalse(
            LibraryPersistenceHelper.shouldPruneOrphanReadingStars(
                classId = classId,
                isParentRole = false,
                isLiveCloudReadingSynced = LibraryPersistenceHelper.isLiveCloudReadingSynced(classId),
                isTeacherFullReadingScope = LibraryPersistenceHelper.isTeacherFullReadingScope(context, classId)
            )
        )

        val st1Star = StarRewardRecord(
            id = "star_book_st1",
            classId = classId,
            studentId = "st_1",
            studentName = "Ali Yılmaz",
            studentNumber = "1",
            categoryId = "cat_kitap_kurdu",
            categoryName = "Kitap Kurdu 📚",
            starCount = 10,
            note = "Küçük Prens okundu (96 sayfa)",
            timestamp = 20_000L
        )
        val st2Star = st1Star.copy(
            id = "star_book_st2",
            studentId = "st_2",
            studentName = "Ayşe Kaya",
            note = "Başka Bir Kitap okundu (80 sayfa)"
        )
        StarRewardPersistenceHelper.saveStarRecords(context, classId, listOf(st1Star, st2Star))

        val report = LibraryPersistenceHelper.cleanupStaleAndOrphanedLibraryData(
            context = context,
            classId = classId,
            validStudents = students,
            resequenceNumbers = false
        )

        assertEquals(0, report.revokedStarsCount)
        val remainingStars = StarRewardPersistenceHelper.loadStarRecords(context, classId)
        assertEquals(setOf("star_book_st1", "star_book_st2"), remainingStars.map { it.id }.toSet())
    }

    @Test
    fun `returnBook and deleteReadingRecord on unsynced cache update summary count delta and respect StudentReadingSummary repeat check`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val classId = "cls_lib_summary_delta"
        val libPrefs = context.getSharedPreferences("biriz_library_prefs", Context.MODE_PRIVATE)
        val starPrefs = context.getSharedPreferences("biriz_star_rewards_prefs", Context.MODE_PRIVATE)
        val settingsPrefs = context.getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
        libPrefs.edit().clear().commit()
        starPrefs.edit().clear().commit()
        settingsPrefs.edit().putString("key_saved_role", "TEACHER").commit()

        // Önceden meta/reading_summary belgesinden 120 okuma sayısı gelmiş, ama tüm kayıtlar henüz yerelde yok
        libPrefs.edit().putInt("lib_reading_summary_count_$classId", 120).commit()

        val book = Book(
            id = "book_repeat_1",
            registrationNo = 1,
            name = "Şeker Portakalı",
            author = "Vasconcelos",
            pageCount = 180,
            status = "Okunuyor"
        )
        LibraryPersistenceHelper.saveBooks(context, classId, listOf(book))
        LibraryPersistenceHelper.borrowBook(context, classId, book.id, "st_1", "Elif Yazıcı")

        // Öğrencinin 1-belgelik okuma özetinde bu kitabın daha önce okunduğu kayıtlı olsun
        val studentSummary = StudentReadingSummary(
            studentId = "st_1",
            totalBooksRead = 15,
            totalPagesRead = 1500,
            totalReadingStars = 150,
            readBookIdCounts = mapOf(book.id to 1),
            readBookNameCounts = mapOf("ŞEKER PORTAKALI" to 1),
            initializedByTeacher = true
        )
        libPrefs.edit()
            .putString(
                "lib_student_reading_summary_${classId}_st_1",
                LibraryPersistenceHelper.serializeStudentReadingSummaryJson(studentSummary)
            )
            .commit()

        // Yerel okuma listesi boş olsa bile özet nedeniyle tekrar okuma -> 0 yıldız verilmeli ve toplam sayaç 120 -> 121 olmalı
        val earned = LibraryPersistenceHelper.returnBook(
            context = context,
            classRoomId = classId,
            bookId = book.id,
            studentId = "st_1",
            studentName = "Elif Yazıcı"
        )
        assertEquals(0, earned)
        assertEquals(121, LibraryPersistenceHelper.loadReadingSummaryCount(context, classId))

        // Eklenen tek kaydı silince toplam sayaç 121 -> 120'ye dönmeli (asla 0'a sıfırlanmamalı)
        val addedRecordId = LibraryPersistenceHelper.loadReadingRecords(context, classId).single().id
        LibraryPersistenceHelper.deleteReadingRecord(context, classId, addedRecordId)
        assertEquals(120, LibraryPersistenceHelper.loadReadingSummaryCount(context, classId))
    }

    @Test
    fun `cleanupStaleAndOrphanedTournamentData preserves older tournament stars when snapshot is windowed`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val classId = "cls_tourney_window"
        context.getSharedPreferences("biriz_tournament_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("biriz_star_rewards_prefs", Context.MODE_PRIVATE).edit().clear().commit()

        val recentTournament = Tournament(
            id = "t_recent_1",
            classRoomId = classId,
            name = "Satranç Turnuvası 26",
            participants = listOf("st_1", "st_2"),
            createdAt = 26_000L,
            updatedAt = 26_000L
        )
        TournamentPersistenceHelper.saveTournaments(context, classId, listOf(recentTournament))

        val olderWindowedStar = StarRewardRecord(
            id = "star_tourney_old_1",
            classId = classId,
            studentId = "st_1",
            studentName = "Öğrenci 1",
            studentNumber = "1",
            categoryId = "cat_turnuva",
            categoryName = "Turnuva Şampiyonu 🏆",
            starCount = 15,
            note = "Turnuva Ödülü: [Satranç Turnuvası 1] (Şampiyon 🥇)",
            timestamp = 1_000L
        )
        val recentStar = olderWindowedStar.copy(
            id = "star_tourney_recent_1",
            note = "Turnuva Ödülü: [Satranç Turnuvası 26] (Şampiyon 🥇)",
            timestamp = 26_000L
        )
        StarRewardPersistenceHelper.saveStarRecords(context, classId, listOf(olderWindowedStar, recentStar))

        // Varsayılan / pencereli (pruneOrphanTournamentStars = false) temizlikte 25+ eski turnuva yıldızı korunmalı
        TournamentPersistenceHelper.cleanupStaleAndOrphanedTournamentData(
            context = context,
            classId = classId,
            pruneOrphanTournamentStars = false
        )
        assertEquals(2, StarRewardPersistenceHelper.loadStarRecords(context, classId).size)

        // Sunucu tam liste döndüğünde (< 25 belge) gerçek yetim turnuva yıldızı temizlenmeli, aktif turnuvanın yıldızı kalmalı
        TournamentPersistenceHelper.cleanupStaleAndOrphanedTournamentData(
            context = context,
            classId = classId,
            pruneOrphanTournamentStars = true
        )
        val remainingIds = StarRewardPersistenceHelper.loadStarRecords(context, classId).map { it.id }
        assertEquals(listOf("star_tourney_recent_1"), remainingIds)
    }

    @Test
    fun `mergeAnnouncementsWindowPreservingOlder preserves already-loaded older announcements and prunes deletions`() {
        val classId = "cls_ann_window"
        val cachedOlderAndRecent = (1..8).map { idx ->
            Announcement(
                id = "ann_$idx",
                classId = classId,
                title = "Duyuru $idx",
                content = "İçerik $idx",
                createdAt = idx * 10_000L,
                updatedAt = idx * 10_000L
            )
        }
        // Canlı pencere (limit = 5) yalnızca 4..8 aralığını döndürüyor; ann_5 canlı pencerede silinmiş, ann_8 güncellenmiş
        val live5Window = listOf(4, 6, 7, 8).map { idx ->
            val base = cachedOlderAndRecent.first { it.id == "ann_$idx" }
            if (idx == 8) base.copy(title = "Güncel Duyuru 8") else base
        }

        val mergedWindowed = CommunicationPersistenceHelper.mergeAnnouncementsWindowPreservingOlder(
            liveWindow = live5Window,
            cachedLocal = cachedOlderAndRecent,
            deletedIds = setOf("ann_2"),
            queryLimit = 5,
            rawCloudDocCount = 5,
            isFromCache = false
        )

        // ann_1 ve ann_3 pencere altı olduğu için korunmalı; ann_2 tombstoned; ann_5 canlı pencereden düştüğü için silinmeli
        assertEquals(listOf("ann_8", "ann_7", "ann_6", "ann_4", "ann_3", "ann_1"), mergedWindowed.map { it.id })
        assertEquals("Güncel Duyuru 8", mergedWindowed.first { it.id == "ann_8" }.title)

        // Sunucu 5 limitinden az (< 5) belge döndürdüğünde koleksiyon tam gelmiştir; pencere dışındakiler de sunucuya eşitlenir
        val fullServerList = live5Window.takeLast(3)
        val mergedAuthoritative = CommunicationPersistenceHelper.mergeAnnouncementsWindowPreservingOlder(
            liveWindow = fullServerList,
            cachedLocal = cachedOlderAndRecent,
            deletedIds = emptySet(),
            queryLimit = 5,
            rawCloudDocCount = 3,
            isFromCache = false
        )
        assertEquals(listOf("ann_8", "ann_7", "ann_6"), mergedAuthoritative.map { it.id })
    }
}
