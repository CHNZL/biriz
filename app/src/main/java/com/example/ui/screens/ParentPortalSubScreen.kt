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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Campaign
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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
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
    READING("Kitaplık", Icons.Default.MenuBook, "📚"),
    SCHEDULE("Dersler", Icons.Default.Schedule, "📅"),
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
    notificationPreferences: Map<String, Boolean> = NotificationPreferencesHelper.defaultPreferences(),
    onToggleNotificationCategory: (NotificationCategory, Boolean) -> Unit = { _, _ -> },
    onSetAllNotificationCategories: (Boolean) -> Unit = {},
    quietHoursConfig: com.example.util.QuietHoursConfig = com.example.util.QuietHoursConfig(),
    deferredQuietCount: Int = 0,
    onToggleQuietHours: (Boolean) -> Unit = {},
    onUpdateQuietHoursWindow: (Int, Int, Int, Int) -> Unit = { _, _, _, _ -> }
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(ParentPortalTab.HOME) }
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

    // Geri Tuşu: Detay ekranlarındayken ana sayfaya dön
    BackHandler(enabled = activeTab != ParentPortalTab.HOME) {
        activeTab = ParentPortalTab.HOME
    }

    // Aktif sınıf kimliği
    val classRoomId = classRoom?.id ?: ""

    // Tüm sınıfın yıldız kayıtları (Firestore canlı dinleyici ile anlık güncellenir)
    var allClassStars by remember(classRoomId) {
        mutableStateOf(
            if (classRoom != null) StarRewardPersistenceHelper.loadStarRecords(context, classRoom.id) else emptyList()
        )
    }

    DisposableEffect(classRoomId) {
        if (classRoom != null) {
            val reg = StarRewardPersistenceHelper.observeFirestoreStars(context, classRoom.id) { updated ->
                allClassStars = updated
            }
            onDispose { reg?.remove() }
        } else {
            onDispose {}
        }
    }

    // Aktif öğrencinin öğretmeninden aldığı yıldız kayıtları ve puanları
    val activeStudentStars = remember(allClassStars, activeStudent) {
        if (activeStudent != null) {
            allClassStars.filter { it.studentId == activeStudent.id }
        } else emptyList()
    }
    val totalStars = remember(activeStudentStars) { activeStudentStars.sumOf { it.starCount } }

    // Aktif öğrencinin kütüphane ve turnuva verilerini Firestore'dan canlı dinle
    var classBooks by remember { mutableStateOf(emptyList<Book>()) }
    var rawReadingRecords by remember { mutableStateOf(emptyList<com.example.data.model.ReadingRecord>()) }
    var classLibraryRequests by remember { mutableStateOf(emptyList<com.example.data.model.LibraryBookRequest>()) }
    var classTournaments by remember { mutableStateOf(emptyList<Tournament>()) }
    var tournamentMatches by remember { mutableStateOf(emptyList<TournamentMatch>()) }
    var classDailyQuizzes by remember { mutableStateOf(emptyList<com.example.data.model.DailyQuiz>()) }
    var classDailyQuizSubmissions by remember { mutableStateOf(emptyList<com.example.data.model.DailyQuizSubmission>()) }

    DisposableEffect(classRoom?.id) {
        val cid = classRoom?.id
        if (!cid.isNullOrBlank()) {
            classBooks = LibraryPersistenceHelper.loadBooks(context, cid)
            rawReadingRecords = LibraryPersistenceHelper.loadReadingRecords(context, cid)
            classLibraryRequests = com.example.util.LibraryRequestPersistenceHelper.loadRequests(context, cid)
            classTournaments = TournamentPersistenceHelper.loadTournaments(context, cid)
            classDailyQuizzes = com.example.util.DailyQuizPersistenceHelper.loadQuizzes(context, cid)
            classDailyQuizSubmissions = com.example.util.DailyQuizPersistenceHelper.loadSubmissions(context, cid)

            val booksListener = LibraryPersistenceHelper.observeFirestoreBooks(context, cid) { updated ->
                classBooks = updated
            }
            val recordsListener = LibraryPersistenceHelper.observeFirestoreReadingRecords(context, cid) { updated ->
                rawReadingRecords = updated
            }
            val requestsListener = com.example.util.LibraryRequestPersistenceHelper.observeFirestoreRequests(context, cid) { updated ->
                classLibraryRequests = updated
            }
            val tourneysListener = TournamentPersistenceHelper.observeFirestoreTournaments(context, cid) { updated ->
                classTournaments = updated
            }
            val dailyQuizListener = com.example.util.DailyQuizPersistenceHelper.observeFirestoreQuizzes(context, cid) { updated ->
                classDailyQuizzes = updated
            }
            val dailySubListener = com.example.util.DailyQuizPersistenceHelper.observeFirestoreSubmissions(context, cid) { updated ->
                classDailyQuizSubmissions = updated
            }
            onDispose {
                booksListener?.remove()
                recordsListener?.remove()
                requestsListener?.remove()
                tourneysListener?.remove()
                dailyQuizListener?.remove()
                dailySubListener?.remove()
            }
        } else {
            classBooks = emptyList()
            rawReadingRecords = emptyList()
            classLibraryRequests = emptyList()
            classTournaments = emptyList()
            classDailyQuizzes = emptyList()
            classDailyQuizSubmissions = emptyList()
            onDispose {}
        }
    }

    val studentReadingRecords = remember(rawReadingRecords, activeStudent) {
        if (activeStudent != null) {
            rawReadingRecords.filter { it.studentId == activeStudent.id }
        } else emptyList()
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

    DisposableEffect(selectedPortalTournament?.id) {
        val tid = selectedPortalTournament?.id
        if (!tid.isNullOrBlank()) {
            tournamentMatches = TournamentPersistenceHelper.loadMatches(context, tid)
            val matchesListener = TournamentPersistenceHelper.observeFirestoreMatches(context, tid) { updated ->
                tournamentMatches = updated
            }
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
        requestedTab != null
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
            .background(if (isDarkTheme) Color(0xFF070E1B) else Color(0xFFF8FAFC))
            .testTag("screen_parent_portal")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {

            // =========================================================================
            // 1. ÜST HEADER: BENTO GLASS & KULLANICI / BİLDİRİM / PROFİL
            // =========================================================================
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = if (isDarkTheme) BirizDarkSurfaceGlass else BirizNavyPrimary,
                shadowElevation = if (isDarkTheme) 0.dp else 4.dp,
                border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else Color.Transparent)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (isDarkTheme) {
                                Brush.verticalGradient(listOf(BirizDarkSurfaceGlass, Color(0xCC0E1A38)))
                            } else {
                                Brush.verticalGradient(listOf(BirizNavyPrimary, BirizNavyLight))
                            }
                        )
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Sol: BİRİZ Amblem + Selamlama (Tıklanınca Veli Ana Sayfasına Yönlendirir)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { activeTab = ParentPortalTab.HOME }
                                    .testTag("parent_header_home_logo")
                            ) {
                                if (activeTab != ParentPortalTab.HOME) {
                                    IconButton(
                                        onClick = { activeTab = ParentPortalTab.HOME },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Ana Sayfaya Dön",
                                            tint = Color.White
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                }

                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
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
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "${currentUser.fullName} 👋",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 16.sp,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = RoundedCornerShape(4.dp),
                                            color = BirizTurquoise.copy(alpha = 0.25f)
                                        ) {
                                            Text(
                                                text = "Veli Portalı",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        if (classRoom != null) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "• ${classRoom.gradeLevel}/${classRoom.section}",
                                                fontSize = 11.5.sp,
                                                color = Color.White.copy(alpha = 0.9f),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }

                            // Sağ: Bildirim Zili + Profil Avatarı
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val unreadNotificationsCount = safeNotifications.count { !it.isRead }
                                Surface(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .clickable { onOpenNotificationCenter() }
                                        .testTag("parent_notification_bell"),
                                    shape = CircleShape,
                                    color = if (isDarkTheme) Color(0x35334E68) else Color(0x20FFFFFF),
                                    border = BorderStroke(1.dp, if (isDarkTheme) Color(0x4064748B) else Color(0x30FFFFFF))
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
                                                    .padding(top = 4.dp, end = 4.dp)
                                                    .size(9.dp)
                                                    .clip(CircleShape)
                                                    .background(BirizAmber)
                                            )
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
            }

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
                                todayLessons = todayLessons,
                                studentSeatDesc = studentSeatDesc,
                                readingRecords = studentReadingRecords,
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
                                isDarkTheme = isDarkTheme,
                                onSelectActiveStudent = onSelectActiveStudent,
                                onOpenLinkCodeDialog = { showLinkCodeDialog = true },
                                onUnlinkStudent = { studentToUnlink = it },
                                onNavigate = { activeTab = it },
                                onOpenDailyQuiz = { tabIdx ->
                                    dailyQuizInitialTab = tabIdx
                                    activeTab = ParentPortalTab.DAILY_QUIZ
                                },
                                onNavigateToCommunication = { openChat ->
                                    isCommChatSubTabActive = openChat
                                    activeTab = ParentPortalTab.COMMUNICATION
                                }
                            )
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
                                onSubmissionSaved = { newSub ->
                                    classDailyQuizSubmissions = listOf(newSub) + classDailyQuizSubmissions.filterNot { it.id == newSub.id }
                                    if (classRoomId.isNotBlank()) {
                                        allClassStars = StarRewardPersistenceHelper.loadStarRecords(context, classRoomId)
                                    }
                                },
                                onBack = { activeTab = ParentPortalTab.HOME }
                            )
                        }

                        ParentPortalTab.STARS -> {
                            ParentStarsDetailView(
                                student = activeStudent,
                                stars = activeStudentStars,
                                allClassStars = allClassStars,
                                allStudents = allStudents,
                                classRoom = classRoom,
                                linkedStudentIds = linkedStudentIds,
                                isDarkTheme = isDarkTheme
                            )
                        }

                        ParentPortalTab.READING -> {
                            ParentReadingDetailView(
                                student = activeStudent,
                                records = studentReadingRecords,
                                classBooks = classBooks,
                                isDarkTheme = isDarkTheme,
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
                                onClearChatHistoryForMe = { onClearChatHistoryForMe(activeStudent.id) }
                            )
                        }
                    }
                }
            }

            // =========================================================================
            // 3. ALT NAVİGASYON ÇUBUĞU (Klavye açıkken sohbet alanını daraltmamak için gizlenir)
            // =========================================================================
            val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
            val activeStudentUnreadChatCount = parentCommBadges.unreadMessages
            val totalUnreadCommunicationCount = parentCommBadges.total
            if (!isImeVisible) {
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
                            .background(
                                if (isDarkTheme) {
                                    Brush.horizontalGradient(
                                        listOf(Color(0xFF0B192C), Color(0xFF133354), Color(0xFF0B192C))
                                    )
                                } else {
                                    Brush.horizontalGradient(
                                        listOf(BirizNavyPrimary, Color(0xFF17466E), BirizNavyPrimary)
                                    )
                                }
                            )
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
        AlertDialog(
            onDismissRequest = { showLinkCodeDialog = false },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🔑", fontSize = 20.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Veli Katılım Kodu Girin", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column {
                    Text(
                        text = "Sınıf öğretmeninizin çocuğunuz için paylaştığı 8 haneli Veli Katılım Kodunu girerek hesabınızı bağlayabilirsiniz.",
                        fontSize = 12.5.sp,
                        color = secondaryTextColor,
                        lineHeight = 17.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = inviteCodeInput,
                        onValueChange = { inviteCodeInput = TurkishTextHelper.normalizeVeliKatilimKodu(it) },
                        placeholder = { Text("Örn: 8K3N9P2X", fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (inviteCodeInput.isNotBlank()) {
                            onLinkStudentByCode(inviteCodeInput.trim())
                            showLinkCodeDialog = false
                            inviteCodeInput = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BirizNavyPrimary),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Çocuğumu Bağla", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLinkCodeDialog = false }) { Text("İptal") }
            }
        )
    }

    studentToUnlink?.let { s ->
        AlertDialog(
            onDismissRequest = { studentToUnlink = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("⚠️", fontSize = 18.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Öğrenci Bağlantısını Kaldır", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            },
            text = {
                Column {
                    Text(
                        text = "${s.fullName} (${s.studentNumber}) adlı öğrencinin veli takip hesabınızdaki bağlantısını kaldırmak istediğinize emin misiniz?",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "İstediğiniz zaman öğretmenden alacağınız 8 haneli kod ile tekrar bağlayabilirsiniz.",
                        fontSize = 12.sp,
                        color = secondaryTextColor
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUnlinkStudent(s.id)
                        studentToUnlink = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Evet, Kaldır", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { studentToUnlink = null }) { Text("Vazgeç") }
            }
        )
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
                        isCommChatSubTabActive = false
                        activeTab = ParentPortalTab.COMMUNICATION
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
            }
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
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        BentoCard(
            isDark = isDarkTheme,
            glowColor = BirizAmber,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(text = "👨‍👩‍👧‍👦", fontSize = 48.sp)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "BİRİZ Veli Portalı",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isDarkTheme) Color.White else BirizNavyPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Çocuğunuzun günlük ders akışını, yıldızlarını, kitap okumalarını, sınıf oturma yerini ve öğretmen duyurularını anlık takip edebilmek için öğretmeninizin verdiği 8 haneli Veli Katılım Kodunu girin.",
                    fontSize = 12.5.sp,
                    color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onOpenCodeDialog,
                    colors = ButtonDefaults.buttonColors(containerColor = BirizAmber),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("parent_empty_add_student_button")
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("🔑 8 Haneli Veli Kodunu Gir ve Öğrenci Ekle", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        }
    }
}

// =========================================================================
// BİLEŞEN: BENTO DASHBOARD ANA SAYFASI ("BUGÜN ÇOCUĞUM")
// =========================================================================
@Composable
private fun ParentDashboardHomeView(
    student: Student,
    linkedStudents: List<Student>,
    classRoom: ClassRoom?,
    totalStars: Int,
    lastStarRecord: StarRewardRecord?,
    todayLessons: List<ScheduleLesson>,
    studentSeatDesc: String,
    readingRecords: List<com.example.data.model.ReadingRecord>,
    classBooks: List<Book> = emptyList(),
    activeTournament: Tournament?,
    activeTournamentMatches: List<TournamentMatch> = emptyList(),
    allStudents: List<Student> = emptyList(),
    lastAnnouncement: Announcement?,
    unreadAnnouncementsCount: Int = 0,
    unreadChatMessagesCount: Int = 0,
    lastChatMessage: ChatMessage?,
    dailyQuizzes: List<com.example.data.model.DailyQuiz> = emptyList(),
    dailyQuizSubmissions: List<com.example.data.model.DailyQuizSubmission> = emptyList(),
    isDarkTheme: Boolean,
    onSelectActiveStudent: (String) -> Unit,
    onOpenLinkCodeDialog: () -> Unit,
    onUnlinkStudent: (Student) -> Unit,
    onNavigate: (ParentPortalTab) -> Unit,
    onOpenDailyQuiz: (Int) -> Unit = { onNavigate(ParentPortalTab.DAILY_QUIZ) },
    onNavigateToCommunication: (Boolean) -> Unit = { onNavigate(ParentPortalTab.COMMUNICATION) }
) {
    val canvasBackground = if (isDarkTheme) Color(0xFF070E1B) else Color(0xFFEAF0F6)
    val currentlyReadingBook = remember(classBooks, student.id) {
        classBooks.firstOrNull { book ->
            book.activeAssignments.any { it.studentId == student.id } || book.currentStudentId == student.id
        }
    }
    var showStudentMenu by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasBackground),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // --- 1. HERO PROFİL KARTI ---
        item {
            val heroShape = RoundedCornerShape(18.dp)
            val heroBrush = if (isDarkTheme) {
                Brush.linearGradient(listOf(Color(0xFF0F2038), lerp(Color(0xFF0F2038), BirizTurquoise, 0.16f)))
            } else {
                Brush.linearGradient(listOf(Color.White, lerp(Color.White, Color(0xFF0284C7), 0.10f)))
            }
            Surface(
                shape = heroShape,
                color = if (isDarkTheme) Color(0xFF0F2038) else Color.White,
                shadowElevation = if (isDarkTheme) 0.dp else 4.dp,
                border = BorderStroke(1.2.dp, if (isDarkTheme) BirizTurquoise.copy(alpha = 0.55f) else Color(0xFF60A5FA)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(heroShape)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(heroBrush)
                        .padding(horizontal = 13.dp, vertical = 11.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (student.gender.equals("Kız", ignoreCase = true)) Color(0xFFFCE7F3) else Color(0xFFE0F2FE),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = if (student.gender.equals("Kız", ignoreCase = true)) "👧" else "👦", fontSize = 25.sp)
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = BirizTurquoise
                            ) {
                                Text(
                                    text = "NO: ${student.studentNumber}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = BirizNavyDark,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.5.dp)
                                )
                            }
                            Text(
                                text = classRoom?.let { "${it.gradeLevel}/${it.section} • ${it.teacherName}" } ?: "Sınıf",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) Color.LightGray else Color(0xFF334155),
                                maxLines = 2
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = BirizAmber.copy(alpha = 0.16f),
                            border = BorderStroke(1.2.dp, BirizAmber)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(text = "⭐ $totalStars", fontSize = 18.sp, fontWeight = FontWeight.Black, color = BirizAmber)
                                Text(text = "Yıldız", fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, color = BirizAmber)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showStudentMenu = true }
                                    .padding(vertical = 4.dp, horizontal = 2.dp)
                                    .testTag("parent_hero_student_switcher")
                            ) {
                                Text(
                                    text = student.fullName,
                                    fontSize = 18.5.sp,
                                    lineHeight = 23.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (isDarkTheme) Color.White else BirizNavyPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .testTag("parent_hero_student_name")
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                if (linkedStudents.size > 1) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (isDarkTheme) BirizTurquoise.copy(alpha = 0.20f) else Color(0xFFE0F2FE),
                                        border = BorderStroke(
                                            1.dp,
                                            if (isDarkTheme) BirizTurquoise.copy(alpha = 0.55f) else Color(0xFF7DD3FC)
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${linkedStudents.size} Kardeş",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isDarkTheme) BirizTurquoise else Color(0xFF0369A1)
                                            )
                                            Icon(
                                                imageVector = Icons.Default.KeyboardArrowDown,
                                                contentDescription = "Öğrenci Değiştir",
                                                tint = if (isDarkTheme) BirizTurquoise else Color(0xFF0369A1),
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Öğrenci İşlemleri",
                                        tint = if (isDarkTheme) Color.White.copy(alpha = 0.65f) else BirizNavyPrimary.copy(alpha = 0.55f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }

                            DropdownMenu(
                                expanded = showStudentMenu,
                                onDismissRequest = { showStudentMenu = false }
                            ) {
                                linkedStudents.forEach { linkedStudent ->
                                    val isSelected = linkedStudent.id == student.id
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            Text(
                                                text = if (linkedStudent.gender.equals("Kız", ignoreCase = true)) "👧" else "👦",
                                                fontSize = 18.sp
                                            )
                                        },
                                        text = {
                                            Column {
                                                Text(
                                                    text = linkedStudent.fullName,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "No: ${linkedStudent.studentNumber}",
                                                    fontSize = 11.sp,
                                                    color = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
                                                )
                                            }
                                        },
                                        trailingIcon = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Default.CheckCircle,
                                                        contentDescription = "Seçili Öğrenci",
                                                        tint = BirizTurquoise,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = {
                                                        showStudentMenu = false
                                                        onUnlinkStudent(linkedStudent)
                                                    },
                                                    modifier = Modifier
                                                        .size(28.dp)
                                                        .testTag("chip_unlink_${linkedStudent.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Öğrenci Bağlantısını Kaldır",
                                                        tint = Color(0xFFEF4444),
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                        },
                                        onClick = {
                                            onSelectActiveStudent(linkedStudent.id)
                                            showStudentMenu = false
                                        }
                                    )
                                }
                                HorizontalDivider()
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.PersonAdd,
                                            contentDescription = null,
                                            tint = BirizTurquoise
                                        )
                                    },
                                    text = {
                                        Text(
                                            text = "Kardeş / Öğrenci Ekle",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    },
                                    onClick = {
                                        showStudentMenu = false
                                        onOpenLinkCodeDialog()
                                    }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        IconButton(
                            onClick = onOpenLinkCodeDialog,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("parent_hero_add_sibling_button")
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isDarkTheme) BirizTurquoise.copy(alpha = 0.22f) else BirizNavyPrimary.copy(alpha = 0.10f),
                                border = BorderStroke(
                                    1.dp,
                                    if (isDarkTheme) BirizTurquoise.copy(alpha = 0.65f) else BirizNavyPrimary.copy(alpha = 0.30f)
                                ),
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.PersonAdd,
                                        contentDescription = "Kardeş Ekle",
                                        tint = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // --- 1B. BENTO KART: GÜNÜN YILDIZLI SORULARI & BİRİKİMLİ GELİŞİM ---
        item {
            val todayKey = remember { com.example.util.DailyQuizAnalyticsHelper.todayDateKey() }
            val activeTodayQuizzes = remember(dailyQuizzes, todayKey) {
                com.example.util.DailyQuizAnalyticsHelper.findActiveTodayQuizzes(dailyQuizzes, todayKey)
            }
            val studentSubs = remember(dailyQuizSubmissions, student.id) {
                dailyQuizSubmissions.filter { it.studentId == student.id }
            }
            val solvedQuizIds = remember(studentSubs) { studentSubs.map { it.quizId }.toSet() }
            val unsolvedToday = activeTodayQuizzes.filterNot { it.id in solvedQuizIds }
            val masterySummary = remember(student, studentSubs) {
                com.example.util.DailyQuizAnalyticsHelper.computeStudentMastery(
                    student = student,
                    allSubmissions = studentSubs
                )
            }

            val hasUnsolved = unsolvedToday.isNotEmpty()
            val cardAccent = if (hasUnsolved) Color(0xFF2563EB) else Color(0xFF10B981)
            val cardBgBrush = if (hasUnsolved) {
                Brush.linearGradient(
                    colors = if (isDarkTheme) {
                        listOf(Color(0xFF3730A3), Color(0xFF1D4ED8), Color(0xFF0284C7))
                    } else {
                        listOf(Color(0xFF4F46E5), Color(0xFF2563EB), Color(0xFF0EA5E9))
                    }
                )
            } else {
                val neutralBg = if (isDarkTheme) Color(0xFF0F2038) else Color.White
                Brush.linearGradient(listOf(neutralBg, neutralBg))
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (hasUnsolved) {
                    if (isDarkTheme) Color(0xFF1D4ED8) else Color(0xFF2563EB)
                } else {
                    if (isDarkTheme) Color(0xFF0F2038) else Color.White
                },
                shadowElevation = when {
                    hasUnsolved -> if (isDarkTheme) 4.dp else 8.dp
                    isDarkTheme -> 0.dp
                    else -> 3.dp
                },
                border = BorderStroke(
                    width = if (hasUnsolved) 1.8.dp else 1.dp,
                    color = if (hasUnsolved) {
                        Color(0xFFFDE047).copy(alpha = 0.8f)
                    } else {
                        cardAccent.copy(alpha = 0.4f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("parent_home_daily_quiz_card")
                    .clickable { onOpenDailyQuiz(0) }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cardBgBrush)
                ) {
                    if (hasUnsolved) {
                        // Yumuşak yıldız parıltısı dekoratif katmanı
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(92.dp)
                                .offset(x = 22.dp, y = (-26).dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                        )
                    }

                    Column(
                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (hasUnsolved) {
                                        Color(0xFFFACC15).copy(alpha = 0.24f)
                                    } else {
                                        cardAccent.copy(alpha = if (isDarkTheme) 0.2f else 0.12f)
                                    },
                                    border = if (hasUnsolved) {
                                        BorderStroke(1.dp, Color(0xFFFDE047).copy(alpha = 0.65f))
                                    } else null,
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(text = if (hasUnsolved) "🌟" else "🎯", fontSize = 20.sp)
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Günün Yıldızlı Soruları",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = when {
                                            hasUnsolved -> Color.White
                                            isDarkTheme -> Color.White
                                            else -> BirizNavyPrimary
                                        }
                                    )
                                    Text(
                                        text = when {
                                            hasUnsolved -> {
                                                val qCount = unsolvedToday.sumOf { it.questions.size }
                                                val maxStars = unsolvedToday.sumOf { it.maxEarnableStars }
                                                "Bugün $qCount soru seni bekliyor • Maks. +$maxStars ⭐"
                                            }
                                            activeTodayQuizzes.isNotEmpty() ->
                                                "Bugünün soruları tamamlandı! Cevaplarını inceleyebilirsin ✅"
                                            masterySummary.totalQuestions > 0 ->
                                                "Genel Başarı: %${masterySummary.accuracyPercent} (${masterySummary.correctCount}/${masterySummary.totalQuestions} doğru)"
                                            else ->
                                                "Öğretmenin paylaştığı günlük sorular ve gelişim takibi"
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = if (hasUnsolved) FontWeight.SemiBold else FontWeight.Normal,
                                        color = when {
                                            hasUnsolved -> Color.White.copy(alpha = 0.92f)
                                            isDarkTheme -> BirizDarkTextSecondary
                                            else -> BirizTextSecondary
                                        }
                                    )
                                }
                            }
                            if (hasUnsolved) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = Color(0xFFFACC15)
                                ) {
                                    Text(
                                        text = "YENİ",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color(0xFF0F172A),
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onOpenDailyQuiz(0) },
                                shape = RoundedCornerShape(10.dp),
                                colors = if (hasUnsolved) {
                                    ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFFFACC15),
                                        contentColor = Color(0xFF0F172A)
                                    )
                                } else {
                                    ButtonDefaults.buttonColors(containerColor = cardAccent)
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .testTag("parent_home_open_daily_quiz_button")
                            ) {
                                Text(
                                    text = if (hasUnsolved) "Soruları Çöz ⭐" else "Günün Soruları",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            OutlinedButton(
                                onClick = { onOpenDailyQuiz(1) },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    width = 1.2.dp,
                                    color = if (hasUnsolved) {
                                        Color.White.copy(alpha = 0.65f)
                                    } else {
                                        cardAccent.copy(alpha = 0.55f)
                                    }
                                ),
                                colors = if (hasUnsolved) {
                                    ButtonDefaults.outlinedButtonColors(
                                        containerColor = Color.White.copy(alpha = 0.14f),
                                        contentColor = Color.White
                                    )
                                } else {
                                    ButtonDefaults.outlinedButtonColors()
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 40.dp)
                                    .testTag("parent_home_open_mastery_button")
                            ) {
                                Text(
                                    text = if (masterySummary.totalQuestions > 0) "Genel Başarı (%${masterySummary.accuracyPercent})" else "Genel Başarı",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // --- 2. BENTO KART: GÜNCEL YILDIZ & GELİŞİM NOTU ---
        item {
            BentoSummaryCard(
                icon = "⭐",
                title = "Yıldız & Başarı Akışı",
                subtitle = if (lastStarRecord != null) {
                    val timeStr = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(lastStarRecord.timestamp))
                    "Son: ${lastStarRecord.note.ifBlank { lastStarRecord.categoryName }} (+${lastStarRecord.starCount} ★) • $timeStr"
                } else {
                    "Toplam $totalStars yıldız • Henüz yeni ödül yok"
                },
                badgeText = "Detaylar →",
                accentColor = Color(0xFFD97706),
                isDarkTheme = isDarkTheme,
                onClick = { onNavigate(ParentPortalTab.STARS) }
            )
        }

        // --- 3. ÖĞRENCİ TAKİP MODÜLLERİ (2x2 BELİRGİN KUTULAR) ---
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                ParentSectionHeader(
                    title = "GÜNLÜK TAKİP MODÜLLERİ",
                    isDark = isDarkTheme
                )

                // 1. Satır: Bugünkü Dersler & Sınıftaki Yeri
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BentoCompactCard(
                        icon = "📅",
                        title = "Bugünkü Dersler",
                        subtitle = if (todayLessons.isNotEmpty()) {
                            "${todayLessons.size} Ders • İlk: ${todayLessons.first().subjectName}"
                        } else {
                            "Bugün için ders yok"
                        },
                        modifier = Modifier.weight(1f),
                        accentColor = Color(0xFF0284C7),
                        isDarkTheme = isDarkTheme,
                        onClick = { onNavigate(ParentPortalTab.SCHEDULE) }
                    )

                    BentoCompactCard(
                        icon = "🪑",
                        title = "Sınıftaki Yeri",
                        subtitle = studentSeatDesc,
                        modifier = Modifier.weight(1f),
                        accentColor = Color(0xFF0D9488),
                        isDarkTheme = isDarkTheme,
                        onClick = { onNavigate(ParentPortalTab.SEATING) }
                    )
                }

                // 2. Satır: Kitap & Okuma & Turnuva Durumu
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val readingSubtitle = when {
                        currentlyReadingBook != null -> {
                            val activeAssign = currentlyReadingBook.activeAssignments.firstOrNull { it.studentId == student.id }
                            val rawAssignMs = activeAssign?.assignmentDate ?: currentlyReadingBook.assignmentDate ?: System.currentTimeMillis()
                            val validAssignMs = if (rawAssignMs > 0L) rawAssignMs else System.currentTimeMillis()
                            val days = ((System.currentTimeMillis() - validAssignMs) / (1000L * 60L * 60L * 24L)).coerceAtLeast(1L)
                            "📖 ${currentlyReadingBook.name} (${days}. gün)"
                        }
                        readingRecords.isNotEmpty() -> "${readingRecords.size} Kitap Tamamlandı"
                        else -> "Henüz okuma kaydı yok"
                    }

                    BentoCompactCard(
                        icon = if (currentlyReadingBook != null) "📖" else "📚",
                        title = "Kitap & Okuma",
                        subtitle = readingSubtitle,
                        modifier = Modifier.weight(1f),
                        accentColor = if (currentlyReadingBook != null) Color(0xFFEA580C) else Color(0xFF7C3AED),
                        isDarkTheme = isDarkTheme,
                        onClick = { onNavigate(ParentPortalTab.READING) }
                    )

                    val tournamentSubtitle = remember(activeTournament, activeTournamentMatches, allStudents, student.id) {
                        if (activeTournament == null) {
                            "Aktif turnuva bulunmuyor"
                        } else if (activeTournamentMatches.isNotEmpty() || activeTournament.status == TournamentStatus.TAMAMLANDI) {
                            val outcome = TournamentOutcomeHelper.evaluateChildTournamentOutcome(
                                tournament = activeTournament,
                                matches = activeTournamentMatches,
                                students = allStudents,
                                childId = student.id
                            )
                            "${activeTournament.name} • ${outcome.medalEmoji} ${outcome.badgeText}"
                        } else {
                            "${activeTournament.name} • Devam Ediyor"
                        }
                    }

                    BentoCompactCard(
                        icon = "🏆",
                        title = "Turnuvalar",
                        subtitle = tournamentSubtitle,
                        modifier = Modifier.weight(1f),
                        accentColor = Color(0xFFE11D48),
                        isDarkTheme = isDarkTheme,
                        onClick = { onNavigate(ParentPortalTab.TOURNAMENT) }
                    )
                }
            }
        }

        // --- 4. İLETİŞİM & DUYURULAR ---
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                ParentSectionHeader(
                    title = "İLETİŞİM & DUYURULAR",
                    isDark = isDarkTheme
                )

                BentoSummaryCard(
                    icon = "📢",
                    title = "Sınıf Duyuruları",
                    subtitle = lastAnnouncement?.let { "${it.title}: ${it.content}" } ?: "Henüz yeni bir duyuru bulunmuyor.",
                    badgeText = when {
                        unreadAnnouncementsCount > 0 -> "$unreadAnnouncementsCount Yeni Duyuru →"
                        lastAnnouncement?.poll?.options?.isNotEmpty() == true -> "Anket Var 🗳️"
                        else -> "Duyurular →"
                    },
                    accentColor = Color(0xFFDB2777),
                    isDarkTheme = isDarkTheme,
                    onClick = { onNavigateToCommunication(false) }
                )

                BentoSummaryCard(
                    icon = "💬",
                    title = "Öğretmen İletişimi",
                    subtitle = lastChatMessage?.let {
                        val sender = if (it.isFromTeacher) "Öğretmen" else "Siz"
                        "$sender: ${it.text}"
                    } ?: "Öğretmeninizle buradan birebir mesajlaşabilirsiniz.",
                    badgeText = if (unreadChatMessagesCount > 0) "$unreadChatMessagesCount Yeni Mesaj →" else "Mesaj Yaz →",
                    accentColor = Color(0xFF059669),
                    isDarkTheme = isDarkTheme,
                    onClick = { onNavigateToCommunication(true) }
                )
            }
        }
    }
}

