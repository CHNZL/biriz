package com.example.util

import com.example.data.model.BirizNotification
import com.example.data.model.ChatMessage
import com.example.data.model.NotificationType

/**
 * Mesajlaşma ve uygulama güncelleme bildirimlerinin yaşam döngüsünü
 * (ekran açıkken bildirim engelleme, okununca silme, sürüme göre eski güncelleme
 * bildirimlerini otomatik temizleme) deterministik olarak yöneten yardımcı katman.
 */
object NotificationLifecycleHelper {

    private val VERSION_NAME_REGEX = Regex("""v?(\d+\.\d+\.\d+)""", RegexOption.IGNORE_CASE)

    fun isUpdateNotification(notif: BirizNotification): Boolean {
        return notif.type == NotificationType.APP_UPDATE ||
            notif.id.startsWith("app_update_") ||
            notif.targetSubPageName == "APP_UPDATE"
    }

    fun extractUpdateNotificationVersionCode(notif: BirizNotification): Int? {
        notif.targetId?.trim()?.toIntOrNull()?.let { return it }
        if (notif.id.startsWith("app_update_")) {
            notif.id.removePrefix("app_update_").trim().toIntOrNull()?.let { return it }
        }
        val versionName = extractUpdateNotificationVersionName(notif) ?: return null
        val parts = versionName.split(".").mapNotNull { part ->
            part.filter { it.isDigit() }.toIntOrNull()
        }
        return when {
            parts.size >= 3 -> parts[0] * 1000 + parts[1] * 100 + parts[2]
            parts.size == 2 -> parts[0] * 1000 + parts[1] * 100
            parts.size == 1 -> 1000 + parts[0]
            else -> null
        }
    }

    fun extractUpdateNotificationVersionName(notif: BirizNotification): String? {
        val fromTitle = VERSION_NAME_REGEX.find(notif.title)?.groupValues?.getOrNull(1)
        if (!fromTitle.isNullOrBlank()) return fromTitle
        val fromMessage = VERSION_NAME_REGEX.find(notif.message)?.groupValues?.getOrNull(1)
        if (!fromMessage.isNullOrBlank()) return fromMessage
        return null
    }

    fun compareVersionNames(first: String, second: String): Int {
        val fParts = first.trim().removePrefix("v").removePrefix("V").split(".").mapNotNull { it.toIntOrNull() }
        val sParts = second.trim().removePrefix("v").removePrefix("V").split(".").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(fParts.size, sParts.size)
        for (i in 0 until maxLen) {
            val f = fParts.getOrElse(i) { 0 }
            val s = sParts.getOrElse(i) { 0 }
            if (f != s) return f.compareTo(s)
        }
        return 0
    }

    /**
     * Güncelleme bildiriminin yüklü sürüm veya son sunucu kontrolüne göre geçersizleşip
     * otomatik olarak silinmesi gerekip gerekmediğini belirler.
     */
    fun isStaleUpdateNotification(
        notif: BirizNotification,
        currentVersionCode: Int,
        currentVersionName: String,
        latestCheckInfo: UpdateInfo? = null
    ): Boolean {
        if (!isUpdateNotification(notif)) return false

        // Sunucu son kontrolü "güncelleme yok" diyorsa tüm güncelleme bildirimlerini temizle
        if (latestCheckInfo != null && !latestCheckInfo.isUpdateAvailable) {
            return true
        }

        val notifCode = extractUpdateNotificationVersionCode(notif)
        val notifName = extractUpdateNotificationVersionName(notif)

        // Yüklü sürüm kodu veya sürüm adı bildirimdeki sürüme eşit veya büyükse artık eskimiştir
        if (notifCode != null && notifCode <= currentVersionCode) {
            return true
        }
        if (notifName != null && compareVersionNames(notifName, currentVersionName) <= 0) {
            return true
        }

        // Sürüm bilgisi hiç çıkarılamayan eski/bozuk güncelleme bildirimlerini de temizle
        if (notifCode == null && notifName == null) {
            return true
        }

        // Daha yeni bir sürüm yayınlanmışsa ondan eski olan bildirimleri de temizle
        if (latestCheckInfo != null && latestCheckInfo.isUpdateAvailable) {
            if (notifCode != null && notifCode < latestCheckInfo.latestVersionCode) {
                return true
            }
            if (notifName != null && compareVersionNames(notifName, latestCheckInfo.latestVersionName) < 0) {
                return true
            }
        }

        return false
    }

