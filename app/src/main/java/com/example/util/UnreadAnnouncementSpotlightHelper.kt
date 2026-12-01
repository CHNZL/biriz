package com.example.util

import com.example.data.model.Announcement
import com.example.data.model.AnnouncementTargetType
import com.example.data.model.Student

/**
 * Veli ana ekranında okunmamış öğretmen duyurularını dikkat çekici animasyonlu
 * mektup zarfı olarak göstermek için kullanılan saf iş mantığı yardımcısı.
 */
object UnreadAnnouncementSpotlightHelper {

    data class AnnouncementSpotlightState(
        val unreadAnnouncements: List<Announcement> = emptyList(),
        val unreadCount: Int = 0,
        val latestUnread: Announcement? = null,
        val hasPollInUnread: Boolean = false,
        val hasEditedInUnread: Boolean = false,
        val badgeLabel: String = "",
        val headlineText: String = "",
        val ctaLabel: String = "",
        val unreadKeys: Set<String> = emptySet()
    )

    /**
     * Bir duyuru için oturum içi benzersiz izleme anahtarı üretir.
     * Öğretmen aynı duyuruyu düzenlediğinde (isEdited = true ve updatedAt değiştiğinde)
     * yeni bir anahtar oluşur, böylece düzenlenmiş duyuru veliye yeniden gösterilir.
     */
    fun announcementVersionKey(announcement: Announcement): String {
        val versionTs = if (announcement.isEdited && announcement.updatedAt > 0L) {
            announcement.updatedAt
        } else {
            announcement.createdAt
        }
        return "${announcement.id}:$versionTs"
    }

    /**
     * Aktif öğrenci için görünür ve henüz okunmamış duyuruları derler.
     */
    fun buildSpotlightState(
        student: Student?,
        announcements: List<Announcement>
    ): AnnouncementSpotlightState {
        if (student == null || announcements.isEmpty()) {
            return AnnouncementSpotlightState()
        }

        val unread = announcements
            .filter { ann ->
                val isVisibleToStudent =
                    ann.targetType == AnnouncementTargetType.ALL_CLASS ||
                        ann.targetStudentIds.isEmpty() ||
                        ann.targetStudentIds.contains(student.id)
                isVisibleToStudent &&
                    AnnouncementIdentityHelper.findStudentReadTimestamp(student, ann.readReceipts) == null
            }
            .sortedByDescending { ann ->
                if (ann.isEdited && ann.updatedAt > 0L) ann.updatedAt else ann.createdAt
            }

        if (unread.isEmpty()) {
            return AnnouncementSpotlightState()
        }

        val count = unread.size
        val badgeLabel = if (count == 1) "YENİ DUYURU" else "YENİ $count DUYURU"
        val headlineText = if (count == 1) {
            "Öğretmeninizden Yeni Duyuru Var!"
        } else {
            "Öğretmeninizden $count Okunmamış Duyuru Var!"
        }
        val ctaLabel = if (count == 1) {
            "Zarfı Aç ve Duyuruyu Oku"
        } else {
            "Duyurulara Git ($count)"
        }

        return AnnouncementSpotlightState(
            unreadAnnouncements = unread,
            unreadCount = count,
            latestUnread = unread.firstOrNull(),
            hasPollInUnread = unread.any { it.poll?.options?.isNotEmpty() == true },
            hasEditedInUnread = unread.any { it.isEdited },
            badgeLabel = badgeLabel,
            headlineText = headlineText,
            ctaLabel = ctaLabel,
            unreadKeys = unread.map { announcementVersionKey(it) }.toSet()
        )
    }

    /**
     * Animasyonlu mektup zarfı penceresinin şu an gösterilip gösterilmeyeceğini belirler:
     * - Yalnızca Veli Ana Ekranında (HOME) ve başka bir pencere/bildirim merkezi açık değilken görünür.
     * - Uygulama her yeni açıldığında [dismissedKeysForStudent] boş başladığından okunmamış duyuru
     *   varsa her açılışta mutlaka gösterilir.
     * - Aynı oturum içinde kapatıldıktan sonra yeni bir duyuru yayınlanır veya mevcut bir duyuru
     *   düzenlenirse (yeni sürüm anahtarı oluşursa) tekrar gösterilir.
     */
    fun shouldShowSpotlight(
        state: AnnouncementSpotlightState,
        dismissedKeysForStudent: Set<String>,
        isHomeTab: Boolean,
        hasBlockingModal: Boolean
    ): Boolean {
        if (!isHomeTab || hasBlockingModal || state.unreadCount <= 0) return false
        return state.unreadKeys.any { it !in dismissedKeysForStudent }
    }
}
