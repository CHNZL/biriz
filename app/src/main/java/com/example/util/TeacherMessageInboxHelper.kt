package com.example.util

import com.example.data.model.ChatMessage
import com.example.data.model.LinkedParentAccount
import com.example.data.model.MessageStatus
import com.example.data.model.Student
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Öğretmen Veli Mesajları ekranında öğrencilerin mesaj durumunu, renk kodlamasını ve
 * öncelik sıralamasını yöneten saf iş mantığı yardımcısı.
 *
 * Renk ve Sıralama Kuralları:
 * 1. Okunmamış veli mesajı olan öğrenciler (HAS_UNREAD -> Yeşil kart) listenin EN ÜSTÜNDE yer alır
 *    ve en eski okunmamış mesajdan en yeniye doğru (artan zaman damgası) sıralanır.
 * 2. Mesajlaşılmış ancak okunmamış mesajı kalmayan öğrenciler (READ_CONVERSATION -> Sarı kart) ve
 *    hiç mesajlaşılmamış / sohbeti temizlenmiş öğrenciler (NO_MESSAGES -> Standart kart)
 *    kendi sınıf numarası sırasında listelenir.
 * 3. Bağlı velisi olmayan pasif öğrenciler en altta sınıf numarası sırasında yer alır.
 */
object TeacherMessageInboxHelper {

    enum class StudentChatVisualState {
        HAS_UNREAD,
        READ_CONVERSATION,
        NO_MESSAGES
    }

    enum class InboxFilterMode {
        ALL,
        UNREAD_ONLY,
        LINKED_ONLY,
        UNLINKED_ONLY
    }

    data class StudentInboxSummary(
        val student: Student,
        val visibleMessages: List<ChatMessage>,
        val unreadCount: Int,
        val oldestUnreadTimestamp: Long?,
        val latestMessage: ChatMessage?,
        val visualState: StudentChatVisualState
    )

    fun extractActiveVisibleMessagesForStudent(
        studentId: String,
        chatMessages: List<ChatMessage>
    ): List<ChatMessage> {
        return chatMessages.filter { msg ->
            msg.studentId == studentId &&
                !msg.hiddenForTeacher &&
                !msg.isDeletedForEveryone
        }
    }

    fun summarizeStudent(
        student: Student,
        chatMessages: List<ChatMessage>
    ): StudentInboxSummary {
        val visibleMessages = extractActiveVisibleMessagesForStudent(student.id, chatMessages)
        val unreadParentMessages = visibleMessages.filter { msg ->
            !msg.isFromTeacher && msg.status != MessageStatus.READ
        }
        val unreadCount = unreadParentMessages.size
        val oldestUnreadTimestamp = unreadParentMessages.minOfOrNull { it.timestamp }
        val latestMessage = visibleMessages.maxByOrNull { it.timestamp }
        val visualState = when {
            unreadCount > 0 -> StudentChatVisualState.HAS_UNREAD
            visibleMessages.isNotEmpty() -> StudentChatVisualState.READ_CONVERSATION
            else -> StudentChatVisualState.NO_MESSAGES
        }
        return StudentInboxSummary(
            student = student,
            visibleMessages = visibleMessages,
            unreadCount = unreadCount,
            oldestUnreadTimestamp = oldestUnreadTimestamp,
            latestMessage = latestMessage,
            visualState = visualState
        )
    }

    fun countTotalUnreadParentMessages(chatMessages: List<ChatMessage>): Int {
        return chatMessages.count { msg ->
            !msg.isFromTeacher &&
                !msg.hiddenForTeacher &&
                !msg.isDeletedForEveryone &&
                msg.status != MessageStatus.READ
        }
    }