    fun pruneStaleUpdateNotifications(
        notifications: List<BirizNotification>,
        currentVersionCode: Int,
        currentVersionName: String,
        latestCheckInfo: UpdateInfo? = null
    ): List<BirizNotification> {
        return notifications.filterNot {
            isStaleUpdateNotification(
                notif = it,
                currentVersionCode = currentVersionCode,
                currentVersionName = currentVersionName,
                latestCheckInfo = latestCheckInfo
            )
        }
    }

    /**
     * Gelen bir sohbet mesajının mevcut oturumdaki kullanıcıya ait yeni bir gelen mesaj olup olmadığını belirler.
     * Veli rolünde bağlı öğrenci listesi boşsa kesinlikle false döner (fail-closed).
     */
    fun isIncomingMessageForViewer(
        msg: ChatMessage,
        viewerIsTeacher: Boolean,
        viewerIsParent: Boolean,
        linkedParentStudentIds: List<String>,
        currentUserEmail: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (msg.isTeacherClearedNotice() || msg.isPendingScheduled(nowMillis)) return false
        return when {
            viewerIsTeacher -> !msg.isFromTeacher
            viewerIsParent -> {
                if (!msg.isFromTeacher) return false
                ChatVisibilityHelper.isMessageOwnedByParentViewer(
                    msg = msg,
                    linkedParentStudentIds = linkedParentStudentIds,
                    currentParentEmail = currentUserEmail
                )
            }
            else -> false
        }
    }

    /**
     * Bir mesaj emoji tepkisinin mevcut oturumdaki kullanıcıya bildirim olarak iletilip
     * iletilemeyeceğini rol, bağlı öğrenci ve çoklu veli e-posta izolasyonu ile doğrular.
     */
    fun isChatReactionNotificationAllowedForViewer(
        msg: ChatMessage,
        reactorParticipantKey: String,
        viewerIsTeacher: Boolean,
        viewerIsParent: Boolean,
        linkedParentStudentIds: Collection<String>,
        currentUserEmail: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (msg.isTeacherClearedNotice() || msg.isDeletedForEveryone || msg.isPendingScheduled(nowMillis)) return false
        if (reactorParticipantKey.isBlank()) return false

        val ownParticipantKey = ChatFeatureHelper.reactionParticipantKey(
            viewerIsTeacher = viewerIsTeacher,
            userEmail = currentUserEmail,
            studentId = msg.studentId
        )
        val isOwnReaction = reactorParticipantKey == ownParticipantKey ||
            (viewerIsTeacher && reactorParticipantKey == "teacher")
        if (isOwnReaction) return false

        return when {
            viewerIsTeacher -> reactorParticipantKey != "teacher"
            viewerIsParent -> {
                if (!ChatVisibilityHelper.isMessageOwnedByParentViewer(
                        msg = msg,
                        linkedParentStudentIds = linkedParentStudentIds,
                        currentParentEmail = currentUserEmail
                    )
                ) {
                    return false
                }
                // Veliye yalnızca öğretmenin bıraktığı tepkiler bildirim üretir
                reactorParticipantKey == "teacher"
            }
            else -> false
        }
    }

    /**
     * İlk girişte veya yerel önbellekten buluta geçerken eski tepkilerin yeniymiş gibi
     * toplu bildirim üretmesini engeller; yalnızca canlı tepki değişimlerine izin verir.
     */
    fun shouldEmitLiveReactionNotification(
        msgId: String,
        msgTimestamp: Long,
        reactorParticipantKey: String,
        newEmoji: String,
        prevReactionsSnapshot: Map<String, Map<String, String>>?,
        effectiveBaselineMs: Long
    ): Boolean {
        if (prevReactionsSnapshot == null || newEmoji.isBlank()) return false
        val wasMessageTracked = prevReactionsSnapshot.containsKey(msgId)
        if (wasMessageTracked) {
            return prevReactionsSnapshot[msgId]?.get(reactorParticipantKey) != newEmoji
        }
        // Önceki anlık görüntüde hiç bulunmayan bir mesaj için yalnızca temel eşik sonrası yeni mesajlara izin ver
        return effectiveBaselineMs > 0L && msgTimestamp > effectiveBaselineMs
    }

