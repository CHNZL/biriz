package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.Announcement
import com.example.data.model.AnnouncementTargetType
import com.example.data.model.BirizNotification
import com.example.data.model.Book
import com.example.data.model.ChatMessage
import com.example.data.model.ClassRoom
import com.example.data.model.DeskPosition
import com.example.data.model.DoorPosition
import com.example.data.model.MessageStatus
import com.example.data.model.NotificationType
import com.example.data.model.ScheduleConfig
import com.example.data.model.ScheduleLesson
import com.example.data.model.ScheduleTimelineItem
import com.example.data.model.SeatingConfig
import com.example.data.model.SeatingPlanState
import com.example.data.model.StarRewardRecord
import com.example.data.model.Student
import com.example.data.model.Tournament
import com.example.data.model.TournamentMatch
import com.example.data.model.UserRole
import com.example.data.model.WindowPosition
import com.example.data.repository.StarRewardPersistenceHelper
import com.example.ui.components.BentoCard
import com.example.ui.components.MessageInfoDialog
import com.example.ui.components.MessageLongPressActionDialog
import com.example.ui.components.NotificationCenterDialog
import com.example.ui.components.ReactionDetailsDialog
import com.example.ui.theme.birizAtmosphericBackground
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.components.ReplyComposerBanner
import com.example.ui.components.UnreadAnnouncementEnvelopeOverlay
import com.example.ui.components.UserAvatarCircle
import com.example.ui.components.UserProfileMenuDialog
import com.example.ui.components.WhatsAppChatBubble
import com.example.ui.components.WhatsAppChatComposer
import com.example.ui.theme.BirizAmber
import com.example.ui.theme.BirizBorder
import com.example.ui.theme.BirizDarkCardBorder
import com.example.ui.theme.BirizDarkCardGlass
import com.example.ui.theme.BirizDarkSurfaceGlass
import com.example.ui.theme.BirizDarkTextMuted
import com.example.ui.theme.BirizDarkTextPrimary
import com.example.ui.theme.BirizDarkTextSecondary
import com.example.ui.theme.BirizNavyDark
import com.example.ui.theme.BirizNavyLight
import com.example.ui.theme.BirizNavyPrimary
import com.example.ui.theme.BirizTextMuted
import com.example.ui.theme.BirizTextPrimary
import com.example.ui.theme.BirizTextSecondary
import com.example.ui.theme.BirizTurquoise
import com.example.ui.viewmodel.AuthenticatedUser
import com.example.util.AnnouncementIdentityHelper
import com.example.util.ChatFeatureHelper
import com.example.util.ChatVisibilityHelper
import com.example.util.CommunicationPersistenceHelper
import com.example.util.LibraryPersistenceHelper
import com.example.util.ParentPrivacyHelper
import com.example.data.model.TournamentStatus
import com.example.util.NotificationCategory
import com.example.util.NotificationLifecycleHelper
import com.example.util.NotificationPreferencesHelper
import com.example.util.ScheduleHelper
import com.example.util.TournamentEngine
import com.example.util.TournamentOutcomeHelper
import com.example.util.TournamentPersistenceHelper
import com.example.util.TurkishTextHelper
import com.example.util.CommunicationBadgeHelper
import com.example.util.UnreadAnnouncementSpotlightHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Veli Portalı Navigasyon Sekmeleri
 */
enum class ParentPortalTab(
    val title: String,
    val iconVector: ImageVector,
    val emoji: String,
    val showInBottomBar: Boolean = true
) {
    HOME("Ana Sayfa", Icons.Default.Home, "🏠"),
    STARS("Yıldızlar", Icons.Default.Star, "⭐"),
    DAILY_QUIZ("Günün Soruları", Icons.Default.Quiz, "🎯", showInBottomBar = false),
    GIFT_EVENT("Sürpriz Hediye", Icons.Default.CardGiftcard, "🎁", showInBottomBar = false),
    BIRTHDAY_GIFT("Doğum Günü", Icons.Default.CardGiftcard, "🎂", showInBottomBar = false),
    READING("Kitaplık", Icons.Default.MenuBook, "📚"),
    EXAMS("Sınavlar", Icons.Default.FactCheck, "📊"),
    SCHEDULE("Dersler", Icons.Default.Schedule, "📅", showInBottomBar = false),
    SEATING("Sıra Düzeni", Icons.Default.EventSeat, "🪑", showInBottomBar = false),
    TOURNAMENT("Turnuva", Icons.Default.EmojiEvents, "🏆"),
    COMMUNICATION("İletişim", Icons.Default.Chat, "💬")
}