    fun buildSortedInboxItems(
        students: List<Student>,
        chatMessages: List<ChatMessage>,
        searchQuery: String = "",
        filterMode: InboxFilterMode = InboxFilterMode.ALL
    ): List<StudentInboxSummary> {
        val cleanQuery = searchQuery.trim()
        val messagesByStudent = chatMessages
            .filter { !it.hiddenForTeacher && !it.isDeletedForEveryone }
            .groupBy { it.studentId }

        return students
            .map { student ->
                val studentMsgs = messagesByStudent[student.id].orEmpty()
                val unreadParentMsgs = studentMsgs.filter { !it.isFromTeacher && it.status != MessageStatus.READ }
                val unreadCount = unreadParentMsgs.size
                val oldestUnreadTs = unreadParentMsgs.minOfOrNull { it.timestamp }
                val latestMsg = studentMsgs.maxByOrNull { it.timestamp }
                val state = when {
                    unreadCount > 0 -> StudentChatVisualState.HAS_UNREAD
                    studentMsgs.isNotEmpty() -> StudentChatVisualState.READ_CONVERSATION
                    else -> StudentChatVisualState.NO_MESSAGES
                }
                StudentInboxSummary(
                    student = student,
                    visibleMessages = studentMsgs,
                    unreadCount = unreadCount,
                    oldestUnreadTimestamp = oldestUnreadTs,
                    latestMessage = latestMsg,
                    visualState = state
                )
            }
            .filter { summary ->
                val student = summary.student
                val matchesSearch = cleanQuery.isBlank() ||
                    student.fullName.contains(cleanQuery, ignoreCase = true) ||
                    student.studentNumber.contains(cleanQuery, ignoreCase = true) ||
                    student.allLinkedParents.any {
                        it.name.contains(cleanQuery, ignoreCase = true) ||
                            it.email.contains(cleanQuery, ignoreCase = true)
                    }
                val matchesFilter = when (filterMode) {
                    InboxFilterMode.ALL -> true
                    InboxFilterMode.UNREAD_ONLY -> student.isParentLinked && summary.unreadCount > 0
                    InboxFilterMode.LINKED_ONLY -> student.isParentLinked
                    InboxFilterMode.UNLINKED_ONLY -> !student.isParentLinked
                }
                matchesSearch && matchesFilter
            }
            .sortedWith(
                compareBy<StudentInboxSummary>(
                    // Grup 0: Bağlı velisi olup okunmamış mesajı bulunan öğrenciler
                    // Grup 1: Bağlı velisi olup okunmamış mesajı bulunmayan öğrenciler
                    // Grup 2: Bağlı velisi olmayan pasif öğrenciler
                    { summary ->
                        when {
                            summary.student.isParentLinked && summary.unreadCount > 0 -> 0
                            summary.student.isParentLinked -> 1
                            else -> 2
                        }
                    },
                    // Okunmamış öğrencilerde en eski okunmamış mesaj EN ÜSTTE (artan zaman damgası)
                    { summary ->
                        if (summary.student.isParentLinked && summary.unreadCount > 0) {
                            summary.oldestUnreadTimestamp ?: Long.MAX_VALUE
                        } else {
                            0L
                        }
                    },
                    // Sınıf listesi (öğrenci numarası) sırası
                    { summary ->
                        summary.student.studentNumber.trim().toIntOrNull() ?: Int.MAX_VALUE
                    },
                    { summary ->
                        summary.student.fullName.lowercase(Locale.forLanguageTag("tr"))
                    }
                )
            )
    }

    /**
     * Öğrenci kartının kendisine dokunulduğunda hangi veli sohbetinin açılacağını belirler:
     * 1. Tek veli varsa doğrudan o veli.
     * 2. Birden fazla veli varsa, en eski okunmamış mesaja sahip veli.
     * 3. Okunmamış yoksa en son mesajlaşılan veli.
     * 4. Hiç mesaj yoksa ilk bağlı veli.
     */
    fun pickPrimaryParentForCardTap(
        student: Student,
        visibleStudentMessages: List<ChatMessage>
    ): LinkedParentAccount? {
        val parents = student.allLinkedParents
        if (parents.isEmpty()) return null
        if (parents.size == 1) return parents.first()

        val parentWithOldestUnread = parents.mapNotNull { parent ->
            val oldestUnread = visibleStudentMessages
                .filter { msg ->
                    !msg.isFromTeacher &&
                        msg.status != MessageStatus.READ &&
                        (msg.parentEmail.isBlank() || msg.parentEmail.trim().equals(parent.email.trim(), ignoreCase = true))
                }
                .minOfOrNull { it.timestamp }
            oldestUnread?.let { parent to it }
        }.minByOrNull { it.second }?.first
        if (parentWithOldestUnread != null) return parentWithOldestUnread

        val parentWithLatestMsg = parents.mapNotNull { parent ->
            val latestTs = visibleStudentMessages
                .filter { msg ->
                    msg.parentEmail.isBlank() || msg.parentEmail.trim().equals(parent.email.trim(), ignoreCase = true)
                }
                .maxOfOrNull { it.timestamp }
            latestTs?.let { parent to it }
        }.maxByOrNull { it.second }?.first

        return parentWithLatestMsg ?: parents.first()
    }

    fun formatCompactInboxTime(
        timestampMs: Long,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        if (timestampMs <= 0L) return ""
        val trLocale = Locale.forLanguageTag("tr")
        val targetCal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val isSameYear = targetCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)
        val isSameDay = isSameYear && targetCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)
        val yesterdayCal = Calendar.getInstance().apply {
            timeInMillis = nowMs
            add(Calendar.DAY_OF_YEAR, -1)
        }
        val isYesterday = targetCal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
            targetCal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR)

        return when {
            isSameDay -> SimpleDateFormat("HH:mm", trLocale).format(Date(timestampMs))
            isYesterday -> "Dün ${SimpleDateFormat("HH:mm", trLocale).format(Date(timestampMs))}"
            isSameYear -> SimpleDateFormat("d MMM", trLocale).format(Date(timestampMs))
            else -> SimpleDateFormat("dd.MM.yy", trLocale).format(Date(timestampMs))
        }
    }
}