    /**
     * Tek bir bildirimin veli oturumunda gösterilmeye yetkili olup olmadığını doğrular.
     * Başka öğrenciye, başka veliye veya öğretmen ekranlarına ait bildirimleri engeller.
     */
    fun isNotificationAllowedForParent(
        notif: BirizNotification,
        linkedStudentIds: Set<String>,
        currentUserEmail: String = "",
        messagesById: Map<String, ChatMessage> = emptyMap()
    ): Boolean {
        if (isUpdateNotification(notif)) return true
        if (linkedStudentIds.isEmpty()) return false

        val targetSub = notif.targetSubPageName.uppercase()
        if (targetSub.startsWith("ILETISIM_") ||
            targetSub == "SINIF_LISTESI" ||
            targetSub == "KITAPLIK" ||
            targetSub == "YILDIZLAR" ||
            targetSub == "TURNUVA"
        ) {
            return false
        }

        if (notif.type == NotificationType.MESSAGE ||
            notif.id.startsWith("msg_notif_") ||
            notif.id.startsWith("msg_react_") ||
            notif.id.startsWith("sched_confirm_")
        ) {
            if (notif.id.startsWith("sched_confirm_")) return false
            val targetStudentId = notif.targetId?.takeIf { it.isNotBlank() }
                ?: if (notif.id.startsWith("msg_notif_")) notif.id.removePrefix("msg_notif_").takeIf { it.isNotBlank() } else null
            if (targetStudentId.isNullOrBlank() || targetStudentId !in linkedStudentIds) {
                return false
            }

            if (notif.id.startsWith("msg_react_") && messagesById.isNotEmpty()) {
                val matchedMsg = messagesById.values.firstOrNull { m ->
                    notif.id.startsWith("msg_react_${m.id}_")
                }
                if (matchedMsg != null && !ChatVisibilityHelper.isMessageOwnedByParentViewer(
                        msg = matchedMsg,
                        linkedParentStudentIds = linkedStudentIds,
                        currentParentEmail = currentUserEmail
                    )
                ) {
                    return false
                }
            }
            return true
        }

        if (notif.type == NotificationType.STAR_REWARD ||
            notif.type == NotificationType.LIBRARY ||
            notif.type == NotificationType.TOURNAMENT ||
            notif.type == NotificationType.SEATING ||
            notif.type == NotificationType.GROUP ||
            notif.type == NotificationType.PARENT_REGISTRATION
        ) {
            val tid = notif.targetId?.takeIf { it.isNotBlank() }
            if (tid != null && tid !in linkedStudentIds) {
                return false
            }
        }

        return true
    }

    /**
     * Yerel önbellekte önceden birikmiş olsa dahi mevcut oturum rolüne / bağlı öğrencilere
     * ait olmayan tüm özel bildirimleri ayıklar.
     */
    fun sanitizeNotificationsForViewer(
        notifications: List<BirizNotification>,
        viewerIsTeacher: Boolean,
        viewerIsParent: Boolean,
        linkedParentStudentIds: Collection<String>,
        currentUserEmail: String = "",
        messagesById: Map<String, ChatMessage> = emptyMap()
    ): List<BirizNotification> {
        if (viewerIsTeacher) return notifications
        if (!viewerIsParent) {
            return notifications.filter { isUpdateNotification(it) }
        }
        val linkedSet = linkedParentStudentIds.filter { it.isNotBlank() }.toSet()
        return notifications.filter { notif ->
            isNotificationAllowedForParent(
                notif = notif,
                linkedStudentIds = linkedSet,
                currentUserEmail = currentUserEmail,
                messagesById = messagesById
            )
        }
    }

    /**
     * Kullanıcının tam o anda ilgili öğrencinin mesajlaşma ekranında aktif olup olmadığını belirler.
     * Aktif sohbet ekranındayken yeni mesaj için sesli/görsel bildirim üretilmez; mesaj anında okundu sayılır.
     */
    fun isChatScreenActivelyOpenForStudent(
        studentId: String,
        viewerIsTeacher: Boolean,
        viewerIsParent: Boolean,
        isAppInForeground: Boolean,
        isTeacherChatPageOpen: Boolean,
        activeTeacherChatStudentId: String?,
        isParentCommTabActive: Boolean,
        isParentChatSubTabActive: Boolean,
        activeParentStudentId: String?,
        isNotificationCenterOpen: Boolean
    ): Boolean {
        if (!isAppInForeground || isNotificationCenterOpen) return false
        return when {
            viewerIsTeacher -> {
                isTeacherChatPageOpen && activeTeacherChatStudentId == studentId
            }
            viewerIsParent -> {
                isParentCommTabActive && isParentChatSubTabActive && activeParentStudentId == studentId
            }
            else -> false
        }
    }

    fun removeMessageNotificationsForStudent(
        notifications: List<BirizNotification>,
        studentId: String
    ): List<BirizNotification> {
        return notifications.filterNot { notif ->
            notif.type == NotificationType.MESSAGE &&
                !notif.id.startsWith("msg_react_") &&
                !notif.id.startsWith("sched_confirm_") &&
                (notif.targetId == studentId || notif.id == "msg_notif_$studentId")
        }
    }

