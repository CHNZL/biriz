package com.example.util

import com.example.data.model.Announcement
import com.example.data.model.BirizNotification
import com.example.data.model.ChatMessage
import com.example.data.model.MessageStatus
import com.example.data.model.NotificationType
import com.example.data.model.Student

/**
 * Hem Veli hem de Öğretmen rolleri için alt gezinme çubuğundaki "İletişim" sekmesinde
 * gösterilen okunmamış bildirim sayısını (mesaj + duyuru) tek ve tutarlı bir kaynaktan hesaplar.
 */
object CommunicationBadgeHelper {

    data class CommunicationBadgeCounts(
        val unreadMessages: Int = 0,
        val unreadAnnouncements: Int = 0
    ) {
        val total: Int get() = unreadMessages + unreadAnnouncements
    }

    /**
     * Baloncuk metni: 1..99 arası doğrudan sayıyı, 100 ve üzeri için "99+" döndürür.
     */
    fun formatBadgeLabel(count: Int): String = if (count > 99) "99+" else count.toString()

    /**
     * Veli görünümünde aktif öğrenciye ait okunmamış öğretmen mesajı + okunmamış duyuru
     * sayılarını hesaplar.
     */
    fun computeParentBadgeCounts(
        activeStudent: Student?,
        announcements: List<Announcement>,
        chatMessages: List<ChatMessage>,
        currentParentEmail: String,
        nowMillis: Long = System.currentTimeMillis()
    ): CommunicationBadgeCounts {
        if (activeStudent == null) return CommunicationBadgeCounts()

        val unreadAnnouncements = UnreadAnnouncementSpotlightHelper.buildSpotlightState(
            student = activeStudent,
            announcements = announcements
        ).unreadCount

        val parentKey = ChatVisibilityHelper.normalizeParentKey(currentParentEmail, activeStudent.id)
        val fallbackDefaultKey = "parent_${activeStudent.id}"

        val unreadMessages = chatMessages.count { msg ->
            !msg.isPendingScheduled(nowMillis) &&
                !msg.isDeletedForEveryone &&
                msg.isFromTeacher &&
                msg.status != MessageStatus.READ &&
                parentKey !in msg.hiddenForParentEmails &&
                fallbackDefaultKey !in msg.hiddenForParentEmails &&
                ChatVisibilityHelper.isMessageOwnedByParentViewer(
                    msg = msg,
                    linkedParentStudentIds = listOf(activeStudent.id),
                    currentParentEmail = currentParentEmail
                )
        }

        return CommunicationBadgeCounts(
            unreadMessages = unreadMessages,
            unreadAnnouncements = unreadAnnouncements
        )
    }

    /**
     * Öğretmen görünümünde okunmamış veli mesajı + okunmamış duyuru bildirimleri
     * toplamını hesaplar.
     */
    fun computeTeacherBadgeCounts(
        chatMessages: List<ChatMessage>,
        notifications: List<BirizNotification>
    ): CommunicationBadgeCounts {
        val unreadMessages = TeacherMessageInboxHelper.countTotalUnreadParentMessages(chatMessages)
        val unreadAnnouncements = notifications.count { notif ->
            !notif.isRead && notif.type == NotificationType.ANNOUNCEMENT
        }
        return CommunicationBadgeCounts(
            unreadMessages = unreadMessages,
            unreadAnnouncements = unreadAnnouncements
        )
    }
}