@Composable
fun ParentPortalSubScreen(
    classRoom: ClassRoom?,
    allStudents: List<Student>,
    linkedStudents: List<Student>,
    activeStudent: Student?,
    announcements: List<Announcement>,
    chatMessages: List<ChatMessage>,
    scheduleConfig: ScheduleConfig,
    scheduleLessons: List<ScheduleLesson>,
    seatingPlanState: SeatingPlanState,
    currentUser: AuthenticatedUser,
    notifications: List<BirizNotification>,
    isNotificationCenterOpen: Boolean = false,
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onLinkStudentByCode: (String) -> Unit,
    onUnlinkStudent: (String) -> Unit = {},
    onSelectActiveStudent: (String) -> Unit,
    onDeleteRole: () -> Unit = {},
    onDeleteEntireAccount: () -> Unit = {},
    onOpenNotificationCenter: () -> Unit,
    onCloseNotificationCenter: () -> Unit = {},
    onMarkNotificationAsRead: (String) -> Unit = {},
    onMarkAllNotificationsAsRead: () -> Unit = {},
    onOpenUpdateDialog: () -> Unit = {},
    onLogout: () -> Unit = {},
    onVotePoll: (String, String) -> Unit,
    onSendChatMessage: (String, String, ChatMessage?) -> Unit,
    onToggleChatReaction: (String, String) -> Unit = { _, _ -> },
    onMarkAnnouncementRead: (String) -> Unit = {},
    requestedTab: ParentPortalTab? = null,
    requestedCommIsChat: Boolean? = null,
    onRequestedTabConsumed: () -> Unit = {},
    onCommunicationTabStateChanged: (isCommTabActive: Boolean, isChatSubTabActive: Boolean) -> Unit = { _, _ -> },
    onMarkChatAsRead: (String) -> Unit = {},
    onDeleteChatMessagesForMe: (Set<String>) -> Unit = {},
    onDeleteChatMessagesForEveryone: (Set<String>) -> Unit = {},
    onClearChatHistoryForMe: (String) -> Unit = {},
    hasMoreOlderChatMessages: Boolean = false,
    isLoadingOlderChatMessages: Boolean = false,
    onLoadOlderChatMessages: () -> Unit = {},
    hasMoreOlderAnnouncements: Boolean = false,
    isLoadingOlderAnnouncements: Boolean = false,
    onLoadOlderAnnouncements: () -> Unit = {},
    notificationPreferences: Map<String, Boolean> = NotificationPreferencesHelper.defaultPreferences(),
    onToggleNotificationCategory: (NotificationCategory, Boolean) -> Unit = { _, _ -> },
    onSetAllNotificationCategories: (Boolean) -> Unit = {},
    quietHoursConfig: com.example.util.QuietHoursConfig = com.example.util.QuietHoursConfig(),
    deferredQuietCount: Int = 0,
    onToggleQuietHours: (Boolean) -> Unit = {},
    onUpdateQuietHoursWindow: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    onFullscreenFocusModeChanged: (Boolean) -> Unit = {},
    onUpdateOwnParentPhone: ((phone: String, relationship: String?) -> Unit)? = null
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(ParentPortalTab.HOME) }
    var isQuizFullscreenActive by remember { mutableStateOf(false) }
    var dailyQuizInitialTab by remember { mutableIntStateOf(0) }
    var isCommChatSubTabActive by remember { mutableStateOf(true) }
    var showLinkCodeDialog by remember { mutableStateOf(false) }
    var showProfileMenuDialog by remember { mutableStateOf(false) }
    var studentToUnlink by remember { mutableStateOf<Student?>(null) }
    var inviteCodeInput by remember { mutableStateOf("") }
    var chatInputText by remember { mutableStateOf("") }

    // Okunmamış duyuru animasyonlu zarf oturum durumu:
    // Uygulama her açıldığında (soğuk başlatma veya arka plandan geri dönüşte) sıfırlanır.
    var dismissedAnnouncementKeysByStudent by remember {
        mutableStateOf<Map<String, Set<String>>>(emptyMap())
    }
    var foregroundResumeTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        var wasStopped = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    wasStopped = true
                }
                Lifecycle.Event.ON_START -> {
                    if (wasStopped) {
                        dismissedAnnouncementKeysByStudent = emptyMap()
                        foregroundResumeTick += 1
                        wasStopped = false
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Dışarıdan (ör. bildirime dokunularak) belirli bir sekmeye geçiş istendiyse uygula
    LaunchedEffect(requestedTab, requestedCommIsChat) {
        if (requestedTab != null) {
            activeTab = requestedTab
            if (requestedTab == ParentPortalTab.COMMUNICATION) {
                isCommChatSubTabActive = requestedCommIsChat ?: true
            }
            onRequestedTabConsumed()
        }
    }

    // Aktif iletişim/sohbet durumu ViewModel'e canlı aktarılır (sohbet açıkken bildirim üretilmemesi için)
    LaunchedEffect(activeTab, isCommChatSubTabActive) {
        onCommunicationTabStateChanged(
            activeTab == ParentPortalTab.COMMUNICATION,
            isCommChatSubTabActive
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            onCommunicationTabStateChanged(false, false)
        }
    }

    // Velinin bağlı olduğu çocuk kimlikleri kümesi (Gizlilik ve filtreleme için)
    val linkedStudentIds = remember(linkedStudents) { linkedStudents.map { it.id }.toSet() }
    val safeNotifications = remember(notifications, linkedStudentIds, currentUser.email, chatMessages) {
        NotificationLifecycleHelper.sanitizeNotificationsForViewer(
            notifications = notifications,
            viewerIsTeacher = false,
            viewerIsParent = true,
            linkedParentStudentIds = linkedStudentIds,
            currentUserEmail = currentUser.email,
            messagesById = chatMessages.associateBy { it.id }
        )
    }

    LaunchedEffect(activeTab, activeStudent) {
        if (activeTab != ParentPortalTab.DAILY_QUIZ || activeStudent == null) {
            isQuizFullscreenActive = false
        }
    }
    LaunchedEffect(isQuizFullscreenActive) {
        onFullscreenFocusModeChanged(isQuizFullscreenActive)
    }
    DisposableEffect(Unit) {
        onDispose {
            onFullscreenFocusModeChanged(false)
        }
    }

    // Geri Tuşu: Detay ekranlarındayken ana sayfaya dön (tam ekran soru çözümünde kendi onaylı koruyucusu devrededir)
    BackHandler(enabled = activeTab != ParentPortalTab.HOME && !isQuizFullscreenActive) {
        activeTab = ParentPortalTab.HOME
    }

    // Aktif sınıf kimliği ve bağlı öğrenci kümesi
    val classRoomId = classRoom?.id ?: ""
    val linkedStudentIdsKey = remember(linkedStudentIds) {
        linkedStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct().sorted().joinToString(",")
    }

    // Yıldız kayıtları: Ana Sayfa'da yerel önbellek + yalnızca velinin kendi öğrencilerinin yıldızları canlı dinlenir;
    // Veli yıldız verileri öğrenci başına TEK BELGELİK özet (`student_star_summaries/{studentId}`)
    // üzerinden okunur (BirizViewModel ile aynı FirestoreListenerHub kanalını paylaşır -> 1 okuma).
    var allClassStars by remember(classRoomId) {
        mutableStateOf(
            if (classRoom != null) StarRewardPersistenceHelper.loadStarRecords(context, classRoom.id) else emptyList()
        )
    }
    var studentStarSummaries by remember(classRoomId, linkedStudentIdsKey) {
        mutableStateOf<Map<String, com.example.data.repository.StudentStarSummary>>(
            if (classRoom != null) {
                linkedStudentIds.mapNotNull { sid ->
                    StarRewardPersistenceHelper.loadStudentStarSummary(context, classRoom.id, sid)?.let { sid to it }
                }.toMap()
            } else emptyMap()
        )
    }

    DisposableEffect(classRoomId, linkedStudentIdsKey) {
        val cid = classRoom?.id
        if (!cid.isNullOrBlank() && linkedStudentIds.isNotEmpty()) {
            val reg = StarRewardPersistenceHelper.observeStudentStarSummariesForParent(
                context = context,
                classId = cid,
                studentIds = linkedStudentIds
            ) { summaryMap ->
                studentStarSummaries = summaryMap
                val recentMerged = summaryMap.values
                    .flatMap { it.recentStars }
                    .distinctBy { it.id }
                    .sortedByDescending { it.timestamp }
                if (recentMerged.isNotEmpty()) {
                    allClassStars = recentMerged
                }
            }
            onDispose { reg?.remove() }
        } else {
            onDispose {}
        }
    }

    // Sınıf geneli yıldız sıralaması yalnızca Yıldızlar sekmesine girildiğinde TEK BELGELİK özet üzerinden
    // canlı yüklenir (yüzlerce kayıt yerine 1 okuma; eski öğretmen APK'sında otomatik yedek kanala düşer).
    var classStarTotalsSummary by remember(classRoomId) {
        mutableStateOf<Map<String, Int>?>(
            if (classRoom != null) {
                StarRewardPersistenceHelper.loadClassStarTotalsSummary(context, classRoom.id).takeIf { it.isNotEmpty() }
            } else null
        )
    }

    DisposableEffect(classRoomId, activeTab == ParentPortalTab.STARS) {
        val cid = classRoom?.id
        if (!cid.isNullOrBlank() && activeTab == ParentPortalTab.STARS) {
            val reg = StarRewardPersistenceHelper.observeFirestoreStarsSummaryForParent(context, cid) { totals ->
                classStarTotalsSummary = totals
            }
            onDispose { reg?.remove() }
        } else {
            onDispose {}
        }
    }

    // Aktif öğrencinin 1 belgelik yıldız özeti ve son 5 yıldız kaydı
    val activeStudentStarSummary = remember(studentStarSummaries, activeStudent, allClassStars, classRoomId) {
        val sid = activeStudent?.id ?: return@remember null
        studentStarSummaries[sid] ?: run {
            val fallbackRecords = allClassStars.filter { it.studentId == sid }
            if (fallbackRecords.isNotEmpty()) {
                StarRewardPersistenceHelper.buildStudentStarSummary(
                    classId = classRoomId,
                    studentId = sid,
                    recordsForStudent = fallbackRecords,
                    initializedByTeacher = false
                )
            } else null
        }
    }
    val activeStudentStars = remember(activeStudentStarSummary, allClassStars, activeStudent) {
        activeStudentStarSummary?.recentStars ?: if (activeStudent != null) {
            allClassStars.filter { it.studentId == activeStudent.id }
                .sortedByDescending { it.timestamp }
                .take(StarRewardPersistenceHelper.MAX_RECENT_PARENT_STARS)
        } else emptyList()
    }
    val totalStars = remember(activeStudentStarSummary, classStarTotalsSummary, activeStudent, activeStudentStars) {
        activeStudentStarSummary?.totalStars
            ?: activeStudent?.id?.let { classStarTotalsSummary?.get(it) }
            ?: activeStudentStars.sumOf { it.starCount }
    }

    // Kitaplık, turnuva ve Günün Soruları durumları (açılışta anında yerel önbellekten yüklenir; ağır dinleyiciler tembel açılır)
    var classBooks by remember { mutableStateOf(emptyList<Book>()) }
    var rawReadingRecords by remember { mutableStateOf(emptyList<com.example.data.model.ReadingRecord>()) }
    var studentReadingSummaries by remember(classRoomId, linkedStudentIdsKey) {
        mutableStateOf<Map<String, com.example.data.model.StudentReadingSummary>>(
            if (classRoom != null && linkedStudentIds.isNotEmpty()) {
                linkedStudentIds.mapNotNull { sid ->
                    LibraryPersistenceHelper.loadStudentReadingSummary(context, classRoom.id, sid)?.let { sid to it }
                }.toMap()
            } else emptyMap()
        )
    }
    var fullLoadedReadingRecordsByStudent by remember(classRoomId) {
        mutableStateOf<Map<String, List<com.example.data.model.ReadingRecord>>>(emptyMap())
    }
    var isLoadingOlderReadingRecords by remember(classRoomId) { mutableStateOf(false) }
    var olderReadingRecordsError by remember(classRoomId) { mutableStateOf<String?>(null) }
    var classLibraryRequests by remember { mutableStateOf(emptyList<com.example.data.model.LibraryBookRequest>()) }
    var classTournaments by remember { mutableStateOf(emptyList<Tournament>()) }
    var tournamentMatches by remember { mutableStateOf(emptyList<TournamentMatch>()) }
    var classDailyQuizzes by remember { mutableStateOf(emptyList<com.example.data.model.DailyQuiz>()) }
    var classDailyQuizSubmissions by remember { mutableStateOf(emptyList<com.example.data.model.DailyQuizSubmission>()) }
    var isDailyQuizSyncing by remember { mutableStateOf(false) }
    val dailyQuizSyncScope = rememberCoroutineScope()

    fun refreshDailyQuizzesNow(
        targetClassId: String = classRoom?.id.orEmpty(),
        force: Boolean = false
    ) {
        if (targetClassId.isBlank() || targetClassId == "default") return
        if (isDailyQuizSyncing) return
        dailyQuizSyncScope.launch {
            isDailyQuizSyncing = true
            try {
                val quizzesResult = if (force) {
                    com.example.util.DailyQuizPersistenceHelper.refreshQuizzesFromCloud(context, targetClassId, force = true)
                } else {
                    com.example.util.DailyQuizPersistenceHelper.fetchQuizzesIfStale(
                        context = context,
                        classId = targetClassId,
                        ttlMs = com.example.util.DailyQuizPersistenceHelper.PARENT_QUIZZES_TAB_TTL_MS,
                        force = false
                    )
                }
                quizzesResult.onSuccess { classDailyQuizzes = it }

                val subsResult = if (force) {
                    com.example.util.DailyQuizPersistenceHelper.refreshSubmissionsForStudentsFromCloud(
                        context = context,
                        classId = targetClassId,
                        studentIds = linkedStudentIds,
                        force = true,
                        forceFullHistory = true
                    )
                } else {
                    com.example.util.DailyQuizPersistenceHelper.fetchSubmissionsForStudentsIfStale(
                        context = context,
                        classId = targetClassId,
                        studentIds = linkedStudentIds,
                        ttlMs = com.example.util.DailyQuizPersistenceHelper.PARENT_DAILY_QUIZ_ENTRY_TTL_MS,
                        force = false
                    )
                }
                subsResult.onSuccess { classDailyQuizSubmissions = it }
            } finally {
                isDailyQuizSyncing = false
            }
        }
    }

    // Not: Günün Soruları sekmesi ve Ana Sayfa senkronizasyonu aşağıdaki birleşik nabız/TTL
    // LaunchedEffect blokları (satır 800+) tarafından tekil olarak yürütülür; burada çift çağrı yapılmaz.

    // 1) Açılışta yerel önbellekleri anında doldur (0 Firestore okuması)
    LaunchedEffect(classRoom?.id, linkedStudentIdsKey) {
        val cid = classRoom?.id
        if (!cid.isNullOrBlank()) {
            val scopedSet = linkedStudentIds.toSet()
            classBooks = LibraryPersistenceHelper.loadBooks(context, cid)
            rawReadingRecords = LibraryPersistenceHelper.loadReadingRecords(context, cid)
            classLibraryRequests = com.example.util.LibraryRequestPersistenceHelper.loadRequests(context, cid)
            classTournaments = TournamentPersistenceHelper.loadTournaments(context, cid)
            classDailyQuizzes = com.example.util.DailyQuizPersistenceHelper.loadQuizzes(context, cid)
            classDailyQuizSubmissions = com.example.util.DailyQuizPersistenceHelper.loadSubmissions(context, cid)
                .let { all -> if (scopedSet.isNotEmpty()) all.filter { it.studentId in scopedSet } else all }
        } else {
            classBooks = emptyList()
            rawReadingRecords = emptyList()
            classLibraryRequests = emptyList()
            classTournaments = emptyList()
            classDailyQuizzes = emptyList()
            classDailyQuizSubmissions = emptyList()
        }
    }

    // 1f) Okuma & Başarı Rozetleri öğretmen yapılandırması (tek 1 belge + nabız/30 dk TTL, 0 dinleyici)
    var classBadgeConfig by remember(classRoomId) {
        mutableStateOf(
            if (classRoomId.isNotBlank()) {
                com.example.data.repository.ClassBadgeConfigPersistenceHelper.loadLocal(context, classRoomId)
            } else {
                com.example.util.StudentMilestoneBadgesHelper.ClassBadgeConfig.DEFAULT
            }
        )
    }
    LaunchedEffect(classRoomId, activeTab == ParentPortalTab.HOME) {
        if (classRoomId.isNotBlank() && activeTab == ParentPortalTab.HOME) {
            classBadgeConfig = com.example.data.repository.ClassBadgeConfigPersistenceHelper.fetchIfStale(
                context = context,
                classId = classRoomId
            )
        }
    }

    // 1f2) Yayınlanan Optik Sınav Sonuç Belgeleri (nabız + 15 dk TTL, yalnızca bu çocuğun sonucu okunur)
    var parentOpticalExamsBundle by remember(classRoomId, activeStudent?.id) {
        val sid = activeStudent?.id.orEmpty()
        val sNum = activeStudent?.studentNumber.orEmpty()
        mutableStateOf(
            if (classRoomId.isNotBlank() && sid.isNotBlank()) {
                com.example.data.repository.OpticalExamPersistenceHelper.loadParentPublishedBundleLocal(
                    context = context,
                    classId = classRoomId,
                    studentId = sid,
                    studentNumber = sNum
                )
            } else {
                com.example.data.repository.OpticalExamPersistenceHelper.ParentOpticalExamsBundle()
            }
        )
    }
    var isOpticalExamsSyncing by remember { mutableStateOf(false) }

    fun refreshParentOpticalExams(force: Boolean = false) {
        val cid = classRoomId
        val sid = activeStudent?.id.orEmpty()
        val sNum = activeStudent?.studentNumber.orEmpty()
        if (cid.isBlank() || sid.isBlank() || isOpticalExamsSyncing) return
        dailyQuizSyncScope.launch {
            isOpticalExamsSyncing = true
            try {
                parentOpticalExamsBundle = com.example.data.repository.OpticalExamPersistenceHelper
                    .fetchPublishedExamsAndStudentResultsForParent(
                        context = context,
                        classId = cid,
                        studentId = sid,
                        studentNumber = sNum,
                        force = force
                    )
            } finally {
                isOpticalExamsSyncing = false
            }
        }
    }

    LaunchedEffect(
        classRoomId,
        activeStudent?.id,
        activeTab == ParentPortalTab.HOME || activeTab == ParentPortalTab.EXAMS,
        foregroundResumeTick
    ) {
        if (classRoomId.isNotBlank() && !activeStudent?.id.isNullOrBlank() &&
            (activeTab == ParentPortalTab.HOME || activeTab == ParentPortalTab.EXAMS)
        ) {
            refreshParentOpticalExams(force = false)
        }
    }

    // 1g) Sürpriz Hediye & Paylaşım Etkinliği: Sıfır kalıcı dinleyici; 30 dk TTL önbellekli 1 belgelik ayar
    // + yalnızca aktifse çocuğun kendi 1 belgelik katılım kaydı + WorkManager açılış bildirimi zamanlayıcısı.
    var giftEventConfig by remember(classRoomId) {
        mutableStateOf(com.example.data.repository.GiftEventPersistenceHelper.loadConfigLocal(context, classRoomId))
    }
    var activeGiftEventClaim by remember(classRoomId, activeStudent?.id, giftEventConfig?.campaignId) {
        val cfg = giftEventConfig
        val sid = activeStudent?.id
        mutableStateOf(
            if (cfg != null && !sid.isNullOrBlank()) {
                com.example.data.repository.GiftEventPersistenceHelper.loadStudentClaimLocal(context, classRoomId, cfg.campaignId, sid)
            } else null
        )
    }

    LaunchedEffect(classRoomId, linkedStudentIdsKey) {
        if (classRoomId.isNotBlank()) {
            val freshCfg = com.example.data.repository.GiftEventPersistenceHelper.fetchConfigIfStale(
                context = context,
                classId = classRoomId,
                force = false
            )
            giftEventConfig = freshCfg
            com.example.util.GiftEventNotificationScheduler.syncScheduledNotification(
                context = context,
                classId = classRoomId,
                config = freshCfg,
                linkedStudentIds = linkedStudentIds.toList()
            )
        } else {
            giftEventConfig = null
        }
    }

    LaunchedEffect(classRoomId, activeStudent?.id, giftEventConfig?.campaignId, giftEventConfig?.isEnabled) {
        val cfg = giftEventConfig
        val sid = activeStudent?.id
        if (classRoomId.isNotBlank() && cfg != null && !sid.isNullOrBlank() &&
            com.example.data.model.GiftEventEngine.isVisibleForStudent(cfg, sid)
        ) {
            val freshClaim = com.example.data.repository.GiftEventPersistenceHelper.fetchStudentClaimIfStale(
                context = context,
                classId = classRoomId,
                campaignId = cfg.campaignId,
                studentId = sid,
                force = false
            )
            if (freshClaim != null) {
                activeGiftEventClaim = freshClaim
            }
        }
    }

    // 1h) Gizli Planlamalı Doğum Günü Hediyesi: Tek belgelik sınıf planı (30 dk TTL, 0 dinleyici).
    // Öğrencinin planlanan günü gelmeden önce claim belgesi dahi okunmaz (kota dostu & tam sürpriz).
    var birthdayGiftConfig by remember(classRoomId) {
        mutableStateOf(
            if (classRoomId.isNotBlank()) {
                com.example.data.repository.BirthdayGiftPersistenceHelper.loadBirthdayConfigLocal(context, classRoomId)
            } else null
        )
    }
    val activeBirthdayEntry = remember(birthdayGiftConfig, activeStudent?.id) {
        val sid = activeStudent?.id
        if (sid.isNullOrBlank()) null else birthdayGiftConfig?.entries?.get(sid)
    }
    var activeBirthdayGiftClaim by remember(classRoomId, activeStudent?.id, activeBirthdayEntry?.scheduledDateYmd) {
        val sid = activeStudent?.id
        val ymd = activeBirthdayEntry?.scheduledDateYmd
        mutableStateOf(
            if (classRoomId.isNotBlank() && !sid.isNullOrBlank() && !ymd.isNullOrBlank()) {
                com.example.data.repository.BirthdayGiftPersistenceHelper.loadBirthdayClaimLocal(context, classRoomId, sid, ymd)
            } else null
        )
    }

    LaunchedEffect(classRoomId) {
        if (classRoomId.isNotBlank()) {
            birthdayGiftConfig = com.example.data.repository.BirthdayGiftPersistenceHelper.fetchBirthdayConfigIfStale(
                context = context,
                classId = classRoomId,
                force = false
            )
        } else {
            birthdayGiftConfig = null
        }
    }

    LaunchedEffect(classRoomId, activeStudent?.id, activeBirthdayEntry?.scheduledDateYmd, activeBirthdayEntry?.isScheduled) {
        val sid = activeStudent?.id
        val entry = activeBirthdayEntry
        if (classRoomId.isNotBlank() && !sid.isNullOrBlank() && entry != null &&
            com.example.data.model.GiftEventEngine.isBirthdayGiftRevealedToday(entry)
        ) {
            val freshClaim = com.example.data.repository.BirthdayGiftPersistenceHelper.fetchBirthdayClaimIfStale(
                context = context,
                classId = classRoomId,
                studentId = sid,
                scheduledDateYmd = entry.scheduledDateYmd,
                force = false
            )
            if (freshClaim != null) {
                activeBirthdayGiftClaim = freshClaim
            }
        }
    }

    // 1i) Arkadaş Doğum Günü Hediyeleşmesi: Yalnızca aktif 1 haftalık doğum günü penceresinde
    // arkadaş varsa tek seferlik (10 dk TTL) gönderim geçmişi çekilir; doğum günü olmayan haftalarda 0 okuma!
    val activeBirthdayPeerEntries = remember(birthdayGiftConfig, activeStudent?.id) {
        val sid = activeStudent?.id ?: return@remember emptyList()
        com.example.data.model.GiftEventEngine.activePeerBirthdayEntriesForSender(birthdayGiftConfig, sid)
    }
    var sentBirthdayPeerGifts by remember(classRoomId, activeStudent?.id) {
        val sid = activeStudent?.id
        mutableStateOf(
            if (classRoomId.isNotBlank() && !sid.isNullOrBlank()) {
                com.example.data.repository.BirthdayGiftPersistenceHelper.loadCachedSentBirthdayPeerGifts(
                    context = context,
                    classId = classRoomId,
                    senderId = sid
                )
            } else emptyList()
        )
    }
    var selectedBirthdayPeerTarget by remember(classRoomId, activeStudent?.id) {
        mutableStateOf<Pair<com.example.data.model.BirthdayGiftEntry, Student>?>(null)
    }

    LaunchedEffect(classRoomId, activeStudent?.id, activeBirthdayPeerEntries.size) {
        val sid = activeStudent?.id
        if (classRoomId.isNotBlank() && !sid.isNullOrBlank() && activeBirthdayPeerEntries.isNotEmpty()) {
            sentBirthdayPeerGifts = com.example.data.repository.BirthdayGiftPersistenceHelper.fetchSentBirthdayPeerGiftsIfStale(
                context = context,
                classId = classRoomId,
                senderId = sid,
                force = false
            )
        }
    }

    // 1) Kota Dostu Nabız + Delta Senkronizasyonu: Veli ekranlarında Günün Soruları için
    // kalıcı 2 ayrı snapshot listener (LIMIT 5 + LIMIT 12 = her açılışta ~24-34 RU) açmak yerine
    // `meta/activity_pulse.dailyQuizzesAt` + artımlı delta + TTL ile yalnızca öğretmen değişiklik
    // yaptığında soru çeker (normal açılışlarda 0-1 RU ve 0 kalıcı dinleyici).
    LaunchedEffect(classRoom?.id, activeTab, foregroundResumeTick) {
        val cid = classRoom?.id
        if (cid.isNullOrBlank()) return@LaunchedEffect
        val isDailyQuizTab = activeTab == ParentPortalTab.DAILY_QUIZ
        val isHomeTab = activeTab == ParentPortalTab.HOME
        if (!isDailyQuizTab && !isHomeTab) return@LaunchedEffect
        val ttl = if (isDailyQuizTab) {
            com.example.util.DailyQuizPersistenceHelper.PARENT_QUIZZES_TAB_TTL_MS
        } else {
            com.example.util.DailyQuizPersistenceHelper.PARENT_QUIZZES_HOME_TTL_MS
        }
        com.example.util.DailyQuizPersistenceHelper.fetchQuizzesIfStale(
            context = context,
            classId = cid,
            ttlMs = ttl,
            force = false
        ).onSuccess { updated ->
            classDailyQuizzes = updated
        }
    }

    LaunchedEffect(
        classRoom?.id,
        linkedStudentIdsKey,
        activeTab,
        classDailyQuizzes.isNotEmpty(),
        foregroundResumeTick
    ) {
        val cid = classRoom?.id
        if (cid.isNullOrBlank() || linkedStudentIds.isEmpty()) return@LaunchedEffect
        val shouldSyncForDailyQuiz = activeTab == ParentPortalTab.DAILY_QUIZ
        val shouldSyncForHome = activeTab == ParentPortalTab.HOME && classDailyQuizzes.isNotEmpty()
        if (shouldSyncForDailyQuiz || shouldSyncForHome) {
            val ttl = if (shouldSyncForDailyQuiz) {
                com.example.util.DailyQuizPersistenceHelper.PARENT_DAILY_QUIZ_ENTRY_TTL_MS
            } else {
                com.example.util.DailyQuizPersistenceHelper.PARENT_SUBMISSIONS_TTL_MS
            }
            com.example.util.DailyQuizPersistenceHelper.fetchSubmissionsForStudentsIfStale(
                context = context,
                classId = cid,
                studentIds = linkedStudentIds,
                ttlMs = ttl,
                force = false
            ).onSuccess { updated ->
                classDailyQuizSubmissions = updated
            }
        }
    }

    // 2) Tembel Yükleme + Nabız Senkronizasyonu: Kitaplık sekmesinde 40-60 KB katalog ve talepler
    // için kalıcı canlı dinleyici açmak yerine saat kaymasına dayanıklı nabız + TTL tek seferlik
    // okuma kullanılır (değişiklik yoksa 0 RU); yeni veli talepleri anında yerel dinleyiciden yansır.
    // Okuma geçmişi için öğrenci başına TEK BELGELİK özet (`student_reading_summaries/{sid}`)
    // dinlenir (1 okuma); toplamlar ve "Okundu" rozetleri %100 doğru kalırken açılışta son 5 kitap gösterilir.
    DisposableEffect(classRoom?.id, linkedStudentIdsKey, activeTab == ParentPortalTab.READING) {
        val cid = classRoom?.id
        if (!cid.isNullOrBlank() && activeTab == ParentPortalTab.READING) {
            val linkedSet = linkedStudentIds.toSet()
            val readingSummaryListener = LibraryPersistenceHelper.observeStudentReadingSummariesForParent(
                context = context,
                classId = cid,
                studentIds = linkedStudentIds
            ) { summaryMap ->
                studentReadingSummaries = summaryMap
            }
            val localRequestsListener = com.example.util.LibraryRequestPersistenceHelper.observeLocalRequests(
                context = context,
                classId = cid
            ) { allLocal ->
                classLibraryRequests = if (linkedSet.isEmpty()) {
                    allLocal
                } else {
                    allLocal.filter { it.studentId in linkedSet }
                }
            }
            onDispose {
                readingSummaryListener?.remove()
                localRequestsListener.remove()
            }
        } else {
            onDispose {}
        }
    }

    LaunchedEffect(
        classRoom?.id,
        linkedStudentIdsKey,
        activeTab == ParentPortalTab.READING,
        foregroundResumeTick
    ) {
        val cid = classRoom?.id
        if (cid.isNullOrBlank() || activeTab != ParentPortalTab.READING) return@LaunchedEffect
        classBooks = LibraryPersistenceHelper.fetchBooksSummaryForParentIfStale(
            context = context,
            classId = cid,
            force = false
        )
        if (linkedStudentIds.isNotEmpty()) {
            classLibraryRequests = com.example.util.LibraryRequestPersistenceHelper.fetchRequestsForStudentsIfStale(
                context = context,
                classId = cid,
                studentIds = linkedStudentIds,
                force = false
            )
        }
    }

    // 3) Tembel Yükleme (Lazy Loading): Turnuva listesi yalnızca Turnuva sekmesine girilince canlı dinlenir.
    DisposableEffect(classRoom?.id, activeTab == ParentPortalTab.TOURNAMENT) {
        val cid = classRoom?.id
        if (!cid.isNullOrBlank() && activeTab == ParentPortalTab.TOURNAMENT) {
            val tourneysListener = TournamentPersistenceHelper.observeFirestoreTournaments(context, cid) { updated ->
                classTournaments = updated
            }
            onDispose {
                tourneysListener?.remove()
            }
        } else {
            onDispose {}
        }
    }

    val activeStudentReadingSummary = remember(studentReadingSummaries, rawReadingRecords, activeStudent) {
        val sid = activeStudent?.id ?: return@remember null
        studentReadingSummaries[sid] ?: run {
            val fallbackLocal = rawReadingRecords.filter { it.studentId == sid }
            if (fallbackLocal.isNotEmpty()) {
                LibraryPersistenceHelper.buildStudentReadingSummary(
                    studentId = sid,
                    recordsForStudent = fallbackLocal,
                    initializedByTeacher = false
                )
            } else null
        }
    }
    val activeStudentFullLoadedRecords = remember(fullLoadedReadingRecordsByStudent, activeStudent) {
        val sid = activeStudent?.id ?: return@remember null
        fullLoadedReadingRecordsByStudent[sid]
    }
    val studentReadingRecords = remember(activeStudentReadingSummary, activeStudentFullLoadedRecords, rawReadingRecords, activeStudent) {
        val sid = activeStudent?.id ?: return@remember emptyList()
        when {
            activeStudentFullLoadedRecords != null -> {
                LibraryPersistenceHelper.mergeSummaryAndFullReadingRecords(
                    summary = activeStudentReadingSummary,
                    fullLoadedRecords = activeStudentFullLoadedRecords
                )
            }
            activeStudentReadingSummary != null -> activeStudentReadingSummary.recentRecords
            else -> rawReadingRecords
                .filter { it.studentId == sid }
                .distinctBy { it.id }
                .sortedByDescending { maxOf(it.endDate, it.createdAt) }
                .take(LibraryPersistenceHelper.MAX_RECENT_PARENT_READING_RECORDS)
        }
    }
    val hasMoreOlderReadingRecords = remember(activeStudentReadingSummary, activeStudentFullLoadedRecords, studentReadingRecords) {
        val totalCount = activeStudentReadingSummary?.totalBooksRead ?: studentReadingRecords.size
        activeStudentFullLoadedRecords == null && totalCount > studentReadingRecords.size
    }
    val activeStudentLibraryRequests = remember(classLibraryRequests, activeStudent) {
        if (activeStudent != null) {
            classLibraryRequests.filter { it.studentId == activeStudent.id }
        } else emptyList()
    }

    val activeTournament = remember(classTournaments) {
        classTournaments.firstOrNull { it.status == TournamentStatus.DEVAM_EDIYOR }
            ?: classTournaments.firstOrNull()
    }
    var selectedTournamentId by remember { mutableStateOf<String?>(null) }
    val selectedPortalTournament = remember(classTournaments, selectedTournamentId, activeTournament) {
        selectedTournamentId?.let { id -> classTournaments.find { it.id == id } } ?: activeTournament
    }

    // Turnuva maçları yalnızca Turnuva sekmesi açıkken ve turnuva henüz tamamlanmamışsa (veya yerelde maç önbelleği yoksa) canlı dinlenir
    DisposableEffect(selectedPortalTournament?.id, selectedPortalTournament?.status, activeTab == ParentPortalTab.TOURNAMENT) {
        val tid = selectedPortalTournament?.id
        if (!tid.isNullOrBlank()) {
            val localMatches = TournamentPersistenceHelper.loadMatches(context, tid)
            tournamentMatches = localMatches
            val needsLiveMatches = activeTab == ParentPortalTab.TOURNAMENT &&
                (selectedPortalTournament?.status != TournamentStatus.TAMAMLANDI || localMatches.isEmpty())
            val matchesListener = if (needsLiveMatches) {
                TournamentPersistenceHelper.observeFirestoreMatches(context, tid) { updated ->
                    tournamentMatches = updated
                }
            } else null
            onDispose {
                matchesListener?.remove()
            }
        } else {
            tournamentMatches = emptyList()
            onDispose {}
        }
    }

    // Velinin görebileceği duyurular (Tüm sınıfa veya bu öğrenciye özel duyurular)
    val parentAnnouncements = remember(announcements, activeStudent) {
        if (activeStudent == null) announcements
        else announcements.filter { ann ->
            ann.targetType == com.example.data.model.AnnouncementTargetType.ALL_CLASS ||
            ann.targetStudentIds.isEmpty() ||
            ann.targetStudentIds.contains(activeStudent.id)
        }
    }

    // Aktif öğrenci için okunmamış duyuru zarfı özeti ve görünürlük kararı
    val unreadAnnouncementSpotlight = remember(activeStudent, parentAnnouncements) {
        UnreadAnnouncementSpotlightHelper.buildSpotlightState(
            student = activeStudent,
            announcements = parentAnnouncements
        )
    }
    val parentCommBadges = remember(activeStudent, parentAnnouncements, chatMessages, currentUser.email) {
        CommunicationBadgeHelper.computeParentBadgeCounts(
            activeStudent = activeStudent,
            announcements = parentAnnouncements,
            chatMessages = chatMessages,
            currentParentEmail = currentUser.email
        )
    }
    val activeStudentDismissedAnnouncementKeys = remember(activeStudent?.id, dismissedAnnouncementKeysByStudent) {
        activeStudent?.id?.let { dismissedAnnouncementKeysByStudent[it] }.orEmpty()
    }
    val hasBlockingOverlay = isNotificationCenterOpen ||
        showLinkCodeDialog ||
        showProfileMenuDialog ||
        studentToUnlink != null ||
        selectedBirthdayPeerTarget != null ||
        requestedTab != null ||
        isQuizFullscreenActive
    val showUnreadAnnouncementEnvelope = UnreadAnnouncementSpotlightHelper.shouldShowSpotlight(
        state = unreadAnnouncementSpotlight,
        dismissedKeysForStudent = activeStudentDismissedAnnouncementKeys,
        isHomeTab = activeTab == ParentPortalTab.HOME,
        hasBlockingModal = hasBlockingOverlay
    )

    // Bugünkü dersler (PZT, SAL, ÇAR, PER, CUM)
    val todayCode = remember {
        when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "PZT"
            Calendar.TUESDAY -> "SAL"
            Calendar.WEDNESDAY -> "ÇAR"
            Calendar.THURSDAY -> "PER"
            Calendar.FRIDAY -> "CUM"
            else -> "PZT" // Hafta sonu için Pazartesi planını önizle
        }
    }
    val todayLessons = remember(scheduleLessons, todayCode) {
        scheduleLessons.filter {
            it.dayOfWeek == todayCode ||
                    (todayCode in listOf("ÇAR", "CAR") && it.dayOfWeek in listOf("ÇAR", "CAR"))
        }.sortedBy { it.lessonIndex }
    }

    // Oturma yeri bilgisi
    val studentSeatDesc = remember(seatingPlanState, activeStudent) {
        if (activeStudent != null) {
            val entry = seatingPlanState.assignments.entries.firstOrNull { it.value == activeStudent.id }
            if (entry != null) {
                val parts = entry.key.split("-")
                val g = if (parts.isNotEmpty()) (parts[0].removePrefix("g").toIntOrNull() ?: 0) + 1 else 1
                val r = if (parts.size > 1) (parts[1].removePrefix("r").toIntOrNull() ?: 0) + 1 else 1
                "Grup $g, Sıra $r"
            } else "Henüz bir sıraya atanmadı"
        } else "Belirtilmedi"
    }

    val primaryTextColor = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryTextColor = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .birizAtmosphericBackground(isDarkTheme)
            .testTag("screen_parent_portal")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {

            // =========================================================================
            // 1. ÜST HEADER: OCEAN-TEAL STUDIO (Tam Ekran Soru Çözümünde Gizlenir)
            // =========================================================================
            if (!isQuizFullscreenActive) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Color.Transparent,
                shadowElevation = if (isDarkTheme) 0.dp else 6.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CommDesignTokens.heroGradient(isDarkTheme))
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.08f),
                                radius = size.height * 1.15f,
                                center = Offset(size.width * 0.92f, size.height * 0.10f)
                            )
                            drawCircle(
                                color = BirizTurquoise.copy(alpha = 0.12f),
                                radius = size.height * 0.85f,
                                center = Offset(size.width * 0.14f, size.height * 1.15f)
                            )
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Sol: Geri + BİRİZ Amblem + Selamlama
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { activeTab = ParentPortalTab.HOME }
                                .testTag("parent_header_home_logo")
                        ) {
                            if (activeTab != ParentPortalTab.HOME) {
                                CommIconActionButton(
                                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Ana Sayfaya Dön",
                                    onClick = { activeTab = ParentPortalTab.HOME },
                                    tint = Color.White,
                                    containerColor = Color.White.copy(alpha = 0.16f),
                                    borderColor = Color.White.copy(alpha = 0.24f),
                                    visualSize = 36.dp,
                                    iconSize = 18.dp
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .padding(3.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                androidx.compose.foundation.Image(
                                    painter = painterResource(id = R.drawable.ic_biriz_emblem),
                                    contentDescription = "BİRİZ Ana Sayfa",
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "${currentUser.fullName} 👋",
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 15.5.sp,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = BirizTurquoise.copy(alpha = 0.28f),
                                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.25f))
                                    ) {
                                        Text(
                                            text = "Veli Portalı",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp)
                                        )
                                    }
                                    if (classRoom != null) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "• ${classRoom.gradeLevel}/${classRoom.section}",
                                            fontSize = 11.5.sp,
                                            color = Color.White.copy(alpha = 0.90f),
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }

                        // Sağ: Bildirim Zili (>= 48.dp dokunma alanı) + Profil Avatarı
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val unreadNotificationsCount = safeNotifications.count { !it.isRead }
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable { onOpenNotificationCenter() }
                                    .testTag("parent_notification_bell")
                            ) {
                                Surface(
                                    modifier = Modifier.size(38.dp),
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.26f))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Notifications,
                                            contentDescription = "Bildirimler",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        if (unreadNotificationsCount > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(top = 5.dp, end = 5.dp)
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(BirizAmber)
                                            )
                                        }
                                    }
                                }
                            }

                            UserAvatarCircle(
                                user = currentUser,
                                isDarkTheme = isDarkTheme,
                                onClick = { showProfileMenuDialog = true },
                                size = 38.dp
                            )
                        }
                    }
                }
            }
            } // !isQuizFullscreenActive (Üst Header Sonu)

            // =========================================================================
            // 2. ANA İÇERİK ALANI (SEÇİLİ SEKME VEYA BENTO DASHBOARD)
            // =========================================================================
            Box(modifier = Modifier.weight(1f)) {
                if (activeStudent == null) {
                    ParentEmptyStateView(
                        isDarkTheme = isDarkTheme,
                        onOpenCodeDialog = { showLinkCodeDialog = true }
                    )
                } else {
                    when (activeTab) {
                        ParentPortalTab.HOME -> {
                            ParentDashboardHomeView(
                                student = activeStudent,
                                linkedStudents = linkedStudents,
                                classRoom = classRoom,
                                totalStars = totalStars,
                                lastStarRecord = activeStudentStars.maxByOrNull { it.timestamp },
                                scheduleConfig = scheduleConfig,
                                todayLessons = todayLessons,
                                studentSeatDesc = studentSeatDesc,
                                readingRecords = studentReadingRecords,
                                totalBooksReadCount = activeStudentReadingSummary?.takeIf { it.initializedByTeacher }?.totalBooksRead
                                    ?: maxOf(activeStudentReadingSummary?.totalBooksRead ?: 0, studentReadingRecords.distinctBy { it.id }.size),
                                classBooks = classBooks,
                                activeTournament = activeTournament,
                                activeTournamentMatches = if (selectedPortalTournament?.id == activeTournament?.id) tournamentMatches else emptyList(),
                                allStudents = allStudents,
                                lastAnnouncement = parentAnnouncements.firstOrNull(),
                                unreadAnnouncementsCount = parentCommBadges.unreadAnnouncements,
                                unreadChatMessagesCount = parentCommBadges.unreadMessages,
                                lastChatMessage = chatMessages.filter { it.studentId == activeStudent.id }.lastOrNull(),
                                dailyQuizzes = classDailyQuizzes,
                                dailyQuizSubmissions = classDailyQuizSubmissions,
                                publishedOpticalExams = parentOpticalExamsBundle.publishedExams,
                                opticalStudentResultsByExamId = parentOpticalExamsBundle.studentResultsByExamId,
                                giftEventConfig = giftEventConfig,
                                giftEventClaim = activeGiftEventClaim,
                                birthdayGiftConfig = birthdayGiftConfig,
                                birthdayGiftEntry = activeBirthdayEntry,
                                birthdayGiftClaim = activeBirthdayGiftClaim,
                                sentBirthdayPeerGifts = sentBirthdayPeerGifts,
                                badgeConfig = classBadgeConfig,
                                isDarkTheme = isDarkTheme,
                                onSelectActiveStudent = onSelectActiveStudent,
                                onOpenLinkCodeDialog = { showLinkCodeDialog = true },
                                onUnlinkStudent = { studentToUnlink = it },
                                onNavigate = { activeTab = it },
                                onOpenDailyQuiz = { tabIdx ->
                                    dailyQuizInitialTab = tabIdx
                                    activeTab = ParentPortalTab.DAILY_QUIZ
                                },
                                onOpenGiftEvent = { activeTab = ParentPortalTab.GIFT_EVENT },
                                onOpenBirthdayGift = { activeTab = ParentPortalTab.BIRTHDAY_GIFT },
                                onOpenSendBirthdayPeerGift = { entry, recipient ->
                                    selectedBirthdayPeerTarget = entry to recipient
                                },
                                onNavigateToCommunication = { openChat ->
                                    isCommChatSubTabActive = openChat
                                    activeTab = ParentPortalTab.COMMUNICATION
                                }
                            )
                        }

                        ParentPortalTab.GIFT_EVENT -> {
                            val cfg = giftEventConfig
                            if (cfg != null && com.example.data.model.GiftEventEngine.isVisibleForStudent(cfg, activeStudent.id)) {
                                ParentGiftEventSubScreen(
                                    classId = classRoomId,
                                    teacherName = classRoom?.teacherName.orEmpty(),
                                    student = activeStudent,
                                    allStudents = allStudents,
                                    config = cfg,
                                    initialClaim = activeGiftEventClaim,
                                    incomingStarRecords = activeStudentStars,
                                    isPreviewSandbox = false,
                                    onClaimUpdated = { updated -> activeGiftEventClaim = updated },
                                    onStarsAwardedLocally = {
                                        if (classRoomId.isNotBlank()) {
                                            allClassStars = StarRewardPersistenceHelper.loadStarRecords(context, classRoomId)
                                            val refreshedSummaries = linkedStudentIds.mapNotNull { sid ->
                                                StarRewardPersistenceHelper.loadStudentStarSummary(context, classRoomId, sid)?.let { sid to it }
                                            }.toMap()
                                            if (refreshedSummaries.isNotEmpty()) {
                                                studentStarSummaries = studentStarSummaries + refreshedSummaries
                                            }
                                        }
                                    },
                                    onBack = { activeTab = ParentPortalTab.HOME }
                                )
                            } else {
                                LaunchedEffect(Unit) {
                                    activeTab = ParentPortalTab.HOME
                                }
                            }
                        }

                        ParentPortalTab.BIRTHDAY_GIFT -> {
                            val cfg = birthdayGiftConfig
                            val entry = activeBirthdayEntry
                            if (cfg != null && entry != null &&
                                com.example.data.model.GiftEventEngine.isBirthdayGiftRevealedToday(entry)
                            ) {
                                ParentBirthdayGiftSubScreen(
                                    classId = classRoomId,
                                    teacherName = classRoom?.teacherName.orEmpty(),
                                    student = activeStudent,
                                    scheduleConfig = cfg,
                                    entry = entry,
                                    initialClaim = activeBirthdayGiftClaim,
                                    isPreviewSandbox = false,
                                    onClaimOpened = { updated -> activeBirthdayGiftClaim = updated },
                                    onStarsAwardedLocally = {
                                        if (classRoomId.isNotBlank()) {
                                            allClassStars = StarRewardPersistenceHelper.loadStarRecords(context, classRoomId)
                                            val refreshedSummaries = linkedStudentIds.mapNotNull { sid ->
                                                StarRewardPersistenceHelper.loadStudentStarSummary(context, classRoomId, sid)?.let { sid to it }
                                            }.toMap()
                                            if (refreshedSummaries.isNotEmpty()) {
                                                studentStarSummaries = studentStarSummaries + refreshedSummaries
                                            }
                                        }
                                    },
                                    onBack = { activeTab = ParentPortalTab.HOME }
                                )
                            } else {
                                LaunchedEffect(Unit) {
                                    activeTab = ParentPortalTab.HOME
                                }
                            }
                        }

                        ParentPortalTab.DAILY_QUIZ -> {
                            ParentDailyQuizSubScreen(
                                classId = classRoomId,
                                student = activeStudent,
                                parentEmail = currentUser.email,
                                parentName = currentUser.fullName,
                                quizzes = classDailyQuizzes,
                                submissions = classDailyQuizSubmissions,
                                isDarkTheme = isDarkTheme,
                                initialTab = dailyQuizInitialTab,
                                isSyncing = isDailyQuizSyncing,
                                onRefreshFromCloud = { refreshDailyQuizzesNow(classRoomId, force = true) },
                                onActiveQuizFullscreenChanged = { isFullscreen ->
                                    isQuizFullscreenActive = isFullscreen
                                },
                                onSubmissionSaved = { newSub ->
                                    classDailyQuizSubmissions = listOf(newSub) + classDailyQuizSubmissions.filterNot { it.id == newSub.id }
                                    if (classRoomId.isNotBlank()) {
                                        allClassStars = StarRewardPersistenceHelper.loadStarRecords(context, classRoomId)
                                        val refreshedSummaries = linkedStudentIds.mapNotNull { sid ->
                                            StarRewardPersistenceHelper.loadStudentStarSummary(context, classRoomId, sid)?.let { sid to it }
                                        }.toMap()
                                        if (refreshedSummaries.isNotEmpty()) {
                                            studentStarSummaries = studentStarSummaries + refreshedSummaries
                                        }
                                    }
                                },
                                onBack = {
                                    isQuizFullscreenActive = false
                                    activeTab = ParentPortalTab.HOME
                                }
                            )
                        }

                        ParentPortalTab.STARS -> {
                            ParentStarsDetailView(
                                classId = classRoomId,
                                student = activeStudent,
                                studentStarSummary = activeStudentStarSummary,
                                linkedStudentSummaryTotals = studentStarSummaries.mapValues { it.value.totalStars },
                                stars = activeStudentStars,
                                allClassStars = allClassStars,
                                classStarTotalsSummary = classStarTotalsSummary,
                                allStudents = allStudents,
                                classRoom = classRoom,
                                linkedStudentIds = linkedStudentIds,
                                activeGiftClaim = activeGiftEventClaim,
                                sentBirthdayPeerGifts = sentBirthdayPeerGifts,
                                isDarkTheme = isDarkTheme
                            )
                        }

                        ParentPortalTab.READING -> {
                            ParentReadingDetailView(
                                student = activeStudent,
                                records = studentReadingRecords,
                                classBooks = classBooks,
                                isDarkTheme = isDarkTheme,
                                readingSummary = activeStudentReadingSummary,
                                hasMoreOlderRecords = hasMoreOlderReadingRecords,
                                isLoadingOlderRecords = isLoadingOlderReadingRecords,
                                olderRecordsError = olderReadingRecordsError,
                                onLoadOlderRecords = {
                                    val cid = classRoom?.id.orEmpty()
                                    val sid = activeStudent.id
                                    if (cid.isNotBlank() && !isLoadingOlderReadingRecords) {
                                        dailyQuizSyncScope.launch {
                                            isLoadingOlderReadingRecords = true
                                            olderReadingRecordsError = null
                                            try {
                                                LibraryPersistenceHelper.fetchAllReadingRecordsForStudentFromCloud(
                                                    context = context,
                                                    classId = cid,
                                                    studentId = sid
                                                ).onSuccess { fetched ->
                                                    fullLoadedReadingRecordsByStudent = fullLoadedReadingRecordsByStudent + (sid to fetched)
                                                }.onFailure {
                                                    olderReadingRecordsError = "Eski okumalar yüklenemedi. Lütfen tekrar deneyin."
                                                }
                                            } finally {
                                                isLoadingOlderReadingRecords = false
                                            }
                                        }
                                    }
                                },
                                classId = classRoom?.id.orEmpty(),
                                parentName = currentUser.fullName,
                                parentEmail = currentUser.email,
                                studentRequests = activeStudentLibraryRequests,
                                onRequestsChanged = {
                                    val cid = classRoom?.id
                                    if (!cid.isNullOrBlank()) {
                                        classLibraryRequests = com.example.util.LibraryRequestPersistenceHelper.loadRequests(context, cid)
                                    }
                                }
                            )
                        }

                        ParentPortalTab.EXAMS -> {
                            ParentOpticalExamsSubScreen(
                                student = activeStudent,
                                classRoom = classRoom,
                                publishedExams = parentOpticalExamsBundle.publishedExams,
                                studentResultsByExamId = parentOpticalExamsBundle.studentResultsByExamId,
                                isSyncing = isOpticalExamsSyncing,
                                isDarkTheme = isDarkTheme,
                                onRefresh = { refreshParentOpticalExams(force = true) }
                            )
                        }

                        ParentPortalTab.SCHEDULE -> {
                            ParentScheduleDetailView(
                                scheduleConfig = scheduleConfig,
                                scheduleLessons = scheduleLessons,
                                isDarkTheme = isDarkTheme
                            )
                        }

                        ParentPortalTab.SEATING -> {
                            ParentSeatingDetailView(
                                student = activeStudent,
                                seatingPlanState = seatingPlanState,
                                allStudents = allStudents,
                                linkedStudentIds = linkedStudentIds,
                                isDarkTheme = isDarkTheme
                            )
                        }

                        ParentPortalTab.TOURNAMENT -> {
                            ParentTournamentDetailView(
                                student = activeStudent,
                                tournaments = classTournaments,
                                selectedTournament = selectedPortalTournament,
                                matches = tournamentMatches,
                                allStudents = allStudents,
                                linkedStudentIds = linkedStudentIds,
                                isDarkTheme = isDarkTheme,
                                onSelectTournament = { selectedTournamentId = it.id }
                            )
                        }

                        ParentPortalTab.COMMUNICATION -> {
                            val studentChatMessages = remember(chatMessages, activeStudent, currentUser.email) {
                                chatMessages.filter { msg ->
                                    !msg.isPendingScheduled() &&
                                        ChatVisibilityHelper.isMessageOwnedByParentViewer(
                                            msg = msg,
                                            linkedParentStudentIds = listOf(activeStudent.id),
                                            currentParentEmail = currentUser.email
                                        )
                                }
                            }
                            ParentCommunicationDetailView(
                                student = activeStudent,
                                linkedStudents = linkedStudents,
                                classRoom = classRoom,
                                announcements = parentAnnouncements,
                                chatMessages = studentChatMessages,
                                currentUser = currentUser,
                                isDarkTheme = isDarkTheme,
                                isChatSubTabActive = isCommChatSubTabActive,
                                onSelectChatSubTab = { isChat -> isCommChatSubTabActive = isChat },
                                onVotePoll = onVotePoll,
                                onMarkAnnouncementRead = onMarkAnnouncementRead,
                                onMarkChatAsRead = { onMarkChatAsRead(activeStudent.id) },
                                onSendMessage = { text, replyTo ->
                                    if (text.isNotBlank()) {
                                        onSendChatMessage(activeStudent.id, text, replyTo)
                                    }
                                },
                                onToggleReaction = onToggleChatReaction,
                                onDeleteMessagesForMe = onDeleteChatMessagesForMe,
                                onDeleteMessagesForEveryone = onDeleteChatMessagesForEveryone,
                                onClearChatHistoryForMe = { onClearChatHistoryForMe(activeStudent.id) },
                                hasMoreOlderChatMessages = hasMoreOlderChatMessages,
                                isLoadingOlderChatMessages = isLoadingOlderChatMessages,
                                onLoadOlderChatMessages = onLoadOlderChatMessages,
                                hasMoreOlderAnnouncements = hasMoreOlderAnnouncements,
                                isLoadingOlderAnnouncements = isLoadingOlderAnnouncements,
                                onLoadOlderAnnouncements = onLoadOlderAnnouncements
                            )
                        }
                    }
                }
            }

            // =========================================================================
            // 3. ALT NAVİGASYON ÇUBUĞU (Klavye veya Tam Ekran Soru Çözümü açıkken gizlenir)
            // =========================================================================
            val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
            val activeStudentUnreadChatCount = parentCommBadges.unreadMessages
            val totalUnreadCommunicationCount = parentCommBadges.total
            if (!isImeVisible && !isQuizFullscreenActive &&
                activeTab != ParentPortalTab.GIFT_EVENT &&
                activeTab != ParentPortalTab.BIRTHDAY_GIFT
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(22.dp),
                    color = Color.Transparent,
                    shadowElevation = 14.dp,
                    border = BorderStroke(1.5.dp, BirizTurquoise.copy(alpha = 0.75f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(CommDesignTokens.heroGradient(isDarkTheme))
                    ) {
                        NavigationBar(
                            containerColor = Color.Transparent,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets(0, 0, 0, 0),
                            modifier = Modifier.height(74.dp)
                        ) {
                            ParentPortalTab.entries.filter { it.showInBottomBar }.forEach { tab ->
                                val isSelected = activeTab == tab
                                NavigationBarItem(
                                    selected = isSelected,
                                    onClick = {
                                        if (tab == ParentPortalTab.COMMUNICATION && activeTab != ParentPortalTab.COMMUNICATION) {
                                            when {
                                                activeStudentUnreadChatCount > 0 && parentCommBadges.unreadAnnouncements == 0 ->
                                                    isCommChatSubTabActive = true
                                                parentCommBadges.unreadAnnouncements > 0 && activeStudentUnreadChatCount == 0 ->
                                                    isCommChatSubTabActive = false
                                            }
                                        }
                                        activeTab = tab
                                    },
                                    icon = {
                                        if (tab == ParentPortalTab.COMMUNICATION && totalUnreadCommunicationCount > 0) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(
                                                        containerColor = BirizAmber,
                                                        contentColor = Color.White,
                                                        modifier = Modifier.testTag("parent_nav_communication_badge")
                                                    ) {
                                                        Text(
                                                            text = CommunicationBadgeHelper.formatBadgeLabel(totalUnreadCommunicationCount),
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Black,
                                                            maxLines = 1,
                                                            softWrap = false
                                                        )
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = tab.iconVector,
                                                    contentDescription = tab.title,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = tab.iconVector,
                                                contentDescription = tab.title,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = tab.title,
                                            fontSize = 10.5.sp,
                                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    alwaysShowLabel = true,
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = BirizNavyDark,
                                        selectedTextColor = Color(0xFF5EEAD4),
                                        unselectedIconColor = Color.White.copy(alpha = 0.88f),
                                        unselectedTextColor = Color.White.copy(alpha = 0.92f),
                                        indicatorColor = BirizTurquoise
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 4. ANİMASYONLU OKUNMAMIŞ DUYURU MEKTUP ZARFI (VELİ ANA EKRANI ORTASINDA)
        // =========================================================================
        UnreadAnnouncementEnvelopeOverlay(
            visible = showUnreadAnnouncementEnvelope,
            spotlightState = unreadAnnouncementSpotlight,
            teacherName = classRoom?.teacherName.orEmpty(),
            studentName = activeStudent?.fullName.orEmpty(),
            isDarkTheme = isDarkTheme,
            onOpenAnnouncements = {
                val sid = activeStudent?.id
                if (!sid.isNullOrBlank()) {
                    val prev = dismissedAnnouncementKeysByStudent[sid].orEmpty()
                    dismissedAnnouncementKeysByStudent =
                        dismissedAnnouncementKeysByStudent + (sid to (prev + unreadAnnouncementSpotlight.unreadKeys))
                }
                isCommChatSubTabActive = false
                activeTab = ParentPortalTab.COMMUNICATION
            },
            onDismiss = {
                val sid = activeStudent?.id
                if (!sid.isNullOrBlank()) {
                    val prev = dismissedAnnouncementKeysByStudent[sid].orEmpty()
                    dismissedAnnouncementKeysByStudent =
                        dismissedAnnouncementKeysByStudent + (sid to (prev + unreadAnnouncementSpotlight.unreadKeys))
                }
            }
        )
    }

    // =========================================================================
    // DİYALOGLAR (KOD İLE BAĞLAMA, ÇIKARMA, PROFİL MENÜSÜ)
    // =========================================================================
    if (showLinkCodeDialog) {
        Dialog(
            onDismissRequest = { showLinkCodeDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CommDesignTokens.dialogSurface(isDarkTheme),
                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 460.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CommGradientDialogHeader(
                        title = "Veli Katılım Kodu",
                        subtitle = "8 haneli öğrenci davet kodunu girin",
                        icon = Icons.Default.Key,
                        gradient = CommDesignTokens.heroGradient(isDarkTheme),
                        onDismiss = { showLinkCodeDialog = false }
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OutlinedTextField(
                            value = inviteCodeInput,
                            onValueChange = { inviteCodeInput = TurkishTextHelper.normalizeVeliKatilimKodu(it) },
                            placeholder = { Text("Örn: 8K3N9P2X", fontSize = 14.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showLinkCodeDialog = false },
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("İptal", fontWeight = FontWeight.Bold)
                            }
                            CommGradientActionButton(
                                text = "Çocuğumu Bağla",
                                icon = Icons.Default.PersonAdd,
                                gradient = CommDesignTokens.primaryActionGradient(isDarkTheme),
                                enabled = inviteCodeInput.isNotBlank(),
                                onClick = {
                                    if (inviteCodeInput.isNotBlank()) {
                                        onLinkStudentByCode(inviteCodeInput.trim())
                                        showLinkCodeDialog = false
                                        inviteCodeInput = ""
                                    }
                                },
                                modifier = Modifier.weight(1.3f)
                            )
                        }
                    }
                }
            }
        }
    }

    studentToUnlink?.let { s ->
        Dialog(
            onDismissRequest = { studentToUnlink = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = CommDesignTokens.dialogSurface(isDarkTheme),
                border = BorderStroke(1.dp, CommDesignTokens.Rose.copy(alpha = 0.35f)),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .widthIn(max = 460.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CommGradientDialogHeader(
                        title = "Bağlantıyı Kaldır",
                        subtitle = "${s.fullName} • No ${s.studentNumber}",
                        icon = Icons.Default.Warning,
                        gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                        onDismiss = { studentToUnlink = null }
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "${s.fullName} öğrencisinin bağlantısı kaldırılacak. Dilediğiniz zaman 8 haneli kod ile yeniden ekleyebilirsiniz.",
                            fontSize = 13.sp,
                            color = CommDesignTokens.secondaryText(isDarkTheme),
                            lineHeight = 19.sp
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { studentToUnlink = null },
                                shape = RoundedCornerShape(13.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text("Vazgeç", fontWeight = FontWeight.Bold)
                            }
                            CommGradientActionButton(
                                text = "Kaldır",
                                icon = Icons.Default.DeleteOutline,
                                gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                                onClick = {
                                    onUnlinkStudent(s.id)
                                    studentToUnlink = null
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (isNotificationCenterOpen) {
        NotificationCenterDialog(
            notifications = safeNotifications,
            isDarkTheme = isDarkTheme,
            onDismiss = onCloseNotificationCenter,
            onNotificationClick = { notif ->
                onMarkNotificationAsRead(notif.id)
                val targetStudentId = notif.targetId
                if (!targetStudentId.isNullOrBlank() && linkedStudents.any { it.id == targetStudentId }) {
                    onSelectActiveStudent(targetStudentId)
                }
                when (notif.type) {
                    NotificationType.APP_UPDATE -> {
                        onOpenUpdateDialog()
                    }
                    NotificationType.STAR_REWARD -> {
                        activeTab = ParentPortalTab.STARS
                    }
                    NotificationType.LIBRARY -> {
                        activeTab = ParentPortalTab.READING
                    }
                    NotificationType.TOURNAMENT -> {
                        activeTab = ParentPortalTab.TOURNAMENT
                    }
                    NotificationType.ANNOUNCEMENT -> {
                        if (notif.targetSubPageName.equals("EXAMS", ignoreCase = true)) {
                            activeTab = ParentPortalTab.EXAMS
                        } else {
                            isCommChatSubTabActive = false
                            activeTab = ParentPortalTab.COMMUNICATION
                        }
                    }
                    NotificationType.MESSAGE -> {
                        isCommChatSubTabActive = true
                        activeTab = ParentPortalTab.COMMUNICATION
                    }
                    NotificationType.PARENT_REGISTRATION -> {
                        activeTab = ParentPortalTab.HOME
                    }
                    NotificationType.SCHEDULE -> {
                        activeTab = ParentPortalTab.SCHEDULE
                    }
                    NotificationType.SEATING -> {
                        activeTab = ParentPortalTab.SEATING
                    }
                    NotificationType.GROUP -> {
                        activeTab = ParentPortalTab.HOME
                    }
                }
            },
            onMarkAllAsRead = onMarkAllNotificationsAsRead
        )
    }

    val peerTarget = selectedBirthdayPeerTarget
    val peerCfg = birthdayGiftConfig
    if (peerTarget != null && peerCfg != null && activeStudent != null) {
        val (targetEntry, targetRecipient) = peerTarget
        val alreadySentPeer = sentBirthdayPeerGifts.firstOrNull {
            it.recipientId == targetRecipient.id && it.scheduledDateYmd == targetEntry.scheduledDateYmd
        }
        ParentBirthdayPeerGiftDialog(
            classId = classRoomId,
            scheduleConfig = peerCfg,
            entry = targetEntry,
            sender = activeStudent,
            recipient = targetRecipient,
            availableStars = totalStars,
            alreadySentRecord = alreadySentPeer,
            isPreviewSandbox = false,
            onGiftSent = { sentRecord ->
                sentBirthdayPeerGifts = (listOf(sentRecord) + sentBirthdayPeerGifts)
                    .distinctBy { it.id }
                    .sortedByDescending { it.sentAt }
                if (classRoomId.isNotBlank()) {
                    allClassStars = StarRewardPersistenceHelper.loadStarRecords(context, classRoomId)
                    val refreshedSummaries = linkedStudentIds.mapNotNull { sid ->
                        StarRewardPersistenceHelper.loadStudentStarSummary(context, classRoomId, sid)?.let { sid to it }
                    }.toMap()
                    if (refreshedSummaries.isNotEmpty()) {
                        studentStarSummaries = studentStarSummaries + refreshedSummaries
                    }
                }
            },
            onDismiss = { selectedBirthdayPeerTarget = null }
        )
    }

    if (showProfileMenuDialog) {
        UserProfileMenuDialog(
            currentUser = currentUser,
            currentRole = UserRole.PARENT,
            classRoom = classRoom,
            linkedStudents = linkedStudents,
            isDarkTheme = isDarkTheme,
            notificationPreferences = notificationPreferences,
            onToggleNotificationCategory = onToggleNotificationCategory,
            onSetAllNotificationCategories = onSetAllNotificationCategories,
            quietHoursConfig = quietHoursConfig,
            deferredQuietCount = deferredQuietCount,
            onToggleQuietHours = onToggleQuietHours,
            onUpdateQuietHoursWindow = onUpdateQuietHoursWindow,
            onToggleTheme = onToggleTheme,
            onDeleteRole = onDeleteRole,
            onDeleteEntireAccount = onDeleteEntireAccount,
            onCheckUpdate = onOpenUpdateDialog,
            onLogout = onLogout,
            onDismissRequest = { showProfileMenuDialog = false },
            activeParentStudentId = activeStudent?.id,
            onSelectParentStudent = onSelectActiveStudent,
            onAddParentStudentClick = {
                showProfileMenuDialog = false
                showLinkCodeDialog = true
            },
            onUnlinkParentStudentClick = { student ->
                showProfileMenuDialog = false
                studentToUnlink = student
            },
            onUpdateOwnParentPhone = onUpdateOwnParentPhone
        )
    }
}

// =========================================================================
// BİLEŞEN: VELİ BOŞ DURUMU (HİÇ ÇOCUK BAĞLANMAMIŞSA)
// =========================================================================
@Composable
private fun ParentEmptyStateView(
    isDarkTheme: Boolean,
    onOpenCodeDialog: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(22.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = CommDesignTokens.cardSurface(isDarkTheme),
            border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
            shadowElevation = if (isDarkTheme) 0.dp else 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CommDesignTokens.heroGradient(isDarkTheme))
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.08f),
                                radius = size.height * 0.9f,
                                center = Offset(size.width * 0.90f, size.height * 0.15f)
                            )
                        }
                        .padding(vertical = 24.dp, horizontal = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f)),
                            modifier = Modifier.size(62.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.PersonAdd,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "BİRİZ Veli Portalı",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Öğretmeninizin paylaştığı 8 haneli katılım koduyla öğrencinizi bağlayın.",
                        fontSize = 13.5.sp,
                        color = CommDesignTokens.secondaryText(isDarkTheme),
                        textAlign = TextAlign.Center,
                        lineHeight = 19.sp
                    )
                    CommGradientActionButton(
                        text = "8 Haneli Kodu Gir ve Bağla",
                        icon = Icons.Default.Key,
                        gradient = CommDesignTokens.amberGradient(isDarkTheme),
                        onClick = onOpenCodeDialog,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parent_empty_add_student_button")
                    )
                }
            }
        }
    }
}

// NOT: Veli Ana Sayfası (ParentDashboardHomeView) modüler tasarım için ParentHomeSubScreen.kt dosyasına taşınmıştır.

// =========================================================================
// DETAY 1: YILDIZLAR & GELİŞİM (KVKK SIRALAMA İLE)
// =========================================================================
@Composable
private fun ParentStarsDetailView(
    classId: String,
    student: Student,
    studentStarSummary: com.example.data.repository.StudentStarSummary?,
    linkedStudentSummaryTotals: Map<String, Int>,
    stars: List<StarRewardRecord>,
    allClassStars: List<StarRewardRecord>,
    classStarTotalsSummary: Map<String, Int>?,
    allStudents: List<Student>,
    classRoom: ClassRoom?,
    linkedStudentIds: Set<String>,
    activeGiftClaim: com.example.data.model.GiftEventClaim? = null,
    sentBirthdayPeerGifts: List<com.example.data.model.BirthdayPeerGiftRecord> = emptyList(),
    isDarkTheme: Boolean
) {
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    var selectedSubTab by remember { mutableIntStateOf(0) } // 0 = Yıldız Özeti, 1 = İlk 10 Sıralaması, 2 = 🎁 Hediyelerim

    // Sınıf sıralamasında yalnızca İLK 10 öğrenci gösterilir (Kendi çocuğu ilk 10'daysa ismiyle, diğerleri 'Öğrenci' olarak maskelenir)
    val rankedStudents = remember(
        allStudents,
        allClassStars,
        classStarTotalsSummary,
        linkedStudentSummaryTotals,
        linkedStudentIds,
        student.id
    ) {
        ParentPrivacyHelper.buildMaskedClassStarRanking(
            allStudents = allStudents,
            allClassStars = allClassStars,
            linkedStudentIds = linkedStudentIds,
            activeStudentId = student.id,
            maxLimit = 10,
            studentTotalsOverride = classStarTotalsSummary,
            linkedStudentSummaryTotals = linkedStudentSummaryTotals.takeIf { it.isNotEmpty() }
        )
    }

    val totalStarsCount = remember(studentStarSummary, stars) {
        studentStarSummary?.totalStars ?: stars.sumOf { it.starCount }
    }
    val thisWeekStars = remember(studentStarSummary) {
        StarRewardPersistenceHelper.effectiveThisWeekStars(studentStarSummary)
    }
    val thisMonthStars = remember(studentStarSummary) {
        StarRewardPersistenceHelper.effectiveThisMonthStars(studentStarSummary)
    }
    val categoryBreakdown = remember(studentStarSummary, stars) {
        val rawMap = studentStarSummary?.categoryTotals?.takeIf { it.isNotEmpty() } ?: run {
            val computed = LinkedHashMap<String, Int>()
            stars.forEach { rec ->
                if (rec.starCount > 0) {
                    val label = rec.categoryName.trim().ifBlank { "Genel" }
                    computed[label] = (computed[label] ?: 0) + rec.starCount
                }
            }
            computed
        }
        rawMap.entries
            .filter { it.value > 0 }
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
    }
    val maxCategoryStars = remember(categoryBreakdown) {
        (categoryBreakdown.maxOfOrNull { it.value } ?: 1).coerceAtLeast(1)
    }
    val recentFiveStars = remember(studentStarSummary, stars) {
        (studentStarSummary?.recentStars ?: stars)
            .distinctBy { it.id }
            .sortedByDescending { it.timestamp }
            .take(StarRewardPersistenceHelper.MAX_RECENT_PARENT_STARS)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Üst Luminous Amber Hero Kartı & Sekme Seçici
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                shadowElevation = if (isDarkTheme) 0.dp else 7.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CommDesignTokens.amberGradient(isDarkTheme))
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.12f),
                                radius = size.height * 0.85f,
                                center = Offset(size.width * 0.92f, size.height * 0.12f)
                            )
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "TOPLAM YILDIZ",
                                    fontSize = 11.sp,
                                    letterSpacing = 0.8.sp,
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "$totalStarsCount Yıldız",
                                    fontSize = 27.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color.White.copy(alpha = 0.20f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        tint = Color(0xFFFEF08A),
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.26f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Bu Hafta",
                                        fontSize = 11.5.sp,
                                        color = Color.White.copy(alpha = 0.88f),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "+$thisWeekStars ⭐",
                                        fontSize = 13.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.White.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.26f)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Bu Ay",
                                        fontSize = 11.5.sp,
                                        color = Color.White.copy(alpha = 0.88f),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "+$thisMonthStars ⭐",
                                        fontSize = 13.sp,
                                        color = Color.White,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Sekme Geçiş Çubuğu: 1. Yıldız Özeti | 2. İlk 10 | 3. Hediyelerim
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CommDesignTokens.subtleSurface(isDarkTheme),
                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val tabs = listOf(
                        "Yıldız Özeti" to "tab_star_history",
                        "İlk 10 Sıralama" to "tab_class_ranking"
                    )
                    tabs.forEachIndexed { index, (label, tag) ->
                        val isSelected = selectedSubTab == index
                        Surface(
                            onClick = { selectedSubTab = index },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) Color.Transparent else Color.Transparent,
                            shadowElevation = if (isSelected) 3.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag(tag)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .then(
                                        if (isSelected) Modifier.background(CommDesignTokens.heroGradient(isDarkTheme))
                                        else Modifier
                                    )
                                    .padding(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (isSelected) Color.White else secondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    // 3. Sekme: Hediyelerim (Kompakt İkon, >= 48.dp dokunma alanı)
                    val isGiftsSelected = selectedSubTab == 2
                    Surface(
                        onClick = { selectedSubTab = 2 },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isGiftsSelected) {
                            CommDesignTokens.PinkParent
                        } else {
                            if (isDarkTheme) Color(0x28F59E0B) else Color(0xFFFDF2F8)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isGiftsSelected) Color.Transparent
                            else if (isDarkTheme) BirizAmber.copy(alpha = 0.45f) else Color(0xFFFBCFE8)
                        ),
                        shadowElevation = if (isGiftsSelected) 2.dp else 0.dp,
                        modifier = Modifier
                            .width(52.dp)
                            .heightIn(min = 48.dp)
                            .testTag("tab_my_gifts")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.CardGiftcard,
                                contentDescription = "Hediyelerim",
                                tint = if (isGiftsSelected) Color.White else {
                                    if (isDarkTheme) BirizAmber else CommDesignTokens.PinkParent
                                },
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        // Seçili Sekme İçeriği
        if (selectedSubTab == 0) {
            // SEKME 1: KATEGORİ DAĞILIMI + SON 5 YILDIZ VE AÇIKLAMALARI
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (totalStarsCount <= 0 && categoryBreakdown.isEmpty() && recentFiveStars.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDarkTheme) BirizDarkCardGlass else Color.White,
                            border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            Text(
                                text = "Henüz öğretmen tarafından verilmiş bir yıldız kaydı bulunmuyor.",
                                fontSize = 13.sp,
                                color = secondaryText,
                                modifier = Modifier.padding(18.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    // 1. Kategoriye Göre Yıldız Toplamları
                    if (categoryBreakdown.isNotEmpty()) {
                        item(key = "section_category_breakdown") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isDarkTheme) BirizDarkCardGlass else Color.White,
                                border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("card_star_category_breakdown")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "Kategoriye Göre Yıldızlar",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = primaryText
                                    )
                                    val barPalette = listOf(
                                        BirizAmber,
                                        BirizTurquoise,
                                        Color(0xFF10B981),
                                        Color(0xFF6366F1),
                                        Color(0xFFF43F5E)
                                    )
                                    categoryBreakdown.forEachIndexed { idx, (catName, catStars) ->
                                        val barColor = barPalette[idx % barPalette.size]
                                        val ratio = (catStars.toFloat() / maxCategoryStars.toFloat()).coerceIn(0.08f, 1f)
                                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = catName,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = primaryText,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = barColor.copy(alpha = 0.16f)
                                                ) {
                                                    Text(
                                                        text = "$catStars ⭐",
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = if (isDarkTheme) barColor else BirizNavyPrimary,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(7.dp)
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(
                                                        if (isDarkTheme) Color(0x33FFFFFF) else Color(0xFFE2E8F0)
                                                    )
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(ratio)
                                                        .fillMaxHeight()
                                                        .clip(RoundedCornerShape(999.dp))
                                                        .background(barColor)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 2. Son 5 Yıldız ve Açıklamaları
                    if (recentFiveStars.isNotEmpty()) {
                        item(key = "header_recent_stars") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp, start = 2.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Son ${recentFiveStars.size} Yıldız",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = primaryText
                                )
                                Text(
                                    text = "En güncel ödüller",
                                    fontSize = 11.5.sp,
                                    color = secondaryText
                                )
                            }
                        }

                        items(recentFiveStars, key = { it.id }) { rec ->
                            val isPositive = rec.starCount >= 0
                            val accent = if (isPositive) CommDesignTokens.Amber else CommDesignTokens.Rose
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = CommDesignTokens.cardSurface(isDarkTheme),
                                border = BorderStroke(1.dp, accent.copy(alpha = if (isDarkTheme) 0.35f else 0.22f)),
                                shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(4.dp)
                                            .fillMaxHeight()
                                            .background(accent)
                                    )
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = rec.note.ifBlank { rec.categoryName },
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = primaryText
                                            )
                                            Spacer(modifier = Modifier.height(3.dp))
                                            val dateStr = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(rec.timestamp))
                                            Text(
                                                text = "$dateStr • ${rec.categoryName}",
                                                fontSize = 11.5.sp,
                                                color = secondaryText
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = accent.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = if (isPositive) "+${rec.starCount} ⭐" else "${rec.starCount} ⭐",
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Black,
                                                color = accent,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else if (selectedSubTab == 1) {
            // SEKME 2: SINIF BAŞARI SIRALAMASI (Yalnızca İlk 10 Öğrenci - KVKK Korumalı)
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDarkTheme) Color(0x300284C7) else Color(0xFFF0F9FF),
                        border = BorderStroke(1.dp, if (isDarkTheme) Color(0x5538BDF8) else Color(0xFFBAE6FD)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "KVKK Gizliliği",
                                tint = if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF0284C7),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Pedagojik hassasiyet ve KVKK gereği yalnızca sınıftaki ilk 10 sıra listelenir; çocuğunuz ilk 10'daysa ismiyle, diğer öğrenciler ise anonim ('Öğrenci') olarak gösterilir.",
                                fontSize = 11.5.sp,
                                color = if (isDarkTheme) BirizDarkTextSecondary else Color(0xFF0369A1),
                                lineHeight = 15.sp
                            )
                        }
                    }
                }

                if (rankedStudents.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isDarkTheme) BirizDarkCardGlass else Color.White,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Sınıfta kayıtlı öğrenci bilgisi bulunamadı.",
                                fontSize = 13.sp,
                                color = secondaryText,
                                modifier = Modifier.padding(16.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    items(rankedStudents, key = { it.studentId }) { entry ->
                        val rankLabel = when (entry.rank) {
                            1 -> "🥇 1."
                            2 -> "🥈 2."
                            3 -> "🥉 3."
                            else -> "${entry.rank}."
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                entry.isActiveChild -> BirizTurquoise.copy(alpha = 0.22f)
                                entry.isMyChild -> BirizTurquoise.copy(alpha = 0.12f)
                                isDarkTheme -> BirizDarkCardGlass
                                else -> Color.White
                            },
                            border = BorderStroke(
                                if (entry.isActiveChild) 1.6.dp else 1.dp,
                                when {
                                    entry.isActiveChild -> BirizTurquoise
                                    entry.isMyChild -> BirizTurquoise.copy(alpha = 0.6f)
                                    isDarkTheme -> BirizDarkCardBorder
                                    else -> BirizBorder
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = when {
                                            entry.rank <= 3 -> BirizAmber.copy(alpha = 0.18f)
                                            entry.isMyChild -> BirizTurquoise.copy(alpha = 0.18f)
                                            isDarkTheme -> Color(0x30334E68)
                                            else -> Color(0xFFF1F5F9)
                                        },
                                        modifier = Modifier.widthIn(min = 42.dp)
                                    ) {
                                        Text(
                                            text = rankLabel,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Black,
                                            color = when {
                                                entry.rank <= 3 -> BirizAmber
                                                entry.isMyChild -> BirizTurquoise
                                                else -> secondaryText
                                            },
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(10.dp))

                                    Text(
                                        text = entry.displayName,
                                        fontWeight = if (entry.isMyChild) FontWeight.ExtraBold else FontWeight.Medium,
                                        fontSize = 13.5.sp,
                                        color = if (entry.isMyChild) primaryText else secondaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (entry.isMyChild) BirizAmber.copy(alpha = 0.18f) else Color.Transparent
                                ) {
                                    Text(
                                        text = "${entry.starCount} ⭐",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 13.5.sp,
                                        color = if (entry.isMyChild) BirizAmber else secondaryText,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // SEKME 3: 🎁 HEDİYELERİM (GELEN & GÖNDERDİĞİM — EN YENİDEN EN ESKİYE)
            ParentGiftHistoryTabContent(
                classId = classId,
                student = student,
                localStudentStars = stars,
                activeGiftClaim = activeGiftClaim,
                allStudents = allStudents,
                sentBirthdayPeerGifts = sentBirthdayPeerGifts,
                isDarkTheme = isDarkTheme,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        }
    }
}

// Veli Kitaplık ekranı modüler olarak ParentLibrarySection.kt içinde tanımlanır.


// =========================================================================
// DETAY 3A: SADECE HAFTALIK DERS PROGRAMI & ZİL SAATLERİ
// =========================================================================
@Composable
private fun ParentScheduleDetailView(
    scheduleConfig: ScheduleConfig,
    scheduleLessons: List<ScheduleLesson>,
    isDarkTheme: Boolean
) {
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val defaultDayCode = remember {
        when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "PZT"
            Calendar.TUESDAY -> "SAL"
            Calendar.WEDNESDAY -> "ÇAR"
            Calendar.THURSDAY -> "PER"
            Calendar.FRIDAY -> "CUM"
            else -> "PZT"
        }
    }
    var selectedDay by remember { mutableStateOf(defaultDayCode) }
    val dayItems = remember {
        listOf(
            Triple("PZT", "Pzt", "Pazartesi"),
            Triple("SAL", "Sal", "Salı"),
            Triple("ÇAR", "Çar", "Çarşamba"),
            Triple("PER", "Per", "Perşembe"),
            Triple("CUM", "Cum", "Cuma")
        )
    }
    val selectedFullDayName = remember(selectedDay, dayItems) {
        dayItems.firstOrNull { it.first == selectedDay }?.third ?: "Pazartesi"
    }
    val effectiveDayConfig = remember(scheduleConfig, selectedDay) {
        scheduleConfig.effectiveForDay(selectedDay)
    }
    val selectedDayOverrideDesc = remember(scheduleConfig, selectedDay) {
        ScheduleHelper.describeDayOverride(scheduleConfig, selectedDay)
    }
    val dayLessons = remember(scheduleLessons, selectedDay, effectiveDayConfig.dailyLessonCount) {
        scheduleLessons.filter {
            (it.dayOfWeek == selectedDay ||
                    (selectedDay in listOf("ÇAR", "CAR") && it.dayOfWeek in listOf("ÇAR", "CAR"))) &&
                it.lessonIndex <= effectiveDayConfig.dailyLessonCount
        }.sortedBy { it.lessonIndex }
    }
    val timeline = remember(scheduleConfig, dayLessons, selectedDay) {
        ScheduleHelper.calculateTimeline(scheduleConfig, dayLessons, selectedDay)
    }

    var tickerTime by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5000L)
            tickerTime++
        }
    }
    val realTodayDayCode = remember(tickerTime) {
        when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "PZT"
            Calendar.TUESDAY -> "SAL"
            Calendar.WEDNESDAY -> "ÇAR"
            Calendar.THURSDAY -> "PER"
            Calendar.FRIDAY -> "CUM"
            else -> null
        }
    }
    val isViewingToday = realTodayDayCode != null && (
        selectedDay == realTodayDayCode ||
            (realTodayDayCode == "ÇAR" && selectedDay in listOf("ÇAR", "CAR"))
    )
    val liveStatus = remember(scheduleConfig, scheduleLessons, tickerTime) {
        val normalized = scheduleLessons.map {
            if (it.dayOfWeek == "CAR") it.copy(dayOfWeek = "ÇAR") else it
        }
        ScheduleHelper.calculateLiveScheduleStatus(scheduleConfig, normalized)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("parent_schedule_detail_view"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                shadowElevation = if (isDarkTheme) 0.dp else 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(CommDesignTokens.heroGradient(isDarkTheme))
                        .drawBehind {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.08f),
                                radius = size.height * 0.9f,
                                center = Offset(size.width * 0.94f, size.height * 0.12f)
                            )
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "$selectedFullDayName Programı",
                                fontWeight = FontWeight.Black,
                                fontSize = 18.sp,
                                color = Color.White
                            )
                            Text(
                                text = "İlk Ders ${effectiveDayConfig.firstLessonStartTime} • ${dayLessons.size} Ders",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Gün Seçici Sekmeleri (>= 48.dp dokunma alanı)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = CommDesignTokens.subtleSurface(isDarkTheme),
                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    dayItems.forEach { (code, shortName, _) ->
                        val isSel = selectedDay == code
                        val hasSpecialDay = scheduleConfig.hasOverrideForDay(code)
                        Surface(
                            onClick = { selectedDay = code },
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Transparent,
                            shadowElevation = if (isSel) 2.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("parent_schedule_day_$code")
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .then(
                                        if (isSel) Modifier.background(CommDesignTokens.heroGradient(isDarkTheme))
                                        else Modifier
                                    )
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = shortName,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (isSel) Color.White else primaryText,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (hasSpecialDay) {
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(if (isSel) Color(0xFFFACC15) else BirizAmber)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (selectedDayOverrideDesc != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDarkTheme) Color(0x28F59E0B) else Color(0xFFFEF3C7),
                    border = BorderStroke(1.dp, BirizAmber.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parent_schedule_special_day_badge")
                ) {
                    Text(
                        text = "Özel Saatler: $selectedDayOverrideDesc",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }
            }
        }

        if (dayLessons.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isDarkTheme) BirizDarkCardGlass else Color.White,
                    border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                ) {
                    Text(
                        text = "Bu gün için henüz ders programı girilmemiş.",
                        fontSize = 13.sp,
                        color = secondaryText,
                        modifier = Modifier.padding(16.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            val visibleTimelineItems = timeline.filter { item ->
                when (item) {
                    is ScheduleTimelineItem.LessonSlot -> item.lesson != null
                    is ScheduleTimelineItem.LunchBreakSlot -> true
                    is ScheduleTimelineItem.RecessSlot -> false
                }
            }
            items(visibleTimelineItems) { slotItem ->
                if (slotItem is ScheduleTimelineItem.LunchBreakSlot) {
                    val isLunchLive = isViewingToday && liveStatus.isLive && liveStatus.iconType == "LUNCH"
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isLunchLive) {
                            if (isDarkTheme) Color(0x38F59E0B) else Color(0xFFFEF3C7)
                        } else {
                            if (isDarkTheme) Color(0x22F59E0B) else Color(0xFFFFFBEB)
                        },
                        border = BorderStroke(
                            width = if (isLunchLive) 2.dp else 1.dp,
                            color = if (isLunchLive) BirizAmber else BirizAmber.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("parent_schedule_lunch_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(text = "🍽️", fontSize = 17.sp)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Öğle Arası (${slotItem.durationMinutes} dk)",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E)
                                    )
                                    if (isLunchLive) {
                                        Text(
                                            text = "🟡 ŞU AN ÖĞLE ARASI • Bitişe ${liveStatus.remainingMinutes ?: 0} dk",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isDarkTheme) Color(0xFFFBBF24) else Color(0xFFB45309)
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = BirizAmber.copy(alpha = if (isDarkTheme) 0.28f else 0.18f)
                            ) {
                                Text(
                                    text = "${slotItem.startTime} - ${slotItem.endTime}",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    return@items
                }

                val slot = slotItem as ScheduleTimelineItem.LessonSlot
                val lesson = slot.lesson ?: return@items
                val timeRange = "${slot.startTime} - ${slot.endTime}"
                val isLiveActive = isViewingToday &&
                    liveStatus.isLive &&
                    liveStatus.activeLessonIndex != null &&
                    liveStatus.activeLessonIndex == lesson.lessonIndex
                val remainingMinutes = if (isLiveActive) (liveStatus.remainingMinutes ?: 0) else 0

                val (bgHex, _) = ScheduleHelper.getColorsForTheme(lesson.colorTheme)
                val subjectAccent = if (isLiveActive) {
                    CommDesignTokens.Emerald
                } else {
                    try {
                        Color(android.graphics.Color.parseColor(bgHex))
                    } catch (_: Exception) {
                        CommDesignTokens.Sky
                    }
                }

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isLiveActive) {
                        if (isDarkTheme) Color(0xFF0B2B23) else Color(0xFFF0FDF4)
                    } else {
                        CommDesignTokens.cardSurface(isDarkTheme)
                    },
                    border = BorderStroke(
                        width = if (isLiveActive) 1.8.dp else 1.dp,
                        color = if (isLiveActive) CommDesignTokens.EmeraldBright else subjectAccent.copy(alpha = if (isDarkTheme) 0.35f else 0.24f)
                    ),
                    shadowElevation = if (isLiveActive) 4.dp else if (isDarkTheme) 0.dp else 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parent_lesson_card_${lesson.lessonIndex}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .fillMaxHeight()
                                .background(subjectAccent)
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 13.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(11.dp),
                                    color = if (isLiveActive) CommDesignTokens.Emerald else subjectAccent.copy(alpha = 0.16f),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${lesson.lessonIndex}",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 15.sp,
                                            color = if (isLiveActive) Color.White else subjectAccent
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = lesson.subjectName,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 15.sp,
                                        color = primaryText
                                    )
                                    Text(
                                        text = lesson.teacherName.ifBlank { "Sınıf Öğretmeni" },
                                        fontSize = 12.sp,
                                        color = secondaryText
                                    )
                                    if (isLiveActive) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = Color(0xFF15803D),
                                            modifier = Modifier
                                                .padding(top = 5.dp)
                                                .testTag("parent_active_lesson_badge_${lesson.lessonIndex}")
                                        ) {
                                            Text(
                                                text = "● ŞU AN İŞLENİYOR • $remainingMinutes dk",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (isLiveActive) {
                                    if (isDarkTheme) Color(0x4016A34A) else Color(0xFFDCFCE7)
                                } else {
                                    CommDesignTokens.subtleSurface(isDarkTheme)
                                }
                            ) {
                                Text(
                                    text = timeRange,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLiveActive) {
                                        if (isDarkTheme) Color(0xFF86EFAC) else Color(0xFF15803D)
                                    } else {
                                        primaryText
                                    },
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// DETAY 3B: SADECE SINIF OTURMA PLANI KROKİSİ (ÖĞRETMENİN AYARLARI İLE BİREBİR)
// =========================================================================
@Composable
private fun ParentSeatingDetailView(
    student: Student,
    seatingPlanState: SeatingPlanState,
    allStudents: List<Student>,
    linkedStudentIds: Set<String>,
    isDarkTheme: Boolean
) {
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val config = seatingPlanState.config

    // Öğretmenin aktif atamalarında config sınırlarını aşan indeks varsa dinamik genişlet
    val maxAssignedGroup = remember(seatingPlanState.assignments) {
        seatingPlanState.assignments.keys.mapNotNull { key ->
            key.split("-").getOrNull(0)?.removePrefix("g")?.toIntOrNull()
        }.maxOrNull() ?: -1
    }
    val maxAssignedSeat = remember(seatingPlanState.assignments) {
        seatingPlanState.assignments.keys.mapNotNull { key ->
            key.split("-").getOrNull(2)?.removePrefix("s")?.toIntOrNull()
        }.maxOrNull() ?: -1
    }

    val effectiveGroupCount = maxOf(config.groupCount, maxAssignedGroup + 1).coerceAtLeast(1)
    val effectivePeoplePerRow = maxOf(config.peoplePerRow, maxAssignedSeat + 1).coerceAtLeast(1)

    val deskTypeLabel = when (effectivePeoplePerRow) {
        1 -> "Tekli Sıra Düzeni"
        2 -> "İkili Sıra Düzeni"
        3 -> "Üçlü Sıra Düzeni"
        else -> "${effectivePeoplePerRow}'lü Sıra Düzeni"
    }

    // Çocuğun tam sıra ve koltuk açıklaması
    val childSeatPositionText = remember(seatingPlanState, student, effectivePeoplePerRow) {
        val entry = seatingPlanState.assignments.entries.firstOrNull { it.value == student.id }
        if (entry != null) {
            val parts = entry.key.split("-")
            val g = (parts.getOrNull(0)?.removePrefix("g")?.toIntOrNull() ?: 0) + 1
            val r = (parts.getOrNull(1)?.removePrefix("r")?.toIntOrNull() ?: 0) + 1
            val s = parts.getOrNull(2)?.removePrefix("s")?.toIntOrNull()
            val seatPos = when {
                effectivePeoplePerRow <= 1 || s == null -> ""
                effectivePeoplePerRow == 2 -> if (s == 0) " • Sol Koltuk" else " • Sağ Koltuk"
                effectivePeoplePerRow == 3 -> when (s) {
                    0 -> " • Sol Koltuk"
                    1 -> " • Orta Koltuk"
                    else -> " • Sağ Koltuk"
                }
                else -> " • ${s + 1}. Koltuk"
            }
            "$g. Grup, $r. Sıra$seatPos"
        } else {
            "Henüz bir sıraya atanmadı"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("parent_seating_detail_view"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Üst Luminous Emerald Hero Kartı: Çocuğun Yeri & Sıra Düzeni
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = Color.Transparent,
            shadowElevation = if (isDarkTheme) 0.dp else 7.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CommDesignTokens.emeraldGradient(isDarkTheme))
                    .drawBehind {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.10f),
                            radius = size.height * 0.9f,
                            center = Offset(size.width * 0.94f, size.height * 0.14f)
                        )
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SINIFTAKİ YERİ",
                            fontSize = 10.5.sp,
                            letterSpacing = 0.8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = childSeatPositionText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "$effectiveGroupCount Grup • $deskTypeLabel",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White.copy(alpha = 0.84f)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color.White.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f)),
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.EventSeat,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }
        }

        // Renk Açıklama Lejantı
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(Color(0xFF10B981))
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text("Çocuğunuz", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = primaryText)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFE2E8F0))
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text("Dolu Koltuk (Öğrenci)", fontSize = 11.sp, color = secondaryText)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (isDarkTheme) Color(0x20334E68) else Color.White)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text("Boş Koltuk", fontSize = 11.sp, color = secondaryText)
            }
        }

        // Sınıf Ön Cephesi (Akıllı Tahta, Öğretmen Masası, Ön Kapı ve Yan Pencereler)
        ParentClassroomFrontBanner(
            config = config,
            isDarkTheme = isDarkTheme
        )

        // Öğretmenin Sıra ve Grup Kolonları (Yatay Kaydırılabilir Birebir Kroki)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                for (groupIndex in 0 until effectiveGroupCount) {
                    val configuredRows = config.rowsPerGroup.getOrElse(groupIndex) {
                        config.rowsPerGroup.lastOrNull() ?: 5
                    }
                    val maxAssignedRowInGroup = seatingPlanState.assignments.keys.mapNotNull { key ->
                        val parts = key.split("-")
                        val g = parts.getOrNull(0)?.removePrefix("g")?.toIntOrNull()
                        val r = parts.getOrNull(1)?.removePrefix("r")?.toIntOrNull()
                        if (g == groupIndex) r else null
                    }.maxOrNull() ?: -1
                    val rowsInGroup = maxOf(configuredRows, maxAssignedRowInGroup + 1).coerceAtLeast(1)

                    val columnWidth = when (effectivePeoplePerRow) {
                        1 -> 125.dp
                        2 -> 215.dp
                        3 -> 295.dp
                        else -> 360.dp
                    }

                    Column(
                        modifier = Modifier.width(columnWidth),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Grup Başlığı
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isDarkTheme) Color(0x4013294B) else Color(0xFFE2E8F0),
                            border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else Color(0xFFCBD5E1)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${groupIndex + 1}. Grup • $rowsInGroup Sıra",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(vertical = 5.dp)
                            )
                        }

                        // Sıralar (Önden Arkaya)
                        for (rowIndex in 0 until rowsInGroup) {
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isDarkTheme) Color(0xFF13203E) else Color(0xFFF8FAFC)
                                ),
                                border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else Color(0xFFCBD5E1)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(6.dp)) {
                                    Text(
                                        text = if (rowIndex == 0) "1. Sıra (Ön)" else "${rowIndex + 1}. Sıra",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (rowIndex == 0) BirizAmber else secondaryText,
                                        modifier = Modifier.padding(start = 2.dp, bottom = 4.dp)
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        for (seatIndex in 0 until effectivePeoplePerRow) {
                                            val seatId = "g$groupIndex-r$rowIndex-s$seatIndex"
                                            val legacySeatId = "g$groupIndex-r$rowIndex"
                                            val studentIdInSeat = seatingPlanState.assignments[seatId]
                                                ?: if (seatIndex == 0) seatingPlanState.assignments[legacySeatId] else null

                                            val isActiveChild = studentIdInSeat == student.id
                                            val isLinkedSibling = !isActiveChild &&
                                                    studentIdInSeat != null &&
                                                    linkedStudentIds.contains(studentIdInSeat)
                                            val isOccupied = !studentIdInSeat.isNullOrBlank()
                                            val matchedOwnStudent = if (isActiveChild) {
                                                student
                                            } else if (isLinkedSibling) {
                                                allStudents.firstOrNull { it.id == studentIdInSeat }
                                            } else null

                                            val seatBg = when {
                                                isActiveChild -> Color(0xFF10B981)
                                                isLinkedSibling -> BirizTurquoise.copy(alpha = 0.25f)
                                                isOccupied -> if (isDarkTheme) Color(0xFF1E293B) else Color(0xFFE2E8F0)
                                                else -> if (isDarkTheme) Color(0x20334E68) else Color.White
                                            }
                                            val seatBorder = when {
                                                isActiveChild -> Color(0xFF059669)
                                                isLinkedSibling -> BirizTurquoise
                                                isOccupied -> if (isDarkTheme) BirizDarkCardBorder else Color(0xFFCBD5E1)
                                                else -> if (isDarkTheme) Color(0x4064748B) else Color(0xFFE2E8F0)
                                            }

                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = seatBg,
                                                border = BorderStroke(if (isActiveChild) 2.dp else 1.dp, seatBorder),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(54.dp)
                                                    .testTag("parent_seat_$seatId")
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    when {
                                                        matchedOwnStudent != null -> {
                                                            Column(
                                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                                verticalArrangement = Arrangement.Center
                                                            ) {
                                                                Text(
                                                                    text = "★ ${matchedOwnStudent.studentNumber}",
                                                                    fontSize = 10.sp,
                                                                    fontWeight = FontWeight.ExtraBold,
                                                                    color = if (isActiveChild) Color.White else primaryText,
                                                                    maxLines = 1
                                                                )
                                                                Text(
                                                                    text = TurkishTextHelper.toTurkishUpperCase(matchedOwnStudent.fullName),
                                                                    fontSize = 9.5.sp,
                                                                    fontWeight = FontWeight.Bold,
                                                                    color = if (isActiveChild) Color.White else primaryText,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis,
                                                                    textAlign = TextAlign.Center
                                                                )
                                                            }
                                                        }
                                                        isOccupied -> {
                                                            Text(
                                                                text = "Öğrenci",
                                                                fontSize = 10.5.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                color = if (isDarkTheme) Color.LightGray else Color(0xFF475569),
                                                                maxLines = 1
                                                            )
                                                        }
                                                        else -> {
                                                            Text(
                                                                text = "Boş",
                                                                fontSize = 10.sp,
                                                                color = secondaryText,
                                                                maxLines = 1
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sınıf Arka Cephesi (Arka Kapı ve Arka Pencereler)
        ParentClassroomBackBanner(
            config = config,
            isDarkTheme = isDarkTheme
        )
    }
}

@Composable
private fun ParentClassroomFrontBanner(
    config: SeatingConfig,
    isDarkTheme: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (isDarkTheme) Color(0x600E1A38) else Color(0xFFF1F5F9),
        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Sol Duvar Elemanları
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (config.doorPosition == DoorPosition.ON_SOL || config.doorPosition == DoorPosition.SOL_ON) {
                    ParentArchBadge(label = "🚪 Kapı", isDarkTheme = isDarkTheme, isDoor = true)
                }
                if (config.windowPosition == WindowPosition.LEFT) {
                    ParentArchBadge(label = "🪟 Pencere", isDarkTheme = isDarkTheme)
                }
                if (config.deskPosition == DeskPosition.LEFT) {
                    ParentTeacherDeskBadge(isDarkTheme = isDarkTheme)
                }
            }

            // Orta Duvar: Akıllı Tahta & Orta Öğretmen Masası
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(7.dp),
                    color = if (isDarkTheme) Color(0xFF0F172A) else Color(0xFF334155),
                    border = BorderStroke(1.dp, Color(0xFF475569))
                ) {
                    Text(
                        text = "📋 AKILLI TAHTA",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
                if (config.deskPosition == DeskPosition.CENTER) {
                    ParentTeacherDeskBadge(isDarkTheme = isDarkTheme)
                }
            }

            // Sağ Duvar Elemanları
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (config.deskPosition == DeskPosition.RIGHT) {
                    ParentTeacherDeskBadge(isDarkTheme = isDarkTheme)
                }
                if (config.windowPosition == WindowPosition.RIGHT) {
                    ParentArchBadge(label = "🪟 Pencere", isDarkTheme = isDarkTheme)
                }
                if (config.doorPosition == DoorPosition.ON_SAG || config.doorPosition == DoorPosition.SAG_ON) {
                    ParentArchBadge(label = "🚪 Kapı", isDarkTheme = isDarkTheme, isDoor = true)
                }
            }
        }
    }
}