// =========================================================================
// YARDIMCI BENTO KARTLARI
// =========================================================================
@Composable
private fun ParentSectionHeader(
    title: String,
    isDark: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 2.dp, top = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.5.dp)
                .height(13.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (isDark) BirizTurquoise else BirizNavyPrimary)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.7.sp,
            color = if (isDark) BirizTurquoise else BirizNavyPrimary
        )
    }
}

@Composable
private fun BentoSummaryCard(
    icon: String,
    title: String,
    subtitle: String,
    badgeText: String,
    accentColor: Color,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(15.dp)
    val cardBrush = if (isDarkTheme) {
        Brush.linearGradient(
            listOf(
                Color(0xFF132240),
                lerp(Color(0xFF132240), accentColor, 0.16f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White,
                lerp(Color.White, accentColor, 0.08f)
            )
        )
    }
    val borderColor = if (isDarkTheme) {
        accentColor.copy(alpha = 0.50f)
    } else {
        accentColor.copy(alpha = 0.34f)
    }

    Surface(
        onClick = onClick,
        shape = shape,
        color = if (isDarkTheme) Color(0xFF132240) else Color.White,
        shadowElevation = if (isDarkTheme) 0.dp else 3.dp,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBrush)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(accentColor.copy(alpha = if (isDarkTheme) 0.88f else 0.82f))
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor.copy(alpha = if (isDarkTheme) 0.28f else 0.14f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(text = icon, fontSize = 18.sp)
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.5.sp,
                        color = if (isDarkTheme) Color.White else BirizNavyPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDarkTheme) BirizDarkTextSecondary else Color(0xFF475569),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accentColor.copy(alpha = if (isDarkTheme) 0.28f else 0.14f)
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isDarkTheme) Color.White else accentColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BentoCompactCard(
    icon: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    accentColor: Color,
    isDarkTheme: Boolean,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(15.dp)
    val tileBrush = if (isDarkTheme) {
        Brush.linearGradient(
            listOf(
                Color(0xFF132240),
                lerp(Color(0xFF132240), accentColor, 0.18f)
            )
        )
    } else {
        Brush.linearGradient(
            listOf(
                Color.White,
                lerp(Color.White, accentColor, 0.10f)
            )
        )
    }
    val borderColor = if (isDarkTheme) {
        accentColor.copy(alpha = 0.52f)
    } else {
        accentColor.copy(alpha = 0.36f)
    }

    Surface(
        onClick = onClick,
        shape = shape,
        color = if (isDarkTheme) Color(0xFF132240) else Color.White,
        shadowElevation = if (isDarkTheme) 0.dp else 3.dp,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.clip(shape)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(tileBrush)
        ) {
            // Her modül kartını görsel olarak ayıran renkli üst şerit
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(accentColor.copy(alpha = if (isDarkTheme) 0.90f else 0.85f))
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 11.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = accentColor.copy(alpha = if (isDarkTheme) 0.28f else 0.14f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                        modifier = Modifier.size(30.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = icon, fontSize = 15.sp)
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = accentColor.copy(alpha = if (isDarkTheme) 0.28f else 0.14f)
                    ) {
                        Text(
                            text = "Detay →",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) Color.White else accentColor,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(5.dp))

                // 1. Büyük ve dikkat çekici başlık
                Text(
                    text = title,
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.Black,
                    color = if (isDarkTheme) Color.White else BirizNavyPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(1.dp))

                // 2. Tek temiz alt satır
                Text(
                    text = subtitle,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDarkTheme) BirizDarkTextSecondary else Color(0xFF475569),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// =========================================================================
// DETAY 1: YILDIZLAR & GELİŞİM (KVKK SIRALAMA İLE)
// =========================================================================
@Composable
private fun ParentStarsDetailView(
    student: Student,
    stars: List<StarRewardRecord>,
    allClassStars: List<StarRewardRecord>,
    allStudents: List<Student>,
    classRoom: ClassRoom?,
    linkedStudentIds: Set<String>,
    isDarkTheme: Boolean
) {
    val primaryText = if (isDarkTheme) BirizDarkTextPrimary else BirizTextPrimary
    val secondaryText = if (isDarkTheme) BirizDarkTextSecondary else BirizTextSecondary
    var selectedSubTab by remember { mutableIntStateOf(0) } // 0 = Yıldız Geçmişi, 1 = Sınıf Sıralaması

    // Sınıf sıralamasında yalnızca İLK 10 öğrenci gösterilir (Kendi çocuğu ilk 10'daysa ismiyle, diğerleri 'Öğrenci' olarak maskelenir)
    val rankedStudents = remember(allStudents, allClassStars, linkedStudentIds, student.id) {
        ParentPrivacyHelper.buildMaskedClassStarRanking(
            allStudents = allStudents,
            allClassStars = allClassStars,
            linkedStudentIds = linkedStudentIds,
            activeStudentId = student.id,
            maxLimit = 10
        )
    }
    val sortedStarHistory = remember(stars) {
        stars.sortedByDescending { it.timestamp }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Üst Özet Kartı & İki Sekmeli Seçici
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = BirizAmber.copy(alpha = 0.12f),
                border = BorderStroke(1.5.dp, BirizAmber),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "⭐ Toplam Yıldız",
                            fontSize = 12.5.sp,
                            color = BirizAmber,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${stars.sumOf { it.starCount }} Yıldız",
                            fontSize = 25.sp,
                            fontWeight = FontWeight.Black,
                            color = primaryText
                        )
                    }
                    Text(text = "🌟", fontSize = 36.sp)
                }
            }

            // İki Sekmeli Geçiş Çubuğu: 1. Yıldız Geçmişi | 2. Sınıf Sıralaması (İlk 10)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isDarkTheme) Color(0x301E293B) else Color(0xFFF1F5F9),
                border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val tabs = listOf(
                        "📜 Yıldız Geçmişi (${sortedStarHistory.size})" to "tab_star_history",
                        "🏆 İlk 10 Sıralaması" to "tab_class_ranking"
                    )
                    tabs.forEachIndexed { index, (label, tag) ->
                        val isSelected = selectedSubTab == index
                        Surface(
                            onClick = { selectedSubTab = index },
                            shape = RoundedCornerShape(10.dp),
                            color = when {
                                isSelected -> if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                                else -> Color.Transparent
                            },
                            shadowElevation = if (isSelected) 2.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag(tag)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = when {
                                        isSelected -> if (isDarkTheme) BirizNavyDark else Color.White
                                        else -> secondaryText
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }

        // Seçili Sekme İçeriği
        if (selectedSubTab == 0) {
            // SEKME 1: YILDIZ KAZANIM GEÇMİŞİ & NOTLAR
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (sortedStarHistory.isEmpty()) {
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
                    items(sortedStarHistory, key = { it.id }) { rec ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isDarkTheme) BirizDarkCardGlass else Color.White,
                            border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rec.note.ifBlank { rec.categoryName },
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = primaryText
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    val dateStr = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(rec.timestamp))
                                    Text(
                                        text = "$dateStr • ${rec.categoryName}",
                                        fontSize = 12.sp,
                                        color = secondaryText
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = BirizAmber.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = "+${rec.starCount} ⭐",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Black,
                                        color = BirizAmber,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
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
    val dayLessons = remember(scheduleLessons, selectedDay) {
        scheduleLessons.filter {
            it.dayOfWeek == selectedDay ||
                    (selectedDay in listOf("ÇAR", "CAR") && it.dayOfWeek in listOf("ÇAR", "CAR"))
        }.sortedBy { it.lessonIndex }
    }
    val timeline = remember(scheduleConfig, dayLessons) {
        ScheduleHelper.calculateTimeline(scheduleConfig, dayLessons)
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
            Text(
                text = "📅 Haftalık Ders Programı & Zil Saatleri",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = primaryText
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Sınıf öğretmeninin oluşturduğu güncel haftalık ders dağılımı ve ders saatleri",
                fontSize = 12.sp,
                color = secondaryText
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Gün Seçici Sekmeleri — tüm günler kaydırmadan ekrana sığar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isDarkTheme) Color(0x350A162B) else Color(0xFFF1F5F9))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                dayItems.forEach { (code, shortName, fullName) ->
                    val isSel = selectedDay == code
                    Surface(
                        onClick = { selectedDay = code },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSel) BirizNavyPrimary else Color.Transparent,
                        shadowElevation = if (isSel) 2.dp else 0.dp,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 44.dp)
                            .testTag("parent_schedule_day_$code")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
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
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "📌 $selectedFullDayName Ders Programı",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
            )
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
            items(dayLessons) { lesson ->
                val slot = timeline.filterIsInstance<ScheduleTimelineItem.LessonSlot>()
                    .firstOrNull { it.lessonIndex == lesson.lessonIndex }
                val timeRange = if (slot != null) "${slot.startTime} - ${slot.endTime}" else "${lesson.lessonIndex}. Ders"
                val isLiveActive = isViewingToday &&
                    liveStatus.isLive &&
                    liveStatus.activeLessonIndex != null &&
                    liveStatus.activeLessonIndex == lesson.lessonIndex
                val remainingMinutes = if (isLiveActive) (liveStatus.remainingMinutes ?: 0) else 0

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isLiveActive) {
                        if (isDarkTheme) Color(0x2810B981) else Color(0xFFF0FDF4)
                    } else {
                        if (isDarkTheme) BirizDarkCardGlass else Color.White
                    },
                    border = if (isLiveActive) {
                        BorderStroke(2.2.dp, Color(0xFF22C55E))
                    } else {
                        BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder)
                    },
                    shadowElevation = if (isLiveActive) 4.dp else 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("parent_lesson_card_${lesson.lessonIndex}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isLiveActive) {
                                    Color(0xFF16A34A)
                                } else {
                                    BirizTurquoise.copy(alpha = 0.2f)
                                },
                                modifier = Modifier.size(38.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "${lesson.lessonIndex}",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 15.sp,
                                        color = if (isLiveActive) {
                                            Color.White
                                        } else if (isDarkTheme) {
                                            BirizTurquoise
                                        } else {
                                            BirizNavyPrimary
                                        }
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = lesson.subjectName,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = primaryText
                                )
                                Text(
                                    text = lesson.teacherName.ifBlank { "Sınıf Öğretmeni" },
                                    fontSize = 12.5.sp,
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
                                            text = "🟢 ŞU AN İŞLENİYOR • Bitişe $remainingMinutes dk",
                                            fontSize = 10.5.sp,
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
                            shape = RoundedCornerShape(8.dp),
                            color = if (isLiveActive) {
                                if (isDarkTheme) Color(0x4016A34A) else Color(0xFFDCFCE7)
                            } else {
                                if (isDarkTheme) Color(0x30334E68) else Color(0xFFF1F5F9)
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
        // Üst Bilgi Kartı: Çocuğun Yeri & Öğretmenin Sıra Düzeni Özeti
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF10B981).copy(alpha = 0.14f),
            border = BorderStroke(1.2.dp, Color(0xFF10B981)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "🪑 Çocuğunuzun Sınıftaki Yeri",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF059669)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = childSeatPositionText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = primaryText
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Sınıf Düzeni: $effectiveGroupCount Grup • $deskTypeLabel",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = secondaryText
                    )
                }
                Text(text = "🎯", fontSize = 32.sp)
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
    onClearChatHistoryForMe: () -> Unit = {}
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
                        Surface(
                            shape = CircleShape,
                            color = BirizNavyPrimary,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("👨‍🏫", fontSize = 20.sp)
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = classRoom?.teacherName?.ifBlank { "Sınıf Öğretmeni" } ?: "Sınıf Öğretmeni",
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isDarkTheme) Color.White else BirizNavyPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${classRoom?.gradeLevel ?: 4}/${classRoom?.section ?: "D"} • ${student.studentNumber} ${student.fullName}",
                                fontSize = 11.sp,
                                color = secondaryText,
                                maxLines = 2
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
                            Color(0xFF10B981)
                        } else if (isDarkTheme) {
                            Color(0xFF94A3B8)
                        } else {
                            Color(0xFF64748B)
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isTeacherConnected) {
                                Color(0xFF10B981).copy(alpha = 0.14f)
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
                                },
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Sohbette Ara",
                                    tint = primaryText,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Box {
                                IconButton(
                                    onClick = { showOverflowMenu = true },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("btn_parent_chat_menu")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "Sohbet Seçenekleri",
                                        tint = primaryText,
                                        modifier = Modifier.size(20.dp)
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

                    // İletişim Alt Sekmeleri: Birebir Sohbet | Duyurular & Anketler
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = { onSelectChatSubTab(true) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isChatSubTabActive) BirizTurquoise else if (isDarkTheme) Color(0x251E293B) else Color(0xFFF1F5F9),
                            border = BorderStroke(
                                1.dp,
                                if (isChatSubTabActive) BirizTurquoise else if (isDarkTheme) BirizDarkCardBorder else BirizBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                                .testTag("parent_tab_chat")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "💬 Birebir Sohbet",
                                    fontSize = 12.5.sp,
                                    fontWeight = if (isChatSubTabActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (isChatSubTabActive) BirizNavyDark else primaryText
                                )
                                if (unreadFromTeacherCount > 0) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(shape = CircleShape, color = BirizAmber) {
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

                        Surface(
                            onClick = { onSelectChatSubTab(false) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (!isChatSubTabActive) BirizNavyPrimary else if (isDarkTheme) Color(0x251E293B) else Color(0xFFF1F5F9),
                            border = BorderStroke(
                                1.dp,
                                if (!isChatSubTabActive) BirizNavyPrimary else if (isDarkTheme) BirizDarkCardBorder else BirizBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                                .testTag("parent_tab_announcements")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "📢 Duyurular (${announcements.size})",
                                    fontSize = 12.5.sp,
                                    fontWeight = if (!isChatSubTabActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (!isChatSubTabActive) Color.White else primaryText
                                )
                                if (unreadAnnouncementsCount > 0) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(shape = CircleShape, color = BirizAmber) {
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

                    Spacer(modifier = Modifier.height(8.dp))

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
                    .background(if (isDarkTheme) Color(0xFF091427) else Color(0xFFEFEAE2))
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
                                shape = RoundedCornerShape(8.dp),
                                color = if (isDarkTheme) Color(0x401E293B) else Color(0x90FFFBEB)
                            ) {
                                Text(
                                    text = "🔒 Bu sohbet yalnızca sizin (${currentUser.email.ifBlank { "Doğrulanmış Veli" }}) ve sınıf öğretmeniniz arasındadır. Yanıtlamak için sağa kaydırın; tepki ve bilgi için basılı tutun.",
                                    fontSize = 10.sp,
                                    color = if (isDarkTheme) BirizDarkTextMuted else Color(0xFF92400E),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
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
                AlertDialog(
                    onDismissRequest = { showDeleteChoiceDialog = false },
                    title = {
                        Text(
                            text = if (selectedMessages.size == 1) "Mesajı Sil" else "${selectedMessages.size} Mesajı Sil",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (allSelectedAreMine) {
                                    "Mesajları yalnızca kendi sohbetinizden silebilirsiniz (öğretmeninizdeki mesaj kalır) veya her iki taraftan da kaldırabilirsiniz."
                                } else {
                                    "Seçilen mesajlar yalnızca sizin sohbet geçmişinizden silinecek. Öğretmeninizin sohbet geçmişi silinmez."
                                },
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    val ids = selectedMessageIds
                                    showDeleteChoiceDialog = false
                                    selectedMessageIds = emptySet()
                                    isSelectionMode = false
                                    onDeleteMessagesForMe(ids)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BirizNavyPrimary),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Benden Sil (Karşı Taraf Etkilenmez)", fontWeight = FontWeight.Bold, color = Color.White)
                            }
                            if (allSelectedAreMine) {
                                Button(
                                    onClick = {
                                        val ids = selectedMessageIds
                                        showDeleteChoiceDialog = false
                                        selectedMessageIds = emptySet()
                                        isSelectionMode = false
                                        onDeleteMessagesForEveryone(ids)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Herkesten Sil", fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = {
                        TextButton(onClick = { showDeleteChoiceDialog = false }) { Text("İptal") }
                    }
                )
            }

            if (showClearHistoryDialog) {
                AlertDialog(
                    onDismissRequest = { showClearHistoryDialog = false },
                    title = { Text("Sohbet Geçmişini Temizle", fontWeight = FontWeight.Bold) },
                    text = {
                        Text(
                            text = "Bu sohbetteki tüm mesaj geçmişi yalnızca sizin veli hesabınızdan temizlenecektir. Öğretmeninizin sohbet geçmişi silinmez ve yeni gelecek mesajlar görünmeye devam eder.",
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                showClearHistoryDialog = false
                                selectedMessageIds = emptySet()
                                isSelectionMode = false
                                onClearChatHistoryForMe()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Benden Temizle", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showClearHistoryDialog = false }) { Text("Vazgeç") }
                    }
                )
            }
        } else {
            // --- 2. SINIF DUYURULARI & VELİ ANKETLERİ (Kompakt Satır Listesi + Detay Görünümü) ---
            val voterAccountKeys = remember(currentUser.email) {
                AnnouncementIdentityHelper.buildVoterAccountKeys(
                    userEmail = currentUser.email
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
        shape = RoundedCornerShape(10.dp),
        color = if (isDarkTheme) Color(0x351E293B) else Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, if (isDarkTheme) BirizDarkCardBorder else BirizBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "🔍 Yazı Boyutu",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onDecrease,
                    enabled = fontOffset > -2,
                    shape = RoundedCornerShape(8.dp),
                    color = if (fontOffset > -2) {
                        if (isDarkTheme) Color(0x551E293B) else Color.White
                    } else {
                        if (isDarkTheme) Color(0x201E293B) else Color(0xFFE2E8F0)
                    },
                    border = BorderStroke(
                        0.8.dp,
                        if (fontOffset > -2) (if (isDarkTheme) BirizDarkCardBorder else BirizBorder) else Color.Transparent
                    ),
                    modifier = Modifier
                        .size(width = 38.dp, height = 32.dp)
                        .testTag("btn_parent_font_decrease")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "A⁻",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (fontOffset > -2) (if (isDarkTheme) Color.White else BirizNavyPrimary) else Color.Gray
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isDarkTheme) Color(0x400284C7) else Color(0xFFE0F2FE),
                    border = BorderStroke(0.8.dp, if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF7DD3FC)),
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
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) Color(0xFF38BDF8) else Color(0xFF0369A1),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    onClick = onIncrease,
                    enabled = fontOffset < 6,
                    shape = RoundedCornerShape(8.dp),
                    color = if (fontOffset < 6) {
                        if (isDarkTheme) Color(0x551E293B) else Color.White
                    } else {
                        if (isDarkTheme) Color(0x201E293B) else Color(0xFFE2E8F0)
                    },
                    border = BorderStroke(
                        0.8.dp,
                        if (fontOffset < 6) (if (isDarkTheme) BirizDarkCardBorder else BirizBorder) else Color.Transparent
                    ),
                    modifier = Modifier
                        .size(width = 38.dp, height = 32.dp)
                        .testTag("btn_parent_font_increase")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "A⁺",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Black,
                            color = if (fontOffset < 6) (if (isDarkTheme) Color.White else BirizNavyPrimary) else Color.Gray
                        )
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
        // Üst Bilgi Kartı
        item {
            BentoCard(
                isDark = isDarkTheme,
                glowColor = BirizAmber,
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BirizAmber.copy(alpha = 0.16f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Campaign,
                                contentDescription = null,
                                tint = BirizAmber,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(11.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "📢 Sınıf Duyuruları & Anketler",
                            fontSize = (14.5 + (fontOffset / 2)).sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                        )
                        Text(
                            text = "İçeriği okumak ve anketlere oy vermek için duyuru satırına dokunun.",
                            fontSize = (11.5 + (fontOffset / 2)).sp,
                            color = secondaryText,
                            lineHeight = (15 + (fontOffset / 2)).sp
                        )
                    }
                }
            }
        }

        // Filtre Çipleri
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                filters.forEach { filter ->
                    val isSelected = selectedFilter == filter
                    Surface(
                        onClick = { selectedFilter = filter },
                        shape = RoundedCornerShape(10.dp),
                        color = when {
                            isSelected -> if (isDarkTheme) BirizTurquoise else BirizNavyPrimary
                            else -> if (isDarkTheme) Color(0x351E293B) else Color(0xFFF1F5F9)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) (if (isDarkTheme) BirizTurquoise else BirizNavyPrimary) else BirizBorder
                        ),
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = filter,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = when {
                                    isSelected -> if (isDarkTheme) BirizNavyDark else Color.White
                                    else -> if (isDarkTheme) Color.White else BirizNavyPrimary
                                }
                            )
                        }
                    }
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
                    AnnouncementIdentityHelper.hasVotedInPoll(it, voterAliases, voterAccountKeys)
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
        !isRead -> BirizAmber
        hasPoll -> Color(0xFF10B981)
        isAll -> BirizTurquoise
        else -> BirizAmber
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(15.dp),
        color = if (!isRead) {
            if (isDarkTheme) Color(0x38251C12) else Color(0xFFFFFBEB)
        } else {
            if (isDarkTheme) Color(0x30101F36) else Color.White
        },
        border = BorderStroke(
            if (!isRead) 1.4.dp else 1.dp,
            if (!isRead) BirizAmber.copy(alpha = 0.7f)
            else if (isDarkTheme) BirizDarkCardBorder
            else accentColor.copy(alpha = 0.35f)
        ),
        shadowElevation = if (!isRead) 2.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("parent_announcement_row_${announcement.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Sol Tür İkonu
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accentColor.copy(alpha = if (isDarkTheme) 0.22f else 0.14f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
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
        // Üst Geri Dönüş Başlığı
        Surface(
            color = if (isDarkTheme) Color(0xFF0C1829) else Color.White,
            shadowElevation = 2.dp,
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
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("btn_parent_back_announcement_list")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Duyurulara Dön",
                            tint = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                        )
                    }
                    Column {
                        Text(
                            text = "Duyuru Detayı",
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isDarkTheme) BirizDarkTextPrimary else BirizNavyPrimary
                        )
                        Text(
                            text = "Tüm duyurulara dönmek için geri tuşuna dokunun",
                            fontSize = 10.sp,
                            color = if (isDarkTheme) BirizDarkTextMuted else BirizTextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isDarkTheme) Color(0x3510B981) else Color(0xFFDCFCE7),
                    border = BorderStroke(0.8.dp, Color(0xFF10B981).copy(alpha = 0.6f)),
                    modifier = Modifier.padding(end = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DoneAll,
                            contentDescription = null,
                            tint = Color(0xFF059669),
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (readTimestamp != null) "Okundu" else "Okunuyor",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF059669)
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
            BentoCard(
                isDark = isDarkTheme,
                glowColor = if (isAll) BirizTurquoise else BirizAmber,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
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
                        val hasVotedInPoll = AnnouncementIdentityHelper.hasVotedInPoll(poll, voterAliases, voterAccountKeys)
                        var voteSubmittedLocally by remember(announcement.id, poll.id) { mutableStateOf(false) }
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
                                            text = if (isPollLocked) "🔒 Oyunuz Kaydedildi" else "Tek Oy Hakkı",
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
                                        text = "Tercihinizi seçin (oy verdikten sonra cevap değiştirilemez):",
                                        fontSize = (11.5 + (fontOffset / 2)).sp,
                                        color = secondaryText,
                                        modifier = Modifier.padding(top = 3.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                poll.options.forEach { opt ->
                                    val isVotedByMe = AnnouncementIdentityHelper.isOptionVotedByParent(opt, voterAliases, voterAccountKeys)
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
                                                .padding(vertical = 4.dp)
                                        ) {
                                            optionContent()
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = if (isPollLocked) {
                                        "🔒 Ankete oy kullandınız (Toplam ${poll.totalVotes} oy). Verilen oy değiştirilemez."
                                    } else {
                                        "Toplam ${poll.totalVotes} oy kullanıldı."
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