    const val MAX_SYNCED_READ_IDS = 15
    const val MAX_SYNCED_SEEN_KEYS = 16
    const val MAX_SYNCED_MESSAGE_IDS = 12
    private const val MAX_SYNCED_UPDATE_IDS = 6
    const val MAX_SYNCED_KEY_LENGTH = 128

    fun effectiveBaselineMs(state: NotificationReadSyncState): Long {
        return maxOf(state.baselineMs, state.readAllBeforeMs)
    }

    /**
     * Buluta yazılacak okundu durumunu 1 KiB (1-2 Write Unit) Firestore Enterprise hedefine
     * yaklaştırır; aşırı uzun/bozuk anahtarları ayıklar ve güncelleme bildirimlerinin
     * kapatılma bilgisini korur.
     */
    fun compactForCloudStorage(state: NotificationReadSyncState): NotificationReadSyncState {
        val updateIds = state.readNotificationIds
            .map { it.trim() }
            .filter { it.startsWith("app_update_") && it.length <= MAX_SYNCED_KEY_LENGTH }
            .takeLast(MAX_SYNCED_UPDATE_IDS)
        val regularBudget = (MAX_SYNCED_READ_IDS - updateIds.size).coerceAtLeast(0)
        val regularIds = state.readNotificationIds
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("app_update_") && it.length <= MAX_SYNCED_KEY_LENGTH }
            .takeLast(regularBudget)
        val compactReadIds = LinkedHashSet<String>(updateIds.size + regularIds.size).apply {
            addAll(updateIds)
            addAll(regularIds)
        }
        return NotificationReadSyncState(
            readAllBeforeMs = state.readAllBeforeMs,
            baselineMs = state.baselineMs,
            readNotificationIds = compactReadIds,
            seenEventKeys = capPreservingOrder(state.seenEventKeys, emptyList(), MAX_SYNCED_SEEN_KEYS),
            dismissedMessageIds = capPreservingOrder(state.dismissedMessageIds, emptyList(), MAX_SYNCED_MESSAGE_IDS)
        )
    }

    /**
     * İki cihaz arasındaki okundu/temizlendi durumunu kayıpsız ve tek yönlü (monotonic) olarak birleştirir.
     */
    fun mergeReadSyncState(
        local: NotificationReadSyncState,
        remote: NotificationReadSyncState
    ): NotificationReadSyncState {
        val mergedReadIds = capPreservingOrder(local.readNotificationIds, remote.readNotificationIds, MAX_SYNCED_READ_IDS * 2)
        val merged = NotificationReadSyncState(
            readAllBeforeMs = maxOf(local.readAllBeforeMs, remote.readAllBeforeMs),
            baselineMs = maxOf(local.baselineMs, remote.baselineMs),
            readNotificationIds = mergedReadIds,
            seenEventKeys = capPreservingOrder(local.seenEventKeys, remote.seenEventKeys, MAX_SYNCED_SEEN_KEYS),
            dismissedMessageIds = capPreservingOrder(local.dismissedMessageIds, remote.dismissedMessageIds, MAX_SYNCED_MESSAGE_IDS)
        )
        return compactForCloudStorage(merged)
    }

    private fun capPreservingOrder(
        first: Collection<String>,
        second: Collection<String>,
        limit: Int
    ): Set<String> {
        val ordered = LinkedHashSet<String>()
        first.forEach { raw ->
            val clean = raw.trim()
            if (clean.isNotBlank() && clean.length <= MAX_SYNCED_KEY_LENGTH) ordered.add(clean)
        }
        second.forEach { raw ->
            val clean = raw.trim()
            if (clean.isNotBlank() && clean.length <= MAX_SYNCED_KEY_LENGTH) ordered.add(clean)
        }
        if (ordered.size <= limit) return ordered
        return ordered.toList().takeLast(limit).toCollection(LinkedHashSet())
    }

    /**
     * Bir bildirimin kullanıcı tarafından (bu cihazda veya başka bir cihazda)
     * daha önce okunmuş / kapatılmış olup olmadığını belirler.
     */
    fun isNotificationDismissed(
        notif: BirizNotification,
        state: NotificationReadSyncState
    ): Boolean {
        if (notif.id in state.readNotificationIds) return true
        if (notif.id.startsWith("notif_")) {
            val eventKey = notif.id.removePrefix("notif_")
            if (eventKey.isNotBlank() && eventKey in state.seenEventKeys) return true
        }
        if (isUpdateNotification(notif)) {
            return false
        }
        return state.readAllBeforeMs > 0L && notif.timestamp in 1L..state.readAllBeforeMs
    }

    fun isChatMessageNotificationDismissed(
        msg: ChatMessage,
        state: NotificationReadSyncState
    ): Boolean {
        if (msg.id in state.dismissedMessageIds) return true
        return state.readAllBeforeMs > 0L && msg.timestamp in 1L..state.readAllBeforeMs
    }

    fun pruneDismissedNotifications(
        notifications: List<BirizNotification>,
        state: NotificationReadSyncState
    ): List<BirizNotification> {
        return notifications.filterNot { isNotificationDismissed(it, state) }
    }

    fun recordSingleNotificationRead(
        state: NotificationReadSyncState,
        notificationId: String,
        extraDismissedMessageIds: Collection<String> = emptyList()
    ): NotificationReadSyncState {
        val extraSeen = if (notificationId.startsWith("notif_")) {
            listOf(notificationId.removePrefix("notif_")).filter { it.isNotBlank() }
        } else {
            emptyList()
        }
        return compactForCloudStorage(
            NotificationReadSyncState(
                readAllBeforeMs = state.readAllBeforeMs,
                baselineMs = state.baselineMs,
                readNotificationIds = capPreservingOrder(state.readNotificationIds, listOf(notificationId), MAX_SYNCED_READ_IDS * 2),
                seenEventKeys = capPreservingOrder(state.seenEventKeys, extraSeen, MAX_SYNCED_SEEN_KEYS),
                dismissedMessageIds = capPreservingOrder(state.dismissedMessageIds, extraDismissedMessageIds, MAX_SYNCED_MESSAGE_IDS)
            )
        )
    }

    fun recordAllNotificationsRead(
        state: NotificationReadSyncState,
        currentNotifications: List<BirizNotification>,
        currentUnreadMessageIds: Collection<String> = emptyList(),
        currentSeenEventKeys: Collection<String> = emptyList(),
        nowMillis: Long = System.currentTimeMillis()
    ): NotificationReadSyncState {
        val maxNotifTs = currentNotifications.maxOfOrNull { it.timestamp } ?: 0L
        val cutoffMs = maxOf(nowMillis, state.readAllBeforeMs, maxNotifTs)
        // readAllBeforeMs (cutoffMs) zaman damgalı tüm normal bildirimleri zaten bastırır;
        // yalnızca güncelleme bildirimleri ve zaman damgasız/özel kimlikler listede tutulur.
        val retainedReadIds = LinkedHashSet<String>().apply {
            state.readNotificationIds.forEach { id ->
                if (id.startsWith("app_update_")) add(id)
            }
            currentNotifications.forEach { notif ->
                if (isUpdateNotification(notif) || notif.timestamp <= 0L || notif.timestamp > cutoffMs) {
                    if (notif.id.isNotBlank()) add(notif.id)
                }
            }
        }
        val nonTimestampedEventKeys = currentNotifications.mapNotNull { notif ->
            if (notif.id.startsWith("notif_") && (notif.timestamp <= 0L || notif.timestamp > cutoffMs)) {
                notif.id.removePrefix("notif_").takeIf { it.isNotBlank() }
            } else {
                null
            }
        }
        return compactForCloudStorage(
            NotificationReadSyncState(
                readAllBeforeMs = cutoffMs,
                baselineMs = maxOf(state.baselineMs, cutoffMs),
                readNotificationIds = retainedReadIds,
                seenEventKeys = capPreservingOrder(
                    state.seenEventKeys.toList().takeLast(6),
                    (nonTimestampedEventKeys + currentSeenEventKeys).takeLast(10),
                    12
                ),
                dismissedMessageIds = capPreservingOrder(
                    emptyList(),
                    currentUnreadMessageIds.toList().takeLast(10),
                    10
                )
            )
        )
    }

    fun recordDismissedMessageIds(
        state: NotificationReadSyncState,
        messageIds: Collection<String>
    ): NotificationReadSyncState {
        if (messageIds.isEmpty()) return state
        return compactForCloudStorage(
            state.copy(
                dismissedMessageIds = capPreservingOrder(state.dismissedMessageIds, messageIds, MAX_SYNCED_MESSAGE_IDS)
            )
        )
    }
}

/**
 * Aynı hesabın farklı cihazlarında bildirimlerin tekrar baştan gelmesini önlemek için
 * bulutta tutulan kişi ve sınıf bazlı okundu / temizlendi eşitleme durumu.
 */
data class NotificationReadSyncState(
    val readAllBeforeMs: Long = 0L,
    val baselineMs: Long = 0L,
    val readNotificationIds: Set<String> = emptySet(),
    val seenEventKeys: Set<String> = emptySet(),
    val dismissedMessageIds: Set<String> = emptySet()
)