@Composable
private fun ParentClassroomBackBanner(
    config: SeatingConfig,
    isDarkTheme: Boolean
) {
    val hasBackDoorLeft = config.doorPosition == DoorPosition.ARKA_SOL || config.doorPosition == DoorPosition.SOL_ARKA
    val hasBackDoorRight = config.doorPosition == DoorPosition.ARKA_SAG || config.doorPosition == DoorPosition.SAG_ARKA
    val hasBackWindow = config.windowPosition == WindowPosition.BACK

    if (!hasBackDoorLeft && !hasBackDoorRight && !hasBackWindow) return

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (isDarkTheme) Color(0x400E1A38) else Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            if (hasBackDoorLeft) {
                Box(modifier = Modifier.align(Alignment.CenterStart)) {
                    ParentArchBadge(label = "🚪 Kapı (Arka Sol)", isDarkTheme = isDarkTheme, isDoor = true)
                }
            }
            if (hasBackWindow) {
                ParentArchBadge(label = "🪟 Pencereler (Arka Cephe)", isDarkTheme = isDarkTheme)
            }
            if (hasBackDoorRight) {
                Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                    ParentArchBadge(label = "🚪 Kapı (Arka Sağ)", isDarkTheme = isDarkTheme, isDoor = true)
                }
            }
        }
    }
}

@Composable
private fun ParentArchBadge(label: String, isDarkTheme: Boolean, isDoor: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = if (isDoor) {
            if (isDarkTheme) Color(0x40D97706) else Color(0xFFFEF3C7)
        } else {
            if (isDarkTheme) Color(0x400284C7) else Color(0xFFE0F2FE)
        },
        border = BorderStroke(1.dp, if (isDoor) Color(0xFFD97706) else Color(0xFF0284C7))
    ) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = if (isDoor) Color(0xFFB45309) else Color(0xFF0284C7),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun ParentTeacherDeskBadge(isDarkTheme: Boolean) {
    Surface(
        shape = RoundedCornerShape(7.dp),
        color = if (isDarkTheme) Color(0x40F59E0B) else Color(0xFFFFFBEB),
        border = BorderStroke(1.dp, Color(0xFFF59E0B))
    ) {
        Text(
            text = "👩‍🏫 Öğretmen Masası",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFD97706),
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
        )
    }
}

// =========================================================================
// DETAY 4: TURNUVALAR (ParentTournamentSection.kt içinde tanımlıdır)
// =========================================================================

// =========================================================================
// DETAY 5: DUYURU & ANKET & BİREBİR ANLIK MESAJLAŞMA
// =========================================================================
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ParentCommunicationDetailView(
    student: Student,
    linkedStudents: List<Student> = emptyList(),
    classRoom: ClassRoom?,
    announcements: List<Announcement>,
    chatMessages: List<ChatMessage>,
    currentUser: AuthenticatedUser,
    isDarkTheme: Boolean,
    isChatSubTabActive: Boolean = true,
    onSelectChatSubTab: (Boolean) -> Unit = {},
    onVotePoll: (String, String) -> Unit,
    onMarkAnnouncementRead: (String) -> Unit = {},
    onMarkChatAsRead: () -> Unit = {},
    onSendMessage: (String, ChatMessage?) -> Unit,
    onToggleReaction: (String, String) -> Unit = { _, _ -> },
    onDeleteMessagesForMe: (Set<String>) -> Unit = {},
    onDeleteMessagesForEveryone: (Set<String>) -> Unit = {},
    onClearChatHistoryForMe: () -> Unit = {},
    hasMoreOlderChatMessages: Boolean = false,
    isLoadingOlderChatMessages: Boolean = false,
    onLoadOlderChatMessages: () -> Unit = {},
    hasMoreOlderAnnouncements: Boolean = false,
    isLoadingOlderAnnouncements: Boolean = false,
    onLoadOlderAnnouncements: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    var chatText by remember { mutableStateOf(TextFieldValue("")) }
    val chatListState = rememberLazyListState()

    // Veli iletişim yazı boyutu ayarı (-2, 0, +2, +4, +6)
    var fontOffset by remember {
        mutableIntStateOf(CommunicationPersistenceHelper.loadParentFontOffset(context))
    }
    val updateFontOffset: (Int) -> Unit = { next ->
        val clamped = next.coerceIn(-2, 6)
        fontOffset = clamped
        CommunicationPersistenceHelper.saveParentFontOffset(context, clamped)
    }

    var isSearchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedMessageIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showDeleteChoiceDialog by remember { mutableStateOf(false) }
    var selectedAnnouncementId by remember { mutableStateOf<String?>(null) }

    var replyingToMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var actionMenuMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var infoDialogMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var reactionDetailsMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var highlightedMessageId by remember { mutableStateOf<String?>(null) }

    val currentReactionKey = remember(currentUser.email, student.id) {
        ChatFeatureHelper.reactionParticipantKey(
            viewerIsTeacher = false,
            userEmail = currentUser.email,
            studentId = student.id
        )
    }

    val selectedAnnouncement = remember(announcements, selectedAnnouncementId) {
        selectedAnnouncementId?.let { id -> announcements.firstOrNull { it.id == id } }
    }

    val displayedMessages = remember(chatMessages, isSearchOpen, searchQuery) {
        if (!isSearchOpen || searchQuery.isBlank()) {
            chatMessages
        } else {
            val q = searchQuery.trim()
            chatMessages.filter {
                !it.isDeletedForEveryone && it.text.contains(q, ignoreCase = true)
            }
        }
    }

    LaunchedEffect(student.id) {
        selectedMessageIds = emptySet()
        isSelectionMode = false
        isSearchOpen = false
        searchQuery = ""
        selectedAnnouncementId = null
        chatText = TextFieldValue("")
        replyingToMessage = null
        actionMenuMessage = null
        infoDialogMessage = null
        reactionDetailsMessage = null
        highlightedMessageId = null
    }

    LaunchedEffect(highlightedMessageId) {
        if (highlightedMessageId != null) {
            delay(1600L)
            highlightedMessageId = null
        }
    }

    LaunchedEffect(isChatSubTabActive) {
        if (isChatSubTabActive) {
            selectedAnnouncementId = null
        }
    }

    LaunchedEffect(selectedAnnouncementId, selectedAnnouncement) {
        if (selectedAnnouncementId != null && selectedAnnouncement == null) {
            selectedAnnouncementId = null
        }
    }

    BackHandler(enabled = isChatSubTabActive && (isSelectionMode || isSearchOpen || replyingToMessage != null)) {
        when {
            isSelectionMode -> {
                selectedMessageIds = emptySet()
                isSelectionMode = false
            }
            isSearchOpen -> {
                isSearchOpen = false
                searchQuery = ""
            }
            replyingToMessage != null -> {
                replyingToMessage = null
            }
        }
    }

    BackHandler(enabled = !isChatSubTabActive && selectedAnnouncement != null) {
        selectedAnnouncementId = null
    }

    val unreadFromTeacherCount = remember(chatMessages) {
        chatMessages.count {
            !it.isPendingScheduled() &&
                it.isFromTeacher &&
                !it.isDeletedForEveryone &&
                it.status != MessageStatus.READ
        }
    }

    val unreadAnnouncementsCount = remember(announcements, student) {
        announcements.count {
            AnnouncementIdentityHelper.findStudentReadTimestamp(student, it.readReceipts) == null
        }
    }

    val parentDisplayName = currentUser.fullName.ifBlank { "Veli" }

    // Veli duyuru satırına dokunup detayını açtığında yalnızca o duyuruyu okundu işaretle
    LaunchedEffect(selectedAnnouncement?.id, isChatSubTabActive, student.id) {
        val opened = selectedAnnouncement
        if (!isChatSubTabActive && opened != null) {
            if (AnnouncementIdentityHelper.findStudentReadTimestamp(student, opened.readReceipts) == null) {
                onMarkAnnouncementRead(opened.id)
            }
        }
    }

    // Sohbet sekmesi açıkken gelen öğretmen mesajlarını anında okundu işaretle ve en alta kaydır
    LaunchedEffect(student.id, chatMessages.size, isChatSubTabActive, isSearchOpen) {
        if (isChatSubTabActive) {
            onMarkChatAsRead()
            if (!isSearchOpen && displayedMessages.isNotEmpty()) {
                chatListState.animateScrollToItem(displayedMessages.size)
            }
        }
    }

    val sendCurrentParentMessage = {
        val trimmed = chatText.text.trim()
        if (trimmed.isNotEmpty()) {
            onSendMessage(trimmed, replyingToMessage)
            chatText = TextFieldValue("")
            replyingToMessage = null
        }
    }

    val toggleMessageSelection: (String) -> Unit = { msgId ->
        val next = if (msgId in selectedMessageIds) selectedMessageIds - msgId else selectedMessageIds + msgId
        selectedMessageIds = next
        if (next.isEmpty()) isSelectionMode = false
    }

    val scrollToQuotedMessage: (String) -> Unit = { quotedId ->
        val idx = displayedMessages.indexOfFirst { it.id == quotedId }
        if (idx >= 0) {
            highlightedMessageId = quotedId
            coroutineScope.launch {
                chatListState.animateScrollToItem(idx + 1)
            }
        } else {
            Toast.makeText(context, "Alıntılanan mesaj bu görünümde bulunamadı", Toast.LENGTH_SHORT).show()
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // --- 0. ÖĞRETMEN İLETİŞİM ÖZETİ & SEKME SEÇİCİ (veya WhatsApp Seçim Çubuğu) ---
        Surface(
            color = if (isSelectionMode && isChatSubTabActive) {
                if (isDarkTheme) Color(0xFF0F2F3C) else BirizNavyPrimary
            } else {
                if (isDarkTheme) Color(0xFF0C1829) else Color.White
            },
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isSelectionMode && isChatSubTabActive) {
                val selectedMessages = chatMessages.filter { it.id in selectedMessageIds }
                val copyableText = selectedMessages.filter { !it.isDeletedForEveryone && it.text.isNotBlank() }
                    .joinToString("\n") { it.text }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            selectedMessageIds = emptySet()
                            isSelectionMode = false
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Seçimi İptal Et", tint = Color.White)
                    }
                    Text(
                        text = "${selectedMessageIds.size} mesaj seçildi",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    if (copyableText.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("BİRİZ Mesaj", copyableText))
                                Toast.makeText(context, "Mesaj kopyalandı", Toast.LENGTH_SHORT).show()
                                selectedMessageIds = emptySet()
                                isSelectionMode = false
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Kopyala", tint = Color.White)
                        }
                    }
                    IconButton(
                        onClick = {
                            if (selectedMessageIds.isNotEmpty()) {
                                showDeleteChoiceDialog = true
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("btn_parent_delete_selected_messages")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "Seçilenleri Sil", tint = Color(0xFFFCA5A5))
                    }
                }
            } else {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(CommDesignTokens.heroGradient(isDarkTheme)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = classRoom?.teacherName?.ifBlank { "Sınıf Öğretmeni" } ?: "Sınıf Öğretmeni",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black,
                                color = if (isDarkTheme) Color.White else BirizNavyPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${classRoom?.gradeLevel ?: 4}/${classRoom?.section ?: "D"} • ${student.studentNumber} ${student.fullName}",
                                fontSize = 11.sp,
                                color = secondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        var presenceClockMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
                        LaunchedEffect(Unit) {
                            while (true) {
                                delay(3_000L)
                                presenceClockMs = System.currentTimeMillis()
                            }
                        }
                        val isTeacherConnected = classRoom?.isTeacherCurrentlyActive(presenceClockMs) == true
                        val statusColor = if (isTeacherConnected) {
                            CommDesignTokens.Emerald
                        } else if (isDarkTheme) {
                            Color(0xFF94A3B8)
                        } else {
                            Color(0xFF64748B)
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isTeacherConnected) {
                                CommDesignTokens.Emerald.copy(alpha = 0.14f)
                            } else if (isDarkTheme) {
                                Color(0xFF1E293B)
                            } else {
                                Color(0xFFF1F5F9)
                            },
                            modifier = Modifier.testTag("badge_parent_teacher_presence")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(statusColor)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isTeacherConnected) "Bağlı" else "Bağlı değil",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor
                                )
                            }
                        }
                        if (isChatSubTabActive) {
                            IconButton(
                                onClick = {
                                    isSearchOpen = !isSearchOpen
                                    if (!isSearchOpen) searchQuery = ""
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Sohbette Ara",
                                    tint = primaryText,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { showOverflowMenu = true },
                                    modifier = Modifier.testTag("btn_parent_chat_menu")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "Sohbet Seçenekleri",
                                        tint = primaryText,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Sohbette Ara") },
                                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            isSearchOpen = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Mesajları Seç ve Sil") },
                                        leadingIcon = { Icon(Icons.Default.SelectAll, contentDescription = null) },
                                        enabled = chatMessages.isNotEmpty(),
                                        onClick = {
                                            showOverflowMenu = false
                                            isSelectionMode = true
                                            selectedMessageIds = emptySet()
                                            Toast.makeText(context, "Silmek istediğiniz mesajlara dokunun veya uzun basın", Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                    HorizontalDivider()
                                    DropdownMenuItem(
                                        text = { Text("Sohbet Geçmişini Temizle", color = Color(0xFFEF4444)) },
                                        leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = Color(0xFFEF4444)) },
                                        enabled = chatMessages.isNotEmpty(),
                                        onClick = {
                                            showOverflowMenu = false
                                            showClearHistoryDialog = true
                                        }
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = isChatSubTabActive && isSearchOpen) {
                        Column {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Mesajlarda ara...", fontSize = 12.5.sp) },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                trailingIcon = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (searchQuery.isNotBlank()) {
                                            Text(
                                                text = "${displayedMessages.size}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = BirizTurquoise,
                                                modifier = Modifier.padding(end = 4.dp)
                                            )
                                        }
                                        IconButton(onClick = {
                                            isSearchOpen = false
                                            searchQuery = ""
                                        }) {
                                            Icon(Icons.Default.Close, contentDescription = "Aramayı Kapat", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // İletişim Alt Sekmeleri: Sohbet | Duyurular (48.dp)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = CommDesignTokens.subtleSurface(isDarkTheme),
                        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isChatSubTabActive) CommDesignTokens.heroGradient(isDarkTheme)
                                        else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                    )
                                    .clickable { onSelectChatSubTab(true) }
                                    .testTag("parent_tab_chat"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Chat,
                                        contentDescription = null,
                                        tint = if (isChatSubTabActive) Color.White else secondaryText,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Sohbet",
                                        fontSize = 13.sp,
                                        fontWeight = if (isChatSubTabActive) FontWeight.Black else FontWeight.Bold,
                                        color = if (isChatSubTabActive) Color.White else primaryText
                                    )
                                    if (unreadFromTeacherCount > 0) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(shape = CircleShape, color = CommDesignTokens.AmberGold) {
                                            Text(
                                                text = "$unreadFromTeacherCount",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (!isChatSubTabActive) CommDesignTokens.heroGradient(isDarkTheme)
                                        else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                    )
                                    .clickable { onSelectChatSubTab(false) }
                                    .testTag("parent_tab_announcements"),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Campaign,
                                        contentDescription = null,
                                        tint = if (!isChatSubTabActive) Color.White else secondaryText,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Duyurular (${announcements.size})",
                                        fontSize = 13.sp,
                                        fontWeight = if (!isChatSubTabActive) FontWeight.Black else FontWeight.Bold,
                                        color = if (!isChatSubTabActive) Color.White else primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (unreadAnnouncementsCount > 0) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(shape = CircleShape, color = CommDesignTokens.AmberGold) {
                                            Text(
                                                text = "$unreadAnnouncementsCount",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    ParentCommunicationPuntoBar(
                        fontOffset = fontOffset,
                        isDarkTheme = isDarkTheme,
                        onDecrease = { if (fontOffset > -2) updateFontOffset(fontOffset - 2) },
                        onIncrease = { if (fontOffset < 6) updateFontOffset(fontOffset + 2) }
                    )
                }
            }
        }

        if (isChatSubTabActive) {
            // --- 1. WHATSAPP STİLİ BİREBİR SOHBET PANELİ ---
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(CommDesignTokens.chatCanvasBackground(isDarkTheme))
            ) {
                LazyColumn(
                    state = chatListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    contentPadding = PaddingValues(vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isDarkTheme) Color(0x401E293B) else Color(0xD8FFFBEB),
                                border = BorderStroke(
                                    0.8.dp,
                                    if (isDarkTheme) Color(0x55F59E0B) else Color(0xFFFDE68A)
                                ),
                                modifier = Modifier.testTag("banner_parent_chat_24h_policy")
                            ) {
                                Text(
                                    text = "⏱️ Bu sohbet yalnızca sizin (${currentUser.email.ifBlank { "Doğrulanmış Veli" }}) ve sınıf öğretmeniniz arasındadır. Gizlilik ve hız için mesajlar 24 saat sonra otomatik olarak silinir.",
                                    fontSize = 10.5.sp,
                                    lineHeight = 14.5.sp,
                                    color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    if (hasMoreOlderChatMessages || isLoadingOlderChatMessages) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                OutlinedButton(
                                    onClick = onLoadOlderChatMessages,
                                    enabled = !isLoadingOlderChatMessages,
                                    shape = RoundedCornerShape(20.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("btn_load_older_parent_messages")
                                ) {
                                    Text(
                                        text = if (isLoadingOlderChatMessages) "Eski mesajlar yükleniyor..." else "⬆️ Eski mesajları yükle",
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    if (displayedMessages.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isDarkTheme) Color(0x401E293B) else Color.White.copy(alpha = 0.92f),
                                    border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder)
                                ) {
                                    Text(
                                        text = if (isSearchOpen && searchQuery.isNotBlank()) {
                                            "🔍 \"$searchQuery\" ile eşleşen mesaj bulunamadı."
                                        } else {
                                            "💬 Öğretmeniniz ile gösterilecek mesaj bulunmuyor.\nAşağıdan mesaj yazarak anlık sohbeti başlatabilirsiniz."
                                        },
                                        fontSize = (12.5 + (fontOffset / 2)).sp,
                                        color = secondaryText,
                                        textAlign = TextAlign.Center,
                                        lineHeight = (18 + (fontOffset / 2)).sp,
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        items(displayedMessages.indices.toList(), key = { idx -> displayedMessages[idx].id }) { idx ->
                            val msg = displayedMessages[idx]
                            val prevDayKey = if (idx > 0) ChatVisibilityHelper.dayKeyForTimestamp(displayedMessages[idx - 1].timestamp) else null
                            val currDayKey = ChatVisibilityHelper.dayKeyForTimestamp(msg.timestamp)
                            if (idx == 0 || prevDayKey != currDayKey) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isDarkTheme) Color(0xFF182229) else Color(0xFFE1F3FB)
                                    ) {
                                        Text(
                                            text = ChatVisibilityHelper.formatChatDateDivider(msg.timestamp),
                                            fontSize = (10.5 + (fontOffset / 2).coerceAtLeast(0)).sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isDarkTheme) Color(0xFF94A3B8) else Color(0xFF334155),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }

                            if (msg.isTeacherClearedNotice()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isDarkTheme) Color(0x35F59E0B) else Color(0xFFFEF3C7),
                                        border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.5f)),
                                        modifier = Modifier.testTag("parent_teacher_cleared_notice_pill")
                                    ) {
                                        Text(
                                            text = "🧹 ${msg.text.ifBlank { ChatMessage.TEACHER_CLEARED_NOTICE_TEXT }} • ${CommunicationPersistenceHelper.formatTime(msg.timestamp)}",
                                            fontSize = (11 + (fontOffset / 2).coerceAtLeast(0)).sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isDarkTheme) Color(0xFFFDE68A) else Color(0xFF92400E),
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            } else {
                                WhatsAppChatBubble(
                                    message = msg,
                                    isMe = !msg.isFromTeacher,
                                    isDarkTheme = isDarkTheme,
                                    fontOffset = fontOffset,
                                    isSelected = msg.id in selectedMessageIds,
                                    isHighlighted = highlightedMessageId == msg.id,
                                    isSelectionMode = isSelectionMode,
                                    showEmailInHeader = false,
                                    fallbackIncomingSenderName = classRoom?.teacherName?.ifBlank { "Sınıf Öğretmeni" } ?: "Sınıf Öğretmeni",
                                    onClick = {
                                        if (isSelectionMode) {
                                            toggleMessageSelection(msg.id)
                                        }
                                    },
                                    onLongClick = {
                                        if (isSelectionMode) {
                                            toggleMessageSelection(msg.id)
                                        } else {
                                            actionMenuMessage = msg
                                        }
                                    },
                                    onSwipeReply = {
                                        replyingToMessage = msg
                                    },
                                    onQuotedMessageClick = scrollToQuotedMessage,
                                    onReactionBadgeClick = {
                                        reactionDetailsMessage = msg
                                    }
                                )
                            }
                        }
                    }
                }

                // Mesaj Yazma ve Gönderme Alanı (WhatsApp Stili Alıntı & Emoji Çekmecesi ile)
                WhatsAppChatComposer(
                    value = chatText,
                    onValueChange = { chatText = it },
                    placeholder = "Öğretmene mesaj yazın...",
                    isDarkTheme = isDarkTheme,
                    inputTestTag = "input_parent_chat_message",
                    sendTestTag = "btn_parent_send_chat",
                    emojiToggleTestTag = "btn_parent_emoji_toggle",
                    onSend = sendCurrentParentMessage,
                    resetKey = "${student.id}_$isChatSubTabActive",
                    enableScheduledSend = false,
                    replyPreviewContent = {
                        ReplyComposerBanner(
                            replyingTo = replyingToMessage,
                            isDarkTheme = isDarkTheme,
                            onCancelReply = { replyingToMessage = null }
                        )
                    }
                )
            }

            actionMenuMessage?.let { targetMsg ->
                val myReaction = targetMsg.activeReactions()[currentReactionKey]
                MessageLongPressActionDialog(
                    message = targetMsg,
                    currentReactionEmoji = myReaction,
                    viewerIsTeacher = false,
                    isDarkTheme = isDarkTheme,
                    onDismiss = { actionMenuMessage = null },
                    onSelectReaction = { emoji -> onToggleReaction(targetMsg.id, emoji) },
                    onReply = { replyingToMessage = targetMsg },
                    onShowInfo = { infoDialogMessage = targetMsg },
                    onCopyText = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("BİRİZ Mesaj", targetMsg.text))
                        Toast.makeText(context, "Mesaj kopyalandı", Toast.LENGTH_SHORT).show()
                    },
                    onDeliverNow = {},
                    onEnterSelectionMode = {
                        isSelectionMode = true
                        selectedMessageIds = setOf(targetMsg.id)
                    },
                    onDeleteSingle = {
                        selectedMessageIds = setOf(targetMsg.id)
                        showDeleteChoiceDialog = true
                    }
                )
            }

            infoDialogMessage?.let { infoMsg ->
                val latestMsg = chatMessages.firstOrNull { it.id == infoMsg.id } ?: infoMsg
                MessageInfoDialog(
                    message = latestMsg,
                    viewerIsMe = !latestMsg.isFromTeacher,
                    isDarkTheme = isDarkTheme,
                    onDismiss = { infoDialogMessage = null }
                )
            }

            reactionDetailsMessage?.let { reactMsg ->
                val latestMsg = chatMessages.firstOrNull { it.id == reactMsg.id } ?: reactMsg
                ReactionDetailsDialog(
                    message = latestMsg,
                    currentParticipantKey = currentReactionKey,
                    teacherDisplayName = classRoom?.teacherName?.ifBlank { "Sınıf Öğretmeni" } ?: "Sınıf Öğretmeni",
                    isDarkTheme = isDarkTheme,
                    onDismiss = { reactionDetailsMessage = null },
                    onSelectEmoji = { emoji -> onToggleReaction(latestMsg.id, emoji) }
                )
            }

            if (showDeleteChoiceDialog && selectedMessageIds.isNotEmpty()) {
                val selectedMessages = chatMessages.filter { it.id in selectedMessageIds }
                val allSelectedAreMine = selectedMessages.isNotEmpty() && selectedMessages.all { !it.isFromTeacher && !it.isDeletedForEveryone }
                Dialog(
                    onDismissRequest = { showDeleteChoiceDialog = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = CommDesignTokens.cardSurface(isDarkTheme),
                        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                        shadowElevation = 14.dp,
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .widthIn(max = 440.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CommGradientDialogHeader(
                                title = if (selectedMessages.size == 1) "Mesajı Sil" else "${selectedMessages.size} Mesajı Sil",
                                icon = Icons.Default.Delete,
                                gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                                onDismiss = { showDeleteChoiceDialog = false }
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = if (allSelectedAreMine) {
                                        "Mesajları yalnızca kendinizden veya her iki taraftan kaldırabilirsiniz."
                                    } else {
                                        "Seçilen mesajlar yalnızca sizin sohbet geçmişinizden silinir."
                                    },
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    color = secondaryText
                                )
                                CommGradientActionButton(
                                    text = "Benden Sil",
                                    icon = Icons.Default.DeleteOutline,
                                    gradient = CommDesignTokens.heroGradient(isDarkTheme),
                                    onClick = {
                                        val ids = selectedMessageIds
                                        showDeleteChoiceDialog = false
                                        selectedMessageIds = emptySet()
                                        isSelectionMode = false
                                        onDeleteMessagesForMe(ids)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (allSelectedAreMine) {
                                    CommGradientActionButton(
                                        text = "Herkesten Sil",
                                        icon = Icons.Default.Delete,
                                        gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                                        onClick = {
                                            val ids = selectedMessageIds
                                            showDeleteChoiceDialog = false
                                            selectedMessageIds = emptySet()
                                            isSelectionMode = false
                                            onDeleteMessagesForEveryone(ids)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showDeleteChoiceDialog = false },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                ) {
                                    Text("İptal", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            if (showClearHistoryDialog) {
                Dialog(
                    onDismissRequest = { showClearHistoryDialog = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false)
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = CommDesignTokens.cardSurface(isDarkTheme),
                        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                        shadowElevation = 14.dp,
                        modifier = Modifier
                            .fillMaxWidth(0.92f)
                            .widthIn(max = 440.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            CommGradientDialogHeader(
                                title = "Sohbeti Temizle",
                                icon = Icons.Default.DeleteSweep,
                                gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                                onDismiss = { showClearHistoryDialog = false }
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Mesaj geçmişi yalnızca sizin hesabınızdan temizlenir. Yeni mesajlar gelmeye devam eder.",
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    color = secondaryText
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showClearHistoryDialog = false },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text("Vazgeç", fontWeight = FontWeight.Bold)
                                    }
                                    CommGradientActionButton(
                                        text = "Temizle",
                                        icon = Icons.Default.DeleteSweep,
                                        gradient = CommDesignTokens.crimsonGradient(isDarkTheme),
                                        onClick = {
                                            showClearHistoryDialog = false
                                            selectedMessageIds = emptySet()
                                            isSelectionMode = false
                                            onClearChatHistoryForMe()
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // --- 2. SINIF DUYURULARI & VELİ ANKETLERİ (Kompakt Satır Listesi + Detay Görünümü) ---
            val voterAccountKeys = remember(student.id) {
                AnnouncementIdentityHelper.buildVoterAccountKeys(
                    studentId = student.id
                )
            }
            if (selectedAnnouncement != null) {
                ParentAnnouncementDetailView(
                    announcement = selectedAnnouncement,
                    student = student,
                    linkedStudents = linkedStudents,
                    parentDisplayName = parentDisplayName,
                    voterAccountKeys = voterAccountKeys,
                    isDarkTheme = isDarkTheme,
                    fontOffset = fontOffset,
                    onBack = { selectedAnnouncementId = null },
                    onVotePoll = { optionId -> onVotePoll(selectedAnnouncement.id, optionId) }
                )
            } else {
                ParentAnnouncementsListView(
                    announcements = announcements,
                    student = student,
                    linkedStudents = linkedStudents,
                    parentDisplayName = parentDisplayName,
                    voterAccountKeys = voterAccountKeys,
                    isDarkTheme = isDarkTheme,
                    fontOffset = fontOffset,
                    hasMoreOlderAnnouncements = hasMoreOlderAnnouncements,
                    isLoadingOlderAnnouncements = isLoadingOlderAnnouncements,
                    onLoadOlderAnnouncements = onLoadOlderAnnouncements,
                    onAnnouncementClick = { ann -> selectedAnnouncementId = ann.id }
                )
            }
        }
    }
}

@Composable
private fun ParentCommunicationPuntoBar(
    fontOffset: Int,
    isDarkTheme: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = CommDesignTokens.subtleSurface(isDarkTheme),
        border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Yazı Boyutu",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = CommDesignTokens.primaryText(isDarkTheme)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = fontOffset > -2, onClick = onDecrease)
                        .testTag("btn_parent_font_decrease")
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (fontOffset > -2) {
                            CommDesignTokens.cardSurface(isDarkTheme)
                        } else {
                            CommDesignTokens.subtleSurface(isDarkTheme)
                        },
                        border = BorderStroke(
                            0.8.dp,
                            if (fontOffset > -2) CommDesignTokens.cardBorder(isDarkTheme) else Color.Transparent
                        ),
                        modifier = Modifier.size(width = 38.dp, height = 32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "A⁻",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (fontOffset > -2) CommDesignTokens.primaryText(isDarkTheme) else Color.Gray
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = CommDesignTokens.OceanTeal.copy(alpha = if (isDarkTheme) 0.22f else 0.12f),
                    border = BorderStroke(0.8.dp, CommDesignTokens.Turquoise.copy(alpha = 0.55f)),
                    modifier = Modifier.testTag("badge_parent_font_level")
                ) {
                    Text(
                        text = when (fontOffset) {
                            -2 -> "Küçük"
                            0 -> "Standart"
                            2 -> "Büyük (+2)"
                            4 -> "Çok Büyük (+4)"
                            else -> "Ekstra (+$fontOffset)"
                        },
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanTeal,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(enabled = fontOffset < 6, onClick = onIncrease)
                        .testTag("btn_parent_font_increase")
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (fontOffset < 6) {
                            CommDesignTokens.cardSurface(isDarkTheme)
                        } else {
                            CommDesignTokens.subtleSurface(isDarkTheme)
                        },
                        border = BorderStroke(
                            0.8.dp,
                            if (fontOffset < 6) CommDesignTokens.cardBorder(isDarkTheme) else Color.Transparent
                        ),
                        modifier = Modifier.size(width = 38.dp, height = 32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "A⁺",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Black,
                                color = if (fontOffset < 6) CommDesignTokens.primaryText(isDarkTheme) else Color.Gray
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ParentAnnouncementsListView(
    announcements: List<Announcement>,
    student: Student,
    linkedStudents: List<Student>,
    parentDisplayName: String,
    voterAccountKeys: Set<String> = emptySet(),
    isDarkTheme: Boolean,
    fontOffset: Int,
    hasMoreOlderAnnouncements: Boolean = false,
    isLoadingOlderAnnouncements: Boolean = false,
    onLoadOlderAnnouncements: () -> Unit = {},
    onAnnouncementClick: (Announcement) -> Unit
) {
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    var selectedFilter by remember { mutableStateOf("Tümü") }
    val filters = listOf("Tümü", "Okunmamış", "Anketli", "Özel")

    val voterAliases = remember(student, linkedStudents, parentDisplayName) {
        AnnouncementIdentityHelper.voterAliasesForParent(
            activeStudent = student,
            linkedStudents = linkedStudents,
            rawParentName = parentDisplayName
        )
    }

    val filteredList = remember(announcements, selectedFilter, student.id) {
        when (selectedFilter) {
            "Okunmamış" -> announcements.filter {
                AnnouncementIdentityHelper.findStudentReadTimestamp(student, it.readReceipts) == null
            }
            "Anketli" -> announcements.filter { it.poll != null && it.poll.options.isNotEmpty() }
            "Özel" -> announcements.filter { it.targetType == AnnouncementTargetType.SPECIFIC_STUDENTS }
            else -> announcements
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Filtre Çipleri (48.dp Studio CommFilterPill)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filters.forEach { filter ->
                    val accentColor = when (filter) {
                        "Okunmamış" -> CommDesignTokens.AmberGold
                        "Anketli" -> CommDesignTokens.Emerald
                        "Özel" -> Color(0xFF7C3AED)
                        else -> if (isDarkTheme) CommDesignTokens.Turquoise else CommDesignTokens.OceanNavy
                    }
                    CommFilterPill(
                        label = filter,
                        selected = selectedFilter == filter,
                        isDark = isDarkTheme,
                        accentColor = accentColor,
                        onClick = { selectedFilter = filter }
                    )
                }
            }
        }

        // Kompakt Duyuru Başlık Satırları
        if (filteredList.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Campaign,
                            contentDescription = null,
                            tint = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (announcements.isEmpty()) {
                                "Henüz yayınlanmış bir sınıf duyurusu bulunmuyor."
                            } else {
                                "Bu filtreye uygun duyuru bulunmuyor."
                            },
                            fontSize = (13 + (fontOffset / 2)).sp,
                            color = secondaryText,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(filteredList, key = { it.id }) { ann ->
                val isRead = AnnouncementIdentityHelper.findStudentReadTimestamp(student, ann.readReceipts) != null
                val hasVoted = ann.poll?.let {
                    AnnouncementIdentityHelper.hasVotedInPoll(
                        poll = it,
                        voterAliases = voterAliases,
                        voterAccountKeys = voterAccountKeys,
                        activeStudent = student
                    )
                } ?: false
                ParentAnnouncementSummaryRowCard(
                    announcement = ann,
                    isRead = isRead,
                    hasVoted = hasVoted,
                    isDarkTheme = isDarkTheme,
                    fontOffset = fontOffset,
                    onClick = { onAnnouncementClick(ann) }
                )
            }
        }

        if (hasMoreOlderAnnouncements || isLoadingOlderAnnouncements) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    OutlinedButton(
                        onClick = onLoadOlderAnnouncements,
                        enabled = !isLoadingOlderAnnouncements,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isDarkTheme) BirizTurquoise.copy(alpha = 0.6f) else BirizNavyPrimary.copy(alpha = 0.4f)
                        ),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("btn_parent_load_older_announcements")
                    ) {
                        Text(
                            text = if (isLoadingOlderAnnouncements) {
                                "Daha eski duyurular yükleniyor..."
                            } else {
                                "⬇️ Daha Eski Duyuruları Yükle (+5)"
                            },
                            fontSize = (12.5 + (fontOffset / 2).coerceAtLeast(0)).sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ParentAnnouncementSummaryRowCard(
    announcement: Announcement,
    isRead: Boolean,
    hasVoted: Boolean,
    isDarkTheme: Boolean,
    fontOffset: Int,
    onClick: () -> Unit
) {
    val isAll = announcement.targetType == AnnouncementTargetType.ALL_CLASS
    val hasPoll = announcement.poll != null && announcement.poll.options.isNotEmpty()
    val accentColor = when {
        !isRead -> CommDesignTokens.AmberGold
        hasPoll -> CommDesignTokens.Emerald
        isAll -> CommDesignTokens.OceanTeal
        else -> Color(0xFF7C3AED)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (!isRead) {
            if (isDarkTheme) Color(0xFF231C0E) else Color(0xFFFFFBEB)
        } else {
            CommDesignTokens.cardSurface(isDarkTheme)
        },
        border = BorderStroke(
            if (!isRead) 1.3.dp else 1.dp,
            if (!isRead) CommDesignTokens.AmberGold.copy(alpha = 0.65f)
            else CommDesignTokens.cardBorder(isDarkTheme)
        ),
        shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("parent_announcement_row_${announcement.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accentColor)
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accentColor.copy(alpha = if (isDarkTheme) 0.22f else 0.13f),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (hasPoll) Icons.Default.Poll else Icons.Default.Campaign,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(11.dp))

            Column(modifier = Modifier.weight(1f)) {
                // Üst satır: Hedef + Anket + Okunma rozeti + Tarih
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (!isRead) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = BirizAmber
                            ) {
                                Text(
                                    text = "YENİ",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = if (isAll) {
                                if (isDarkTheme) Color(0x300284C7) else Color(0xFFE0F2FE)
                            } else {
                                if (isDarkTheme) Color(0x30D97706) else Color(0xFFFEF3C7)
                            }
                        ) {
                            Text(
                                text = if (isAll) "Tüm Sınıf" else "Size Özel",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isAll) Color(0xFF0284C7) else Color(0xFFD97706),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        if (hasPoll) {
                            Surface(
                                shape = RoundedCornerShape(5.dp),
                                color = if (isDarkTheme) Color(0x3010B981) else Color(0xFFDCFCE7)
                            ) {
                                Text(
                                    text = if (hasVoted) "Anket ✓" else "Anketli",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF059669),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        if (announcement.isEdited) {
                            Text(
                                text = "✏️",
                                fontSize = 10.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = CommunicationPersistenceHelper.formatDateTime(announcement.createdAt),
                        fontSize = 9.5.sp,
                        color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Ana Duyuru Başlığı
                Text(
                    text = announcement.title,
                    fontSize = (14.5 + fontOffset).sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = (19 + fontOffset).sp
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Alt özet satırı
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.DoneAll,
                            contentDescription = null,
                            tint = if (isRead) Color(0xFF0284C7) else BirizAmber,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if (isRead) "Okundu" else "Okunmadı • Açmak için dokunun",
                            fontSize = (10.5 + (fontOffset / 2).coerceAtLeast(0)).sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isRead) {
                                if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                            } else BirizAmber
                        )
                    }

                    announcement.poll?.takeIf { it.options.isNotEmpty() }?.let { poll ->
                        Text(
                            text = "• 🗳️ ${poll.totalVotes} Oy" + if (hasVoted) " (Oylandı)" else "",
                            fontSize = (10.5 + (fontOffset / 2).coerceAtLeast(0)).sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF059669)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Duyuru Detayını Aç",
                    tint = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun ParentAnnouncementDetailView(
    announcement: Announcement,
    student: Student,
    linkedStudents: List<Student>,
    parentDisplayName: String,
    voterAccountKeys: Set<String> = emptySet(),
    isDarkTheme: Boolean,
    fontOffset: Int,
    onBack: () -> Unit,
    onVotePoll: (String) -> Unit
) {
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    val isAll = announcement.targetType == AnnouncementTargetType.ALL_CLASS
    val readTimestamp = AnnouncementIdentityHelper.findStudentReadTimestamp(student, announcement.readReceipts)

    Column(modifier = Modifier.fillMaxSize()) {
        // Üst Geri Dönüş Başlığı (Studio)
        Surface(
            color = CommDesignTokens.cardSurface(isDarkTheme),
            shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("btn_parent_back_announcement_list")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Duyurulara Dön",
                            tint = CommDesignTokens.primaryText(isDarkTheme)
                        )
                    }
                    Text(
                        text = "Duyuru Detayı",
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Black,
                        color = CommDesignTokens.primaryText(isDarkTheme)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = CommDesignTokens.Emerald.copy(alpha = if (isDarkTheme) 0.22f else 0.13f),
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DoneAll,
                            contentDescription = null,
                            tint = CommDesignTokens.Emerald,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (readTimestamp != null) "Okundu" else "Okunuyor",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = CommDesignTokens.Emerald
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .padding(bottom = 96.dp)
        ) {
            val detailAccent = if (isAll) CommDesignTokens.OceanTeal else CommDesignTokens.AmberGold
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = CommDesignTokens.cardSurface(isDarkTheme),
                border = BorderStroke(1.dp, CommDesignTokens.cardBorder(isDarkTheme)),
                shadowElevation = if (isDarkTheme) 0.dp else 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .fillMaxHeight()
                            .background(detailAccent)
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(16.dp)
                    ) {
                    // 1. Rozetler & Tarih (Tek satırda hizalı, sıkışma veya dikey taşma olmaz)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isAll) {
                                    if (isDarkTheme) Color(0x350284C7) else Color(0xFFE0F2FE)
                                } else {
                                    if (isDarkTheme) Color(0x35D97706) else Color(0xFFFEF3C7)
                                },
                                border = BorderStroke(
                                    0.8.dp,
                                    if (isAll) Color(0xFF38BDF8) else Color(0xFFF59E0B)
                                )
                            ) {
                                Text(
                                    text = if (isAll) "Tüm Sınıf" else "Size Özel",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isAll) Color(0xFF0284C7) else Color(0xFFD97706),
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }

                            if (announcement.isEdited) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isDarkTheme) Color(0x30F97316) else Color(0xFFFFEDD5),
                                    border = BorderStroke(0.8.dp, Color(0xFFF97316))
                                ) {
                                    Text(
                                        text = "✏️ Düzenlendi",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isDarkTheme) Color(0xFFFDBA74) else Color(0xFFC2410C),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = CommunicationPersistenceHelper.formatDateTime(announcement.createdAt),
                            fontSize = 10.5.sp,
                            color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // 2. Duyuru Başlığı
                    Text(
                        text = announcement.title,
                        fontSize = (16.5 + fontOffset).sp,
                        fontWeight = FontWeight.Black,
                        color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary,
                        lineHeight = (22 + fontOffset).sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // 3. Duyuru Metni
                    Text(
                        text = announcement.content,
                        fontSize = (13.5 + fontOffset).sp,
                        color = secondaryText,
                        lineHeight = (20 + fontOffset).sp
                    )

                    // 4. Anket Bölümü (Tek Oy Kısıtlamalı & KVKK Korumalı)
                    val poll = announcement.poll
                    if (poll != null && poll.options.isNotEmpty()) {
                        val voterAliases = remember(student, linkedStudents, parentDisplayName) {
                            AnnouncementIdentityHelper.voterAliasesForParent(
                                activeStudent = student,
                                linkedStudents = linkedStudents,
                                rawParentName = parentDisplayName
                            )
                        }
                        val hasVotedInPoll = AnnouncementIdentityHelper.hasVotedInPoll(
                            poll = poll,
                            voterAliases = voterAliases,
                            voterAccountKeys = voterAccountKeys,
                            activeStudent = student
                        )
                        var voteSubmittedLocally by remember(announcement.id, poll.id, student.id) { mutableStateOf(false) }
                        val isPollLocked = hasVotedInPoll || voteSubmittedLocally

                        Spacer(modifier = Modifier.height(14.dp))

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDarkTheme) Color(0x40132238) else Color(0xFFF0FDF4),
                            border = BorderStroke(1.dp, if (isDarkTheme) Color(0x5010B981) else Color(0xFF86EFAC)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Poll,
                                            contentDescription = null,
                                            tint = Color(0xFF10B981),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "📊 ANKET",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFF10B981)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isPollLocked) {
                                            Color(0xFF10B981).copy(alpha = 0.16f)
                                        } else {
                                            BirizTurquoise.copy(alpha = 0.14f)
                                        }
                                    ) {
                                        Text(
                                            text = if (isPollLocked) {
                                                "🔒 ${student.fullName.substringBefore(' ')} Oyu Kaydedildi"
                                            } else {
                                                "Öğrenci Başına 1 Oy"
                                            },
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isPollLocked) Color(0xFF059669) else BirizTurquoise,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = poll.question.ifBlank { "Veli Anketi" },
                                    fontSize = (13.5 + fontOffset).sp,
                                    fontWeight = FontWeight.Bold,
                                    color = primaryText,
                                    lineHeight = (19 + fontOffset).sp
                                )

                                if (!isPollLocked) {
                                    Text(
                                        text = "${student.fullName} adına tercihinizi seçin (öğrenci başına 1 oy hakkı vardır; verildikten sonra değiştirilemez):",
                                        fontSize = (11.5 + (fontOffset / 2)).sp,
                                        color = secondaryText,
                                        modifier = Modifier.padding(top = 3.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                poll.options.forEach { opt ->
                                    val isVotedByMe = AnnouncementIdentityHelper.isOptionVotedByParent(
                                        option = opt,
                                        voterAliases = voterAliases,
                                        voterAccountKeys = voterAccountKeys,
                                        activeStudent = student
                                    )
                                    val percent = if (poll.totalVotes > 0) {
                                        (opt.voteCount * 100) / poll.totalVotes
                                    } else 0
                                    val optionShape = RoundedCornerShape(10.dp)
                                    val optionColor = when {
                                        isVotedByMe -> if (isDarkTheme) Color(0x350D9488) else Color(0xFFCCFBF1)
                                        isPollLocked -> if (isDarkTheme) Color(0x18334E68) else Color(0xFFF8FAFC)
                                        else -> if (isDarkTheme) Color(0x301E293B) else Color.White
                                    }
                                    val optionBorder = BorderStroke(
                                        if (isVotedByMe) 1.5.dp else 1.dp,
                                        if (isVotedByMe) BirizTurquoise else if (isDarkTheme) BirizDarkCardBorder else Color(0xFFCBD5E1)
                                    )
                                    val optionContent: @Composable () -> Unit = {
                                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    if (isVotedByMe) {
                                                        Text("✓ ", color = BirizTurquoise, fontWeight = FontWeight.Black)
                                                    }
                                                    Text(
                                                        text = opt.text,
                                                        fontSize = (13 + fontOffset).sp,
                                                        fontWeight = if (isVotedByMe) FontWeight.Bold else FontWeight.SemiBold,
                                                        color = if (isPollLocked && !isVotedByMe) secondaryText else primaryText
                                                    )
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "%$percent (${opt.voteCount} Oy)",
                                                    fontSize = (11.5 + (fontOffset / 2).coerceAtLeast(0)).sp,
                                                    color = if (isVotedByMe) BirizTurquoise else Color(0xFF10B981),
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }

                                            Spacer(modifier = Modifier.height(6.dp))

                                            LinearProgressIndicator(
                                                progress = { if (poll.totalVotes > 0) opt.voteCount.toFloat() / poll.totalVotes else 0f },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(3.dp)),
                                                color = if (isVotedByMe) BirizTurquoise else Color(0xFF10B981),
                                                trackColor = if (isDarkTheme) Color(0x3064748B) else Color(0xFFE2E8F0)
                                            )
                                        }
                                    }

                                    if (isPollLocked) {
                                        Surface(
                                            shape = optionShape,
                                            color = optionColor,
                                            border = optionBorder,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp)
                                        ) {
                                            optionContent()
                                        }
                                    } else {
                                        Surface(
                                            onClick = {
                                                if (!isPollLocked) {
                                                    voteSubmittedLocally = true
                                                    onVotePoll(opt.id)
                                                }
                                            },
                                            shape = optionShape,
                                            color = optionColor,
                                            border = optionBorder,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .padding(vertical = 4.dp)
                                        ) {
                                            optionContent()
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = if (isPollLocked) {
                                        "${student.fullName} adına oy kullanıldı • Toplam ${poll.totalVotes} oy"
                                    } else {
                                        "Toplam ${poll.totalVotes} oy"
                                    },
                                    fontSize = (11 + (fontOffset / 2).coerceAtLeast(0)).sp,
                                    fontWeight = FontWeight.Medium,
                                    color = secondaryText
                                )
                            }
                        }
                    }
                }
                }
            }
        }
    }
}
