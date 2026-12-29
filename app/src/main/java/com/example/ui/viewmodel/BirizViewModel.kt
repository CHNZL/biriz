package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.update
import com.example.util.SchedulePersistenceHelper
import com.example.data.model.BranchStatus
import com.example.data.model.City
import com.example.data.model.ClassRoom
import com.example.data.model.GroupColorTheme
import com.example.data.model.GroupDistributionConfig
import com.example.data.model.GroupMakerState
import com.example.data.model.GroupTeam
import com.example.data.model.ScheduleConfig
import com.example.data.model.ScheduleLesson
import com.example.data.model.School
import com.example.data.model.ArchivedSeatingPlan
import com.example.data.model.SeatingConfig
import com.example.data.model.SeatingPlacementMode
import com.example.data.model.SeatingPlanState
import com.example.data.model.UserRole
import com.example.data.repository.ClassRegistryRepository
import com.example.util.GroupMakerHelper
import com.example.util.GroupMakerPersistenceHelper
import com.example.util.ScheduleHelper
import com.example.util.SeatingPlanHelper
import com.example.util.SeatingPlanPersistenceHelper
import com.example.util.TurkishTextHelper
import com.example.data.model.Announcement
import com.example.data.model.AnnouncementPoll
import com.example.data.model.AnnouncementTargetType
import com.example.data.model.BirizNotification
import com.example.data.model.Book
import com.example.data.model.ChatMessage
import com.example.data.model.LibraryBookRequest
import com.example.data.model.LibraryRequestStatus
import com.example.data.model.MessageStatus
import com.example.data.model.NotificationType
import com.example.data.model.PRESENCE_BACKGROUND_OFFLINE_DEBOUNCE_MS
import com.example.data.model.PRESENCE_ONLINE_WRITE_COOLDOWN_MS
import com.example.data.model.ReadingRecord
import com.example.data.model.StarRewardRecord
import com.example.data.model.Student
import com.example.data.model.Tournament
import com.example.data.model.TournamentMatch
import com.example.data.model.TournamentStatus
import com.example.data.repository.StarRewardPersistenceHelper
import com.example.BuildConfig
import com.example.util.ActivityNotificationHelper
import com.example.util.AnnouncementIdentityHelper
import com.example.util.AuthSessionRoutingHelper
import com.example.util.ChatFeatureHelper
import com.example.util.ChatNotificationHelper
import com.example.util.ChatVisibilityHelper
import com.example.util.CommunicationPersistenceHelper
import com.example.util.AppUpdateDownloadController
import com.example.util.AppUpdateManager
import com.example.util.AppUpdateNotificationHelper
import com.example.util.BackgroundNotificationSyncHelper
import com.example.util.BackgroundUpdateState
import com.example.util.ClassroomPresenceSnapshot
import com.example.util.ParentNotificationDeferralConfig
import com.example.util.DeferredSystemNotification
import com.example.util.FirestoreListenerHub
import com.example.util.LibraryPersistenceHelper
import com.example.util.LibraryRequestPersistenceHelper
import com.example.util.NotificationCategory
import com.example.util.NotificationLifecycleHelper
import com.example.util.NotificationPreferencesHelper
import com.example.util.NotificationReadSyncState
import com.example.util.PresenceSocketManager
import com.example.util.QuietHoursConfig
import com.example.util.SmartBoardHelper
import com.example.util.SmartBoardScreenCastService
import com.example.util.SystemActivityNotificationHelper
import com.example.util.TournamentPersistenceHelper
import com.example.util.UpdateInfo
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.messaging.FirebaseMessaging
import java.util.UUID
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

enum class ScreenState {
    GOOGLE_SIGN_IN,
    ROLE_AND_KVKK,
    TEACHER_SETUP,
    SETUP_SUCCESS,
    TEACHER_DASHBOARD,
    PARENT_PORTAL
}

enum class DashboardSubPage(val title: String, val category: String) {
    // 1. SINIF YÖNETİMİ
    ANA_SAYFA("Ana Sayfa", "SINIF YÖNETİMİ"),
    SINIF_LISTESI("Sınıf Listesi", "SINIF YÖNETİMİ"),
    DERS_PROGRAMI("Ders Programı", "SINIF YÖNETİMİ"),
    OTURMA_PLANI("Oturma Planı", "SINIF YÖNETİMİ"),

    // 2. DERS YÖNETİMİ
    GRUP_OLUSTURMA("Grup Oluşturma", "DERS YÖNETİMİ"),
    SANSLI_OGRENCI("Şanslı Öğrenci", "DERS YÖNETİMİ"),
    YILDIZLAR_SINIFI("Yıldızlar Sınıfı", "DERS YÖNETİMİ"),
    GUNUN_SORULARI("Günün Soruları", "DERS YÖNETİMİ"),
    SURPRIZ_HEDIYE("Sürpriz Hediye", "DERS YÖNETİMİ"),
    ZAMANLAYICI("Zamanlayıcı", "DERS YÖNETİMİ"),

    // 3. İLETİŞİM (DUYURULAR & BİREYSEL MESAJLAR)
    ILETISIM_DUYURULAR("Duyurular", "İLETİŞİM"),
    ILETISIM_MESAJLAR("Mesajlar", "İLETİŞİM"),

    // 4. KİTAPLIK YÖNETİMİ
    KITAPLIK_LISTE("Kitaplık Listesi", "KİTAPLIK YÖNETİMİ"),
    KITAPLIK_GUNCEL_DURUM("Güncel Okuma Durumları", "KİTAPLIK YÖNETİMİ"),
    KITAPLIK_KAYITLAR("Ödünç & İade Geçmişi", "KİTAPLIK YÖNETİMİ"),
    KITAPLIK_DEGERLENDIRME("Okuma İstatistikleri", "KİTAPLIK YÖNETİMİ"),
    KITAPLIK_ISTEKLER("Veli Kitap İstekleri", "KİTAPLIK YÖNETİMİ"),

    // 5. TURNUVA YÖNETİMİ
    TURNUVA_DEVAM_EDENLER("Devam Edenler", "TURNUVA YÖNETİMİ"),
    TURNUVA_TAMAMLANANLAR("Tamamlananlar", "TURNUVA YÖNETİMİ"),

    // 6. ASİSTAN (OPTİK SINAV, RESMİ EVRAK & ÖĞRETMEN ARAÇLARI)
    ASISTAN_OPTIK("Optik Sınav", "ASİSTAN"),
    OGRETMEN_ODASI_ZUMRE("Zümre Toplantısı", "ASİSTAN"),
    OGRETMEN_ODASI_VELI("Veli Toplantısı", "ASİSTAN"),
    OGRETMEN_ODASI_KULUP("Sosyal Kulüp", "ASİSTAN"),
    OGRETMEN_ODASI_GEZI("Okul Gezisi", "ASİSTAN"),
    OGRETMEN_ODASI_DILEKCE("Dilekçe & Formlar", "ASİSTAN"),

    // 7. PROFİL VE HESAP AYARLARI
    PROFIL_AYARLARI("Profil ve Hesap Ayarları", "HESAP")
}

data class AuthenticatedUser(
    val fullName: String = "Öğretmen",
    val email: String = "",
    val provider: String = "Google Hesabı",
    val avatarInitials: String = "Ö",
    val photoUrl: String? = null
)

data class BirizUiState(
    val currentScreen: ScreenState = ScreenState.GOOGLE_SIGN_IN,
    val currentRole: UserRole = UserRole.MEMBER,
    val isKvkkAccepted: Boolean = false,
    val isKvkkDialogVisible: Boolean = false,
    val currentUser: AuthenticatedUser = AuthenticatedUser(),
    val isTestMode: Boolean = false,
    val isDarkTheme: Boolean = false,

    // Öğretmen Hiyerarşik Form Alanları (Varsayılan yok, tamamen temiz başlar)
    val selectedCity: City? = null,
    val selectedDistrict: String? = null,
    val rawSchoolInput: String = "",
    val uppercaseSchoolName: String = "",
    val selectedSchool: School? = null,
    val selectedGradeLevel: Int? = null,
    val selectedSection: String? = null,

    // Çakışma Durumu
    val conflictError: String? = null,
    val occupiedClassRoom: ClassRoom? = null,

    // Başarılı Kurulum Sonucu
    val activeClassRoom: ClassRoom? = null,

    // Veli Portalı Durumu
    val linkedParentStudentIds: List<String> = emptyList(),
    val activeParentStudentId: String? = null,

    // Öğretmen Paneli Alt Sayfa & Öğrenci Durumu
    val currentSubPage: DashboardSubPage = DashboardSubPage.ANA_SAYFA,
    val isAddStudentDialogOpen: Boolean = false,
    val isDeleting: Boolean = false,
    val deletingStatusMessage: String = "Hesap ve veriler kalıcı olarak siliniyor...",
    val isAuthResolving: Boolean = try { Firebase.auth.currentUser != null } catch (_: Throwable) { false },

    // Esnek Ders Programı Durumu
    val scheduleConfig: ScheduleConfig = ScheduleConfig(),
    val scheduleLessons: List<ScheduleLesson> = ScheduleHelper.generateDefaultWeeklySchedule(),
    val isScheduleSettingsStepActive: Boolean = false,
    val activeScheduleDay: String = ScheduleHelper.getDefaultScheduleDayKey(),

    // Akıllı Sınıf Oturma Planı Durumu
    val seatingPlanState: SeatingPlanState = SeatingPlanState(),
    val isSeatingConfigOpen: Boolean = false,

    // Akıllı Grup Oluşturucu Durumu
    val groupMakerState: GroupMakerState = GroupMakerState(),

    // İletişim, Duyurular ve Mesajlaşma Durumu
    val announcements: List<Announcement> = emptyList(),
    val isLoadingOlderAnnouncements: Boolean = false,
    val hasMoreOlderAnnouncements: Boolean = false,
    val chatMessages: List<ChatMessage> = emptyList(),
    val isLoadingOlderChatMessages: Boolean = false,
    val hasMoreOlderChatMessages: Boolean = false,
    val notifications: List<BirizNotification> = emptyList(),
    val activeChatStudentId: String? = null,
    val isNotificationCenterOpen: Boolean = false,
    val requestedParentTabName: String? = null,
    val requestedParentCommIsChat: Boolean? = null,
    val notificationPreferences: Map<String, Boolean> = NotificationPreferencesHelper.defaultPreferences(),
    val quietHoursConfig: QuietHoursConfig = QuietHoursConfig(),
    val teacherParentDeferralConfig: ParentNotificationDeferralConfig = ParentNotificationDeferralConfig(),
    val deferredQuietCount: Int = 0,

    // Uygulama Güncelleme Durumu (Arka planda & gezinirken otomatik tespit)
    val availableUpdateInfo: UpdateInfo? = null,
    val isGlobalUpdateDialogOpen: Boolean = false,
    val isAutoDownloadOnOpen: Boolean = false,
    val isUpdateBannerDismissed: Boolean = false,

    // Akıllı Tahta Kumandası & Canlı Yansıtma Durumu
    val connectedBoardSessionCode: String? = null,
    val isLiveBoardMirrorActive: Boolean = true,
    val isSmartBoardDialogOpen: Boolean = false,
    val isConnectingBoard: Boolean = false,
    val smartBoardMessage: String? = null,
    val activeBoardCastTitle: String? = null,
    val activeBoardCastType: String? = null,
    val isBroadcastingToBoard: Boolean = false,
    val boardCastProgress: Float = 0f,
    val isScreenMirrorPaused: Boolean = false,
    val screenMirrorPauseReason: String? = null,
    val screenMirrorPackageName: String? = null,
    val smartBoardDailyNote: String = "",
    val smartBoardDailyNoteLabel: String = SmartBoardHelper.DEFAULT_DAILY_NOTE_LABEL,
    val activeSmartBoardPoll: SmartBoardHelper.SmartBoardPollState? = null,
    val smartBoardPollVotedCount: Int = 0,
    val smartBoardPollTotalCount: Int = 0,

    // UI Bildirimleri
    val pendingLibraryRequestsCount: Int = 0,
    val snackbarMessage: String? = null
)

class BirizViewModel(
    private val repository: ClassRegistryRepository,
    private val appContext: Context? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(BirizUiState())
    val uiState: StateFlow<BirizUiState> = _uiState.asStateFlow()

    val cities: List<City> = repository.cities
    val students: StateFlow<List<com.example.data.model.Student>> = combine(
        repository.students,
        PresenceSocketManager.snapshot,
        _uiState
    ) { list, wsSnap, state ->
        mergePresenceIntoStudents(list, wsSnap, state.activeClassRoom?.id)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = repository.students.value
    )

    private var updateCheckJob: Job? = null
    private var scheduleListenerRegistration: ListenerRegistration? = null
    private var observedScheduleClassId: String? = null
    private var communicationAnnouncementsListener: ListenerRegistration? = null
    private var announcementReceiptsListener: ListenerRegistration? = null
    private var communicationMessagesListener: ListenerRegistration? = null
    private var observedChatListenerScopeKey: String? = null
    private var communicationClearStateListener: ListenerRegistration? = null
    private var notificationReadStateListener: ListenerRegistration? = null
    private var notificationReadStateGateJob: Job? = null
    private var starsNotificationListener: ListenerRegistration? = null
    private var observedStarsListenerScopeKey: String? = null
    private var libraryBooksNotificationListener: ListenerRegistration? = null
    private var libraryRecordsNotificationListener: ListenerRegistration? = null
    private var libraryRequestsNotificationListener: ListenerRegistration? = null
    private var libraryRequestsLocalListener: ListenerRegistration? = null
    private var tournamentsNotificationListener: ListenerRegistration? = null
    private val tournamentMatchListeners = mutableMapOf<String, ListenerRegistration>()
    private var seatingPlanListenerRegistration: ListenerRegistration? = null
    private var observedSeatingClassId: String? = null
    private var groupMakerListenerRegistration: ListenerRegistration? = null
    private var observedGroupMakerClassId: String? = null
    private var parentPresenceJob: Job? = null
    private var teacherPresenceJob: Job? = null
    private var backgroundListenerPauseJob: Job? = null
    private var backgroundPresenceOfflineJob: Job? = null
    private var listenersHibernatedInBackground: Boolean = false
    private var lastForegroundPresenceMs: Long = 0L
    private var lastBackgroundPresenceMs: Long = 0L
    private var lastTeacherPresenceWriteKey: String? = null
    private var lastTeacherPresenceWriteMs: Long = 0L
    private var lastParentPresenceWriteKey: String? = null
    private var lastParentPresenceWriteMs: Long = 0L
    private var refreshUserJob: Job? = null
    private var activeResolvingUid: String? = null
    private var lastResolvedUid: String? = null
    private val knownMessageIds = mutableSetOf<String>()
    private val processedNotifMessageIds = mutableSetOf<String>()
    private var loadedNotifiedClassId: String? = null
    private var observedNotificationClassId: String? = null
    private var rawChatMessages: List<ChatMessage> = emptyList()
    private var chatClearTimestamps: Map<String, Long> = emptyMap()
    private var loadedClearStateKey: String? = null

    private var latestAnnouncements: List<Announcement> = emptyList()
    private var latestAnnouncementReceipts: Map<String, Map<String, Long>> = emptyMap()
    private var latestStars: List<StarRewardRecord> = emptyList()
    private var latestBooks: List<Book> = emptyList()
    private var latestReadingRecords: List<ReadingRecord> = emptyList()
    private var latestLibraryRequests: List<LibraryBookRequest> = emptyList()
    private var latestTournaments: List<Tournament> = emptyList()
    private val latestMatchesByTournament = mutableMapOf<String, List<TournamentMatch>>()
    private var latestScheduleUpdatedAtMs: Long = 0L
    private var latestSeatingUpdatedAtMs: Long = 0L
    private var latestGroupsUpdatedAtMs: Long = 0L

    private var hasCloudAnnouncements: Boolean = false
    private var hasCloudStars: Boolean = false
    private var hasCloudBooks: Boolean = false
    private var hasCloudReadingRecords: Boolean = false
    private var hasCloudLibraryRequests: Boolean = false
    private var hasCloudTournaments: Boolean = false
    private var hasCloudSchedule: Boolean = false
    private var hasCloudSeating: Boolean = false
    private var hasCloudGroups: Boolean = false
    private var hasCloudStudents: Boolean = false
    private var hasCloudNotificationReadState: Boolean = false
    private var hasBootstrappedCloudReadState: Boolean = false
    private val loadedCloudMatchTournamentIds = mutableSetOf<String>()

    private var previousActivitySnapshot: ActivityNotificationHelper.ActivitySnapshot? = null
    private var previousTeacherStudentsSnapshot: List<Student>? = null
    private var previousTeacherAnnouncements: List<Announcement>? = null
    private var previousTeacherLibraryRequests: List<LibraryBookRequest>? = null
    private var previousChatReactions: Map<String, Map<String, String>>? = null
    private var previousChatReactionsScopeKey: String? = null
    private var seenActivityEventKeys: Set<String> = emptySet()
    private var activityBaselineTimestampMs: Long = 0L
    private var loadedActivityStateKey: String? = null
    private var loadedReadStateKey: String? = null
    private var notificationReadSyncState: NotificationReadSyncState = NotificationReadSyncState()
    private data class PendingPollVote(
        val announcementId: String,
        val studentId: String,
        val student: Student?,
        val optionId: String,
        val voterLabel: String,
        val voterAliases: Set<String>,
        val voterAccountKeys: Set<String>
    )
    private val pendingPollVotes = java.util.concurrent.ConcurrentHashMap<String, PendingPollVote>()
    private fun pollPendingKey(announcementId: String, studentId: String): String =
        if (studentId.isNotBlank()) "${announcementId}_${studentId.trim()}" else announcementId
    @Volatile
    private var isAppInForeground: Boolean = true
    @Volatile
    private var lastForegroundHandledAtMs: Long = 0L
    @Volatile
    private var isParentCommunicationTabActive: Boolean = false
    @Volatile
    private var isParentChatSubTabActive: Boolean = true
    @Volatile
    private var lastRecordedParentAppVersionKey: String = ""
    private var scheduledMessagesDueJob: kotlinx.coroutines.Job? = null

    private fun currentViewerKey(state: BirizUiState = _uiState.value): String {
        return when (state.currentRole) {
            UserRole.TEACHER -> "teacher"
            UserRole.PARENT -> ChatVisibilityHelper.viewerDocumentKey(
                viewerIsTeacher = false,
                userEmail = state.currentUser.email
            )
            else -> "member"
        }
    }

    private fun reloadNotificationPreferences(state: BirizUiState = _uiState.value) {
        val ctx = appContext ?: return
        val viewerKey = currentViewerKey(state)
        val loaded = NotificationPreferencesHelper.loadPreferences(ctx, viewerKey)
        val quietCfg = NotificationPreferencesHelper.loadQuietHours(ctx, viewerKey)
        val pendingCount = NotificationPreferencesHelper.peekDeferredCount(ctx, viewerKey)
        val activeClass = state.activeClassRoom
        val resolvedDeferral = if (activeClass != null && activeClass.id.isNotBlank() && activeClass.id != "default") {
            NotificationPreferencesHelper.saveTeacherParentDeferral(ctx, activeClass.id, activeClass.parentNotificationDeferral)
            activeClass.parentNotificationDeferral
        } else {
            val savedClassId = ctx.getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
                .getString("key_linked_classroom_id", "").orEmpty()
            if (savedClassId.isNotBlank() && savedClassId != "default") {
                NotificationPreferencesHelper.loadTeacherParentDeferral(ctx, savedClassId)
            } else {
                _uiState.value.teacherParentDeferralConfig
            }
        }
        if (_uiState.value.notificationPreferences != loaded ||
            _uiState.value.quietHoursConfig != quietCfg ||
            _uiState.value.teacherParentDeferralConfig != resolvedDeferral ||
            _uiState.value.deferredQuietCount != pendingCount
        ) {
            _uiState.value = _uiState.value.copy(
                notificationPreferences = loaded,
                quietHoursConfig = quietCfg,
                teacherParentDeferralConfig = resolvedDeferral,
                deferredQuietCount = pendingCount
            )
        }
    }

    fun toggleNotificationCategory(category: NotificationCategory, enabled: Boolean) {
        val state = _uiState.value
        val updated = state.notificationPreferences.toMutableMap().apply {
            this[category.key] = enabled
        }
        _uiState.value = state.copy(notificationPreferences = updated)
        appContext?.let { ctx ->
            NotificationPreferencesHelper.saveCategoryPreference(ctx, currentViewerKey(state), category, enabled)
        }
    }

    fun setAllNotificationCategories(enabled: Boolean) {
        val state = _uiState.value
        val roleCategories = NotificationCategory.categoriesForRole(state.currentRole)
        val updated = state.notificationPreferences.toMutableMap().apply {
            roleCategories.forEach { cat -> this[cat.key] = enabled }
        }
        _uiState.value = state.copy(notificationPreferences = updated)
        appContext?.let { ctx ->
            NotificationPreferencesHelper.saveAllPreferences(ctx, currentViewerKey(state), updated)
        }
    }

    fun toggleQuietHours(enabled: Boolean) {
        val state = _uiState.value
        val updated = state.quietHoursConfig.copy(enabled = enabled)
        val viewerKey = currentViewerKey(state)
        _uiState.value = state.copy(
            quietHoursConfig = updated,
            snackbarMessage = if (enabled) {
                "🌙 Sessiz Saatler açıldı (${NotificationPreferencesHelper.formatQuietHoursRange(updated)})"
            } else {
                "🔔 Sessiz Saatler kapatıldı"
            }
        )
        appContext?.let { ctx ->
            NotificationPreferencesHelper.saveQuietHours(ctx, viewerKey, updated)
            val teacherDef = if (state.currentRole == UserRole.PARENT) {
                state.teacherParentDeferralConfig
            } else {
                ParentNotificationDeferralConfig(enabled = false)
            }
            if (enabled || teacherDef.enabled) {
                BackgroundNotificationSyncHelper.scheduleQuietHoursFlush(
                    context = ctx,
                    config = updated,
                    viewerKey = viewerKey,
                    teacherDeferral = teacherDef
                )
                if (!NotificationPreferencesHelper.isWithinQuietHours(updated) &&
                    !NotificationPreferencesHelper.isWithinDeferralWindow(teacherDef)
                ) {
                    flushPendingMorningDigest(ctx, viewerKey, forceEvenIfWithinWindow = false)
                }
            } else {
                BackgroundNotificationSyncHelper.cancelQuietHoursFlush(ctx)
                flushPendingMorningDigest(ctx, viewerKey, forceEvenIfWithinWindow = true)
            }
        }
    }

    fun updateQuietHoursWindow(
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int
    ) {
        val state = _uiState.value
        val updated = state.quietHoursConfig.copy(
            startHour = startHour.coerceIn(0, 23),
            startMinute = startMinute.coerceIn(0, 59),
            endHour = endHour.coerceIn(0, 23),
            endMinute = endMinute.coerceIn(0, 59)
        )
        val viewerKey = currentViewerKey(state)
        _uiState.value = state.copy(
            quietHoursConfig = updated,
            snackbarMessage = "🌙 Sessiz Saatler güncellendi: ${NotificationPreferencesHelper.formatQuietHoursRange(updated)}"
        )
        appContext?.let { ctx ->
            NotificationPreferencesHelper.saveQuietHours(ctx, viewerKey, updated)
            val teacherDef = if (state.currentRole == UserRole.PARENT) {
                state.teacherParentDeferralConfig
            } else {
                ParentNotificationDeferralConfig(enabled = false)
            }
            if (updated.enabled || teacherDef.enabled) {
                BackgroundNotificationSyncHelper.scheduleQuietHoursFlush(
                    context = ctx,
                    config = updated,
                    viewerKey = viewerKey,
                    teacherDeferral = teacherDef
                )
                if (!NotificationPreferencesHelper.isWithinQuietHours(updated) &&
                    !NotificationPreferencesHelper.isWithinDeferralWindow(teacherDef)
                ) {
                    flushPendingMorningDigest(ctx, viewerKey, forceEvenIfWithinWindow = false)
                }
            }
        }
    }

    fun toggleTeacherParentDeferral(enabled: Boolean) {
        val state = _uiState.value
        if (state.currentRole != UserRole.TEACHER) return
        val updated = state.teacherParentDeferralConfig.copy(enabled = enabled)
        val deliverLabel = NotificationPreferencesHelper.formatTime(updated.deliverHour, updated.deliverMinute)
        val rangeLabel = NotificationPreferencesHelper.formatDeferralRange(updated)
        val activeRoom = state.activeClassRoom
        _uiState.value = state.copy(
            teacherParentDeferralConfig = updated,
            activeClassRoom = activeRoom?.copy(parentNotificationDeferral = updated),
            snackbarMessage = if (enabled) {
                "🌙 Veli bildirim erteleme açıldı ($rangeLabel → $deliverLabel)"
            } else {
                "🔔 Veli bildirim erteleme kapatıldı; bildirimler anında iletilir"
            }
        )
        val classId = activeRoom?.id?.trim().orEmpty()
        if (classId.isNotBlank() && classId != "default") {
            appContext?.let { ctx ->
                NotificationPreferencesHelper.saveTeacherParentDeferral(ctx, classId, updated)
            }
            viewModelScope.launch {
                repository.updateParentNotificationDeferral(classId, updated)
            }
        }
    }

    fun updateTeacherParentDeferralWindow(
        startHour: Int,
        startMinute: Int,
        deliverHour: Int,
        deliverMinute: Int
    ) {
        val state = _uiState.value
        if (state.currentRole != UserRole.TEACHER) return
        val updated = state.teacherParentDeferralConfig.copy(
            startHour = startHour.coerceIn(0, 23),
            startMinute = startMinute.coerceIn(0, 59),
            deliverHour = deliverHour.coerceIn(0, 23),
            deliverMinute = deliverMinute.coerceIn(0, 59)
        )
        val deliverLabel = NotificationPreferencesHelper.formatTime(updated.deliverHour, updated.deliverMinute)
        val rangeLabel = NotificationPreferencesHelper.formatDeferralRange(updated)
        val activeRoom = state.activeClassRoom
        _uiState.value = state.copy(
            teacherParentDeferralConfig = updated,
            activeClassRoom = activeRoom?.copy(parentNotificationDeferral = updated),
            snackbarMessage = "⏰ Veli bildirim erteleme saatleri güncellendi ($rangeLabel • İletim: $deliverLabel)"
        )
        val classId = activeRoom?.id?.trim().orEmpty()
        if (classId.isNotBlank() && classId != "default") {
            appContext?.let { ctx ->
                NotificationPreferencesHelper.saveTeacherParentDeferral(ctx, classId, updated)
            }
            viewModelScope.launch {
                repository.updateParentNotificationDeferral(classId, updated)
            }
        }
    }

    private fun flushPendingMorningDigest(
        ctx: Context,
        viewerKey: String,
        forceEvenIfWithinWindow: Boolean = false
    ) {
        val state = _uiState.value
        val teacherDef = if (state.currentRole == UserRole.PARENT) {
            state.teacherParentDeferralConfig
        } else {
            ParentNotificationDeferralConfig(enabled = false)
        }
        val flushed = BackgroundNotificationSyncHelper.flushQuietHoursDigestIfDue(
            context = ctx,
            viewerKey = viewerKey,
            forceFlushEvenIfWithinWindow = forceEvenIfWithinWindow,
            teacherDeferralOverride = teacherDef
        )
        val remaining = NotificationPreferencesHelper.peekDeferredCount(ctx, viewerKey)
        if (flushed > 0 || remaining != _uiState.value.deferredQuietCount) {
            _uiState.value = _uiState.value.copy(deferredQuietCount = remaining)
        }
    }

    private fun dispatchSystemNotifications(
        ctx: Context,
        notifications: List<BirizNotification>,
        isRecipientTeacher: Boolean
    ) {
        if (notifications.isEmpty()) return
        val state = _uiState.value
        val viewerKey = currentViewerKey(state)
        val quietCfg = state.quietHoursConfig
        val teacherDeferral = if (isRecipientTeacher) {
            ParentNotificationDeferralConfig(enabled = false)
        } else {
            state.teacherParentDeferralConfig
        }
        val now = System.currentTimeMillis()
        val (deferred, immediate) = notifications.partition { notif ->
            if (isRecipientTeacher) {
                NotificationPreferencesHelper.shouldDeferForQuietHours(quietCfg, notif, now)
            } else {
                NotificationPreferencesHelper.shouldDeferForParent(quietCfg, teacherDeferral, notif, now)
            }
        }
        if (deferred.isNotEmpty()) {
            val newCount = NotificationPreferencesHelper.enqueueDeferredNotifications(
                context = ctx,
                viewerKey = viewerKey,
                items = deferred.map { DeferredSystemNotification(it, isRecipientTeacher) }
            )
            _uiState.value = _uiState.value.copy(deferredQuietCount = newCount)
            BackgroundNotificationSyncHelper.scheduleQuietHoursFlush(
                context = ctx,
                config = quietCfg,
                viewerKey = viewerKey,
                nowMillis = now,
                teacherDeferral = teacherDeferral
            )
        }
        if (immediate.isNotEmpty()) {
            SystemActivityNotificationHelper.showNotificationsBatch(
                context = ctx,
                notifications = immediate,
                isRecipientTeacher = isRecipientTeacher
            )
        }
    }

    private fun syncBackgroundWorkersAndPushToken(state: BirizUiState = _uiState.value) {
        val ctx = appContext ?: return
        if (state.currentRole != UserRole.TEACHER && state.currentRole != UserRole.PARENT) return
        BackgroundNotificationSyncHelper.schedulePeriodicSync(ctx)
        val viewerKey = currentViewerKey(state)
        val teacherDef = if (state.currentRole == UserRole.PARENT) {
            state.teacherParentDeferralConfig
        } else {
            ParentNotificationDeferralConfig(enabled = false)
        }
        if (state.quietHoursConfig.enabled || teacherDef.enabled) {
            BackgroundNotificationSyncHelper.scheduleQuietHoursFlush(
                context = ctx,
                config = state.quietHoursConfig,
                viewerKey = viewerKey,
                teacherDeferral = teacherDef
            )
        }
        val uid = try { Firebase.auth.currentUser?.uid } catch (_: Throwable) { null } ?: return
        try {
            val activeClassId = resolveActiveClassId()
            val roleStr = if (state.currentRole == UserRole.TEACHER) "teacher" else "parent"
            val emailStr = state.currentUser.email.trim()
            val linkedIds = if (state.currentRole == UserRole.PARENT) state.linkedParentStudentIds else emptyList()
            FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                if (!token.isNullOrBlank()) {
                    viewModelScope.launch {
                        repository.saveFcmToken(uid, token)
                    }
                    if (activeClassId.isNotBlank() && activeClassId != "default") {
                        com.example.util.CloudflarePushRelayHelper.registerDeviceToken(
                            classId = activeClassId,
                            token = token,
                            role = roleStr,
                            email = emailStr,
                            studentIds = linkedIds,
                            context = ctx
                        )
                    }
                }
            }
        } catch (_: Throwable) {
        }
    }

    private fun clearActivityListeners() {
        communicationAnnouncementsListener?.remove()
        communicationAnnouncementsListener = null
        announcementReceiptsListener?.remove()
        announcementReceiptsListener = null
        communicationMessagesListener?.remove()
        communicationMessagesListener = null
        observedChatListenerScopeKey = null
        communicationClearStateListener?.remove()
        communicationClearStateListener = null
        notificationReadStateListener?.remove()
        notificationReadStateListener = null
        notificationReadStateGateJob?.cancel()
        notificationReadStateGateJob = null
        starsNotificationListener?.remove()
        starsNotificationListener = null
        observedStarsListenerScopeKey = null
        libraryBooksNotificationListener?.remove()
        libraryBooksNotificationListener = null
        libraryRecordsNotificationListener?.remove()
        libraryRecordsNotificationListener = null
        libraryRequestsNotificationListener?.remove()
        libraryRequestsNotificationListener = null
        libraryRequestsLocalListener?.remove()
        libraryRequestsLocalListener = null
        tournamentsNotificationListener?.remove()
        tournamentsNotificationListener = null
        tournamentMatchListeners.values.forEach { it.remove() }
        tournamentMatchListeners.clear()
        scheduledMessagesDueJob?.cancel()
        scheduledMessagesDueJob = null
    }

    private fun hibernateActiveListenersForBackground() {
        listenersHibernatedInBackground = true
        scheduleListenerRegistration?.remove()
        scheduleListenerRegistration = null
        observedScheduleClassId = null
        seatingPlanListenerRegistration?.remove()
        seatingPlanListenerRegistration = null
        observedSeatingClassId = null
        groupMakerListenerRegistration?.remove()
        groupMakerListenerRegistration = null
        observedGroupMakerClassId = null
        clearActivityListeners()
        repository.pauseForegroundObservers()
        com.example.util.FirestoreListenerHub.hibernateAllUpstreamsForBackground()
    }

    private fun resumeHibernatedListenersIfNeeded() {
        if (!listenersHibernatedInBackground) return
        listenersHibernatedInBackground = false
        val state = _uiState.value
        val activeClassId = resolveActiveClassId()
        if (activeClassId.isBlank() || activeClassId == "default") return
        if (state.isDeleting || repository.isAccountDeleting) return

        repository.observeActiveClassroom(activeClassId)
        if (state.currentRole == UserRole.PARENT && state.linkedParentStudentIds.isNotEmpty()) {
            repository.observeStudentsForParent(activeClassId, state.linkedParentStudentIds)
        } else if (state.currentRole == UserRole.TEACHER || state.currentRole == UserRole.PARENT) {
            repository.observeStudents(activeClassId)
        }
        loadScheduleFromStorage(activeClassId, resetDayToToday = false)
        loadSeatingPlanFromStorage(activeClassId)
        if (state.currentRole != UserRole.PARENT) {
            loadGroupMakerFromStorage(activeClassId)
        }
        loadCommunicationFromStorage(activeClassId)
    }

    private fun clearAllListenersAndSessionCaches() {
        backgroundListenerPauseJob?.cancel()
        backgroundListenerPauseJob = null
        listenersHibernatedInBackground = false
        latestAnnouncementReceipts = emptyMap()
        scheduleListenerRegistration?.remove()
        scheduleListenerRegistration = null
        observedScheduleClassId = null
        seatingPlanListenerRegistration?.remove()
        seatingPlanListenerRegistration = null
        observedSeatingClassId = null
        groupMakerListenerRegistration?.remove()
        groupMakerListenerRegistration = null
        observedGroupMakerClassId = null
        teacherPresenceJob?.cancel()
        teacherPresenceJob = null
        parentPresenceJob?.cancel()
        parentPresenceJob = null
        foregroundPresenceFallbackJob?.cancel()
        foregroundPresenceFallbackJob = null
        wroteFirestorePresenceThisSession = false
        clearActivityListeners()
        repository.stopSetupWizardObserving()
        repository.stopActiveClassroom()
        FirestoreListenerHub.clearAll()

        observedNotificationClassId = null
        loadedNotifiedClassId = null
        loadedActivityStateKey = null
        loadedClearStateKey = null
        loadedReadStateKey = null
        previousActivitySnapshot = null
        previousTeacherStudentsSnapshot = null
        previousTeacherAnnouncements = null
        previousTeacherLibraryRequests = null
        previousChatReactions = null
        previousChatReactionsScopeKey = null
        seenActivityEventKeys = emptySet()
        activityBaselineTimestampMs = 0L
        notificationReadSyncState = NotificationReadSyncState()

        knownMessageIds.clear()
        processedNotifMessageIds.clear()
        rawChatMessages = emptyList()
        chatClearTimestamps = emptyMap()
        pendingPollVotes.clear()

        latestAnnouncements = emptyList()
        latestStars = emptyList()
        latestBooks = emptyList()
        latestReadingRecords = emptyList()
        latestLibraryRequests = emptyList()
        latestTournaments = emptyList()
        latestMatchesByTournament.clear()
        latestScheduleUpdatedAtMs = 0L
        latestSeatingUpdatedAtMs = 0L
        latestGroupsUpdatedAtMs = 0L

        hasCloudAnnouncements = false
        hasCloudStars = false
        hasCloudBooks = false
        hasCloudReadingRecords = false
        hasCloudLibraryRequests = false
        hasCloudTournaments = false
        hasCloudSchedule = false
        hasCloudSeating = false
        hasCloudGroups = false
        hasCloudStudents = false
        hasCloudNotificationReadState = false
        hasBootstrappedCloudReadState = false
        loadedCloudMatchTournamentIds.clear()
        _uiState.value = _uiState.value.copy(pendingLibraryRequestsCount = 0)
    }

    private fun seedLocalActivitySnapshotsIfNeeded(
        ctx: Context,
        classId: String,
        forceAllLocal: Boolean = false
    ) {
        if (forceAllLocal || !hasCloudAnnouncements) {
            latestAnnouncements = CommunicationPersistenceHelper.loadAnnouncements(ctx, classId, repository.students.value)
        }
        if (forceAllLocal || !hasCloudStars) {
            latestStars = StarRewardPersistenceHelper.loadStarRecords(ctx, classId)
        }
        if (forceAllLocal || !hasCloudBooks) {
            latestBooks = LibraryPersistenceHelper.loadBooks(ctx, classId)
        }
        if (forceAllLocal || !hasCloudReadingRecords) {
            latestReadingRecords = LibraryPersistenceHelper.loadReadingRecords(ctx, classId)
        }
        if (forceAllLocal || !hasCloudTournaments) {
            latestTournaments = TournamentPersistenceHelper.loadTournaments(ctx, classId)
        }
        latestTournaments.forEach { t ->
            if (forceAllLocal || t.id !in loadedCloudMatchTournamentIds) {
                latestMatchesByTournament[t.id] = TournamentPersistenceHelper.loadMatches(ctx, t.id)
            }
        }
    }

    private fun syncTournamentMatchListeners(
        ctx: Context,
        classId: String,
        cloudTournaments: List<Tournament>
    ) {
        val activeIds = cloudTournaments
            .filter { it.status == TournamentStatus.DEVAM_EDIYOR }
            .sortedByDescending { it.updatedAt }
            .take(2)
            .map { it.id }
            .toSet()

        val staleIds = tournamentMatchListeners.keys.filter { it !in activeIds }
        staleIds.forEach { staleId ->
            tournamentMatchListeners.remove(staleId)?.remove()
            latestMatchesByTournament.remove(staleId)
            loadedCloudMatchTournamentIds.remove(staleId)
        }

        cloudTournaments
            .filter { it.id in activeIds && !tournamentMatchListeners.containsKey(it.id) }
            .forEach { tournament ->
                latestMatchesByTournament[tournament.id] = TournamentPersistenceHelper.loadMatches(ctx, tournament.id)
                val reg = TournamentPersistenceHelper.observeFirestoreMatches(ctx, tournament.id) { cloudMatches ->
                    latestMatchesByTournament[tournament.id] = cloudMatches
                    loadedCloudMatchTournamentIds.add(tournament.id)
                    evaluateActivityNotifications(classId)
                }
                if (reg != null) {
                    tournamentMatchListeners[tournament.id] = reg
                }
            }
    }

    private fun applyRemoteNotificationReadSyncState(
        ctx: Context,
        classId: String,
        viewerKey: String,
        mergedState: NotificationReadSyncState
    ) {
        notificationReadSyncState = mergedState
        val effectiveBaseline = NotificationLifecycleHelper.effectiveBaselineMs(mergedState)
        var activityStateChanged = false
        if (effectiveBaseline > activityBaselineTimestampMs) {
            activityBaselineTimestampMs = effectiveBaseline
            activityStateChanged = true
        }
        if (mergedState.seenEventKeys.isNotEmpty() && !seenActivityEventKeys.containsAll(mergedState.seenEventKeys)) {
            seenActivityEventKeys = seenActivityEventKeys + mergedState.seenEventKeys
            activityStateChanged = true
        }
        if (activityStateChanged) {
            CommunicationPersistenceHelper.saveActivityNotificationState(
                context = ctx,
                classId = classId,
                viewerKey = viewerKey,
                baselineMs = activityBaselineTimestampMs,
                seenKeys = seenActivityEventKeys
            )
        }
        if (mergedState.dismissedMessageIds.isNotEmpty() &&
            processedNotifMessageIds.addAll(mergedState.dismissedMessageIds)
        ) {
            CommunicationPersistenceHelper.saveNotifiedMessageIds(ctx, classId, processedNotifMessageIds)
        }

        val currentNotifs = _uiState.value.notifications
        val keptNotifs = NotificationLifecycleHelper.pruneDismissedNotifications(currentNotifs, mergedState)
        val remainingDeferred = NotificationPreferencesHelper.pruneDeferredNotifications(ctx, viewerKey, mergedState)
        if (keptNotifs.size != currentNotifs.size) {
            val prunedItems = currentNotifs.filterNot { item -> keptNotifs.any { it.id == item.id } }
            _uiState.value = _uiState.value.copy(
                notifications = keptNotifs,
                deferredQuietCount = remainingDeferred
            )
            CommunicationPersistenceHelper.saveNotifications(ctx, classId, keptNotifs, viewerKey)
            val prunedActivityIds = prunedItems
                .filterNot { NotificationLifecycleHelper.isUpdateNotification(it) }
                .map { it.id }
            if (prunedActivityIds.isNotEmpty()) {
                SystemActivityNotificationHelper.cancelNotifications(ctx, prunedActivityIds)
            }
            prunedItems
                .filter { it.type == NotificationType.MESSAGE && !it.targetId.isNullOrBlank() }
                .mapNotNull { it.targetId }
                .distinct()
                .forEach { sId -> ChatNotificationHelper.cancelMessageNotification(ctx, sId) }
            if (prunedItems.any { NotificationLifecycleHelper.isUpdateNotification(it) }) {
                AppUpdateNotificationHelper.cancelUpdateNotification(ctx)
            }
        } else if (remainingDeferred != _uiState.value.deferredQuietCount) {
            _uiState.value = _uiState.value.copy(deferredQuietCount = remainingDeferred)
        }
    }

    private fun evaluateActivityNotifications(
        classId: String = resolveActiveClassId(),
        forceReloadViewerNotifications: Boolean = false
    ) {
        val ctx = appContext ?: return
        val state = _uiState.value
        val viewerKey = currentViewerKey(state)
        val viewerDocKey = ChatVisibilityHelper.viewerDocumentKey(
            viewerIsTeacher = state.currentRole == UserRole.TEACHER,
            userEmail = state.currentUser.email
        )
        val stateKey = "$classId|$viewerKey"

        if (forceReloadViewerNotifications || loadedActivityStateKey != stateKey) {
            loadedActivityStateKey = stateKey
            previousActivitySnapshot = null
            previousTeacherStudentsSnapshot = null
            previousTeacherAnnouncements = null
            reloadNotificationPreferences(state)

            val localReadSync = CommunicationPersistenceHelper.loadNotificationReadSyncState(ctx, classId, viewerDocKey)
            notificationReadSyncState = NotificationLifecycleHelper.mergeReadSyncState(notificationReadSyncState, localReadSync)

            val existingUpdateNotifs = state.notifications.filter { NotificationLifecycleHelper.isUpdateNotification(it) }
            val loadedViewerNotifs = CommunicationPersistenceHelper.loadNotifications(ctx, classId, viewerKey)
            val merged = (existingUpdateNotifs + loadedViewerNotifs).distinctBy { it.id }
            val prunedUpdates = NotificationLifecycleHelper.pruneStaleUpdateNotifications(
                notifications = merged,
                currentVersionCode = BuildConfig.VERSION_CODE,
                currentVersionName = BuildConfig.VERSION_NAME,
                latestCheckInfo = state.availableUpdateInfo
            )
            val prunedDismissed = NotificationLifecycleHelper.pruneDismissedNotifications(prunedUpdates, notificationReadSyncState)
            val pruned = NotificationLifecycleHelper.sanitizeNotificationsForViewer(
                notifications = prunedDismissed,
                viewerIsTeacher = state.currentRole == UserRole.TEACHER,
                viewerIsParent = state.currentRole == UserRole.PARENT,
                linkedParentStudentIds = state.linkedParentStudentIds,
                currentUserEmail = state.currentUser.email,
                messagesById = rawChatMessages.associateBy { it.id }
            )
            if (pruned != state.notifications) {
                _uiState.value = _uiState.value.copy(notifications = pruned)
            }
            if (pruned.size != loadedViewerNotifs.size || pruned != loadedViewerNotifs) {
                val removedNotifs = loadedViewerNotifs.filterNot { old -> pruned.any { it.id == old.id } }
                CommunicationPersistenceHelper.saveNotifications(ctx, classId, pruned, viewerKey)
                if (removedNotifs.isNotEmpty()) {
                    SystemActivityNotificationHelper.cancelNotifications(ctx, removedNotifs.map { it.id })
                    removedNotifs
                        .filter { it.type == NotificationType.MESSAGE && !it.targetId.isNullOrBlank() }
                        .mapNotNull { it.targetId }
                        .distinct()
                        .forEach { sId -> ChatNotificationHelper.cancelMessageNotification(ctx, sId) }
                }
                if (pruned.none { NotificationLifecycleHelper.isUpdateNotification(it) }) {
                    AppUpdateNotificationHelper.cancelUpdateNotification(ctx)
                }
            }

            val (loadedBaseline, loadedSeen) = CommunicationPersistenceHelper.loadActivityNotificationState(
                context = ctx,
                classId = classId,
                viewerKey = viewerKey
            )
            activityBaselineTimestampMs = maxOf(
                loadedBaseline,
                NotificationLifecycleHelper.effectiveBaselineMs(notificationReadSyncState)
            )
            seenActivityEventKeys = loadedSeen + notificationReadSyncState.seenEventKeys
        }

        // Buluttaki okundu eşitleme kaydı gelmeden yeni cihazda eski olaylardan bildirim üretme
        if (classId != "default" && !hasCloudNotificationReadState) {
            return
        }

        val freshState = _uiState.value
        val activePrefs = freshState.notificationPreferences
        val effectiveBaselineMs = maxOf(
            activityBaselineTimestampMs,
            NotificationLifecycleHelper.effectiveBaselineMs(notificationReadSyncState)
        )
        val mergedSeenBase = seenActivityEventKeys + notificationReadSyncState.seenEventKeys

        if (freshState.currentRole == UserRole.TEACHER) {
            previousActivitySnapshot = null
            val generatedForTeacher = mutableListOf<BirizNotification>()
            var updatedTeacherSeen = mergedSeenBase

            val currentStudents = repository.students.value
            if (currentStudents.isNotEmpty() && (hasCloudStudents || classId == "default")) {
                val teacherRes = ActivityNotificationHelper.evaluateTeacherNotifications(
                    previousStudents = previousTeacherStudentsSnapshot,
                    currentStudents = currentStudents,
                    seenEventKeys = updatedTeacherSeen,
                    baselineTimestampMs = effectiveBaselineMs
                )
                previousTeacherStudentsSnapshot = currentStudents
                generatedForTeacher.addAll(teacherRes.newNotifications)
                updatedTeacherSeen = teacherRes.updatedSeenKeys
            }

            if (hasCloudAnnouncements || hasCloudBooks || hasCloudLibraryRequests || (classId == "default" && (latestAnnouncements.isNotEmpty() || latestBooks.isNotEmpty() || latestLibraryRequests.isNotEmpty()))) {
                val opRes = ActivityNotificationHelper.evaluateTeacherOperationalNotifications(
                    previousAnnouncements = previousTeacherAnnouncements,
                    currentAnnouncements = latestAnnouncements,
                    books = latestBooks,
                    seenEventKeys = updatedTeacherSeen,
                    baselineTimestampMs = effectiveBaselineMs,
                    previousLibraryRequests = previousTeacherLibraryRequests,
                    currentLibraryRequests = latestLibraryRequests,
                    students = currentStudents
                )
                if (hasCloudAnnouncements || (classId == "default" && latestAnnouncements.isNotEmpty())) {
                    previousTeacherAnnouncements = latestAnnouncements
                }
                if (hasCloudLibraryRequests || (classId == "default" && latestLibraryRequests.isNotEmpty())) {
                    previousTeacherLibraryRequests = latestLibraryRequests
                }
                generatedForTeacher.addAll(opRes.newNotifications)
                updatedTeacherSeen = opRes.updatedSeenKeys
            }

            if (updatedTeacherSeen != seenActivityEventKeys) {
                seenActivityEventKeys = updatedTeacherSeen
                CommunicationPersistenceHelper.saveActivityNotificationState(
                    context = ctx,
                    classId = classId,
                    viewerKey = viewerKey,
                    baselineMs = effectiveBaselineMs,
                    seenKeys = seenActivityEventKeys
                )
            }

            val allowedTeacherNew = generatedForTeacher.filter {
                NotificationPreferencesHelper.isNotificationEnabled(activePrefs, it) &&
                    !NotificationLifecycleHelper.isNotificationDismissed(it, notificationReadSyncState)
            }
            if (allowedTeacherNew.isNotEmpty()) {
                val latestUi = _uiState.value
                val existingIds = latestUi.notifications.map { it.id }.toSet()
                val uniqueNew = allowedTeacherNew.filter { it.id !in existingIds }
                if (uniqueNew.isNotEmpty()) {
                    val updatedNotifs = (uniqueNew + latestUi.notifications)
                        .distinctBy { it.id }
                        .sortedByDescending { it.timestamp }
                        .take(150)
                    val bannerText = if (isAppInForeground) uniqueNew.firstOrNull()?.title else null
                    _uiState.value = latestUi.copy(
                        notifications = updatedNotifs,
                        snackbarMessage = bannerText ?: latestUi.snackbarMessage
                    )
                    CommunicationPersistenceHelper.saveNotifications(ctx, classId, updatedNotifs, viewerKey)
                    dispatchSystemNotifications(ctx, uniqueNew, isRecipientTeacher = true)
                }
            }
            return
        }

        previousTeacherStudentsSnapshot = null
        previousTeacherAnnouncements = null
        previousTeacherLibraryRequests = null
        if (freshState.currentRole != UserRole.PARENT || freshState.linkedParentStudentIds.isEmpty()) {
            previousActivitySnapshot = null
            return
        }

        val currentSnapshot = ActivityNotificationHelper.ActivitySnapshot(
            announcements = latestAnnouncements,
            starRecords = latestStars,
            books = latestBooks,
            readingRecords = latestReadingRecords,
            libraryRequests = latestLibraryRequests,
            tournaments = latestTournaments,
            matchesByTournament = latestMatchesByTournament.mapValues { it.value.toList() },
            students = repository.students.value,
            scheduleConfig = freshState.scheduleConfig,
            scheduleLessons = freshState.scheduleLessons,
            scheduleUpdatedAtMs = latestScheduleUpdatedAtMs,
            seatingPlanState = freshState.seatingPlanState,
            seatingUpdatedAtMs = latestSeatingUpdatedAtMs,
            groupMakerState = freshState.groupMakerState,
            groupsUpdatedAtMs = latestGroupsUpdatedAtMs,
            hasAnnouncements = hasCloudAnnouncements,
            hasStars = hasCloudStars,
            hasBooks = hasCloudBooks,
            hasReadingRecords = hasCloudReadingRecords,
            hasLibraryRequests = hasCloudLibraryRequests,
            hasTournaments = hasCloudTournaments,
            hasSchedule = hasCloudSchedule,
            hasSeating = hasCloudSeating,
            hasGroups = hasCloudGroups,
            loadedMatchTournamentIds = loadedCloudMatchTournamentIds.toSet()
        )

        val result = ActivityNotificationHelper.evaluateParentNotifications(
            previous = previousActivitySnapshot,
            current = currentSnapshot,
            linkedStudentIds = freshState.linkedParentStudentIds.toSet(),
            seenEventKeys = mergedSeenBase,
            baselineTimestampMs = effectiveBaselineMs,
            currentUserEmail = freshState.currentUser.email
        )
        previousActivitySnapshot = currentSnapshot

        val seenChanged = result.updatedSeenKeys.size != seenActivityEventKeys.size ||
            result.updatedSeenKeys != seenActivityEventKeys
        if (seenChanged) {
            seenActivityEventKeys = result.updatedSeenKeys
            CommunicationPersistenceHelper.saveActivityNotificationState(
                context = ctx,
                classId = classId,
                viewerKey = viewerKey,
                baselineMs = effectiveBaselineMs,
                seenKeys = seenActivityEventKeys
            )
        }

        val allowedParentNew = result.newNotifications.filter {
            NotificationPreferencesHelper.isNotificationEnabled(activePrefs, it) &&
                !NotificationLifecycleHelper.isNotificationDismissed(it, notificationReadSyncState)
        }
        if (allowedParentNew.isNotEmpty()) {
            val latestUi = _uiState.value
            val existingIds = latestUi.notifications.map { it.id }.toSet()
            val uniqueNew = allowedParentNew.filter { it.id !in existingIds }
            if (uniqueNew.isNotEmpty()) {
                val updatedNotifs = (uniqueNew + latestUi.notifications)
                    .distinctBy { it.id }
                    .sortedByDescending { it.timestamp }
                    .take(150)
                val bannerText = if (isAppInForeground) uniqueNew.firstOrNull()?.title else null
                _uiState.value = latestUi.copy(
                    notifications = updatedNotifs,
                    snackbarMessage = bannerText ?: latestUi.snackbarMessage
                )
                CommunicationPersistenceHelper.saveNotifications(ctx, classId, updatedNotifs, viewerKey)
                dispatchSystemNotifications(ctx, uniqueNew, isRecipientTeacher = false)
            }
        }
    }

    private var parentLoadedOlderMessages: List<ChatMessage> = emptyList()
    private var parentOlderMessagesExhausted: Boolean = false
    private var loadedOlderAnnouncements: List<Announcement> = emptyList()
    private var olderAnnouncementsExhausted: Boolean = false

    private fun filterMessagesForCurrentViewer(
        messages: List<ChatMessage>,
        state: BirizUiState = _uiState.value,
        clearMap: Map<String, Long> = chatClearTimestamps
    ): List<ChatMessage> {
        val viewerIsTeacher = state.currentRole == UserRole.TEACHER
        val viewerIsParent = state.currentRole == UserRole.PARENT
        if (!viewerIsTeacher && !viewerIsParent) return emptyList()
        return ChatVisibilityHelper.filterVisibleMessages(
            messages = messages,
            viewerIsTeacher = viewerIsTeacher,
            viewerIsParent = viewerIsParent,
            currentParentEmail = state.currentUser.email,
            clearTimestamps = clearMap,
            linkedParentStudentIds = if (viewerIsParent) state.linkedParentStudentIds else null,
            enforceRetention24h = true
        )
    }

    private fun refreshChatClearStateForCurrentViewer(
        classId: String = resolveActiveClassId(),
        forceReload: Boolean = false
    ) {
        val state = _uiState.value
        val viewerIsTeacher = state.currentRole == UserRole.TEACHER
        val viewerDocKey = ChatVisibilityHelper.viewerDocumentKey(viewerIsTeacher, state.currentUser.email)
        val cacheKey = "$classId|$viewerDocKey"
        val ctx = appContext
        if (ctx != null && (forceReload || loadedClearStateKey != cacheKey)) {
            loadedClearStateKey = cacheKey
            chatClearTimestamps = CommunicationPersistenceHelper.loadChatClearTimestamps(ctx, classId, viewerDocKey)
            communicationClearStateListener?.remove()
            communicationClearStateListener = null
            viewModelScope.launch {
                val mergedClearMap = CommunicationPersistenceHelper.fetchChatClearTimestampsFromFirestoreIfStale(
                    context = ctx,
                    classId = classId,
                    viewerDocKey = viewerDocKey,
                    force = forceReload
                )
                if (loadedClearStateKey == cacheKey) {
                    chatClearTimestamps = mergedClearMap
                    val visibleAfter = filterMessagesForCurrentViewer(rawChatMessages, _uiState.value, mergedClearMap)
                    if (_uiState.value.chatMessages != visibleAfter) {
                        _uiState.value = _uiState.value.copy(chatMessages = visibleAfter)
                    }
                }
            }
        }
        val visible = filterMessagesForCurrentViewer(rawChatMessages, _uiState.value, chatClearTimestamps)
        if (_uiState.value.chatMessages != visible) {
            _uiState.value = _uiState.value.copy(chatMessages = visible)
        }
    }

    private fun resolveActiveClassId(): String {
        val activeId = _uiState.value.activeClassRoom?.id
        if (!activeId.isNullOrBlank() && activeId != "default") return activeId
        val savedId = appContext?.getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
            ?.getString("key_linked_classroom_id", null)
        if (!savedId.isNullOrBlank() && savedId != "default") return savedId
        return "default"
    }

    init {
        viewModelScope.launch {
            var hadScreenMirrorSession = false
            SmartBoardScreenCastService.status.collect { mirrorStatus ->
                if (mirrorStatus.isRunning || mirrorStatus.isStoppedKeepingFrozenFrame) {
                    hadScreenMirrorSession = true
                    _uiState.value = _uiState.value.copy(
                        activeBoardCastTitle = mirrorStatus.targetAppName.ifBlank { _uiState.value.activeBoardCastTitle },
                        activeBoardCastType = "SCREEN_MIRROR",
                        screenMirrorPackageName = mirrorStatus.targetPackageName.ifBlank { _uiState.value.screenMirrorPackageName },
                        isScreenMirrorPaused = mirrorStatus.isPaused,
                        screenMirrorPauseReason = mirrorStatus.pauseReason.ifBlank { null },
                        isLiveBoardMirrorActive = true
                    )
                } else if (hadScreenMirrorSession) {
                    hadScreenMirrorSession = false
                    if (_uiState.value.activeBoardCastType == "SCREEN_MIRROR") {
                        _uiState.value = _uiState.value.copy(
                            activeBoardCastTitle = null,
                            activeBoardCastType = null,
                            isScreenMirrorPaused = false,
                            screenMirrorPauseReason = null,
                            screenMirrorPackageName = null,
                            smartBoardMessage = null
                        )
                    }
                }
            }
        }
        SmartBoardHelper.setBoardPollEventListener { ev ->
            val current = _uiState.value
            val activePoll = current.activeSmartBoardPoll ?: return@setBoardPollEventListener
            if (ev.pollId.isNotBlank() && ev.pollId != activePoll.pollId) return@setBoardPollEventListener
            if (ev.closedOnBoard) {
                SmartBoardHelper.clearActiveBoardPollMemory()
                _uiState.value = current.copy(
                    activeSmartBoardPoll = null,
                    smartBoardPollVotedCount = 0,
                    smartBoardPollTotalCount = 0
                )
            } else {
                val updatedPoll = activePoll.copy(
                    phase = ev.phase.ifBlank { activePoll.phase },
                    showVoterNames = ev.showVoterNames ?: activePoll.showVoterNames,
                    votesByStudent = ev.votesByStudent ?: activePoll.votesByStudent,
                    runoffOptions = if (ev.runoffOptions != null || ev.votesByStudent != null) ev.runoffOptions else activePoll.runoffOptions
                )
                _uiState.value = current.copy(
                    activeSmartBoardPoll = updatedPoll,
                    smartBoardPollVotedCount = ev.votedCount.coerceAtLeast(0),
                    smartBoardPollTotalCount = ev.totalCount.coerceAtLeast(0)
                )
            }
        }
        if (appContext != null) {
            val prefs = appContext.getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
            val savedDark = prefs.getBoolean("key_is_dark_theme", false)
            val savedSession = SmartBoardHelper.getSavedSessionCode(appContext)
            val savedMirror = SmartBoardHelper.isMirrorActive(appContext)

            val savedRoleCode = prefs.getString("key_saved_role", "")
            val savedUid = prefs.getString("key_user_uid", "")
            val savedEmail = prefs.getString("key_user_email", "")
            val savedLinkedIdsStr = prefs.getString("key_linked_student_ids", "")
            val savedActiveStudentId = prefs.getString("key_active_parent_student_id", "")
            val savedClassroomId = prefs.getString("key_linked_classroom_id", "")

            val linkedList = if (!savedLinkedIdsStr.isNullOrBlank()) {
                savedLinkedIdsStr.split(",").filter { it.isNotBlank() }
            } else emptyList()

            val restoredClassRoom = if (!savedClassroomId.isNullOrBlank() && savedClassroomId != "default") {
                ClassRoom(
                    id = savedClassroomId,
                    cityName = prefs.getString("key_classroom_city", "") ?: "",
                    districtName = prefs.getString("key_classroom_district", "") ?: "",
                    schoolName = prefs.getString("key_classroom_school", "") ?: "",
                    gradeLevel = prefs.getInt("key_classroom_grade", 4),
                    section = prefs.getString("key_classroom_section", "A") ?: "A",
                    teacherName = prefs.getString("key_classroom_teacher_name", "") ?: "",
                    teacherEmail = prefs.getString("key_classroom_teacher_email", "") ?: "",
                    inviteCode = prefs.getString("key_classroom_invite_code", "") ?: "",
                    isOccupied = true
                )
            } else null

            val activeFirebaseUser = try { Firebase.auth.currentUser } catch (_: Throwable) { null }
            val launchDecision = AuthSessionRoutingHelper.resolveInitialLaunchDecision(
                hasFirebaseUser = activeFirebaseUser != null,
                currentUid = activeFirebaseUser?.uid,
                currentEmail = activeFirebaseUser?.email,
                savedUid = savedUid,
                savedEmail = savedEmail,
                savedRoleCode = savedRoleCode,
                hasSavedClassroom = restoredClassRoom != null
            )

            val restoredRole = launchDecision.role
            val restoredScreen = launchDecision.screen
            val effectiveRestoredClass = if (launchDecision.matchedSavedSession) restoredClassRoom else null
            val effectiveLinkedList = if (launchDecision.matchedSavedSession && restoredRole == UserRole.PARENT) linkedList else emptyList()
            val effectiveActiveStudentId = if (launchDecision.matchedSavedSession && restoredRole == UserRole.PARENT) {
                if (savedActiveStudentId.isNullOrBlank()) effectiveLinkedList.firstOrNull() else savedActiveStudentId
            } else null

            if (!savedSession.isNullOrBlank()) {
                SmartBoardHelper.saveConnectionState(appContext, savedSession, savedMirror)
                viewModelScope.launch {
                    val stillConnected = SmartBoardHelper.verifySessionStillConnected(appContext, savedSession)
                    if (!stillConnected && _uiState.value.connectedBoardSessionCode == savedSession && !_uiState.value.isConnectingBoard) {
                        SmartBoardHelper.saveConnectionState(appContext, null, false)
                        _uiState.value = _uiState.value.copy(
                            connectedBoardSessionCode = null,
                            isLiveBoardMirrorActive = false
                        )
                    } else if (stillConnected && _uiState.value.activeSmartBoardPoll == null) {
                        val restoredPoll = SmartBoardHelper.getRestoredActiveBoardPoll()
                        if (restoredPoll != null) {
                            _uiState.value = _uiState.value.copy(
                                activeSmartBoardPoll = restoredPoll,
                                smartBoardPollVotedCount = restoredPoll.votesByStudent.size,
                                smartBoardPollTotalCount = repository.students.value.size
                            )
                        }
                    }
                }
            }
            _uiState.value = _uiState.value.copy(
                isDarkTheme = savedDark,
                connectedBoardSessionCode = savedSession,
                isLiveBoardMirrorActive = savedMirror,
                activeClassRoom = effectiveRestoredClass ?: _uiState.value.activeClassRoom,
                currentRole = restoredRole,
                isKvkkAccepted = launchDecision.matchedSavedSession && (restoredRole == UserRole.TEACHER || restoredRole == UserRole.PARENT),
                currentScreen = restoredScreen,
                isAuthResolving = launchDecision.isAuthResolving,
                linkedParentStudentIds = effectiveLinkedList,
                activeParentStudentId = effectiveActiveStudentId
            )

            val targetClassId = if (effectiveRestoredClass != null) effectiveRestoredClass.id else "default"
            if (targetClassId != "default") {
                repository.observeActiveClassroom(targetClassId)
                if (restoredRole == UserRole.PARENT && effectiveLinkedList.isNotEmpty()) {
                    repository.observeStudentsForParent(targetClassId, effectiveLinkedList)
                } else {
                    repository.observeStudents(targetClassId)
                }
            }
            loadScheduleFromStorage(targetClassId)
            loadSeatingPlanFromStorage(targetClassId)
            loadCommunicationFromStorage(targetClassId)
            loadGroupMakerFromStorage(targetClassId)
            reloadNotificationPreferences(_uiState.value)
            if (restoredRole == UserRole.TEACHER || restoredRole == UserRole.PARENT) {
                BackgroundNotificationSyncHelper.schedulePeriodicSync(appContext)
            }

            if (linkedList.isNotEmpty() && Firebase.auth.currentUser == null) {
                repository.syncLinkedStudentsWithParent(
                    linkedList,
                    _uiState.value.currentUser.email.ifBlank { "veli@biriz.app" },
                    _uiState.value.currentUser.fullName.ifBlank { "Öğrenci Velisi" }
                )
            }
        } else {
            loadScheduleFromStorage("default")
            loadSeatingPlanFromStorage("default")
            loadCommunicationFromStorage("default")
            loadGroupMakerFromStorage("default")
        }

        // Öğretmen bağlantıyı kestiğinde veli ekranında öğrencinin ANINDA düşmesini sağlayan canlı dinleyici
        viewModelScope.launch {
            repository.students.collect { currentStudents ->
                val state = _uiState.value
                if (state.isDeleting || repository.isAccountDeleting) return@collect
                if (state.currentRole == UserRole.PARENT && state.linkedParentStudentIds.isNotEmpty() && currentStudents.isNotEmpty()) {
                    val userEmail = state.currentUser.email.trim()
                    val stillValidIds = state.linkedParentStudentIds.filter { linkedId ->
                        val studentInClass = currentStudents.find { it.id == linkedId }
                        if (studentInClass == null) {
                            false
                        } else if (!studentInClass.isParentLinked) {
                            false
                        } else if (userEmail.isNotBlank() && userEmail != "veli@biriz.app") {
                            studentInClass.parentEmail?.trim().equals(userEmail, ignoreCase = true) ||
                                    studentInClass.allLinkedParents.any { it.email.trim().equals(userEmail, ignoreCase = true) }
                        } else {
                            true
                        }
                    }

                    if (stillValidIds.size != state.linkedParentStudentIds.size) {
                        val nextActive = if (state.activeParentStudentId in stillValidIds) {
                            state.activeParentStudentId
                        } else {
                            stillValidIds.firstOrNull()
                        }
                        _uiState.value = state.copy(
                            linkedParentStudentIds = stillValidIds,
                            activeParentStudentId = nextActive,
                            snackbarMessage = "ℹ️ Öğretmen tarafından öğrenci-veli bağlantısı sonlandırıldı."
                        )
                        saveParentSessionState()
                    }
                }
                if (currentStudents.isNotEmpty()) {
                    hasCloudStudents = true
                    val currentSeating = _uiState.value.seatingPlanState
                    val reconciledSeating = SeatingPlanHelper.reconcileAndSanitizePlan(currentSeating, currentStudents)
                    if (reconciledSeating != currentSeating) {
                        _uiState.value = _uiState.value.copy(seatingPlanState = reconciledSeating)
                    }
                }
                triggerSmartBoardSync()
                evaluateActivityNotifications()
            }
        }

        // Aktif sınıftaki öğretmen canlı bağlantı durumunu (WebSocket + Firestore fallback) anlık yansıt
        viewModelScope.launch {
            combine(
                repository.registeredClasses,
                PresenceSocketManager.snapshot
            ) { classes, wsSnap ->
                Pair(classes, wsSnap)
            }.collect { (classes, wsSnap) ->
                if (_uiState.value.isDeleting || repository.isAccountDeleting) return@collect
                val currentActive = _uiState.value.activeClassRoom ?: return@collect
                val baseUpdated = classes.firstOrNull { it.id == currentActive.id } ?: currentActive
                val cleanId = baseUpdated.id.trim().replace(Regex("[^A-Za-z0-9_-]"), "")
                val finalRoom = if (wsSnap != null && wsSnap.isConnected && cleanId.isNotBlank() && wsSnap.classId == cleanId) {
                    baseUpdated.copy(
                        teacherIsOnline = wsSnap.teacherOnline,
                        teacherLastActiveMillis = if (wsSnap.teacherOnline) {
                            wsSnap.receivedAtLocalMs
                        } else {
                            wsSnap.teacherLastActiveMillis ?: baseUpdated.teacherLastActiveMillis
                        }
                    )
                } else {
                    baseUpdated
                }
                if (finalRoom != currentActive ||
                    finalRoom.parentNotificationDeferral != _uiState.value.teacherParentDeferralConfig
                ) {
                    val prevDeferral = _uiState.value.teacherParentDeferralConfig
                    val nextDeferral = finalRoom.parentNotificationDeferral
                    _uiState.value = _uiState.value.copy(
                        activeClassRoom = finalRoom,
                        teacherParentDeferralConfig = nextDeferral
                    )
                    appContext?.let { ctx ->
                        if (finalRoom.id.isNotBlank() && finalRoom.id != "default") {
                            NotificationPreferencesHelper.saveTeacherParentDeferral(ctx, finalRoom.id, nextDeferral)
                        }
                        if (_uiState.value.currentRole == UserRole.PARENT && prevDeferral != nextDeferral) {
                            val viewerKey = currentViewerKey(_uiState.value)
                            val personalQuiet = _uiState.value.quietHoursConfig
                            if (nextDeferral.enabled || personalQuiet.enabled) {
                                BackgroundNotificationSyncHelper.scheduleQuietHoursFlush(
                                    context = ctx,
                                    config = personalQuiet,
                                    viewerKey = viewerKey,
                                    teacherDeferral = nextDeferral
                                )
                            }
                            if (!NotificationPreferencesHelper.isWithinQuietHours(personalQuiet) &&
                                !NotificationPreferencesHelper.isWithinDeferralWindow(nextDeferral)
                            ) {
                                flushPendingMorningDigest(ctx, viewerKey, forceEvenIfWithinWindow = false)
                            }
                        }
                    }
                }
            }
        }

        refreshCurrentUser()
        startPeriodicUpdateChecker()
    }

    private var foregroundPresenceFallbackJob: kotlinx.coroutines.Job? = null
    @Volatile
    private var wroteFirestorePresenceThisSession: Boolean = false

    private fun mergePresenceIntoStudents(
        list: List<Student>,
        wsSnap: ClassroomPresenceSnapshot?,
        activeClassId: String?
    ): List<Student> {
        val cleanActiveId = activeClassId?.trim()?.replace(Regex("[^A-Za-z0-9_-]"), "").orEmpty()
        if (wsSnap == null || !wsSnap.isConnected || cleanActiveId.isBlank() || cleanActiveId == "default" || wsSnap.classId != cleanActiveId) {
            return list
        }
        val clockBase = wsSnap.receivedAtLocalMs
        return list.map { student ->
            val baseParents = student.allLinkedParents
            if (baseParents.isEmpty()) return@map student

            val onlineMatches = wsSnap.onlineParents.filter { student.id in it.studentIds }
            val offlineMatches = wsSnap.offlineParents.filter { student.id in it.studentIds }
            if (onlineMatches.isEmpty() && offlineMatches.isEmpty()) return@map student

            var changed = false
            val updatedParents = baseParents.map { p ->
                val emailLower = p.email.trim().lowercase()
                val onlineHit = onlineMatches.firstOrNull { it.email == emailLower }
                if (onlineHit != null) {
                    changed = true
                    p.copy(
                        isOnline = true,
                        lastActiveMillis = clockBase
                    )
                } else {
                    val offlineHit = offlineMatches.firstOrNull { it.email == emailLower }
                    val existingTs = p.lastActiveMillis ?: student.parentLastActiveMillis ?: 0L
                    if (offlineHit != null && offlineHit.lastActiveMillis >= existingTs - 5_000L) {
                        changed = true
                        p.copy(
                            isOnline = false,
                            lastActiveMillis = maxOf(existingTs, offlineHit.lastActiveMillis)
                        )
                    } else p
                }
            }

            if (!changed) return@map student

            val anyOnline = updatedParents.any { it.isOnline }
            val primaryOnline = updatedParents.firstOrNull()?.isOnline ?: anyOnline
            val latestActiveTs = updatedParents.mapNotNull { it.lastActiveMillis }.maxOrNull()
                ?: student.parentLastActiveMillis

            student.copy(
                parentIsOnline = anyOnline || primaryOnline,
                parentLastActiveMillis = latestActiveTs,
                linkedParents = updatedParents
            )
        }
    }

    fun syncLivePresenceSocket(state: BirizUiState = _uiState.value) {
        if (!isAppInForeground || state.isDeleting || repository.isAccountDeleting) {
            PresenceSocketManager.disconnect()
            return
        }
        val classId = state.activeClassRoom?.id?.takeIf { it.isNotBlank() && it != "default" }
            ?: resolveActiveClassId().takeIf { it.isNotBlank() && it != "default" }
        if (classId.isNullOrBlank()) {
            PresenceSocketManager.disconnect()
            return
        }
        when {
            state.currentScreen == ScreenState.TEACHER_DASHBOARD && state.currentRole == UserRole.TEACHER -> {
                PresenceSocketManager.connect(
                    classId = classId,
                    role = "teacher",
                    email = state.currentUser.email,
                    name = state.currentUser.fullName.ifBlank { "Sınıf Öğretmeni" },
                    studentIds = emptyList()
                )
            }
            state.currentScreen == ScreenState.PARENT_PORTAL && state.currentRole == UserRole.PARENT && state.linkedParentStudentIds.isNotEmpty() -> {
                PresenceSocketManager.connect(
                    classId = classId,
                    role = "parent",
                    email = state.currentUser.email.ifBlank { "veli@biriz.app" },
                    name = state.currentUser.fullName.ifBlank { "Öğrenci Velisi" },
                    studentIds = state.linkedParentStudentIds
                )
                val ctx = appContext
                if (ctx != null) {
                    val verKey = "$classId|${state.linkedParentStudentIds.sorted().joinToString(",")}|${BuildConfig.VERSION_CODE}"
                    if (lastRecordedParentAppVersionKey != verKey) {
                        lastRecordedParentAppVersionKey = verKey
                        viewModelScope.launch(Dispatchers.IO) {
                            repository.recordParentAppVersionIfChanged(
                                context = ctx,
                                classroomId = classId,
                                studentIds = state.linkedParentStudentIds,
                                parentEmail = state.currentUser.email
                            )
                        }
                    }
                }
            }
            else -> {
                PresenceSocketManager.disconnect()
            }
        }
    }

    fun onAppForegrounded() {
        val now = System.currentTimeMillis()
        val wasAlreadyForeground = isAppInForeground
        isAppInForeground = true
        backgroundPresenceOfflineJob?.cancel()
        backgroundPresenceOfflineJob = null
        backgroundListenerPauseJob?.cancel()
        backgroundListenerPauseJob = null
        com.example.util.FirestoreListenerHub.onAppForegroundChanged(true)
        val state = _uiState.value
        if (state.isDeleting || repository.isAccountDeleting) return
        if (wasAlreadyForeground && (now - lastForegroundHandledAtMs) < 1500L) {
            return
        }
        lastForegroundHandledAtMs = now
        resumeHibernatedListenersIfNeeded()
        syncLivePresenceSocket(state)

        appContext?.let { ctx ->
            BackgroundNotificationSyncHelper.markAppForegroundActive(ctx, now)
            flushPendingMorningDigest(ctx, currentViewerKey(state), forceEvenIfWithinWindow = false)
            val fgClassId = resolveActiveClassId()
            if (fgClassId.isNotBlank() && fgClassId != "default") {
                val fgViewerKey = currentViewerKey(state)
                val fgViewerDocKey = ChatVisibilityHelper.viewerDocumentKey(
                    state.currentRole == UserRole.TEACHER,
                    state.currentUser.email
                )
                val isParent = state.currentRole == UserRole.PARENT
                viewModelScope.launch {
                    if (!isParent || LibraryRequestPersistenceHelper.hasPendingOutbox(ctx, fgClassId)) {
                        LibraryRequestPersistenceHelper.syncPendingAndRecoverIfNeeded(ctx, fgClassId, force = false)
                    }
                    if (!isParent) {
                        StarRewardPersistenceHelper.flushPendingSyncToFirestore(ctx, fgClassId, force = false)
                    }
                    val (fetched, existsInCloud, mergedReadState) =
                        CommunicationPersistenceHelper.fetchNotificationReadSyncStateIfStale(
                            context = ctx,
                            classId = fgClassId,
                            viewerDocKey = fgViewerDocKey,
                            force = false
                        )
                    if (fetched && existsInCloud && resolveActiveClassId() == fgClassId) {
                        applyRemoteNotificationReadSyncState(ctx, fgClassId, fgViewerKey, mergedReadState)
                    }
                    // Nabız tabanlı tek seferlik tazeleme (meta/activity_pulse paylaşımlı 1 okuma; değişiklik yoksa 0 ek okuma)
                    loadScheduleFromStorage(fgClassId)
                    loadSeatingPlanFromStorage(fgClassId)
                    if (!isParent) {
                        loadGroupMakerFromStorage(fgClassId)
                    }
                }
            }
        }
        evaluateDueScheduledMessages()

        foregroundPresenceFallbackJob?.cancel()
        foregroundPresenceFallbackJob = null
        // Çevrimiçi (yeşil nokta) durumu artık yalnızca ücretsiz Cloudflare WebSocket üzerinden taşınır;
        // Firestore'a online/offline yazması yaparak sınıf genelinde fan-out okuma dalgası oluşturulmaz.
        if (state.currentRole == UserRole.PARENT) {
            if (isParentCommunicationTabActive && isParentChatSubTabActive && !state.activeParentStudentId.isNullOrBlank()) {
                markChatMessagesAsRead(state.activeParentStudentId, viewerIsTeacher = false)
            }
        } else if (state.currentRole == UserRole.TEACHER) {
            if (state.currentScreen == ScreenState.TEACHER_DASHBOARD &&
                state.currentSubPage == DashboardSubPage.ILETISIM_MESAJLAR &&
                !state.activeChatStudentId.isNullOrBlank()
            ) {
                markChatMessagesAsRead(state.activeChatStudentId, viewerIsTeacher = true)
            }
        }
    }

    fun onAppBackgrounded() {
        isAppInForeground = false
        com.example.util.FirestoreListenerHub.onAppForegroundChanged(false)
        appContext?.let { ctx ->
            BackgroundNotificationSyncHelper.markAppForegroundActive(ctx)
        }
        foregroundPresenceFallbackJob?.cancel()
        foregroundPresenceFallbackJob = null
        backgroundPresenceOfflineJob?.cancel()
        backgroundPresenceOfflineJob = null
        wroteFirestorePresenceThisSession = false
        PresenceSocketManager.disconnect()
        if (_uiState.value.isDeleting || repository.isAccountDeleting) return
        lastBackgroundPresenceMs = System.currentTimeMillis()
        // Uygulama arka planda kalırsa tüm canlı Firestore dinleyicilerini uyut
        // (ekran kapalıyken/ağ kopup gelirken sessiz tam yeniden okumaları ve arka plan fan-out'unu sıfırlar).
        val activeClassIdForBg = resolveActiveClassId()
        if (activeClassIdForBg.isNotBlank() && activeClassIdForBg != "default" &&
            !listenersHibernatedInBackground && backgroundListenerPauseJob?.isActive != true
        ) {
            backgroundListenerPauseJob = viewModelScope.launch {
                kotlinx.coroutines.delay(com.example.util.FirestoreListenerHub.BACKGROUND_IDLE_CLOSE_MS)
                if (!isAppInForeground && !_uiState.value.isDeleting && !repository.isAccountDeleting) {
                    hibernateActiveListenersForBackground()
                }
            }
        }
    }

    fun sendTeacherPresenceHeartbeatIfNeeded() {
        val classId = resolveActiveClassId()
        if (PresenceSocketManager.isLiveConnected(classId)) return
        // Yalnızca ücretsiz Cloudflare WebSocket bağlantısını canlı tut; Firestore'a yazma yapma.
        syncLivePresenceSocket()
    }

    fun sendParentPresenceHeartbeatIfNeeded() {
        val classId = resolveActiveClassId()
        if (PresenceSocketManager.isLiveConnected(classId)) return
        syncLivePresenceSocket()
    }

    /**
     * Ekran dönüşü/çıkışında Cloudflare WebSocket kullanıldığından Firestore'a offline yazması yapılmaz.
     */
    fun markTeacherOfflineIfFirestoreUsed() {
        wroteFirestorePresenceThisSession = false
    }

    fun markParentOfflineIfFirestoreUsed() {
        wroteFirestorePresenceThisSession = false
    }

    fun updateTeacherPresence(isOnline: Boolean) {
        val state = _uiState.value
        if (state.currentScreen == ScreenState.GOOGLE_SIGN_IN || state.isDeleting || repository.isAccountDeleting) return
        if (isOnline && !isAppInForeground) return
        if (state.currentRole != UserRole.TEACHER && isOnline) return
        if (!isOnline && state.currentRole != UserRole.TEACHER) return
        val activeClass = state.activeClassRoom ?: return
        val classId = activeClass.id
        if (classId.isBlank() || classId == "default") return

        val nowMillis = System.currentTimeMillis()
        if (isOnline && com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown(nowMillis)) {
            return
        }
        val writeKey = "$classId|$isOnline"
        if (lastTeacherPresenceWriteKey == writeKey && (nowMillis - lastTeacherPresenceWriteMs) < if (isOnline) PRESENCE_ONLINE_WRITE_COOLDOWN_MS else 4_000L) {
            return
        }
        lastTeacherPresenceWriteKey = writeKey
        lastTeacherPresenceWriteMs = nowMillis
        if (isOnline) {
            lastForegroundPresenceMs = nowMillis
        }

        _uiState.value = state.copy(
            activeClassRoom = activeClass.copy(
                teacherIsOnline = isOnline,
                teacherLastActiveMillis = nowMillis
            )
        )

        if (!isOnline) {
            // Çıkış yazmasını hiçbir zaman iptal etme; bekleyen online iş varsa durdur
            if (teacherPresenceJob?.isActive == true) {
                teacherPresenceJob?.cancel()
            }
            teacherPresenceJob = viewModelScope.launch {
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                    if (!_uiState.value.isDeleting && !repository.isAccountDeleting) {
                        repository.updateTeacherPresence(
                            classroomId = classId,
                            isOnline = false
                        )
                    }
                }
            }
        } else {
            teacherPresenceJob?.cancel()
            teacherPresenceJob = viewModelScope.launch {
                if (_uiState.value.isDeleting || repository.isAccountDeleting || !isAppInForeground) return@launch
                repository.updateTeacherPresence(
                    classroomId = classId,
                    isOnline = true
                )
            }
        }
    }

    fun updateParentPresence(isOnline: Boolean) {
        val state = _uiState.value
        if (state.currentScreen == ScreenState.GOOGLE_SIGN_IN || state.isDeleting || repository.isAccountDeleting) return
        if (isOnline && !isAppInForeground) return
        if (state.currentRole != UserRole.PARENT && isOnline) return
        if (!isOnline && state.currentRole != UserRole.PARENT) return
        val linkedIds = state.linkedParentStudentIds
        if (linkedIds.isEmpty()) return
        val classId = resolveActiveClassId()
        if (classId.isBlank() || classId == "default") return
        val email = state.currentUser.email.ifBlank { "veli@biriz.app" }
        val name = state.currentUser.fullName.ifBlank { "Öğrenci Velisi" }

        val nowMillis = System.currentTimeMillis()
        if (isOnline && com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown(nowMillis)) {
            return
        }
        val writeKey = "$classId|${linkedIds.sorted().joinToString(",")}|$isOnline"
        if (lastParentPresenceWriteKey == writeKey && (nowMillis - lastParentPresenceWriteMs) < if (isOnline) PRESENCE_ONLINE_WRITE_COOLDOWN_MS else 4_000L) {
            return
        }
        lastParentPresenceWriteKey = writeKey
        lastParentPresenceWriteMs = nowMillis
        if (isOnline) {
            lastForegroundPresenceMs = nowMillis
        }

        if (!isOnline) {
            if (parentPresenceJob?.isActive == true) {
                parentPresenceJob?.cancel()
            }
            parentPresenceJob = viewModelScope.launch {
                kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                    if (!_uiState.value.isDeleting && !repository.isAccountDeleting) {
                        repository.updateParentPresence(
                            classroomId = classId,
                            studentIds = linkedIds,
                            parentEmail = email,
                            parentName = name,
                            isOnline = false
                        )
                    }
                }
            }
        } else {
            parentPresenceJob?.cancel()
            parentPresenceJob = viewModelScope.launch {
                if (_uiState.value.isDeleting || repository.isAccountDeleting || !isAppInForeground) return@launch
                repository.updateParentPresence(
                    classroomId = classId,
                    studentIds = linkedIds,
                    parentEmail = email,
                    parentName = name,
                    isOnline = true
                )
            }
        }
    }

    private fun saveParentSessionState() {
        if (appContext == null) return
        val state = _uiState.value
        if (state.isDeleting || repository.isAccountDeleting) return
        val prefs = appContext.getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
        val activeClass = state.activeClassRoom
        val activeUid = try { Firebase.auth.currentUser?.uid ?: "" } catch (_: Throwable) { "" }
        val editor = prefs.edit()
            .putString("key_user_uid", activeUid)
            .putString("key_saved_role", state.currentRole.code)
            .putString("key_linked_student_ids", state.linkedParentStudentIds.joinToString(","))
            .putString("key_active_parent_student_id", state.activeParentStudentId ?: "")
            .putString("key_linked_classroom_id", activeClass?.id ?: "")
            .putString("key_user_email", state.currentUser.email)
            .putString("key_user_name", state.currentUser.fullName)
        if (activeClass != null) {
            editor
                .putString("key_classroom_city", activeClass.cityName)
                .putString("key_classroom_district", activeClass.districtName)
                .putString("key_classroom_school", activeClass.schoolName)
                .putInt("key_classroom_grade", activeClass.gradeLevel)
                .putString("key_classroom_section", activeClass.section)
                .putString("key_classroom_teacher_name", activeClass.teacherName)
                .putString("key_classroom_teacher_email", activeClass.teacherEmail)
                .putString("key_classroom_invite_code", activeClass.inviteCode)
        }
        if ((state.currentRole == UserRole.TEACHER || state.currentRole == UserRole.PARENT) &&
            activeClass != null &&
            activeClass.id.isNotBlank() &&
            activeClass.id != "default" &&
            (activeUid.isNotBlank() || state.currentUser.email.isNotBlank())
        ) {
            val existingBookmarks = prefs.getString("key_account_bookmarks_json", "")
            val updatedBookmarks = AuthSessionRoutingHelper.upsertBookmarkJson(
                existingJson = existingBookmarks,
                bookmark = AuthSessionRoutingHelper.AccountSessionBookmark(
                    uid = activeUid,
                    email = state.currentUser.email,
                    roleCode = state.currentRole.code,
                    classId = activeClass.id,
                    cityName = activeClass.cityName,
                    districtName = activeClass.districtName,
                    schoolName = activeClass.schoolName,
                    gradeLevel = activeClass.gradeLevel,
                    section = activeClass.section,
                    teacherName = activeClass.teacherName,
                    teacherEmail = activeClass.teacherEmail,
                    inviteCode = activeClass.inviteCode,
                    linkedStudentIds = state.linkedParentStudentIds
                )
            )
            editor.putString("key_account_bookmarks_json", updatedBookmarks)
        }
        editor.apply()
    }

    /**
     * Kullanıcı programda gezinirken yeni bir sürüm çıktığında
     * anında otomatik olarak algılar (30 saniyede bir periyodik kontrol)
     * hem sistem bildirim çubuğuna bildirim atar hem de uygulama içi bildirim alanını günceller.
     */
    fun startPeriodicUpdateChecker() {
        updateCheckJob?.cancel()
        updateCheckJob = viewModelScope.launch {
            // İlk açılışta 1.5 sn sonra hemen denetle
            delay(1500L)
            while (isActive) {
                checkUpdatesSilently()
                // Program açıkken 10 dakikada bir hafif sürüm denetimi yap (pil/ağ ve GitHub limit dostu)
                delay(10L * 60_000L)
            }
        }
    }

    fun triggerLiveUpdateCheck() {
        viewModelScope.launch {
            checkUpdatesSilently(forceResendNotification = false)
        }
    }

    fun pruneStaleUpdateNotifications(latestCheck: UpdateInfo? = _uiState.value.availableUpdateInfo) {
        val current = _uiState.value.notifications
        val pruned = NotificationLifecycleHelper.pruneStaleUpdateNotifications(
            notifications = current,
            currentVersionCode = BuildConfig.VERSION_CODE,
            currentVersionName = BuildConfig.VERSION_NAME,
            latestCheckInfo = latestCheck
        )
        if (pruned.size != current.size) {
            _uiState.value = _uiState.value.copy(notifications = pruned)
            appContext?.let { ctx ->
                val classId = resolveActiveClassId()
                CommunicationPersistenceHelper.saveNotifications(ctx, classId, pruned, currentViewerKey())
                if (pruned.none { NotificationLifecycleHelper.isUpdateNotification(it) }) {
                    AppUpdateNotificationHelper.cancelUpdateNotification(ctx)
                }
            }
        }
    }

    suspend fun checkUpdatesSilently(forceResendNotification: Boolean = false) {
        val ctx = appContext ?: return
        try {
            val update = AppUpdateManager.checkForUpdates(ctx)
                ?: AppUpdateManager.loadCachedMandatoryFallback(ctx)
            if (update != null && update.isUpdateAvailable) {
                val isMandatory = update.isMandatoryUpdate()
                pruneStaleUpdateNotifications(update)
                syncUpdateNotification(update)
                AppUpdateDownloadController.restoreCachedUpdateIfReady(ctx, update)
                val bg = AppUpdateDownloadController.state.value
                val isDownloadingOrReady = (bg is BackgroundUpdateState.Downloading && bg.info.latestVersionCode == update.latestVersionCode) ||
                    (bg is BackgroundUpdateState.ReadyToInstall && bg.info.latestVersionCode == update.latestVersionCode) ||
                    (bg is BackgroundUpdateState.Installing && bg.info.latestVersionCode == update.latestVersionCode) ||
                    (bg is BackgroundUpdateState.InstallAttention && bg.info.latestVersionCode == update.latestVersionCode)
                val currentUi = _uiState.value
                val canAutoPromptOnScreen = !currentUi.isDeleting &&
                    (isMandatory || (currentUi.currentScreen != ScreenState.GOOGLE_SIGN_IN && !isDownloadingOrReady))
                val shouldAutoOpenDialog = canAutoPromptOnScreen &&
                    AppUpdateManager.shouldAutoOpenUpdateDialogNow(ctx, update)
                if (shouldAutoOpenDialog) {
                    AppUpdateManager.markUpdateDialogAutoPrompted(ctx, update.latestVersionCode)
                }
                val bannerDismissed = if (isMandatory) {
                    false
                } else {
                    AppUpdateManager.isUpdateBannerCurrentlyDismissed(ctx, update)
                }
                _uiState.value = _uiState.value.copy(
                    availableUpdateInfo = update,
                    isUpdateBannerDismissed = bannerDismissed,
                    isGlobalUpdateDialogOpen = _uiState.value.isGlobalUpdateDialogOpen || shouldAutoOpenDialog
                )
                val isAppUpdateNotifEnabled = NotificationPreferencesHelper.isCategoryEnabled(
                    _uiState.value.notificationPreferences,
                    NotificationCategory.APP_UPDATES
                )
                // Uygulama ön plandayken zaten üst banner / güncelleme penceresi görünür; çift bildirim yağmuru yaratma
                val shouldPostSystemNotif = forceResendNotification ||
                    (!AppUpdateDownloadController.isAppInForeground && isAppUpdateNotifEnabled)
                if (!isDownloadingOrReady && shouldPostSystemNotif) {
                    AppUpdateNotificationHelper.showUpdateNotification(ctx, update, forceResend = forceResendNotification)
                }
            } else {
                if (update != null && !update.isUpdateAvailable) {
                    _uiState.value = _uiState.value.copy(availableUpdateInfo = null)
                }
                pruneStaleUpdateNotifications(update)
            }
        } catch (_: Exception) {
            pruneStaleUpdateNotifications(null)
        }
    }

    private fun syncUpdateNotification(update: UpdateInfo) {
        if (!update.isUpdateAvailable) {
            pruneStaleUpdateNotifications(update)
            return
        }
        val ctx = appContext ?: return
        val updateNotifId = "app_update_${update.latestVersionCode}"
        val cleanedNotifs = NotificationLifecycleHelper.pruneStaleUpdateNotifications(
            notifications = _uiState.value.notifications,
            currentVersionCode = BuildConfig.VERSION_CODE,
            currentVersionName = BuildConfig.VERSION_NAME,
            latestCheckInfo = update
        )
        val isAppUpdateNotifEnabled = NotificationPreferencesHelper.isCategoryEnabled(
            _uiState.value.notificationPreferences,
            NotificationCategory.APP_UPDATES
        )
        if (cleanedNotifs.none { it.id == updateNotifId } && isAppUpdateNotifEnabled) {
            val releaseItems = update.parsedReleaseItems().take(3)
            val bulletText = releaseItems.joinToString("\n") { "• ${it.title}: ${it.summary}" }
            val notifMessage = when {
                bulletText.isNotBlank() -> bulletText
                update.releaseTitle.isNotBlank() -> "${update.releaseTitle}. Dokunarak güncelleyebilirsiniz."
                else -> "Yeni sürüm kullanıma hazır. Dokunarak yenilikleri inceleyin ve güncelleyin."
            }
            val notifTitle = if (update.releaseTitle.isNotBlank()) {
                "🚀 v${update.latestVersionName} — ${update.releaseTitle}"
            } else {
                "🚀 Yeni Güncelleme Yayında! (v${update.latestVersionName})"
            }
            val updateNotif = BirizNotification(
                id = updateNotifId,
                title = notifTitle,
                message = notifMessage,
                timestamp = System.currentTimeMillis(),
                type = NotificationType.APP_UPDATE,
                targetSubPageName = "APP_UPDATE",
                targetId = update.latestVersionCode.toString(),
                isRead = false
            )
            val updatedList = listOf(updateNotif) + cleanedNotifs
            _uiState.value = _uiState.value.copy(notifications = updatedList)
            val classId = resolveActiveClassId()
            CommunicationPersistenceHelper.saveNotifications(ctx, classId, updatedList, currentViewerKey())
        } else if (cleanedNotifs.size != _uiState.value.notifications.size) {
            _uiState.value = _uiState.value.copy(notifications = cleanedNotifs)
            val classId = resolveActiveClassId()
            CommunicationPersistenceHelper.saveNotifications(ctx, classId, cleanedNotifs, currentViewerKey())
        }
    }

    fun onManualUpdateDiscovered(update: UpdateInfo) {
        if (update.isUpdateAvailable) {
            _uiState.value = _uiState.value.copy(
                availableUpdateInfo = update,
                isUpdateBannerDismissed = false
            )
            pruneStaleUpdateNotifications(update)
            syncUpdateNotification(update)
        } else {
            _uiState.value = _uiState.value.copy(availableUpdateInfo = null)
            pruneStaleUpdateNotifications(update)
        }
    }

    fun openGlobalUpdateDialog(
        info: UpdateInfo? = null,
        autoStartDownload: Boolean = false,
        forceCheck: Boolean = false
    ) {
        _uiState.value = _uiState.value.copy(
            isGlobalUpdateDialogOpen = true,
            isAutoDownloadOnOpen = autoStartDownload,
            availableUpdateInfo = if (forceCheck) null else (info ?: _uiState.value.availableUpdateInfo)
        )
    }

    fun dismissGlobalUpdateDialog(force: Boolean = false) {
        val currentUpdate = _uiState.value.availableUpdateInfo
        if (!force && currentUpdate?.isUpdateAvailable == true && currentUpdate.isMandatoryUpdate()) {
            return
        }
        _uiState.value = _uiState.value.copy(isGlobalUpdateDialogOpen = false, isAutoDownloadOnOpen = false)
    }

    fun startDirectUpdate(context: Context, info: UpdateInfo? = _uiState.value.availableUpdateInfo) {
        val mandatoryHere = info?.isUpdateAvailable == true && info.isMandatoryUpdate()
        if (mandatoryHere) {
            _uiState.value = _uiState.value.copy(isGlobalUpdateDialogOpen = true)
        } else {
            dismissGlobalUpdateDialog(force = true)
        }
        if (info != null && info.isUpdateAvailable) {
            AppUpdateNotificationHelper.cancelUpdateNotification(context)
            AppUpdateDownloadController.startDownload(context, info)
        } else {
            viewModelScope.launch {
                val ctx = appContext ?: context.applicationContext
                val update = AppUpdateManager.checkForUpdates(ctx)
                if (update != null && update.isUpdateAvailable) {
                    val isMandatoryUpdate = update.isMandatoryUpdate()
                    _uiState.value = _uiState.value.copy(
                        availableUpdateInfo = update,
                        isUpdateBannerDismissed = false,
                        isGlobalUpdateDialogOpen = _uiState.value.isGlobalUpdateDialogOpen || isMandatoryUpdate
                    )
                    pruneStaleUpdateNotifications(update)
                    syncUpdateNotification(update)
                    AppUpdateNotificationHelper.cancelUpdateNotification(ctx)
                    AppUpdateDownloadController.startDownload(ctx, update)
                }
            }
        }
    }

    fun dismissUpdateBanner() {
        val currentUpdate = _uiState.value.availableUpdateInfo
        if (currentUpdate?.isUpdateAvailable == true && currentUpdate.isMandatoryUpdate()) {
            return
        }
        appContext?.let { ctx ->
            currentUpdate?.latestVersionCode?.takeIf { it > 0 }?.let { versionCode ->
                AppUpdateManager.markUpdateBannerDismissed(ctx, versionCode)
            }
        }
        _uiState.value = _uiState.value.copy(isUpdateBannerDismissed = true)
    }

    fun checkUpdatesNow(onResult: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            val ctx = appContext ?: return@launch
            try {
                val update = AppUpdateManager.checkForUpdates(ctx)
                if (update != null && update.isUpdateAvailable) {
                    _uiState.value = _uiState.value.copy(
                        availableUpdateInfo = update,
                        isGlobalUpdateDialogOpen = true
                    )
                    pruneStaleUpdateNotifications(update)
                    syncUpdateNotification(update)
                    AppUpdateDownloadController.restoreCachedUpdateIfReady(ctx, update)
                    onResult?.invoke(true)
                } else {
                    if (update != null && !update.isUpdateAvailable) {
                        _uiState.value = _uiState.value.copy(availableUpdateInfo = null)
                    }
                    pruneStaleUpdateNotifications(update)
                    onResult?.invoke(false)
                }
            } catch (_: Exception) {
                pruneStaleUpdateNotifications(null)
                onResult?.invoke(false)
            }
        }
    }

    fun loadScheduleFromStorage(
        classId: String = resolveActiveClassId(),
        resetDayToToday: Boolean = false,
        attachCloudListener: Boolean = false
    ) {
        val ctx = appContext ?: return
        val savedConfig = SchedulePersistenceHelper.loadScheduleConfig(ctx, classId)
        val savedLessons = SchedulePersistenceHelper.loadScheduleLessons(ctx, classId)
        val targetDay = if (resetDayToToday) {
            ScheduleHelper.getDefaultScheduleDayKey()
        } else {
            _uiState.value.activeScheduleDay
        }

        if (savedConfig != null || savedLessons != null || resetDayToToday) {
            _uiState.value = _uiState.value.copy(
                scheduleConfig = savedConfig ?: _uiState.value.scheduleConfig,
                scheduleLessons = savedLessons ?: _uiState.value.scheduleLessons,
                activeScheduleDay = targetDay
            )
        }

        // Ders programı dönem boyunca nadiren değiştiği için:
        // - Yalnızca Firestore tabanlı Akıllı Tahta canlı aynası bağlıyken anlık dinleyici açılır.
        // - Öğretmen ve Veli ekranlarında kalıcı snapshot listener yerine `meta/activity_pulse`
        //   destekli tek seferlik `.get()` kullanılır (değişiklik yoksa 0 okuma, değişiklikte anında çeker).
        val stateSnapshot = _uiState.value
        val isSmartBoardActive = stateSnapshot.currentRole != UserRole.PARENT &&
            !SmartBoardHelper.getSavedSessionCode(ctx).isNullOrBlank() &&
            !SmartBoardHelper.isCloudflareActive(ctx)
        val shouldAttachCloud = attachCloudListener || isSmartBoardActive

        if (!shouldAttachCloud) {
            if (scheduleListenerRegistration != null) {
                scheduleListenerRegistration?.remove()
                scheduleListenerRegistration = null
                observedScheduleClassId = null
            }
            SchedulePersistenceHelper.syncScheduleFromFirestoreIfStale(
                context = ctx,
                classId = classId,
                onUpdatedAtMillis = { updatedAtMs ->
                    if (updatedAtMs > 0L) latestScheduleUpdatedAtMs = updatedAtMs
                }
            ) { cloudConfig, cloudLessons ->
                if (cloudConfig != null || cloudLessons != null) {
                    hasCloudSchedule = true
                    _uiState.value = _uiState.value.copy(
                        scheduleConfig = cloudConfig ?: _uiState.value.scheduleConfig,
                        scheduleLessons = cloudLessons ?: _uiState.value.scheduleLessons
                    )
                    evaluateActivityNotifications(classId)
                }
            }
            return
        }

        if (scheduleListenerRegistration != null && observedScheduleClassId == classId) {
            return
        }
        scheduleListenerRegistration?.remove()
        observedScheduleClassId = classId
        scheduleListenerRegistration = SchedulePersistenceHelper.observeFirestoreSchedule(
            context = ctx,
            classId = classId,
            onUpdatedAtMillis = { updatedAtMs ->
                if (updatedAtMs > 0L) latestScheduleUpdatedAtMs = updatedAtMs
            }
        ) { cloudConfig, cloudLessons ->
            if (cloudConfig != null || cloudLessons != null) {
                hasCloudSchedule = true
                _uiState.value = _uiState.value.copy(
                    scheduleConfig = cloudConfig ?: _uiState.value.scheduleConfig,
                    scheduleLessons = cloudLessons ?: _uiState.value.scheduleLessons
                )
                evaluateActivityNotifications(classId)
            }
        }
    }

    fun loadSeatingPlanFromStorage(
        classId: String = resolveActiveClassId(),
        attachCloudListener: Boolean = false
    ) {
        val ctx = appContext ?: return
        val currentStudents = repository.students.value
        val savedPlan = SeatingPlanPersistenceHelper.loadActivePlan(ctx, classId)
        val savedConfig = SeatingPlanPersistenceHelper.loadSeatingConfig(ctx, classId)
        if (savedPlan != null) {
            val reconciled = SeatingPlanHelper.reconcileAndSanitizePlan(savedPlan, currentStudents)
            _uiState.value = _uiState.value.copy(seatingPlanState = reconciled)
        } else if (savedConfig != null) {
            _uiState.value = _uiState.value.copy(
                seatingPlanState = _uiState.value.seatingPlanState.copy(config = savedConfig)
            )
        }

        // Oturma planı haftada/ayda bir değiştiğinden:
        // - Yalnızca Firestore tabanlı Akıllı Tahta canlı aynası bağlıyken canlı dinleyici açılır.
        // - Öğretmen ve Veli ekranlarında kalıcı snapshot listener yerine nabız destekli tek seferlik `.get()` kullanılır.
        val stateSnapshot = _uiState.value
        val isSmartBoardActive = stateSnapshot.currentRole != UserRole.PARENT &&
            !SmartBoardHelper.getSavedSessionCode(ctx).isNullOrBlank() &&
            !SmartBoardHelper.isCloudflareActive(ctx)
        val shouldAttachCloud = attachCloudListener || isSmartBoardActive

        if (!shouldAttachCloud) {
            if (seatingPlanListenerRegistration != null) {
                seatingPlanListenerRegistration?.remove()
                seatingPlanListenerRegistration = null
                observedSeatingClassId = null
            }
            SeatingPlanPersistenceHelper.syncActivePlanFromFirestoreIfStale(
                context = ctx,
                classId = classId,
                onUpdatedAtMillis = { updatedAtMs ->
                    if (updatedAtMs > 0L) latestSeatingUpdatedAtMs = updatedAtMs
                }
            ) { cloudPlan ->
                hasCloudSeating = true
                val reconciledCloud = SeatingPlanHelper.reconcileAndSanitizePlan(cloudPlan, repository.students.value)
                _uiState.value = _uiState.value.copy(seatingPlanState = reconciledCloud)
                evaluateActivityNotifications(classId)
            }
            return
        }
        if (seatingPlanListenerRegistration != null && observedSeatingClassId == classId) {
            return
        }

        // Firestore üzerinden anlık canlı oturma planı senkronizasyonu (SSOT - yerel config bulutu ezmez)
        seatingPlanListenerRegistration?.remove()
        observedSeatingClassId = classId
        seatingPlanListenerRegistration = SeatingPlanPersistenceHelper.observeActivePlanFromFirestore(
            context = ctx,
            classId = classId,
            onUpdatedAtMillis = { updatedAtMs ->
                if (updatedAtMs > 0L) latestSeatingUpdatedAtMs = updatedAtMs
            }
        ) { cloudPlan ->
            hasCloudSeating = true
            val reconciledCloud = SeatingPlanHelper.reconcileAndSanitizePlan(cloudPlan, repository.students.value)
            _uiState.value = _uiState.value.copy(seatingPlanState = reconciledCloud)
            evaluateActivityNotifications(classId)
        }
    }

    fun loadGroupMakerFromStorage(
        classId: String = resolveActiveClassId(),
        attachCloudListener: Boolean = false
    ) {
        val ctx = appContext ?: return
        val saved = GroupMakerPersistenceHelper.loadState(ctx, classId)
        if (saved != null) {
            _uiState.value = _uiState.value.copy(groupMakerState = saved)
        }

        // Veli ekranında Grup Oluşturma özelliği bulunmadığından Veli rolünde bulut sorgusu yapılmaz.
        // Öğretmen rolünde Akıllı Tahta yoksa nabız destekli tek seferlik `.get()` ile eşitlenir.
        val stateSnapshot = _uiState.value
        if (stateSnapshot.currentRole == UserRole.PARENT) {
            groupMakerListenerRegistration?.remove()
            groupMakerListenerRegistration = null
            observedGroupMakerClassId = null
            return
        }
        val isSmartBoardActive = !SmartBoardHelper.getSavedSessionCode(ctx).isNullOrBlank() &&
            !SmartBoardHelper.isCloudflareActive(ctx)
        val shouldAttachCloud = attachCloudListener || isSmartBoardActive

        if (!shouldAttachCloud) {
            if (groupMakerListenerRegistration != null) {
                groupMakerListenerRegistration?.remove()
                groupMakerListenerRegistration = null
                observedGroupMakerClassId = null
            }
            GroupMakerPersistenceHelper.syncGroupsFromFirestoreIfStale(
                context = ctx,
                classId = classId,
                onUpdatedAtMillis = { updatedAtMs ->
                    if (updatedAtMs > 0L) latestGroupsUpdatedAtMs = updatedAtMs
                }
            ) { cloudGroups ->
                hasCloudGroups = true
                _uiState.value = _uiState.value.copy(groupMakerState = cloudGroups)
                if (cloudGroups.groups.isNotEmpty()) {
                    evaluateActivityNotifications(classId)
                }
            }
            return
        }
        if (groupMakerListenerRegistration != null && observedGroupMakerClassId == classId) {
            return
        }

        groupMakerListenerRegistration?.remove()
        observedGroupMakerClassId = classId
        groupMakerListenerRegistration = GroupMakerPersistenceHelper.observeFirestoreGroups(
            context = ctx,
            classId = classId,
            onUpdatedAtMillis = { updatedAtMs ->
                if (updatedAtMs > 0L) latestGroupsUpdatedAtMs = updatedAtMs
            }
        ) { cloudGroups ->
            hasCloudGroups = true
            _uiState.value = _uiState.value.copy(groupMakerState = cloudGroups)
            if (cloudGroups.groups.isNotEmpty()) {
                evaluateActivityNotifications(classId)
            }
        }
    }

    private fun persistGroupMakerState(state: GroupMakerState) {
        val ctx = appContext ?: return
        val classId = resolveActiveClassId()
        GroupMakerPersistenceHelper.saveState(ctx, classId, state)
        triggerSmartBoardSync(groupMaker = state)
    }

    fun loadCommunicationFromStorage(classId: String = resolveActiveClassId()) {
        val ctx = appContext ?: return
        val currentStudents = repository.students.value
        val stateSnapshot = _uiState.value
        val viewerKey = currentViewerKey(stateSnapshot)
        val viewerIsTeacher = stateSnapshot.currentRole == UserRole.TEACHER
        val viewerDocKey = ChatVisibilityHelper.viewerDocumentKey(viewerIsTeacher, stateSnapshot.currentUser.email)

        val loadedAnnouncements = CommunicationPersistenceHelper.loadAnnouncements(ctx, classId, currentStudents)
        val loadedMessages = CommunicationPersistenceHelper.loadChatMessages(ctx, classId, currentStudents)
        val existingUpdateNotifs = stateSnapshot.notifications.filter { NotificationLifecycleHelper.isUpdateNotification(it) }
        val loadedNotifications = CommunicationPersistenceHelper.loadNotifications(ctx, classId, viewerKey)
        val hadLocalActivityHistory = CommunicationPersistenceHelper.hasSavedActivityNotificationState(ctx, classId, viewerKey) ||
            loadedNotifications.isNotEmpty()
        val localReadSync = CommunicationPersistenceHelper.loadNotificationReadSyncState(ctx, classId, viewerDocKey)
        notificationReadSyncState = NotificationLifecycleHelper.mergeReadSyncState(notificationReadSyncState, localReadSync)
        val hadLocalSyncHistory = hadLocalActivityHistory ||
            localReadSync.readAllBeforeMs > 0L ||
            localReadSync.baselineMs > 0L

        val rawMerged = (existingUpdateNotifs + loadedNotifications).distinctBy { it.id }
        val prunedUpdates = NotificationLifecycleHelper.pruneStaleUpdateNotifications(
            notifications = rawMerged,
            currentVersionCode = BuildConfig.VERSION_CODE,
            currentVersionName = BuildConfig.VERSION_NAME,
            latestCheckInfo = stateSnapshot.availableUpdateInfo
        )
        val prunedDismissed = NotificationLifecycleHelper.pruneDismissedNotifications(prunedUpdates, notificationReadSyncState)
        val prunedNotifications = NotificationLifecycleHelper.sanitizeNotificationsForViewer(
            notifications = prunedDismissed,
            viewerIsTeacher = viewerIsTeacher,
            viewerIsParent = stateSnapshot.currentRole == UserRole.PARENT,
            linkedParentStudentIds = stateSnapshot.linkedParentStudentIds,
            currentUserEmail = stateSnapshot.currentUser.email,
            messagesById = loadedMessages.associateBy { it.id }
        )
        if (prunedNotifications != loadedNotifications) {
            val removedNotifs = loadedNotifications.filterNot { old -> prunedNotifications.any { it.id == old.id } }
            CommunicationPersistenceHelper.saveNotifications(ctx, classId, prunedNotifications, viewerKey)
            if (removedNotifs.isNotEmpty()) {
                SystemActivityNotificationHelper.cancelNotifications(ctx, removedNotifs.map { it.id })
                removedNotifs
                    .filter { it.type == NotificationType.MESSAGE && !it.targetId.isNullOrBlank() }
                    .mapNotNull { it.targetId }
                    .distinct()
                    .forEach { sId -> ChatNotificationHelper.cancelMessageNotification(ctx, sId) }
            }
            if (prunedNotifications.none { NotificationLifecycleHelper.isUpdateNotification(it) }) {
                AppUpdateNotificationHelper.cancelUpdateNotification(ctx)
            }
        }

        if (loadedNotifiedClassId != classId) {
            loadedNotifiedClassId = classId
            processedNotifMessageIds.clear()
            processedNotifMessageIds.addAll(CommunicationPersistenceHelper.loadNotifiedMessageIds(ctx, classId))
            processedNotifMessageIds.addAll(notificationReadSyncState.dismissedMessageIds)
            knownMessageIds.clear()
            previousChatReactions = null
            previousChatReactionsScopeKey = null
        }
        rawChatMessages = loadedMessages
        knownMessageIds.addAll(loadedMessages.map { it.id })

        val prevClearStateKey = loadedClearStateKey
        loadedClearStateKey = "$classId|$viewerDocKey"
        chatClearTimestamps = CommunicationPersistenceHelper.loadChatClearTimestamps(ctx, classId, viewerDocKey)

        _uiState.value = _uiState.value.copy(
            announcements = loadedAnnouncements,
            chatMessages = filterMessagesForCurrentViewer(rawChatMessages, _uiState.value, chatClearTimestamps),
            notifications = prunedNotifications
        )
        evaluateDueScheduledMessages()
        _uiState.value.availableUpdateInfo?.let { syncUpdateNotification(it) }

        val prevObservedNotificationClassId = observedNotificationClassId
        val classChanged = prevObservedNotificationClassId != classId
        val switchedObservedClass = !prevObservedNotificationClassId.isNullOrBlank() &&
            prevObservedNotificationClassId != "default" &&
            prevObservedNotificationClassId != classId
        if (classChanged) {
            observedNotificationClassId = classId
            hasCloudAnnouncements = false
            hasCloudStars = false
            hasCloudBooks = false
            hasCloudReadingRecords = false
            hasCloudTournaments = false
            hasCloudSchedule = false
            hasCloudSeating = false
            hasCloudGroups = false
            hasCloudStudents = currentStudents.isNotEmpty()
            hasCloudNotificationReadState = (classId == "default")
            hasBootstrappedCloudReadState = false
            latestScheduleUpdatedAtMs = 0L
            latestSeatingUpdatedAtMs = 0L
            latestGroupsUpdatedAtMs = 0L
            loadedCloudMatchTournamentIds.clear()
            latestMatchesByTournament.clear()
            pendingPollVotes.clear()
            previousActivitySnapshot = null
            previousTeacherStudentsSnapshot = null
            previousTeacherAnnouncements = null
            previousChatReactions = null
            previousChatReactionsScopeKey = null
            clearActivityListeners()
        }

        seedLocalActivitySnapshotsIfNeeded(ctx, classId, forceAllLocal = classChanged)
        evaluateActivityNotifications(classId, forceReloadViewerNotifications = true)

        val readStateKey = "$classId|$viewerDocKey"
        val prevReadStateKey = loadedReadStateKey
        val readStateKeyChanged = prevReadStateKey != readStateKey
        val switchedReadStateKey = !prevReadStateKey.isNullOrBlank() && prevReadStateKey != readStateKey
        if (classChanged || readStateKeyChanged || !hasCloudNotificationReadState) {
            notificationReadStateListener?.remove()
            notificationReadStateListener = null
            notificationReadStateGateJob?.cancel()
            notificationReadStateGateJob = null
            loadedReadStateKey = readStateKey
            hasBootstrappedCloudReadState = false
            previousChatReactions = null
            previousChatReactionsScopeKey = null

            if (classId == "default") {
                hasCloudNotificationReadState = true
            } else {
                hasCloudNotificationReadState = false
                notificationReadStateGateJob = viewModelScope.launch {
                    delay(3_000L)
                    if (!hasCloudNotificationReadState && loadedReadStateKey == readStateKey) {
                        hasCloudNotificationReadState = true
                        evaluateActivityNotifications(classId)
                        if (rawChatMessages.isNotEmpty()) {
                            handleIncomingChatMessagesSnapshot(classId, rawChatMessages)
                        }
                    }
                }
                // Kalıcı snapshot listener açmak yerine tek seferlik TTL önbellekli `.get()` ile eşitle
                // (aynı cihazdaki bildirim okundu işaretlemelerinde yankı okuması üretmez).
                viewModelScope.launch {
                    val (fetchedFromCloud, existsInCloud, mergedFromCloud) =
                        CommunicationPersistenceHelper.fetchNotificationReadSyncStateIfStale(
                            context = ctx,
                            classId = classId,
                            viewerDocKey = viewerDocKey,
                            force = switchedObservedClass || switchedReadStateKey
                        )
                    if (loadedReadStateKey != readStateKey) return@launch
                    notificationReadStateGateJob?.cancel()
                    notificationReadStateGateJob = null
                    val now = System.currentTimeMillis()
                    val resolvedState = if (fetchedFromCloud && !existsInCloud && !hasBootstrappedCloudReadState) {
                        hasBootstrappedCloudReadState = true
                        val bootstrapped = if (hadLocalSyncHistory) {
                            val currentBell = _uiState.value.notifications
                            val currentlyUnreadKeys = currentBell.mapNotNull { notif ->
                                if (notif.id.startsWith("notif_")) notif.id.removePrefix("notif_").takeIf { it.isNotBlank() } else null
                            }.toSet()
                            val alreadyHandledSeen = seenActivityEventKeys - currentlyUnreadKeys
                            val readAllCutoff = if (currentBell.isEmpty()) {
                                maxOf(mergedFromCloud.readAllBeforeMs, activityBaselineTimestampMs, now)
                            } else {
                                mergedFromCloud.readAllBeforeMs
                            }
                            NotificationLifecycleHelper.mergeReadSyncState(
                                mergedFromCloud,
                                NotificationReadSyncState(
                                    readAllBeforeMs = readAllCutoff,
                                    baselineMs = maxOf(activityBaselineTimestampMs, readAllCutoff),
                                    seenEventKeys = alreadyHandledSeen,
                                    dismissedMessageIds = processedNotifMessageIds
                                )
                            )
                        } else {
                            // Yeni cihazda ilk giriş ve bulutta henüz okundu kaydı yoksa geçmiş bildirimleri yağdırma
                            NotificationLifecycleHelper.mergeReadSyncState(
                                mergedFromCloud,
                                NotificationReadSyncState(
                                    readAllBeforeMs = now,
                                    baselineMs = now
                                )
                            )
                        }
                        CommunicationPersistenceHelper.updateNotificationReadSyncStateInFirestore(
                            context = ctx,
                            classId = classId,
                            viewerDocKey = viewerDocKey,
                            state = bootstrapped
                        )
                        bootstrapped
                    } else {
                        if (existsInCloud || !fetchedFromCloud) {
                            hasBootstrappedCloudReadState = true
                        }
                        mergedFromCloud
                    }

                    val wasGated = !hasCloudNotificationReadState
                    applyRemoteNotificationReadSyncState(ctx, classId, viewerKey, resolvedState)
                    hasCloudNotificationReadState = true
                    if (wasGated) {
                        evaluateActivityNotifications(classId)
                        if (rawChatMessages.isNotEmpty()) {
                            handleIncomingChatMessagesSnapshot(classId, rawChatMessages)
                        }
                    }
                }
            }
        }

        val clearCacheKey = "$classId|$viewerDocKey"
        val switchedClearStateKey = !prevClearStateKey.isNullOrBlank() && prevClearStateKey != clearCacheKey
        if (classChanged || prevClearStateKey != clearCacheKey) {
            loadedClearStateKey = clearCacheKey
            communicationClearStateListener?.remove()
            communicationClearStateListener = null
            viewModelScope.launch {
                val mergedClearMap = CommunicationPersistenceHelper.fetchChatClearTimestampsFromFirestoreIfStale(
                    context = ctx,
                    classId = classId,
                    viewerDocKey = viewerDocKey,
                    force = switchedObservedClass || switchedClearStateKey
                )
                if (loadedClearStateKey == clearCacheKey) {
                    chatClearTimestamps = mergedClearMap
                    val visible = filterMessagesForCurrentViewer(rawChatMessages, _uiState.value, mergedClearMap)
                    if (_uiState.value.chatMessages != visible) {
                        _uiState.value = _uiState.value.copy(chatMessages = visible)
                    }
                }
            }
        }

        if (classChanged || communicationAnnouncementsListener == null) {
            if (classChanged) {
                latestAnnouncementReceipts = emptyMap()
                loadedOlderAnnouncements = emptyList()
                olderAnnouncementsExhausted = false
            }
            // Firestore üzerinden anlık canlı duyuru ve anket senkronizasyonu (açılışta son 5 duyuru;
            // daha eskiler kullanıcı "Daha eski duyuruları yükle"ye bastıkça 5'er 5'er getirilir)
            communicationAnnouncementsListener?.remove()
            communicationAnnouncementsListener = CommunicationPersistenceHelper.observeFirestoreAnnouncements(
                context = ctx,
                classId = classId,
                limitCount = CommunicationPersistenceHelper.LIVE_ANNOUNCEMENTS_WINDOW_LIMIT
            ) { cloudAnnouncements ->
                val mergedLiveAndOlder = CommunicationPersistenceHelper.mergeLiveAndOlderAnnouncements(
                    liveAnnouncements = cloudAnnouncements,
                    olderAnnouncements = loadedOlderAnnouncements
                )
                val allVisibleIds = mergedLiveAndOlder.map { it.id }.toSet()
                pendingPollVotes.entries.removeAll { it.value.announcementId !in allVisibleIds }
                val reconciledRaw = mergedLiveAndOlder.map { ann ->
                    val matchingPending = pendingPollVotes.entries
                        .filter { it.value.announcementId == ann.id }
                        .map { it.key to it.value }
                    var updatedAnn = ann
                    if (matchingPending.isNotEmpty() && updatedAnn.poll != null) {
                        matchingPending.forEach { (pendingKey, pending) ->
                            val currentPoll = updatedAnn.poll ?: return@forEach
                            val alreadyInCloud = AnnouncementIdentityHelper.hasVotedInPoll(
                                poll = currentPoll,
                                voterAliases = pending.voterAliases + pending.voterLabel,
                                voterAccountKeys = pending.voterAccountKeys,
                                activeStudent = pending.student
                            )
                            if (alreadyInCloud) {
                                pendingPollVotes.remove(pendingKey)
                            } else {
                                val mergedPoll = AnnouncementIdentityHelper.applySingleVote(
                                    poll = currentPoll,
                                    optionId = pending.optionId,
                                    voterLabel = pending.voterLabel,
                                    voterAliases = pending.voterAliases,
                                    voterAccountKeys = pending.voterAccountKeys,
                                    activeStudent = pending.student
                                )
                                if (mergedPoll != null) {
                                    updatedAnn = updatedAnn.copy(poll = mergedPoll)
                                }
                            }
                        }
                    }
                    updatedAnn
                }
                val reconciled = if (_uiState.value.currentRole == UserRole.TEACHER && latestAnnouncementReceipts.isNotEmpty()) {
                    CommunicationPersistenceHelper.mergeAnnouncementReadReceipts(reconciledRaw, latestAnnouncementReceipts)
                } else {
                    reconciledRaw
                }
                latestAnnouncements = reconciled
                hasCloudAnnouncements = true
                val mayHaveMoreOlder = !olderAnnouncementsExhausted &&
                    cloudAnnouncements.size >= CommunicationPersistenceHelper.LIVE_ANNOUNCEMENTS_WINDOW_LIMIT.toInt()
                _uiState.value = _uiState.value.copy(
                    announcements = reconciled,
                    hasMoreOlderAnnouncements = mayHaveMoreOlder
                )
                evaluateActivityNotifications(classId)
            }
        }

        val currentRoleForSync = _uiState.value.currentRole
        if (currentRoleForSync == UserRole.TEACHER) {
            if (classChanged || announcementReceiptsListener == null) {
                announcementReceiptsListener?.remove()
                announcementReceiptsListener = CommunicationPersistenceHelper.observeFirestoreAnnouncementReadReceiptsForTeacher(
                    context = ctx,
                    classId = classId,
                    limitCount = CommunicationPersistenceHelper.LIVE_ANNOUNCEMENTS_WINDOW_LIMIT
                ) { externalReceipts ->
                    // Daha eski yüklenen duyuruların çekilmiş raporlarını koruyarak canlı 5 raporu birleştir
                    latestAnnouncementReceipts = latestAnnouncementReceipts + externalReceipts
                    val currentAnns = if (latestAnnouncements.isNotEmpty()) latestAnnouncements else _uiState.value.announcements
                    val merged = CommunicationPersistenceHelper.mergeAnnouncementReadReceipts(currentAnns, latestAnnouncementReceipts)
                    if (merged != currentAnns) {
                        latestAnnouncements = merged
                        _uiState.value = _uiState.value.copy(announcements = merged)
                        CommunicationPersistenceHelper.saveAnnouncementsLocalOnly(ctx, classId, merged)
                    }
                }
            }
        } else {
            announcementReceiptsListener?.remove()
            announcementReceiptsListener = null
            latestAnnouncementReceipts = emptyMap()
        }

        val parentScopedIds = if (currentRoleForSync == UserRole.PARENT) {
            _uiState.value.linkedParentStudentIds.filter { it.isNotBlank() }.distinct().sorted()
        } else {
            emptyList()
        }
        val desiredScopedKey = "$classId|${currentRoleForSync.name}|${parentScopedIds.joinToString(",")}"

        if (classChanged || observedChatListenerScopeKey != desiredScopedKey ||
            (communicationMessagesListener == null && (currentRoleForSync != UserRole.PARENT || parentScopedIds.isNotEmpty()))
        ) {
            // Firestore üzerinden anlık iki yönlü öğretmen-veli canlı mesajlaşma senkronizasyonu:
            // Veli rolü yalnızca kendi bağlı öğrencilerinin mesajlarını dinler (tüm sınıfın 250 mesajını
            // ve diğer velilerin mesajlarındaki fan-out okumalarını tüketmez).
            communicationMessagesListener?.remove()
            communicationMessagesListener = null
            parentLoadedOlderMessages = emptyList()
            parentOlderMessagesExhausted = false
            observedChatListenerScopeKey = desiredScopedKey
            communicationMessagesListener = when {
                currentRoleForSync == UserRole.PARENT && parentScopedIds.isNotEmpty() -> {
                    CommunicationPersistenceHelper.observeFirestoreChatMessagesForStudents(
                        context = ctx,
                        classId = classId,
                        studentIds = parentScopedIds,
                        limitCount = CommunicationPersistenceHelper.LIVE_PARENT_CHAT_WINDOW_LIMIT
                    ) { cloudMessages ->
                        handleIncomingChatMessagesSnapshot(classId, cloudMessages)
                    }
                }
                currentRoleForSync == UserRole.PARENT -> null
                else -> {
                    CommunicationPersistenceHelper.observeFirestoreChatMessages(ctx, classId) { cloudMessages ->
                        handleIncomingChatMessagesSnapshot(classId, cloudMessages)
                    }
                }
            }
        }

        val isSmartBoardActiveForTeacher = currentRoleForSync != UserRole.PARENT &&
            !SmartBoardHelper.getSavedSessionCode(ctx).isNullOrBlank() &&
            !SmartBoardHelper.isCloudflareActive(ctx)

        if (classChanged || observedStarsListenerScopeKey != desiredScopedKey ||
            (starsNotificationListener == null && (currentRoleForSync == UserRole.PARENT || isSmartBoardActiveForTeacher))
        ) {
            starsNotificationListener?.remove()
            observedStarsListenerScopeKey = desiredScopedKey
            starsNotificationListener = if (currentRoleForSync == UserRole.PARENT && parentScopedIds.isNotEmpty()) {
                // Veli rolü: açılışta tüm stars koleksiyonu yerine öğrenci başına TEK BELGELİK özeti dinler (1 okuma)
                StarRewardPersistenceHelper.observeStudentStarSummariesForParent(ctx, classId, parentScopedIds) { summaryMap ->
                    val scopedSet = parentScopedIds.toSet()
                    val recentScopedStars = summaryMap.values
                        .flatMap { it.recentStars }
                        .distinctBy { it.id }
                        .sortedByDescending { it.timestamp }
                    latestStars = (latestStars.filterNot { it.studentId in scopedSet } + recentScopedStars)
                        .distinctBy { it.id }
                        .sortedByDescending { it.timestamp }
                    hasCloudStars = true
                    evaluateActivityNotifications(classId)
                }
            } else if (currentRoleForSync == UserRole.PARENT) {
                null
            } else if (isSmartBoardActiveForTeacher || FirestoreListenerHub.hasWarmCachedValue("stars:$classId")) {
                // Öğretmen rolü: tüm yıldız koleksiyonu (yüzlerce belge) yalnızca Akıllı Tahta bağlıyken
                // veya Yıldızlar sayfası açılmışken canlı dinlenir; soğuk açılışta 0 ek okuma tüketir.
                StarRewardPersistenceHelper.observeFirestoreStars(ctx, classId) { cloudStars ->
                    latestStars = cloudStars
                    hasCloudStars = true
                    triggerSmartBoardSync()
                    evaluateActivityNotifications(classId)
                }
            } else {
                null
            }
        }

        // Öğretmen rolünde açılışta sınırsız 250-1000+ kitap/okuma belgesi okumamak için:
        // - Kitaplık bildirim/gecikme kontrolü 1 belgelik `meta/library_catalog` özetini kullanır.
        // - Tüm okuma kayıtları yalnızca Akıllı Tahta bağlıyken veya Kitaplık sayfası açıldığında dinlenir.
        // - Veli istekleri rozeti ve aktif turnuva kanalı hafif limitli olarak açık kalır.
        if (currentRoleForSync != UserRole.PARENT) {
            if (classChanged) {
                viewModelScope.launch(Dispatchers.IO) {
                    com.example.util.ClassActivityPulseHelper.ensureInitializedForTeacher(ctx, classId)
                    val knownIds = repository.students.value.map { it.id }
                    StarRewardPersistenceHelper.ensureClassStarsSummaryBootstrappedForTeacher(
                        context = ctx,
                        classId = classId,
                        knownStudentIds = knownIds
                    )
                    LibraryPersistenceHelper.ensureReadingSummariesBootstrappedForTeacher(
                        context = ctx,
                        classId = classId,
                        knownStudentIds = knownIds
                    )
                }
            }
            if (classChanged || libraryBooksNotificationListener == null) {
                libraryBooksNotificationListener?.remove()
                libraryBooksNotificationListener = LibraryPersistenceHelper.observeFirestoreBooksSummaryForParent(ctx, classId) { cloudBooks ->
                    latestBooks = cloudBooks
                    hasCloudBooks = true
                    triggerSmartBoardSync()
                    evaluateActivityNotifications(classId)
                }
            }

            if (classChanged || (libraryRecordsNotificationListener == null && (isSmartBoardActiveForTeacher || FirestoreListenerHub.hasWarmCachedValue("reading:$classId")))) {
                libraryRecordsNotificationListener?.remove()
                libraryRecordsNotificationListener = if (isSmartBoardActiveForTeacher || FirestoreListenerHub.hasWarmCachedValue("reading:$classId")) {
                    LibraryPersistenceHelper.observeFirestoreReadingRecords(ctx, classId) { cloudRecords ->
                        latestReadingRecords = cloudRecords
                        hasCloudReadingRecords = true
                        triggerSmartBoardSync()
                        evaluateActivityNotifications(classId)
                    }
                } else {
                    null
                }
            }

            if (classChanged || libraryRequestsLocalListener == null) {
                libraryRequestsLocalListener?.remove()
                libraryRequestsLocalListener = LibraryRequestPersistenceHelper.observeLocalRequests(ctx, classId) { localReqs ->
                    latestLibraryRequests = localReqs
                    val pendingCount = localReqs.count { it.status == LibraryRequestStatus.PENDING }
                    _uiState.update { cur ->
                        if (cur.pendingLibraryRequestsCount != pendingCount) {
                            cur.copy(pendingLibraryRequestsCount = pendingCount)
                        } else cur
                    }
                }
            }

            if (classChanged || libraryRequestsNotificationListener == null) {
                libraryRequestsNotificationListener?.remove()
                libraryRequestsNotificationListener = LibraryRequestPersistenceHelper.observeFirestoreRequests(ctx, classId) { cloudRequests ->
                    latestLibraryRequests = cloudRequests
                    hasCloudLibraryRequests = true
                    val pendingCount = cloudRequests.count { it.status == LibraryRequestStatus.PENDING }
                    _uiState.update { cur ->
                        if (cur.pendingLibraryRequestsCount != pendingCount) {
                            cur.copy(pendingLibraryRequestsCount = pendingCount)
                        } else cur
                    }
                    evaluateActivityNotifications(classId)
                }
                viewModelScope.launch {
                    LibraryRequestPersistenceHelper.syncPendingAndRecoverIfNeeded(ctx, classId, force = false)
                }
            }

            // Turnuva koleksiyonunu öğretmen arka plan bildirim kanalı olarak açılışta ayrıca dinleme:
            // Öğretmen Ana Sayfa ve Turnuva ekranları ihtiyaç anında ortak hub üzerinden zaten canlı dinler.
            tournamentsNotificationListener?.remove()
            tournamentsNotificationListener = null
            tournamentMatchListeners.values.forEach { it.remove() }
            tournamentMatchListeners.clear()
        } else {
            libraryBooksNotificationListener?.remove()
            libraryBooksNotificationListener = null
            libraryRecordsNotificationListener?.remove()
            libraryRecordsNotificationListener = null
            libraryRequestsNotificationListener?.remove()
            libraryRequestsNotificationListener = null
            libraryRequestsLocalListener?.remove()
            libraryRequestsLocalListener = null
            tournamentsNotificationListener?.remove()
            tournamentsNotificationListener = null
            tournamentMatchListeners.values.forEach { it.remove() }
            tournamentMatchListeners.clear()
        }
    }

    fun saveAnnouncement(announcement: Announcement) {
        if (_uiState.value.currentRole != UserRole.TEACHER) return
        val classId = resolveActiveClassId()
        val savedAnnouncement = announcement.copy(classId = classId)
        val updatedList = listOf(savedAnnouncement) + _uiState.value.announcements.filter { it.id != savedAnnouncement.id }
        val newNotif = BirizNotification(
            id = "notif_${System.currentTimeMillis()}",
            title = "Yeni Sınıf Duyurusu 📢",
            message = "${announcement.title}: ${announcement.content.take(80)}",
            timestamp = System.currentTimeMillis(),
            type = NotificationType.ANNOUNCEMENT,
            targetSubPageName = "ILETISIM_DUYURULAR",
            targetId = announcement.id,
            isRead = true
        )
        val allowAnnNotif = NotificationPreferencesHelper.isNotificationEnabled(
            _uiState.value.notificationPreferences,
            newNotif
        )
        val updatedNotifs = if (allowAnnNotif) {
            listOf(newNotif) + _uiState.value.notifications
        } else {
            _uiState.value.notifications
        }
        latestAnnouncements = updatedList
        _uiState.value = _uiState.value.copy(
            announcements = updatedList,
            notifications = updatedNotifs,
            snackbarMessage = "Duyuru başarıyla yayınlandı 📢"
        )
        appContext?.let {
            CommunicationPersistenceHelper.unmarkAnnouncementDeleted(it, classId, savedAnnouncement.id)
            CommunicationPersistenceHelper.saveAnnouncementsLocalOnly(it, classId, updatedList)
            CommunicationPersistenceHelper.uploadAnnouncementToFirestore(it, classId, savedAnnouncement)
            com.example.util.CloudflarePushRelayHelper.notifyPush(
                classId = classId,
                targetRole = "parent",
                targetStudentIds = if (savedAnnouncement.targetType == com.example.data.model.AnnouncementTargetType.ALL_CLASS) {
                    emptyList()
                } else {
                    savedAnnouncement.targetStudentIds
                },
                title = "Yeni Sınıf Duyurusu 📢",
                body = "${savedAnnouncement.title}: ${savedAnnouncement.content.take(120)}",
                type = NotificationType.ANNOUNCEMENT,
                notifId = "ann_${savedAnnouncement.id}",
                targetSubPage = "COMMUNICATION",
                targetId = savedAnnouncement.id
            )
            if (allowAnnNotif) {
                CommunicationPersistenceHelper.saveNotifications(it, classId, updatedNotifs, currentViewerKey())
                dispatchSystemNotifications(it, listOf(newNotif), isRecipientTeacher = true)
            }
        }
    }

    fun markAnnouncementReadByParent(announcementId: String, parentName: String) {
        val state = _uiState.value
        val classId = resolveActiveClassId()
        val rawName = parentName.ifBlank { state.currentUser.fullName }.ifBlank { "Veli" }
        val allStudents = repository.students.value
        val linkedStudents = allStudents.filter { it.id in state.linkedParentStudentIds }
        val activeStudent = allStudents.firstOrNull { it.id == state.activeParentStudentId } ?: linkedStudents.firstOrNull()
        val resolvedLabel = AnnouncementIdentityHelper.formatParentActionLabel(
            activeStudent = activeStudent,
            linkedStudents = linkedStudents,
            rawParentName = rawName
        )
        val readTs = System.currentTimeMillis()
        var changedAnnouncement: Announcement? = null
        val updatedList = state.announcements.map { ann ->
            if (ann.id == announcementId) {
                val alreadyReadForActive = activeStudent != null &&
                    AnnouncementIdentityHelper.findStudentReadTimestamp(activeStudent, ann.readReceipts) != null
                if (!alreadyReadForActive && !ann.readReceipts.containsKey(resolvedLabel)) {
                    val updatedReceipts = ann.readReceipts + (resolvedLabel to readTs)
                    ann.copy(readReceipts = updatedReceipts).also { changedAnnouncement = it }
                } else ann
            } else ann
        }
        val targetUpdated = changedAnnouncement ?: return
        loadedOlderAnnouncements = loadedOlderAnnouncements.map { if (it.id == announcementId) targetUpdated else it }
        latestAnnouncements = updatedList
        _uiState.value = _uiState.value.copy(announcements = updatedList)
        appContext?.let { ctx ->
            CommunicationPersistenceHelper.saveAnnouncementsLocalOnly(ctx, classId, updatedList)
            CommunicationPersistenceHelper.recordAnnouncementReadInFirestore(
                context = ctx,
                classId = classId,
                announcementId = announcementId,
                readerLabel = resolvedLabel,
                readTimestamp = readTs,
                fallbackAnnouncement = targetUpdated
            )
        }
    }

    fun editAnnouncement(
        id: String,
        newTitle: String,
        newContent: String,
        newPoll: AnnouncementPoll?,
        targetType: AnnouncementTargetType,
        targetStudentIds: List<String>,
        targetStudentNames: List<String>
    ) {
        if (_uiState.value.currentRole != UserRole.TEACHER) return
        val classId = resolveActiveClassId()
        val currentStudents = repository.students.value
        val deliveredParents = AnnouncementIdentityHelper.formatExpectedRecipientsForAnnouncement(
            targetType = targetType,
            targetStudentIds = targetStudentIds,
            allStudents = currentStudents
        )

        var editedAnnouncement: Announcement? = null
        val updatedList = _uiState.value.announcements.map { ann ->
            if (ann.id == id) {
                ann.copy(
                    title = newTitle,
                    content = newContent,
                    poll = newPoll,
                    targetType = targetType,
                    targetStudentIds = targetStudentIds,
                    targetStudentNames = targetStudentNames,
                    updatedAt = System.currentTimeMillis(),
                    isEdited = true,
                    deliveredToParentNames = deliveredParents,
                    readReceipts = emptyMap() // OKUMA VE GÖRÜLDÜ BİLGİSİ YENİ DUYURU GİBİ SIFIRLANDI!
                ).also { editedAnnouncement = it }
            } else ann
        }

        val newNotif = BirizNotification(
            id = "notif_${System.currentTimeMillis()}",
            title = "Duyuru Güncellendi ✏️",
            message = "$newTitle güncellendi. Veli okuma/görüldü bilgisi sıfırlandı.",
            timestamp = System.currentTimeMillis(),
            type = NotificationType.ANNOUNCEMENT,
            targetSubPageName = "ILETISIM_DUYURULAR",
            targetId = id,
            isRead = true
        )
        val allowAnnNotif = NotificationPreferencesHelper.isNotificationEnabled(
            _uiState.value.notificationPreferences,
            newNotif
        )
        val updatedNotifs = if (allowAnnNotif) {
            listOf(newNotif) + _uiState.value.notifications
        } else {
            _uiState.value.notifications
        }
        editedAnnouncement?.let { edited ->
            loadedOlderAnnouncements = loadedOlderAnnouncements.map { if (it.id == id) edited else it }
        }
        latestAnnouncements = updatedList

        _uiState.value = _uiState.value.copy(
            announcements = updatedList,
            notifications = updatedNotifs,
            snackbarMessage = "Duyuru güncellendi. Veli okuma durumu sıfırlandı."
        )
        appContext?.let { ctx ->
            latestAnnouncementReceipts = latestAnnouncementReceipts - id
            CommunicationPersistenceHelper.saveAnnouncementsLocalOnly(ctx, classId, updatedList)
            editedAnnouncement?.let { edited ->
                CommunicationPersistenceHelper.unmarkAnnouncementDeleted(ctx, classId, edited.id)
                CommunicationPersistenceHelper.clearAnnouncementReadReceiptsInFirestore(ctx, classId, edited.id)
                CommunicationPersistenceHelper.uploadAnnouncementToFirestore(ctx, classId, edited)
            }
            if (allowAnnNotif) {
                CommunicationPersistenceHelper.saveNotifications(ctx, classId, updatedNotifs, currentViewerKey())
                dispatchSystemNotifications(ctx, listOf(newNotif), isRecipientTeacher = true)
            }
        }
    }

    fun deleteAnnouncement(id: String) {
        if (_uiState.value.currentRole != UserRole.TEACHER) return
        val classId = resolveActiveClassId()
        pendingPollVotes.entries.removeAll { it.value.announcementId == id }
        loadedOlderAnnouncements = loadedOlderAnnouncements.filter { it.id != id }
        val updatedList = _uiState.value.announcements.filter { it.id != id }
        latestAnnouncements = updatedList
        _uiState.value = _uiState.value.copy(
            announcements = updatedList,
            snackbarMessage = "Duyuru kalıcı olarak silindi."
        )
        appContext?.let { ctx ->
            CommunicationPersistenceHelper.markAnnouncementDeleted(ctx, classId, id)
            CommunicationPersistenceHelper.saveAnnouncementsLocalOnly(ctx, classId, updatedList)
            CommunicationPersistenceHelper.deleteAnnouncementFromFirestore(ctx, classId, id)
        }
    }

    /**
     * Hem öğretmen hem veli duyuru ekranında "Daha Eski Duyuruları Yükle" butonuna tıklandığında
     * tek seferlik sorguyla sıradaki 5 duyuruyu getirir.
     */
    fun loadOlderAnnouncements() {
        val state = _uiState.value
        if (state.isLoadingOlderAnnouncements) return
        val ctx = appContext ?: return
        val classId = resolveActiveClassId()
        if (classId.isBlank() || classId == "default") return

        val baseList = if (latestAnnouncements.isNotEmpty()) latestAnnouncements else state.announcements
        val oldestCreatedAt = baseList.minOfOrNull { it.createdAt } ?: 0L
        if (oldestCreatedAt <= 0L) {
            olderAnnouncementsExhausted = true
            _uiState.value = state.copy(hasMoreOlderAnnouncements = false, isLoadingOlderAnnouncements = false)
            return
        }

        val isTeacher = state.currentRole == UserRole.TEACHER
        _uiState.value = state.copy(isLoadingOlderAnnouncements = true)
        CommunicationPersistenceHelper.loadOlderAnnouncementsPage(
            context = ctx,
            classId = classId,
            beforeCreatedAt = oldestCreatedAt,
            pageSize = CommunicationPersistenceHelper.OLDER_ANNOUNCEMENTS_PAGE_SIZE,
            fetchTeacherReceipts = isTeacher
        ) { olderPage, olderReceipts, hasMore ->
            viewModelScope.launch {
                if (olderReceipts.isNotEmpty()) {
                    latestAnnouncementReceipts = latestAnnouncementReceipts + olderReceipts
                }
                if (olderPage.isNotEmpty()) {
                    loadedOlderAnnouncements = CommunicationPersistenceHelper.mergeLiveAndOlderAnnouncements(
                        liveAnnouncements = olderPage,
                        olderAnnouncements = loadedOlderAnnouncements
                    )
                    val combined = CommunicationPersistenceHelper.mergeLiveAndOlderAnnouncements(
                        liveAnnouncements = latestAnnouncements,
                        olderAnnouncements = loadedOlderAnnouncements
                    )
                    val mergedWithReceipts = if (isTeacher && latestAnnouncementReceipts.isNotEmpty()) {
                        CommunicationPersistenceHelper.mergeAnnouncementReadReceipts(combined, latestAnnouncementReceipts)
                    } else {
                        combined
                    }
                    latestAnnouncements = mergedWithReceipts
                    CommunicationPersistenceHelper.saveAnnouncementsLocalOnly(ctx, classId, mergedWithReceipts)
                }
                olderAnnouncementsExhausted = !hasMore || olderPage.isEmpty()
                val cur = _uiState.value
                _uiState.value = cur.copy(
                    announcements = latestAnnouncements.ifEmpty { cur.announcements },
                    isLoadingOlderAnnouncements = false,
                    hasMoreOlderAnnouncements = !olderAnnouncementsExhausted,
                    snackbarMessage = if (olderPage.isEmpty()) {
                        "Gösterilecek daha eski duyuru bulunmuyor"
                    } else {
                        "${olderPage.size} eski duyuru yüklendi"
                    }
                )
            }
        }
    }

    fun votePollOption(announcementId: String, optionId: String, voterName: String) {
        val state = _uiState.value
        if (state.currentRole != UserRole.PARENT) {
            _uiState.value = state.copy(
                snackbarMessage = "Anket oylamaları yalnızca veli hesapları tarafından yapılabilir."
            )
            return
        }
        val classId = resolveActiveClassId()
        val rawVoter = voterName.ifBlank { state.currentUser.fullName }.ifBlank { "Veli" }
        val allStudents = repository.students.value
        val linkedStudents = allStudents.filter { it.id in state.linkedParentStudentIds }
        val activeStudent = allStudents.firstOrNull { it.id == state.activeParentStudentId } ?: linkedStudents.firstOrNull()
        if (activeStudent == null) {
            _uiState.value = state.copy(
                snackbarMessage = "Oy kullanmak için önce bağlı öğrenci profilini seçin."
            )
            return
        }

        val resolvedVoterLabel = AnnouncementIdentityHelper.formatStudentVoteLabel(
            student = activeStudent,
            rawParentName = rawVoter
        )
        val voterAliases = AnnouncementIdentityHelper.voterAliasesForParent(
            activeStudent = activeStudent,
            linkedStudents = linkedStudents,
            rawParentName = rawVoter
        )
        val voterAccountKeys = AnnouncementIdentityHelper.buildVoterAccountKeys(
            studentId = activeStudent.id
        )
        val pendingKey = pollPendingKey(announcementId, activeStudent.id)

        if (pendingPollVotes.containsKey(pendingKey)) {
            _uiState.value = state.copy(
                snackbarMessage = "🔒 ${activeStudent.fullName} adına bu ankette zaten oy kullanıldı. Verilen oy değiştirilemez."
            )
            return
        }

        val targetAnn = state.announcements.firstOrNull { it.id == announcementId } ?: return
        val currentPoll = targetAnn.poll ?: return
        val updatedPoll = AnnouncementIdentityHelper.applySingleVote(
            poll = currentPoll,
            optionId = optionId,
            voterLabel = resolvedVoterLabel,
            voterAliases = voterAliases,
            voterAccountKeys = voterAccountKeys,
            activeStudent = activeStudent
        )
        if (updatedPoll == null) {
            _uiState.value = state.copy(
                snackbarMessage = "🔒 ${activeStudent.fullName} adına bu ankette zaten oy kullanılmış. Öğrenci başına 1 oy hakkı vardır."
            )
            return
        }

        pendingPollVotes[pendingKey] = PendingPollVote(
            announcementId = announcementId,
            studentId = activeStudent.id,
            student = activeStudent,
            optionId = optionId,
            voterLabel = resolvedVoterLabel,
            voterAliases = voterAliases,
            voterAccountKeys = voterAccountKeys
        )

        var updatedAnnouncement: Announcement? = null
        val updatedList = state.announcements.map { ann ->
            if (ann.id == announcementId) {
                ann.copy(poll = updatedPoll).also { updatedAnnouncement = it }
            } else ann
        }
        val savedAnn = updatedAnnouncement ?: return
        loadedOlderAnnouncements = loadedOlderAnnouncements.map { if (it.id == announcementId) savedAnn else it }
        latestAnnouncements = updatedList
        _uiState.value = state.copy(
            announcements = updatedList,
            snackbarMessage = "✅ ${activeStudent.fullName} adına anket oyu kaydedildi (değiştirilemez)."
        )
        appContext?.let { ctx ->
            CommunicationPersistenceHelper.saveAnnouncementsLocalOnly(ctx, classId, updatedList)
            CommunicationPersistenceHelper.recordPollVoteInFirestore(
                context = ctx,
                classId = classId,
                announcementId = announcementId,
                optionId = optionId,
                voterLabel = resolvedVoterLabel,
                voterAliases = voterAliases,
                voterAccountKeys = voterAccountKeys,
                fallbackAnnouncement = savedAnn,
                activeStudent = activeStudent,
                onResult = { accepted, authoritativeAnn ->
                    viewModelScope.launch {
                        pendingPollVotes.remove(pendingKey)
                        if (!accepted && authoritativeAnn != null) {
                            loadedOlderAnnouncements = loadedOlderAnnouncements.map {
                                if (it.id == announcementId) authoritativeAnn else it
                            }
                            val syncedList = _uiState.value.announcements.map {
                                if (it.id == announcementId) authoritativeAnn else it
                            }
                            latestAnnouncements = syncedList
                            CommunicationPersistenceHelper.saveAnnouncementsLocalOnly(ctx, classId, syncedList)
                            _uiState.value = _uiState.value.copy(
                                announcements = syncedList,
                                snackbarMessage = "🔒 ${activeStudent.fullName} adına başka bir veli veya cihazdan zaten oy kullanılmış."
                            )
                        }
                    }
                }
            )
        }
    }

    fun sendChatMessage(
        studentId: String,
        text: String,
        isFromTeacher: Boolean = true,
        parentEmail: String = "",
        parentName: String = "",
        replyTo: ChatMessage? = null,
        scheduledFor: Long? = null
    ) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return

        val stateSnapshot = _uiState.value
        if (!isFromTeacher && stateSnapshot.currentRole == UserRole.PARENT &&
            studentId !in stateSnapshot.linkedParentStudentIds
        ) {
            return
        }

        val classId = resolveActiveClassId()
        if (classId == "default" && !stateSnapshot.isTestMode) {
            _uiState.value = stateSnapshot.copy(
                snackbarMessage = "⚠️ Mesaj gönderebilmek için aktif bir sınıf bağlantısı gereklidir."
            )
            return
        }

        val student = repository.students.value.find { it.id == studentId }
        val studentNo = student?.studentNumber ?: ""
        val studentName = student?.fullName ?: "Öğrenci"

        val effectiveParentEmailInput = if (parentEmail.isNotBlank()) {
            parentEmail.trim()
        } else if (!isFromTeacher && stateSnapshot.currentUser.email.isNotBlank()) {
            stateSnapshot.currentUser.email.trim()
        } else {
            ""
        }
        val targetParent = student?.allLinkedParents?.find { it.email.equals(effectiveParentEmailInput, ignoreCase = true) }
            ?: student?.allLinkedParents?.firstOrNull()

        val resolvedEmail = if (effectiveParentEmailInput.isNotBlank()) effectiveParentEmailInput else (targetParent?.email ?: "")
        val resolvedParentName = when {
            parentName.isNotBlank() -> parentName.trim()
            targetParent != null && targetParent.name.isNotBlank() -> targetParent.name
            !student?.parentName.isNullOrBlank() -> student!!.parentName!!
            else -> "${studentName.split(" ").first()} Velisi"
        }

        val resolvedTeacherName = _uiState.value.activeClassRoom?.teacherName?.takeIf { it.isNotBlank() }
            ?: _uiState.value.currentUser.fullName.takeIf { it.isNotBlank() && isFromTeacher }
            ?: "Sınıf Öğretmeni"

        val now = System.currentTimeMillis()
        val effectiveScheduledFor = if (isFromTeacher && scheduledFor != null && scheduledFor > now + 5_000L) {
            scheduledFor
        } else {
            null
        }

        val clearWatermark = if (isFromTeacher) {
            ChatVisibilityHelper.resolvedTeacherClearTimestamp(studentId, resolvedEmail, chatClearTimestamps)
        } else {
            chatClearTimestamps[studentId] ?: 0L
        }
        val validReply = replyTo?.takeIf { !it.isDeletedForEveryone && it.text.isNotBlank() }
        val newMsg = ChatMessage(
            id = "chat_${UUID.randomUUID()}",
            classId = classId,
            studentId = studentId,
            studentNumber = studentNo,
            studentName = studentName,
            parentName = resolvedParentName,
            parentEmail = resolvedEmail,
            isFromTeacher = isFromTeacher,
            senderName = if (isFromTeacher) resolvedTeacherName else resolvedParentName,
            text = cleanText,
            timestamp = effectiveScheduledFor ?: maxOf(now, clearWatermark + 1L),
            status = MessageStatus.SENT,
            replyToMessageId = validReply?.id,
            replyToSenderName = validReply?.senderName,
            replyToText = validReply?.text,
            replyToIsFromTeacher = validReply?.isFromTeacher,
            scheduledFor = effectiveScheduledFor
        )

        knownMessageIds.add(newMsg.id)
        processedNotifMessageIds.add(newMsg.id)

        rawChatMessages = (rawChatMessages + newMsg).sortedBy { it.timestamp }
        val visibleMessages = filterMessagesForCurrentViewer(rawChatMessages)
        _uiState.value = _uiState.value.copy(
            chatMessages = visibleMessages,
            snackbarMessage = if (effectiveScheduledFor != null) {
                "⏰ Mesaj ${ChatFeatureHelper.formatScheduledLabel(effectiveScheduledFor, now)} için zamanlandı"
            } else {
                _uiState.value.snackbarMessage
            }
        )
        scheduleNextDueEvaluation()

        appContext?.let { ctx ->
            CommunicationPersistenceHelper.saveChatMessagesLocal(ctx, classId, rawChatMessages)
            CommunicationPersistenceHelper.saveNotifiedMessageIds(ctx, classId, processedNotifMessageIds)
            if (classId != "default") {
                CommunicationPersistenceHelper.uploadChatMessageToFirestore(ctx, classId, newMsg) { err ->
                    _uiState.value = _uiState.value.copy(
                        snackbarMessage = "⚠️ Mesaj buluta gönderilemedi: ${err.localizedMessage ?: "Bağlantı hatası"}"
                    )
                }
                if (effectiveScheduledFor == null) {
                    com.example.util.CloudflarePushRelayHelper.notifyPush(
                        classId = classId,
                        targetRole = if (isFromTeacher) "parent" else "teacher",
                        targetStudentIds = if (isFromTeacher) listOf(studentId) else emptyList(),
                        targetEmail = if (isFromTeacher) resolvedEmail else "",
                        title = if (isFromTeacher) "Öğretmenden Yeni Mesaj 💬" else "Yeni Veli Mesajı 💬",
                        body = if (isFromTeacher) {
                            "${newMsg.senderName}: ${cleanText.take(140)}"
                        } else {
                            "${newMsg.parentName} ($studentNo $studentName): ${cleanText.take(120)}"
                        },
                        type = NotificationType.MESSAGE,
                        notifId = "msg_notif_$studentId",
                        targetSubPage = if (isFromTeacher) "COMMUNICATION" else "ILETISIM_MESAJLAR",
                        targetId = studentId
                    )
                }
            }
        }
    }

    fun sendBulkChatMessages(
        recipients: List<com.example.util.BulkMessageRecipient>,
        text: String,
        scheduledFor: Long? = null
    ) {
        val cleanTemplate = text.trim()
        if (cleanTemplate.isEmpty()) return

        val state = _uiState.value
        if (state.currentRole != UserRole.TEACHER) return

        val uniqueRecipients = com.example.util.BulkMessageHelper.deduplicateRecipients(recipients)
        if (uniqueRecipients.isEmpty()) {
            _uiState.value = state.copy(snackbarMessage = "⚠️ Lütfen en az bir veli seçin.")
            return
        }

        val classId = resolveActiveClassId()
        if (classId == "default" && !state.isTestMode) {
            _uiState.value = state.copy(
                snackbarMessage = "⚠️ Toplu mesaj gönderebilmek için aktif bir sınıf bağlantısı gereklidir."
            )
            return
        }

        val resolvedTeacherName = state.activeClassRoom?.teacherName?.takeIf { it.isNotBlank() }
            ?: state.currentUser.fullName.takeIf { it.isNotBlank() }
            ?: "Sınıf Öğretmeni"

        val now = System.currentTimeMillis()
        val effectiveScheduledFor = if (scheduledFor != null && scheduledFor > now + 5_000L) {
            scheduledFor
        } else {
            null
        }

        val createdMessages = uniqueRecipients.mapIndexed { idx, recipient ->
            val student = recipient.student
            val parent = recipient.parent
            val resolvedEmail = parent.email.trim()
            val resolvedParentName = parent.name.trim().ifBlank {
                student.parentName?.takeIf { it.isNotBlank() }
                    ?: "${student.fullName.split(" ").firstOrNull().orEmpty()} Velisi"
            }
            val personalizedText = com.example.util.BulkMessageHelper.personalizeBulkMessageText(
                template = cleanTemplate,
                studentName = student.fullName,
                parentName = resolvedParentName
            ).ifBlank { cleanTemplate }

            val clearWatermark = ChatVisibilityHelper.resolvedTeacherClearTimestamp(
                student.id,
                resolvedEmail,
                chatClearTimestamps
            )
            val baseTs = effectiveScheduledFor ?: maxOf(now + idx.toLong(), clearWatermark + 1L)

            ChatMessage(
                id = "chat_${UUID.randomUUID()}",
                classId = classId,
                studentId = student.id,
                studentNumber = student.studentNumber,
                studentName = student.fullName,
                parentName = resolvedParentName,
                parentEmail = resolvedEmail,
                isFromTeacher = true,
                senderName = resolvedTeacherName,
                text = personalizedText,
                timestamp = baseTs,
                status = MessageStatus.SENT,
                scheduledFor = effectiveScheduledFor
            )
        }

        createdMessages.forEach { msg ->
            knownMessageIds.add(msg.id)
            processedNotifMessageIds.add(msg.id)
        }

        rawChatMessages = (rawChatMessages + createdMessages).sortedBy { it.timestamp }
        val visibleMessages = filterMessagesForCurrentViewer(rawChatMessages)
        val count = createdMessages.size
        _uiState.value = _uiState.value.copy(
            chatMessages = visibleMessages,
            snackbarMessage = if (effectiveScheduledFor != null) {
                "⏰ $count veli için toplu mesaj ${ChatFeatureHelper.formatScheduledLabel(effectiveScheduledFor, now)} için zamanlandı"
            } else {
                "📢 $count veliye toplu mesaj başarıyla gönderildi"
            }
        )
        scheduleNextDueEvaluation()

        appContext?.let { ctx ->
            CommunicationPersistenceHelper.saveChatMessagesLocal(ctx, classId, rawChatMessages)
            CommunicationPersistenceHelper.saveNotifiedMessageIds(ctx, classId, processedNotifMessageIds)
            if (classId != "default") {
                CommunicationPersistenceHelper.uploadChatMessagesBatchToFirestore(ctx, classId, createdMessages) { err ->
                    _uiState.value = _uiState.value.copy(
                        snackbarMessage = "⚠️ Bazı toplu mesajlar buluta gönderilemedi: ${err.localizedMessage ?: "Bağlantı hatası"}"
                    )
                }
            }
        }
    }

    fun toggleChatMessageReaction(messageId: String, emoji: String) {
        if (messageId.isBlank() || emoji.isBlank()) return
        val state = _uiState.value
        val classId = resolveActiveClassId()
        val viewerIsTeacher = state.currentRole == UserRole.TEACHER
        val viewerIsParent = state.currentRole == UserRole.PARENT
        if (!viewerIsTeacher && !viewerIsParent) return
        var targetMsg: ChatMessage? = null
        var updatedValueForCloud = ""
        var participantKeyUsed = ""

        val updatedRaw = rawChatMessages.map { msg ->
            val canReact = !msg.isDeletedForEveryone && (
                viewerIsTeacher ||
                    ChatVisibilityHelper.isMessageOwnedByParentViewer(
                        msg = msg,
                        linkedParentStudentIds = state.linkedParentStudentIds,
                        currentParentEmail = state.currentUser.email
                    )
            )
            if (msg.id == messageId && canReact) {
                val pKey = ChatFeatureHelper.reactionParticipantKey(
                    viewerIsTeacher = viewerIsTeacher,
                    userEmail = state.currentUser.email,
                    studentId = msg.studentId
                )
                val (newReactions, cloudVal) = ChatFeatureHelper.toggleReaction(msg.reactions, pKey, emoji)
                participantKeyUsed = pKey
                updatedValueForCloud = cloudVal
                msg.copy(reactions = newReactions).also { targetMsg = it }
            } else msg
        }
        if (targetMsg == null) return

        rawChatMessages = updatedRaw
        _uiState.value = state.copy(chatMessages = filterMessagesForCurrentViewer(updatedRaw, state))

        appContext?.let { ctx ->
            CommunicationPersistenceHelper.saveChatMessagesLocal(ctx, classId, updatedRaw)
            if (classId != "default" && participantKeyUsed.isNotBlank()) {
                CommunicationPersistenceHelper.updateChatMessageReactionInFirestore(
                    context = ctx,
                    classId = classId,
                    messageId = messageId,
                    participantKey = participantKeyUsed,
                    emojiOrEmpty = updatedValueForCloud
                )
            }
        }
    }

    fun deliverScheduledMessageNow(messageId: String) {
        val state = _uiState.value
        if (state.currentRole != UserRole.TEACHER) return
        val classId = resolveActiveClassId()
        val now = System.currentTimeMillis()
        var updatedMsg: ChatMessage? = null
        val updatedRaw = rawChatMessages.map { msg ->
            if (msg.id == messageId && msg.isFromTeacher && msg.scheduledFor != null) {
                msg.copy(
                    scheduledFor = null,
                    timestamp = now,
                    status = MessageStatus.DELIVERED,
                    deliveredAt = now
                ).also { updatedMsg = it }
            } else msg
        }.sortedBy { it.timestamp }
        val delivered = updatedMsg ?: return

        rawChatMessages = updatedRaw
        _uiState.value = state.copy(
            chatMessages = filterMessagesForCurrentViewer(updatedRaw, state),
            snackbarMessage = "Mesaj hemen iletildi ✅"
        )
        scheduleNextDueEvaluation()

        appContext?.let { ctx ->
            CommunicationPersistenceHelper.saveChatMessagesLocal(ctx, classId, updatedRaw)
            if (classId != "default") {
                CommunicationPersistenceHelper.uploadChatMessageToFirestore(ctx, classId, delivered)
            }
        }
    }

    fun updateScheduledMessage(
        messageId: String,
        newText: String,
        newScheduledFor: Long
    ) {
        val state = _uiState.value
        if (state.currentRole != UserRole.TEACHER) return
        val cleanText = newText.trim()
        val now = System.currentTimeMillis()
        if (cleanText.isEmpty() || newScheduledFor <= now + 5_000L) return

        val classId = resolveActiveClassId()
        var updatedMsg: ChatMessage? = null
        val updatedRaw = rawChatMessages.map { msg ->
            if (msg.id == messageId && msg.isFromTeacher && msg.isPendingScheduled(now)) {
                msg.copy(
                    text = cleanText,
                    scheduledFor = newScheduledFor,
                    timestamp = newScheduledFor,
                    status = MessageStatus.SENT,
                    deliveredAt = null
                ).also { updatedMsg = it }
            } else msg
        }.sortedBy { it.timestamp }
        val edited = updatedMsg ?: return

        rawChatMessages = updatedRaw
        _uiState.value = state.copy(
            chatMessages = filterMessagesForCurrentViewer(updatedRaw, state),
            snackbarMessage = "⏰ Planlı mesaj güncellendi: ${ChatFeatureHelper.formatScheduledLabel(newScheduledFor, now)}"
        )
        scheduleNextDueEvaluation()

        appContext?.let { ctx ->
            CommunicationPersistenceHelper.saveChatMessagesLocal(ctx, classId, updatedRaw)
            if (classId != "default") {
                CommunicationPersistenceHelper.uploadChatMessageToFirestore(ctx, classId, edited)
            }
        }
    }

    fun cancelScheduledMessage(messageId: String) {
        val state = _uiState.value
        if (state.currentRole != UserRole.TEACHER) return
        val target = rawChatMessages.firstOrNull {
            it.id == messageId && it.isFromTeacher && it.isPendingScheduled()
        } ?: return

        val classId = resolveActiveClassId()
        val updatedRaw = rawChatMessages.filterNot { it.id == target.id }
        knownMessageIds.remove(target.id)
        processedNotifMessageIds.remove(target.id)
        rawChatMessages = updatedRaw

        _uiState.value = state.copy(
            chatMessages = filterMessagesForCurrentViewer(updatedRaw, state),
            snackbarMessage = "🗑️ Planlanmış mesaj silindi"
        )
        scheduleNextDueEvaluation()

        appContext?.let { ctx ->
            CommunicationPersistenceHelper.saveChatMessagesLocal(ctx, classId, updatedRaw)
            CommunicationPersistenceHelper.saveNotifiedMessageIds(ctx, classId, processedNotifMessageIds)
            if (classId != "default") {
                CommunicationPersistenceHelper.deleteChatMessageFromFirestore(ctx, classId, target.id)
            }
        }
    }

    private fun scheduleNextDueEvaluation() {
        scheduledMessagesDueJob?.cancel()
        val now = System.currentTimeMillis()
        val nextScheduledAt = rawChatMessages
            .mapNotNull { it.scheduledFor?.takeIf { ts -> ts > now && !it.isDeletedForEveryone } }
            .minOrNull() ?: return

        val waitMs = (nextScheduledAt - now + 250L).coerceAtLeast(250L)
        scheduledMessagesDueJob = viewModelScope.launch {
            kotlinx.coroutines.delay(waitMs)
            evaluateDueScheduledMessages()
        }
    }

    private fun evaluateDueScheduledMessages() {
        val classId = resolveActiveClassId()
        val state = _uiState.value
        val now = System.currentTimeMillis()
        val ctx = appContext

        val dueTeacherMessages = if (state.currentRole == UserRole.TEACHER) {
            rawChatMessages.filter {
                it.isFromTeacher &&
                    !it.isDeletedForEveryone &&
                    it.scheduledFor != null &&
                    it.scheduledFor <= now &&
                    it.status == MessageStatus.SENT
            }
        } else {
            emptyList()
        }

        if (dueTeacherMessages.isNotEmpty()) {
            val promotedById = dueTeacherMessages.associate { msg ->
                msg.id to msg.copy(
                    status = MessageStatus.DELIVERED,
                    deliveredAt = msg.deliveredAt ?: msg.scheduledFor ?: now
                )
            }
            rawChatMessages = rawChatMessages.map { promotedById[it.id] ?: it }
            if (ctx != null) {
                CommunicationPersistenceHelper.saveChatMessagesLocal(ctx, classId, rawChatMessages)
                if (classId != "default") {
                    promotedById.values.forEach { promoted ->
                        CommunicationPersistenceHelper.uploadChatMessageToFirestore(ctx, classId, promoted)
                    }
                }
            }

            val firstDue = dueTeacherMessages.first()
            val confirmNotif = BirizNotification(
                id = "sched_confirm_${now}_${dueTeacherMessages.size}",
                title = if (dueTeacherMessages.size == 1) "⏰ Planlanan Mesaj İletildi" else "⏰ Planlanan ${dueTeacherMessages.size} Mesaj İletildi",
                message = if (dueTeacherMessages.size == 1) {
                    "${firstDue.parentName} (${firstDue.studentName}) için zamanlanan mesaj iletildi: \"${firstDue.text.take(65)}\""
                } else {
                    "${dueTeacherMessages.size} veli için zamanlanan mesajlar hedef saatte iletildi."
                },
                timestamp = now,
                type = NotificationType.MESSAGE,
                targetSubPageName = "ILETISIM_MESAJLAR",
                targetId = firstDue.studentId,
                isRead = false
            )
            val latestUi = _uiState.value
            if (NotificationPreferencesHelper.isNotificationEnabled(latestUi.notificationPreferences, confirmNotif) &&
                latestUi.notifications.none { it.id == confirmNotif.id }
            ) {
                val updatedNotifs = (listOf(confirmNotif) + latestUi.notifications).distinctBy { it.id }.take(150)
                _uiState.value = latestUi.copy(
                    notifications = updatedNotifs,
                    snackbarMessage = if (isAppInForeground) confirmNotif.title else latestUi.snackbarMessage
                )
                if (ctx != null) {
                    CommunicationPersistenceHelper.saveNotifications(ctx, classId, updatedNotifs, currentViewerKey(latestUi))
                    dispatchSystemNotifications(ctx, listOf(confirmNotif), isRecipientTeacher = true)
                }
            }
        }

        if (rawChatMessages.any { it.scheduledFor != null }) {
            handleIncomingChatMessagesSnapshot(classId, rawChatMessages)
        } else {
            scheduleNextDueEvaluation()
        }
    }

    fun simulateParentReply(
        studentId: String,
        replyText: String,
        parentEmail: String = "",
        parentName: String = ""
    ) {
        val cleanText = replyText.trim()
        if (cleanText.isEmpty()) return
        val classId = resolveActiveClassId()
        val student = repository.students.value.find { it.id == studentId }
        val targetParent = student?.allLinkedParents?.find { it.email.equals(parentEmail, ignoreCase = true) }
            ?: student?.allLinkedParents?.firstOrNull()
        val resolvedParentName = parentName.ifBlank { targetParent?.name ?: "Veli" }
        val resolvedEmail = parentEmail.ifBlank { targetParent?.email ?: "" }
        val simMsg = ChatMessage(
            id = "chat_${UUID.randomUUID()}",
            classId = classId,
            studentId = studentId,
            studentNumber = student?.studentNumber ?: "",
            studentName = student?.fullName ?: "Öğrenci",
            parentName = resolvedParentName,
            parentEmail = resolvedEmail,
            isFromTeacher = false,
            senderName = resolvedParentName,
            text = cleanText,
            timestamp = System.currentTimeMillis(),
            status = MessageStatus.DELIVERED
        )
        handleIncomingChatMessagesSnapshot(classId, rawChatMessages + simMsg)
    }

    private fun handleIncomingChatMessagesSnapshot(classId: String, cloudMessages: List<ChatMessage>) {
        val ctx = appContext
        val state = _uiState.value
        val now = System.currentTimeMillis()
        val cloudIds = cloudMessages.map { it.id }.toSet()
        val pendingLocalMessages = rawChatMessages.filter { local ->
            local.id !in cloudIds &&
                local.status == MessageStatus.SENT &&
                (now - local.timestamp) in -5_000L..12_000L
        }
        val activeLoadedOlder = CommunicationPersistenceHelper.filterNonExpiredChatMessages(
            parentLoadedOlderMessages,
            now
        )
        parentLoadedOlderMessages = activeLoadedOlder
        val mergedMessages = CommunicationPersistenceHelper.filterNonExpiredChatMessages(
            (cloudMessages + activeLoadedOlder + pendingLocalMessages)
                .distinctBy { it.id }
                .sortedBy { it.timestamp },
            now
        )

        rawChatMessages = mergedMessages
        knownMessageIds.addAll(mergedMessages.map { it.id })

        val viewerIsTeacher = state.currentRole == UserRole.TEACHER
        val viewerIsParent = state.currentRole == UserRole.PARENT
        if (viewerIsParent) {
            val mayHaveMore = !parentOlderMessagesExhausted &&
                cloudMessages.size >= CommunicationPersistenceHelper.LIVE_PARENT_CHAT_WINDOW_LIMIT.toInt()
            if (_uiState.value.hasMoreOlderChatMessages != mayHaveMore) {
                _uiState.value = _uiState.value.copy(hasMoreOlderChatMessages = mayHaveMore)
            }
        }
        if (!viewerIsTeacher && !viewerIsParent) {
            _uiState.value = state.copy(chatMessages = emptyList())
            return
        }

        val visibleMessages = filterMessagesForCurrentViewer(mergedMessages, state)
        val incomingUnread = visibleMessages.filter { msg ->
            msg.status != MessageStatus.READ &&
                !msg.isDeletedForEveryone &&
                NotificationLifecycleHelper.isIncomingMessageForViewer(
                    msg = msg,
                    viewerIsTeacher = viewerIsTeacher,
                    viewerIsParent = viewerIsParent,
                    linkedParentStudentIds = state.linkedParentStudentIds,
                    currentUserEmail = state.currentUser.email
                )
        }

        val isTeacherChatPageOpen = state.currentScreen == ScreenState.TEACHER_DASHBOARD &&
            state.currentSubPage == DashboardSubPage.ILETISIM_MESAJLAR

        val openChatUnread = incomingUnread.filter { msg ->
            NotificationLifecycleHelper.isChatScreenActivelyOpenForStudent(
                studentId = msg.studentId,
                viewerIsTeacher = viewerIsTeacher,
                viewerIsParent = viewerIsParent,
                isAppInForeground = isAppInForeground,
                isTeacherChatPageOpen = isTeacherChatPageOpen,
                activeTeacherChatStudentId = state.activeChatStudentId,
                isParentCommTabActive = isParentCommunicationTabActive,
                isParentChatSubTabActive = isParentChatSubTabActive,
                activeParentStudentId = state.activeParentStudentId,
                isNotificationCenterOpen = state.isNotificationCenterOpen
            )
        }

        var updatedRaw = mergedMessages
        var updatedNotifs = state.notifications
        var notifsChanged = false

        // Açık sohbet ekranına gelen mesajları anında OKUNDU say ve bildirim üretme
        if (openChatUnread.isNotEmpty()) {
            val openIds = openChatUnread.map { it.id }.toSet()
            val newlyReadList = openChatUnread.map {
                it.copy(
                    status = MessageStatus.READ,
                    deliveredAt = it.deliveredAt ?: it.timestamp,
                    readAt = it.readAt ?: now
                )
            }
            updatedRaw = mergedMessages.map { msg ->
                if (msg.id in openIds) {
                    msg.copy(
                        status = MessageStatus.READ,
                        deliveredAt = msg.deliveredAt ?: msg.timestamp,
                        readAt = msg.readAt ?: now
                    )
                } else msg
            }
            rawChatMessages = updatedRaw
            processedNotifMessageIds.addAll(openIds)

            val openStudentIds = openChatUnread.map { it.studentId }.distinct()
            openStudentIds.forEach { sId ->
                val beforeCount = updatedNotifs.size
                updatedNotifs = NotificationLifecycleHelper.removeMessageNotificationsForStudent(updatedNotifs, sId)
                if (updatedNotifs.size != beforeCount) notifsChanged = true
                if (ctx != null) ChatNotificationHelper.cancelMessageNotification(ctx, sId)
            }

            if (ctx != null) {
                CommunicationPersistenceHelper.saveChatMessagesLocal(ctx, classId, updatedRaw)
                CommunicationPersistenceHelper.markChatMessagesReadInFirestore(ctx, classId, newlyReadList)
                CommunicationPersistenceHelper.saveNotifiedMessageIds(ctx, classId, processedNotifMessageIds)
            }
        }

        // Başka cihazda, silinerek veya daha önce okunmuş öğrencilerin mesaj bildirimlerini temizle
        val unreadByStudent = incomingUnread.filterNot { msg -> msg.id in openChatUnread.map { it.id }.toSet() }
            .groupBy { it.studentId }
        val staleMsgNotifStudentIds = updatedNotifs
            .filter {
                it.type == NotificationType.MESSAGE &&
                    !it.id.startsWith("msg_react_") &&
                    !it.id.startsWith("sched_confirm_") &&
                    !it.targetId.isNullOrBlank()
            }
            .mapNotNull { it.targetId }
            .filter { sId -> unreadByStudent[sId].isNullOrEmpty() }
            .distinct()
        staleMsgNotifStudentIds.forEach { sId ->
            val beforeCount = updatedNotifs.size
            updatedNotifs = NotificationLifecycleHelper.removeMessageNotificationsForStudent(updatedNotifs, sId)
            if (updatedNotifs.size != beforeCount) notifsChanged = true
            if (ctx != null) ChatNotificationHelper.cancelMessageNotification(ctx, sId)
        }

        if (classId != "default" && !hasCloudNotificationReadState) {
            _uiState.value = _uiState.value.copy(
                chatMessages = filterMessagesForCurrentViewer(updatedRaw, state)
            )
            return
        }

        // Kapalı sohbetlere gelen YENİ okunmamış mesajlar için alıcıya bildirim üret
        val closedChatUnread = incomingUnread.filterNot { msg -> openChatUnread.any { it.id == msg.id } }
        val newlyArrived = closedChatUnread.filter { msg ->
            msg.id !in processedNotifMessageIds &&
                !NotificationLifecycleHelper.isChatMessageNotificationDismissed(msg, notificationReadSyncState)
        }
        var bannerText: String? = null
        val messagesNotifEnabled = NotificationPreferencesHelper.isCategoryEnabled(
            state.notificationPreferences,
            NotificationCategory.MESSAGES
        )

        if (newlyArrived.isNotEmpty()) {
            processedNotifMessageIds.addAll(newlyArrived.map { it.id })
            if (ctx != null) {
                CommunicationPersistenceHelper.saveNotifiedMessageIds(ctx, classId, processedNotifMessageIds)
            }

            if (messagesNotifEnabled) {
                val grouped = newlyArrived.groupBy { it.studentId }
                grouped.forEach { (studentId, msgs) ->
                    val latestMsg = msgs.maxByOrNull { it.timestamp } ?: return@forEach
                    val totalUnreadForStudent = closedChatUnread.count { it.studentId == studentId }
                    val notifId = "msg_notif_$studentId"
                    val notifTitle = if (viewerIsTeacher) {
                        if (totalUnreadForStudent > 1) "Yeni Veli Mesajları ($totalUnreadForStudent) 💬" else "Yeni Veli Mesajı 💬"
                    } else {
                        if (totalUnreadForStudent > 1) "Öğretmenden Yeni Mesajlar ($totalUnreadForStudent) 💬" else "Öğretmenden Yeni Mesaj 💬"
                    }
                    val notifBody = if (viewerIsTeacher) {
                        "${latestMsg.parentName} (${latestMsg.studentNumber} ${latestMsg.studentName}): ${latestMsg.text}"
                    } else {
                        "${latestMsg.senderName}: ${latestMsg.text}"
                    }

                    val notif = BirizNotification(
                        id = notifId,
                        title = notifTitle,
                        message = notifBody,
                        timestamp = latestMsg.timestamp,
                        type = NotificationType.MESSAGE,
                        targetSubPageName = if (viewerIsTeacher) "ILETISIM_MESAJLAR" else "COMMUNICATION",
                        targetId = studentId,
                        isRead = false
                    )
                    updatedNotifs = listOf(notif) + NotificationLifecycleHelper.removeMessageNotificationsForStudent(updatedNotifs, studentId)
                    notifsChanged = true

                    if (ctx != null) {
                        val teacherDeferral = if (viewerIsTeacher) {
                            ParentNotificationDeferralConfig(enabled = false)
                        } else {
                            state.teacherParentDeferralConfig
                        }
                        val shouldDefer = if (viewerIsTeacher) {
                            NotificationPreferencesHelper.shouldDeferForQuietHours(state.quietHoursConfig, notif, now)
                        } else {
                            NotificationPreferencesHelper.shouldDeferForParent(state.quietHoursConfig, teacherDeferral, notif, now)
                        }
                        if (shouldDefer) {
                            val viewerKey = currentViewerKey(state)
                            val deferredCount = NotificationPreferencesHelper.enqueueDeferredNotifications(
                                context = ctx,
                                viewerKey = viewerKey,
                                items = listOf(DeferredSystemNotification(notif, viewerIsTeacher))
                            )
                            _uiState.value = _uiState.value.copy(deferredQuietCount = deferredCount)
                            BackgroundNotificationSyncHelper.scheduleQuietHoursFlush(
                                context = ctx,
                                config = state.quietHoursConfig,
                                viewerKey = viewerKey,
                                nowMillis = now,
                                teacherDeferral = teacherDeferral
                            )
                        } else {
                            ChatNotificationHelper.showIncomingMessageNotification(
                                context = ctx,
                                message = latestMsg,
                                isRecipientTeacher = viewerIsTeacher,
                                unreadCountForStudent = totalUnreadForStudent
                            )
                        }
                    }
                }

                if (isAppInForeground) {
                    val newestOverall = newlyArrived.maxByOrNull { it.timestamp }
                    if (newestOverall != null) {
                        bannerText = "💬 ${newestOverall.senderName}: ${newestOverall.text.take(65)}"
                    }
                }
            }
        }

        // Mesaj emoji tepkileri (👍, ❤️, 👀 vb.) eklendiğinde veya değiştiğinde YALNIZCA yetkili alıcıya canlı bildirim üret
        val reactionScopeKey = "$classId|${currentViewerKey(state)}|${
            if (viewerIsParent) state.linkedParentStudentIds.sorted().joinToString(",") else "teacher"
        }"
        val prevReactionsSnapshot = if (previousChatReactionsScopeKey == reactionScopeKey) {
            previousChatReactions
        } else {
            null
        }
        val effectiveReactionBaselineMs = maxOf(
            activityBaselineTimestampMs,
            NotificationLifecycleHelper.effectiveBaselineMs(notificationReadSyncState)
        )
        val reactionsNotifEnabled = NotificationPreferencesHelper.isCategoryEnabled(
            state.notificationPreferences,
            NotificationCategory.MESSAGE_REACTIONS
        )
        if (prevReactionsSnapshot != null) {
            visibleMessages
                .filter { !it.isDeletedForEveryone && !it.isPendingScheduled(now) }
                .forEach { msg ->
                    val currReactions = msg.activeReactions()
                    currReactions.forEach { (pKey, emoji) ->
                        val isAllowedRecipient = NotificationLifecycleHelper.isChatReactionNotificationAllowedForViewer(
                            msg = msg,
                            reactorParticipantKey = pKey,
                            viewerIsTeacher = viewerIsTeacher,
                            viewerIsParent = viewerIsParent,
                            linkedParentStudentIds = state.linkedParentStudentIds,
                            currentUserEmail = state.currentUser.email,
                            nowMillis = now
                        )
                        val isLiveChange = isAllowedRecipient && NotificationLifecycleHelper.shouldEmitLiveReactionNotification(
                            msgId = msg.id,
                            msgTimestamp = msg.timestamp,
                            reactorParticipantKey = pKey,
                            newEmoji = emoji,
                            prevReactionsSnapshot = prevReactionsSnapshot,
                            effectiveBaselineMs = effectiveReactionBaselineMs
                        )
                        if (isLiveChange) {
                            val isChatOpen = NotificationLifecycleHelper.isChatScreenActivelyOpenForStudent(
                                studentId = msg.studentId,
                                viewerIsTeacher = viewerIsTeacher,
                                viewerIsParent = viewerIsParent,
                                isAppInForeground = isAppInForeground,
                                isTeacherChatPageOpen = isTeacherChatPageOpen,
                                activeTeacherChatStudentId = state.activeChatStudentId,
                                isParentCommTabActive = isParentCommunicationTabActive,
                                isParentChatSubTabActive = isParentChatSubTabActive,
                                activeParentStudentId = state.activeParentStudentId,
                                isNotificationCenterOpen = state.isNotificationCenterOpen
                            )
                            if (!isChatOpen && reactionsNotifEnabled) {
                                val reactorLabel = if (pKey == "teacher") {
                                    state.activeClassRoom?.teacherName?.takeIf { it.isNotBlank() } ?: "Öğretmen"
                                } else {
                                    msg.parentName.ifBlank { "${msg.studentName} Velisi" }
                                }
                                val reactNotifId = "msg_react_${msg.id}_${pKey}_${emoji.hashCode()}"
                                val reactNotif = BirizNotification(
                                    id = reactNotifId,
                                    title = "$emoji Mesajınıza Tepki Bıraktı",
                                    message = "$reactorLabel (${msg.studentName}): \"${msg.text.take(55)}\" mesajına $emoji tepkisi verdi.",
                                    timestamp = now,
                                    type = NotificationType.MESSAGE,
                                    targetSubPageName = if (viewerIsTeacher) "ILETISIM_MESAJLAR" else "COMMUNICATION",
                                    targetId = msg.studentId,
                                    isRead = false
                                )
                                if (updatedNotifs.none { it.id == reactNotifId } &&
                                    !NotificationLifecycleHelper.isNotificationDismissed(reactNotif, notificationReadSyncState)
                                ) {
                                    updatedNotifs = listOf(reactNotif) + updatedNotifs
                                    notifsChanged = true
                                    if (ctx != null) {
                                        dispatchSystemNotifications(ctx, listOf(reactNotif), isRecipientTeacher = viewerIsTeacher)
                                    }
                                    if (isAppInForeground && bannerText == null) {
                                        bannerText = "$emoji $reactorLabel mesajınıza tepki verdi"
                                    }
                                }
                            }
                        }
                    }
                }
        }
        // Boş ilk önbellek görüntüsü gerçek bulut mesajları gelmeden tepki referansını boş haritayla kilitlemesin
        if (mergedMessages.isNotEmpty() || prevReactionsSnapshot != null) {
            previousChatReactions = mergedMessages.associate { it.id to it.activeReactions() }
            previousChatReactionsScopeKey = reactionScopeKey
        }

        val sanitizedNotifs = NotificationLifecycleHelper.sanitizeNotificationsForViewer(
            notifications = updatedNotifs,
            viewerIsTeacher = viewerIsTeacher,
            viewerIsParent = viewerIsParent,
            linkedParentStudentIds = state.linkedParentStudentIds,
            currentUserEmail = state.currentUser.email,
            messagesById = updatedRaw.associateBy { it.id }
        )
        if (sanitizedNotifs.size != updatedNotifs.size) {
            val purged = updatedNotifs.filterNot { old -> sanitizedNotifs.any { it.id == old.id } }
            updatedNotifs = sanitizedNotifs
            notifsChanged = true
            if (ctx != null && purged.isNotEmpty()) {
                SystemActivityNotificationHelper.cancelNotifications(ctx, purged.map { it.id })
                purged
                    .filter { it.type == NotificationType.MESSAGE && !it.targetId.isNullOrBlank() }
                    .mapNotNull { it.targetId }
                    .distinct()
                    .forEach { sId -> ChatNotificationHelper.cancelMessageNotification(ctx, sId) }
            }
        }

        if (notifsChanged && ctx != null) {
            CommunicationPersistenceHelper.saveNotifications(ctx, classId, updatedNotifs, currentViewerKey(state))
        }

        _uiState.value = _uiState.value.copy(
            chatMessages = filterMessagesForCurrentViewer(updatedRaw, state),
            notifications = updatedNotifs,
            snackbarMessage = bannerText ?: _uiState.value.snackbarMessage
        )
        scheduleNextDueEvaluation()
    }

    fun markChatMessagesAsRead(
        studentId: String,
        parentEmail: String = "",
        viewerIsTeacher: Boolean = (_uiState.value.currentRole == UserRole.TEACHER)
    ) {
        val stateSnapshot = _uiState.value
        val classId = resolveActiveClassId()
        val now = System.currentTimeMillis()
        val newlyReadMessages = mutableListOf<ChatMessage>()
        val updatedRaw = rawChatMessages.map { msg ->
            val matchesStudent = msg.studentId == studentId
            val matchesDirection = if (viewerIsTeacher) !msg.isFromTeacher else msg.isFromTeacher
            val matchesParent = if (viewerIsTeacher) {
                parentEmail.isBlank() || msg.parentEmail.isBlank() || msg.parentEmail.equals(parentEmail, ignoreCase = true)
            } else {
                ChatVisibilityHelper.isMessageOwnedByParentViewer(
                    msg = msg,
                    linkedParentStudentIds = stateSnapshot.linkedParentStudentIds,
                    currentParentEmail = stateSnapshot.currentUser.email
                )
            }
            if (matchesStudent &&
                matchesDirection &&
                matchesParent &&
                !msg.isPendingScheduled(now) &&
                msg.status != MessageStatus.READ
            ) {
                val readMsg = msg.copy(
                    status = MessageStatus.READ,
                    deliveredAt = msg.deliveredAt ?: msg.timestamp,
                    readAt = msg.readAt ?: now
                )
                newlyReadMessages.add(readMsg)
                processedNotifMessageIds.add(msg.id)
                readMsg
            } else msg
        }
        rawChatMessages = updatedRaw

        val currentNotifs = _uiState.value.notifications
        val reactIdsToCancel = currentNotifs
            .filter { it.id.startsWith("msg_react_") && it.targetId == studentId }
            .map { it.id }
        val updatedNotifs = NotificationLifecycleHelper.removeMessageNotificationsForStudent(currentNotifs, studentId)
            .filterNot { it.id in reactIdsToCancel }
        val notifsChanged = updatedNotifs.size != currentNotifs.size

        if (newlyReadMessages.isNotEmpty() || notifsChanged) {
            _uiState.value = _uiState.value.copy(
                chatMessages = filterMessagesForCurrentViewer(updatedRaw),
                notifications = updatedNotifs
            )
            appContext?.let { ctx ->
                if (newlyReadMessages.isNotEmpty()) {
                    CommunicationPersistenceHelper.saveChatMessagesLocal(ctx, classId, updatedRaw)
                    CommunicationPersistenceHelper.markChatMessagesReadInFirestore(ctx, classId, newlyReadMessages)
                    CommunicationPersistenceHelper.saveNotifiedMessageIds(ctx, classId, processedNotifMessageIds)
                    val viewerDocKey = ChatVisibilityHelper.viewerDocumentKey(viewerIsTeacher, _uiState.value.currentUser.email)
                    notificationReadSyncState = NotificationLifecycleHelper.recordDismissedMessageIds(
                        state = notificationReadSyncState,
                        messageIds = newlyReadMessages.map { it.id }
                    )
                    if (reactIdsToCancel.isNotEmpty()) {
                        reactIdsToCancel.forEach { rid ->
                            notificationReadSyncState = NotificationLifecycleHelper.recordSingleNotificationRead(
                                state = notificationReadSyncState,
                                notificationId = rid
                            )
                        }
                    }
                    CommunicationPersistenceHelper.updateNotificationReadSyncStateInFirestore(
                        context = ctx,
                        classId = classId,
                        viewerDocKey = viewerDocKey,
                        state = notificationReadSyncState
                    )
                }
                if (notifsChanged) {
                    CommunicationPersistenceHelper.saveNotifications(ctx, classId, updatedNotifs, currentViewerKey())
                }
                ChatNotificationHelper.cancelMessageNotification(ctx, studentId)
                if (reactIdsToCancel.isNotEmpty()) {
                    SystemActivityNotificationHelper.cancelNotifications(ctx, reactIdsToCancel)
                }
            }
        } else {
            appContext?.let { ctx ->
                ChatNotificationHelper.cancelMessageNotification(ctx, studentId)
            }
        }
    }

    /**
     * WhatsApp "Benden Sil": Seçili mesajları yalnızca mevcut kullanıcının kendi görünümünden siler.
     * Karşı tarafın sohbet geçmişi kesinlikle silinmez.
     */
    fun deleteChatMessagesForMe(messageIds: Set<String>) {
        if (messageIds.isEmpty()) return
        val state = _uiState.value
        val classId = resolveActiveClassId()
        val viewerIsTeacher = state.currentRole == UserRole.TEACHER
        val affectedStudentIds = mutableSetOf<String>()

        val updatedRaw = rawChatMessages.map { msg ->
            if (msg.id in messageIds) {
                affectedStudentIds.add(msg.studentId)
                processedNotifMessageIds.add(msg.id)
                if (viewerIsTeacher) {
                    msg.copy(hiddenForTeacher = true)
                } else {
                    val parentKey = ChatVisibilityHelper.normalizeParentKey(state.currentUser.email, msg.studentId)
                    msg.copy(hiddenForParentEmails = (msg.hiddenForParentEmails + parentKey).distinct())
                }
            } else {
                msg
            }
        }
        rawChatMessages = updatedRaw
        val visibleAfter = filterMessagesForCurrentViewer(updatedRaw, state)

        var updatedNotifs = state.notifications
        var notifsChanged = false
        affectedStudentIds.forEach { sId ->
            val hasRemainingUnread = visibleAfter.any { msg ->
                msg.studentId == sId &&
                    msg.status != MessageStatus.READ &&
                    NotificationLifecycleHelper.isIncomingMessageForViewer(
                        msg = msg,
                        viewerIsTeacher = viewerIsTeacher,
                        viewerIsParent = !viewerIsTeacher,
                        linkedParentStudentIds = state.linkedParentStudentIds,
                        currentUserEmail = state.currentUser.email
                    )
            }
            if (!hasRemainingUnread) {
                val before = updatedNotifs.size
                updatedNotifs = NotificationLifecycleHelper.removeMessageNotificationsForStudent(updatedNotifs, sId)
                if (updatedNotifs.size != before) notifsChanged = true
                appContext?.let { ChatNotificationHelper.cancelMessageNotification(it, sId) }
            }
        }

        val deletedCount = messageIds.size
        _uiState.value = state.copy(
            chatMessages = visibleAfter,
            notifications = updatedNotifs,
            snackbarMessage = if (deletedCount == 1) {
                "Mesaj yalnızca sizin sohbetinizden silindi"
            } else {
                "$deletedCount mesaj yalnızca sizin sohbetinizden silindi"
            }
        )

        appContext?.let { ctx ->
            CommunicationPersistenceHelper.saveChatMessagesLocal(ctx, classId, updatedRaw)
            CommunicationPersistenceHelper.saveNotifiedMessageIds(ctx, classId, processedNotifMessageIds)
            if (notifsChanged) {
                CommunicationPersistenceHelper.saveNotifications(ctx, classId, updatedNotifs, currentViewerKey(state))
            }
            val parentKey = ChatVisibilityHelper.normalizeParentKey(
                state.currentUser.email,
                affectedStudentIds.firstOrNull().orEmpty()
            )
            CommunicationPersistenceHelper.hideChatMessagesForUserInFirestore(
                context = ctx,
                classId = classId,
                messageIds = messageIds,
                viewerIsTeacher = viewerIsTeacher,
                parentKey = parentKey
            )
        }
    }

    /**
     * WhatsApp "Herkesten Sil": Yalnızca kullanıcının kendi gönderdiği mesajı her iki tarafta silinmiş olarak işaretler.
     */
    fun deleteChatMessagesForEveryone(messageIds: Set<String>) {
        if (messageIds.isEmpty()) return
        val state = _uiState.value
        val classId = resolveActiveClassId()
        val viewerIsTeacher = state.currentRole == UserRole.TEACHER

        val allowedIds = rawChatMessages.filter { msg ->
            msg.id in messageIds &&
                !msg.isDeletedForEveryone &&
                ((viewerIsTeacher && msg.isFromTeacher) || (!viewerIsTeacher && !msg.isFromTeacher))
        }.map { it.id }.toSet()
        if (allowedIds.isEmpty()) return

        val updatedRaw = rawChatMessages.map { msg ->
            if (msg.id in allowedIds) {
                msg.copy(isDeletedForEveryone = true, text = "")
            } else msg
        }
        rawChatMessages = updatedRaw
        _uiState.value = state.copy(
            chatMessages = filterMessagesForCurrentViewer(updatedRaw, state),
            snackbarMessage = if (allowedIds.size == 1) {
                "Mesaj herkes için silindi"
            } else {
                "${allowedIds.size} mesaj herkes için silindi"
            }
        )
        appContext?.let { ctx ->
            CommunicationPersistenceHelper.saveChatMessagesLocal(ctx, classId, updatedRaw)
            CommunicationPersistenceHelper.deleteChatMessagesForEveryoneInFirestore(ctx, classId, allowedIds)
        }
    }

    /**
     * WhatsApp "Sohbet Geçmişini Temizle":
     * Seçili öğrenci sohbetindeki tüm geçmişi YALNIZCA mevcut kullanıcı için temizler.
     * Karşı taraf kendi geçmişini görmeye devam eder; bu saatten sonra gelen yeni mesajlar yine görünür.
     */
    fun clearChatHistoryForMe(studentId: String, parentEmail: String = "") {
        val state = _uiState.value
        val classId = resolveActiveClassId()
        val viewerIsTeacher = state.currentRole == UserRole.TEACHER
        val student = repository.students.value.find { it.id == studentId }
        val isSingleParent = (student?.allLinkedParents?.size ?: 0) <= 1

        val maxMsgTimestamp = rawChatMessages
            .filter { it.studentId == studentId }
            .maxOfOrNull { it.timestamp } ?: 0L
        val clearTs = maxOf(System.currentTimeMillis(), maxMsgTimestamp)

        val keysToSet = if (viewerIsTeacher) {
            ChatVisibilityHelper.teacherConversationClearKeys(studentId, parentEmail, isSingleParent)
        } else {
            ChatVisibilityHelper.parentConversationClearKeys(studentId)
        }

        val updatedMap = chatClearTimestamps.toMutableMap()
        keysToSet.forEach { k ->
            updatedMap[k] = maxOf(updatedMap[k] ?: 0L, clearTs)
        }
        chatClearTimestamps = updatedMap

        val updatedRaw = rawChatMessages.map { msg ->
            val matchesStudent = msg.studentId == studentId
            val matchesDirection = if (viewerIsTeacher) !msg.isFromTeacher else msg.isFromTeacher
            val matchesParent = if (!viewerIsTeacher || parentEmail.isBlank()) {
                true
            } else {
                msg.parentEmail.isBlank() || msg.parentEmail.equals(parentEmail, ignoreCase = true)
            }
            if (matchesStudent && matchesDirection && matchesParent && msg.status != MessageStatus.READ) {
                processedNotifMessageIds.add(msg.id)
                msg.copy(status = MessageStatus.READ)
            } else msg
        }
        rawChatMessages = updatedRaw

        val visibleAfter = filterMessagesForCurrentViewer(updatedRaw, state, updatedMap)
        val updatedNotifs = NotificationLifecycleHelper.removeMessageNotificationsForStudent(state.notifications, studentId)
        val notifsChanged = updatedNotifs.size != state.notifications.size

        _uiState.value = state.copy(
            chatMessages = visibleAfter,
            notifications = updatedNotifs,
            snackbarMessage = "Sohbet geçmişi yalnızca sizin için temizlendi 🧹"
        )

        appContext?.let { ctx ->
            val viewerDocKey = ChatVisibilityHelper.viewerDocumentKey(viewerIsTeacher, state.currentUser.email)
            CommunicationPersistenceHelper.saveChatClearTimestampsLocal(ctx, classId, viewerDocKey, updatedMap)
            CommunicationPersistenceHelper.updateChatClearTimestampsInFirestore(ctx, classId, viewerDocKey, updatedMap)
            CommunicationPersistenceHelper.saveChatMessagesLocal(ctx, classId, updatedRaw)
            CommunicationPersistenceHelper.saveNotifiedMessageIds(ctx, classId, processedNotifMessageIds)
            if (notifsChanged) {
                CommunicationPersistenceHelper.saveNotifications(ctx, classId, updatedNotifs, currentViewerKey(state))
            }
            ChatNotificationHelper.cancelMessageNotification(ctx, studentId)
        }
    }

    /**
     * Veli sohbet ekranında "Eski mesajları yükle" butonuna basıldığında yalnızca isteğe bağlı olarak
     * 24 saat penceresindeki bir önceki 40 mesajı tek seferlik sorguyla getirir.
     */
    fun loadOlderParentChatMessages() {
        val state = _uiState.value
        if (state.currentRole != UserRole.PARENT || state.isLoadingOlderChatMessages) return
        val ctx = appContext ?: return
        val classId = resolveActiveClassId()
        val scopedIds = state.linkedParentStudentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (classId.isBlank() || classId == "default" || scopedIds.isEmpty()) return

        val oldestTs = rawChatMessages
            .filter { it.studentId in scopedIds && !it.isTeacherClearedNotice() }
            .minOfOrNull { it.timestamp } ?: 0L
        if (oldestTs <= 0L) {
            parentOlderMessagesExhausted = true
            _uiState.value = state.copy(hasMoreOlderChatMessages = false, isLoadingOlderChatMessages = false)
            return
        }

        _uiState.value = state.copy(isLoadingOlderChatMessages = true)
        CommunicationPersistenceHelper.loadOlderChatMessagesForStudents(
            context = ctx,
            classId = classId,
            studentIds = scopedIds,
            beforeTimestamp = oldestTs,
            pageSize = CommunicationPersistenceHelper.OLDER_PARENT_CHAT_PAGE_SIZE
        ) { olderPage, hasMore ->
            viewModelScope.launch {
                val now = System.currentTimeMillis()
                if (olderPage.isNotEmpty()) {
                    parentLoadedOlderMessages = CommunicationPersistenceHelper.filterNonExpiredChatMessages(
                        (parentLoadedOlderMessages + olderPage).distinctBy { it.id },
                        now
                    )
                    rawChatMessages = CommunicationPersistenceHelper.filterNonExpiredChatMessages(
                        (rawChatMessages + olderPage).distinctBy { it.id }.sortedBy { it.timestamp },
                        now
                    )
                    CommunicationPersistenceHelper.saveChatMessagesLocal(ctx, classId, rawChatMessages)
                }
                parentOlderMessagesExhausted = !hasMore || olderPage.isEmpty()
                val cur = _uiState.value
                _uiState.value = cur.copy(
                    chatMessages = filterMessagesForCurrentViewer(rawChatMessages, cur),
                    isLoadingOlderChatMessages = false,
                    hasMoreOlderChatMessages = !parentOlderMessagesExhausted,
                    snackbarMessage = if (olderPage.isEmpty()) {
                        "24 saat içinde gösterilecek daha eski mesaj bulunmuyor"
                    } else {
                        "${olderPage.size} eski mesaj yüklendi"
                    }
                )
            }
        }
    }

    /**
     * Öğretmenin seçtiği velilerin veya tüm sınıfın mesajlarını Firestore'dan KALICI olarak siler.
     * Silinen sohbetlerde velilere "Bu sohbetin mesaj geçmişi öğretmeniniz tarafından temizlendi."
     * bilgisi anında gösterilir (24 saat sonra otomatik kaybolur).
     */
    fun permanentlyClearChatsByTeacher(
        targetStudentIds: Set<String> = emptySet(),
        clearAll: Boolean = false
    ) {
        val state = _uiState.value
        if (state.currentRole != UserRole.TEACHER) return
        val classId = resolveActiveClassId()
        if (classId.isBlank() || classId == "default") return

        val cleanTargets = targetStudentIds.map { it.trim() }.filter { it.isNotBlank() }.toSet()
        if (!clearAll && cleanTargets.isEmpty()) return

        val students = repository.students.value
        val studentsById = students.associateBy { it.id }
        val now = System.currentTimeMillis()
        val teacherName = state.currentUser.fullName.ifBlank {
            state.activeClassRoom?.teacherName?.ifBlank { "Sınıf Öğretmeni" } ?: "Sınıf Öğretmeni"
        }

        val snapshotBeforeClear = rawChatMessages
        val affectedStudentIds = linkedSetOf<String>()
        var localDeletedCount = 0
        val remainingRaw = mutableListOf<ChatMessage>()
        snapshotBeforeClear.forEach { msg ->
            val matches = clearAll || msg.studentId in cleanTargets
            if (matches) {
                if (!msg.isTeacherClearedNotice()) {
                    localDeletedCount++
                    if (msg.studentId.isNotBlank()) affectedStudentIds.add(msg.studentId)
                }
            } else {
                remainingRaw.add(msg)
            }
        }

        val noticeMessages = affectedStudentIds.mapNotNull { sid ->
            val student = studentsById[sid] ?: return@mapNotNull null
            CommunicationPersistenceHelper.buildTeacherClearedSystemMessage(
                classId = classId,
                student = student,
                teacherName = teacherName,
                nowMs = now
            )
        }

        val updatedRaw = (remainingRaw + noticeMessages)
            .distinctBy { it.id }
            .sortedBy { it.timestamp }
        rawChatMessages = updatedRaw

        // Öğretmenin kendi eski clearTimestamps'ı yeni sistem notunu gizlemesin
        val updatedNotifs = affectedStudentIds.fold(state.notifications) { acc, sid ->
            NotificationLifecycleHelper.removeMessageNotificationsForStudent(acc, sid)
        }
        val notifsChanged = updatedNotifs.size != state.notifications.size
        val visibleAfter = filterMessagesForCurrentViewer(updatedRaw, state)

        _uiState.value = state.copy(
            chatMessages = visibleAfter,
            notifications = updatedNotifs,
            snackbarMessage = when {
                clearAll && affectedStudentIds.isNotEmpty() ->
                    "Tüm sınıf mesajları kalıcı olarak temizlendi (${affectedStudentIds.size} sohbet) 🧹"
                affectedStudentIds.isNotEmpty() ->
                    "${affectedStudentIds.size} veli sohbeti kalıcı olarak temizlendi ($localDeletedCount mesaj) 🧹"
                else ->
                    "Seçilen sohbetlerde silinecek mesaj bulunmadı"
            }
        )

        appContext?.let { ctx ->
            CommunicationPersistenceHelper.saveChatMessagesLocal(ctx, classId, updatedRaw)
            if (notifsChanged) {
                CommunicationPersistenceHelper.saveNotifications(ctx, classId, updatedNotifs, currentViewerKey(state))
            }
            affectedStudentIds.forEach { sid -> ChatNotificationHelper.cancelMessageNotification(ctx, sid) }

            CommunicationPersistenceHelper.permanentlyClearChatsByTeacher(
                context = ctx,
                classId = classId,
                targetStudentIds = cleanTargets,
                clearAll = clearAll,
                currentMessages = snapshotBeforeClear,
                students = students,
                teacherName = teacherName,
                onComplete = { cloudDeletedCount, cloudAffectedCount ->
                    if (cloudDeletedCount > localDeletedCount && cloudAffectedCount > 0) {
                        viewModelScope.launch {
                            _uiState.value = _uiState.value.copy(
                                snackbarMessage = "Buluttan toplam $cloudDeletedCount mesaj kalıcı olarak temizlendi 🧹"
                            )
                        }
                    }
                },
                onFailure = { err ->
                    viewModelScope.launch {
                        _uiState.value = _uiState.value.copy(
                            snackbarMessage = "Bulut temizleme tamamlanamadı: ${err.localizedMessage ?: "Bağlantı hatası"}"
                        )
                    }
                }
            )
        }
    }

    fun markNotificationAsRead(notificationId: String) {
        val state = _uiState.value
        val classId = resolveActiveClassId()
        val viewerKey = currentViewerKey(state)
        val viewerIsTeacher = state.currentRole == UserRole.TEACHER
        val viewerDocKey = ChatVisibilityHelper.viewerDocumentKey(viewerIsTeacher, state.currentUser.email)
        val removed = state.notifications.firstOrNull { it.id == notificationId }
        val updatedNotifs = state.notifications.filterNot { it.id == notificationId }

        val isSpecialMessageAlert = removed != null &&
            (removed.id.startsWith("msg_react_") || removed.id.startsWith("sched_confirm_"))
        val extraDismissedMsgIds = if (removed?.type == NotificationType.MESSAGE && !isSpecialMessageAlert && !removed.targetId.isNullOrBlank()) {
            rawChatMessages.filter { msg ->
                msg.studentId == removed.targetId &&
                    msg.status != MessageStatus.READ &&
                    !msg.isDeletedForEveryone &&
                    NotificationLifecycleHelper.isIncomingMessageForViewer(
                        msg = msg,
                        viewerIsTeacher = viewerIsTeacher,
                        viewerIsParent = !viewerIsTeacher,
                        linkedParentStudentIds = state.linkedParentStudentIds,
                        currentUserEmail = state.currentUser.email
                    )
            }.map { it.id }
        } else {
            emptyList()
        }

        notificationReadSyncState = NotificationLifecycleHelper.recordSingleNotificationRead(
            state = notificationReadSyncState,
            notificationId = notificationId,
            extraDismissedMessageIds = extraDismissedMsgIds
        )
        if (notificationId.startsWith("notif_")) {
            val strippedKey = notificationId.removePrefix("notif_")
            if (strippedKey.isNotBlank()) {
                seenActivityEventKeys = seenActivityEventKeys + strippedKey
            }
        }
        if (extraDismissedMsgIds.isNotEmpty()) {
            processedNotifMessageIds.addAll(extraDismissedMsgIds)
        }

        _uiState.value = state.copy(notifications = updatedNotifs)
        appContext?.let { ctx ->
            CommunicationPersistenceHelper.saveNotifications(ctx, classId, updatedNotifs, viewerKey)
            if (extraDismissedMsgIds.isNotEmpty()) {
                CommunicationPersistenceHelper.saveNotifiedMessageIds(ctx, classId, processedNotifMessageIds)
            }
            CommunicationPersistenceHelper.saveActivityNotificationState(
                context = ctx,
                classId = classId,
                viewerKey = viewerKey,
                baselineMs = maxOf(activityBaselineTimestampMs, NotificationLifecycleHelper.effectiveBaselineMs(notificationReadSyncState)),
                seenKeys = seenActivityEventKeys
            )
            CommunicationPersistenceHelper.updateNotificationReadSyncStateInFirestore(
                context = ctx,
                classId = classId,
                viewerDocKey = viewerDocKey,
                state = notificationReadSyncState
            )
            val remainingDeferred = NotificationPreferencesHelper.pruneDeferredNotifications(ctx, viewerKey, notificationReadSyncState)
            if (remainingDeferred != _uiState.value.deferredQuietCount) {
                _uiState.value = _uiState.value.copy(deferredQuietCount = remainingDeferred)
            }
            if (removed?.type == NotificationType.MESSAGE && !isSpecialMessageAlert && !removed.targetId.isNullOrBlank()) {
                ChatNotificationHelper.cancelMessageNotification(ctx, removed.targetId)
            } else if (removed != null && NotificationLifecycleHelper.isUpdateNotification(removed)) {
                AppUpdateNotificationHelper.cancelUpdateNotification(ctx)
            } else {
                SystemActivityNotificationHelper.cancelNotification(ctx, notificationId)
            }
        }
    }

    fun markAllNotificationsAsRead() {
        val state = _uiState.value
        val classId = resolveActiveClassId()
        val viewerKey = currentViewerKey(state)
        val viewerIsTeacher = state.currentRole == UserRole.TEACHER
        val viewerDocKey = ChatVisibilityHelper.viewerDocumentKey(viewerIsTeacher, state.currentUser.email)
        val current = state.notifications
        val now = System.currentTimeMillis()
        val messageStudentIds = current
            .filter { it.type == NotificationType.MESSAGE && !it.targetId.isNullOrBlank() }
            .mapNotNull { it.targetId }
            .distinct()
        val currentUnreadIncomingMsgIds = rawChatMessages.filter { msg ->
            msg.status != MessageStatus.READ &&
                !msg.isDeletedForEveryone &&
                NotificationLifecycleHelper.isIncomingMessageForViewer(
                    msg = msg,
                    viewerIsTeacher = viewerIsTeacher,
                    viewerIsParent = !viewerIsTeacher,
                    linkedParentStudentIds = state.linkedParentStudentIds,
                    currentUserEmail = state.currentUser.email,
                    nowMillis = now
                )
        }.map { it.id }

        if (current.isEmpty() && currentUnreadIncomingMsgIds.isEmpty() && state.deferredQuietCount == 0) {
            return
        }

        notificationReadSyncState = NotificationLifecycleHelper.recordAllNotificationsRead(
            state = notificationReadSyncState,
            currentNotifications = current,
            currentUnreadMessageIds = currentUnreadIncomingMsgIds,
            currentSeenEventKeys = seenActivityEventKeys,
            nowMillis = now
        )
        activityBaselineTimestampMs = maxOf(
            activityBaselineTimestampMs,
            NotificationLifecycleHelper.effectiveBaselineMs(notificationReadSyncState)
        )
        seenActivityEventKeys = seenActivityEventKeys + notificationReadSyncState.seenEventKeys
        if (currentUnreadIncomingMsgIds.isNotEmpty()) {
            processedNotifMessageIds.addAll(currentUnreadIncomingMsgIds)
        }

        _uiState.value = state.copy(notifications = emptyList())
        appContext?.let { ctx ->
            CommunicationPersistenceHelper.saveNotifications(ctx, classId, emptyList(), viewerKey)
            CommunicationPersistenceHelper.saveActivityNotificationState(
                context = ctx,
                classId = classId,
                viewerKey = viewerKey,
                baselineMs = activityBaselineTimestampMs,
                seenKeys = seenActivityEventKeys
            )
            if (currentUnreadIncomingMsgIds.isNotEmpty()) {
                CommunicationPersistenceHelper.saveNotifiedMessageIds(ctx, classId, processedNotifMessageIds)
            }
            CommunicationPersistenceHelper.updateNotificationReadSyncStateInFirestore(
                context = ctx,
                classId = classId,
                viewerDocKey = viewerDocKey,
                state = notificationReadSyncState
            )
            val remainingDeferred = NotificationPreferencesHelper.pruneDeferredNotifications(ctx, viewerKey, notificationReadSyncState)
            if (remainingDeferred != _uiState.value.deferredQuietCount) {
                _uiState.value = _uiState.value.copy(deferredQuietCount = remainingDeferred)
            }
            ChatNotificationHelper.cancelAllMessageNotifications(ctx, messageStudentIds)
            AppUpdateNotificationHelper.cancelUpdateNotification(ctx)
            SystemActivityNotificationHelper.cancelNotifications(ctx, current.map { it.id })
        }
    }

    fun setNotificationCenterOpen(isOpen: Boolean) {
        _uiState.value = _uiState.value.copy(isNotificationCenterOpen = isOpen)
    }

    fun setActiveChatStudent(studentId: String?) {
        _uiState.value = _uiState.value.copy(activeChatStudentId = studentId)
        if (!studentId.isNullOrBlank() &&
            isAppInForeground &&
            _uiState.value.currentRole == UserRole.TEACHER &&
            _uiState.value.currentSubPage == DashboardSubPage.ILETISIM_MESAJLAR
        ) {
            markChatMessagesAsRead(studentId, viewerIsTeacher = true)
        }
    }

    fun setParentCommunicationScreenState(isCommTabActive: Boolean, isChatSubTabActive: Boolean) {
        isParentCommunicationTabActive = isCommTabActive
        isParentChatSubTabActive = isChatSubTabActive
        val state = _uiState.value
        val activeStudentId = state.activeParentStudentId
        if (isCommTabActive && isChatSubTabActive && isAppInForeground && state.currentRole == UserRole.PARENT && !activeStudentId.isNullOrBlank()) {
            markChatMessagesAsRead(activeStudentId, viewerIsTeacher = false)
        }
    }

    fun openChatFromNotification(studentId: String, isTeacherTarget: Boolean? = null) {
        val state = _uiState.value
        val openAsTeacher = isTeacherTarget ?: (state.currentRole == UserRole.TEACHER)
        if (openAsTeacher && state.currentRole == UserRole.TEACHER) {
            _uiState.value = state.copy(
                currentScreen = ScreenState.TEACHER_DASHBOARD,
                currentSubPage = DashboardSubPage.ILETISIM_MESAJLAR,
                activeChatStudentId = studentId
            )
            markChatMessagesAsRead(studentId, viewerIsTeacher = true)
        } else if (state.currentRole == UserRole.PARENT) {
            val resolvedStudentId = if (studentId in state.linkedParentStudentIds) studentId else state.activeParentStudentId
            _uiState.value = state.copy(
                currentScreen = ScreenState.PARENT_PORTAL,
                activeParentStudentId = resolvedStudentId,
                requestedParentTabName = "COMMUNICATION",
                requestedParentCommIsChat = true
            )
            if (!resolvedStudentId.isNullOrBlank()) {
                markChatMessagesAsRead(resolvedStudentId, viewerIsTeacher = false)
            }
        }
    }

    fun openNotificationFromSystemBar(
        notifId: String?,
        typeName: String?,
        targetSubPageName: String?,
        targetId: String?,
        isTeacherTarget: Boolean?
    ) {
        if (!notifId.isNullOrBlank()) {
            markNotificationAsRead(notifId)
        }
        val parsedType = typeName?.let {
            try { NotificationType.valueOf(it) } catch (_: Exception) { null }
        } ?: return

        if (parsedType == NotificationType.APP_UPDATE) {
            openGlobalUpdateDialog()
            return
        }
        if (parsedType == NotificationType.MESSAGE && !targetId.isNullOrBlank()) {
            openChatFromNotification(targetId, isTeacherTarget)
            return
        }

        val state = _uiState.value
        val openAsTeacher = isTeacherTarget ?: (state.currentRole == UserRole.TEACHER)
        if (openAsTeacher && state.currentRole == UserRole.TEACHER) {
            val targetPage = targetSubPageName?.let {
                try { DashboardSubPage.valueOf(it) } catch (_: Exception) { null }
            } ?: when (parsedType) {
                NotificationType.PARENT_REGISTRATION -> DashboardSubPage.SINIF_LISTESI
                NotificationType.STAR_REWARD -> DashboardSubPage.YILDIZLAR_SINIFI
                NotificationType.LIBRARY -> DashboardSubPage.KITAPLIK_LISTE
                NotificationType.TOURNAMENT -> DashboardSubPage.TURNUVA_DEVAM_EDENLER
                NotificationType.MESSAGE -> DashboardSubPage.ILETISIM_MESAJLAR
                NotificationType.SCHEDULE -> DashboardSubPage.DERS_PROGRAMI
                NotificationType.SEATING -> DashboardSubPage.OTURMA_PLANI
                NotificationType.GROUP -> DashboardSubPage.GRUP_OLUSTURMA
                NotificationType.ANNOUNCEMENT,
                NotificationType.APP_UPDATE -> DashboardSubPage.ILETISIM_DUYURULAR
            }
            _uiState.value = state.copy(
                currentScreen = ScreenState.TEACHER_DASHBOARD,
                currentSubPage = targetPage,
                activeChatStudentId = if (targetPage == DashboardSubPage.ILETISIM_MESAJLAR) targetId else state.activeChatStudentId
            )
        } else if (state.currentRole == UserRole.PARENT) {
            val resolvedStudentId = if (!targetId.isNullOrBlank() && targetId in state.linkedParentStudentIds) {
                targetId
            } else {
                state.activeParentStudentId
            }
            val (tabName, isChatSubTab) = if (targetSubPageName.equals("GIFT_EVENT", ignoreCase = true)) {
                "GIFT_EVENT" to null
            } else when (parsedType) {
                NotificationType.STAR_REWARD -> "STARS" to null
                NotificationType.LIBRARY -> "READING" to null
                NotificationType.TOURNAMENT -> "TOURNAMENT" to null
                NotificationType.ANNOUNCEMENT -> "COMMUNICATION" to false
                NotificationType.MESSAGE -> "COMMUNICATION" to true
                NotificationType.SCHEDULE -> "SCHEDULE" to null
                NotificationType.SEATING -> "SEATING" to null
                NotificationType.GROUP,
                NotificationType.PARENT_REGISTRATION,
                NotificationType.APP_UPDATE -> "HOME" to null
            }
            _uiState.value = state.copy(
                currentScreen = ScreenState.PARENT_PORTAL,
                activeParentStudentId = resolvedStudentId,
                requestedParentTabName = tabName,
                requestedParentCommIsChat = isChatSubTab
            )
        }
    }

    fun consumeRequestedParentTab() {
        if (_uiState.value.requestedParentTabName != null || _uiState.value.requestedParentCommIsChat != null) {
            _uiState.value = _uiState.value.copy(
                requestedParentTabName = null,
                requestedParentCommIsChat = null
            )
        }
    }

    fun launchTestSignIn(onComplete: () -> Unit = {}) {
        enterTestMode()
        onComplete()
    }

    fun enterTestMode() {
        val testUid = "test_ogretmen_preview_id"
        repository.enableTestMode(testUid)
        val defaultClass = repository.seedDefaultTestClassroom(testUid)
        loadScheduleFromStorage(defaultClass.id)
        loadSeatingPlanFromStorage(defaultClass.id)
        loadCommunicationFromStorage(defaultClass.id)
        _uiState.value = _uiState.value.copy(
            currentUser = AuthenticatedUser(
                fullName = "Cihan Özel",
                email = "cihan.ozel10@gmail.com",
                provider = "Önizleme Test Modu",
                avatarInitials = "CÖ"
            ),
            currentRole = UserRole.TEACHER,
            isKvkkAccepted = true,
            isTestMode = true,
            activeClassRoom = defaultClass,
            currentScreen = ScreenState.TEACHER_DASHBOARD,
            currentSubPage = DashboardSubPage.ANA_SAYFA,
            snackbarMessage = "Önizleme Test Modu: 4/D Sınıfı (25 Öğrenci) hazır yüklendi."
        )
        refreshChatClearStateForCurrentViewer(defaultClass.id, forceReload = true)
        ensureWebDataMigrationIfNeeded(
            classId = defaultClass.id,
            teacherUid = testUid,
            teacherEmail = "cihan.ozel10@gmail.com"
        )
    }

    private fun ensureWebDataMigrationIfNeeded(
        classId: String,
        teacherUid: String,
        teacherEmail: String,
        force: Boolean = false,
        customJsonStr: String? = null
    ) {
        val ctx = appContext ?: return
        if (!force && customJsonStr.isNullOrBlank() && !com.example.util.WebDataMigrationHelper.isTargetTeacherEmail(teacherEmail)) {
            return
        }
        val wasAlreadyMigrated = com.example.util.WebDataMigrationHelper.hasCompletedMigration(ctx, classId)
        viewModelScope.launch {
            val summary = com.example.util.WebDataMigrationHelper.migrateClassroomData(
                context = ctx,
                repository = repository,
                classId = classId,
                teacherUid = teacherUid,
                customJsonStr = customJsonStr,
                force = force
            )
            if (summary.success) {
                previousActivitySnapshot = null
                seedLocalActivitySnapshotsIfNeeded(ctx, classId, forceAllLocal = true)
                if (force || !customJsonStr.isNullOrBlank() || !wasAlreadyMigrated) {
                    _uiState.value = _uiState.value.copy(snackbarMessage = summary.message)
                }
            } else if (force || !customJsonStr.isNullOrBlank()) {
                _uiState.value = _uiState.value.copy(snackbarMessage = "⚠️ ${summary.message}")
            }
        }
    }

    fun syncWebMigrationDataNow(customJsonStr: String? = null) {
        val state = _uiState.value
        val classId = resolveActiveClassId()
        val uid = try { Firebase.auth.currentUser?.uid } catch (_: Throwable) { null } ?: "teacher_uid"
        ensureWebDataMigrationIfNeeded(
            classId = classId,
            teacherUid = uid,
            teacherEmail = state.currentUser.email,
            force = true,
            customJsonStr = customJsonStr
        )
    }

    fun refreshCurrentUser(forceRetry: Boolean = false) {
        if (_uiState.value.isDeleting) return
        if (_uiState.value.isTestMode && Firebase.auth.currentUser == null) {
            return
        }

        val fbUser = Firebase.auth.currentUser
        if (fbUser != null) {
            if (!forceRetry && lastResolvedUid == fbUser.uid && _uiState.value.currentScreen != ScreenState.GOOGLE_SIGN_IN) {
                return
            }
            if (!forceRetry && refreshUserJob?.isActive == true && activeResolvingUid == fbUser.uid) {
                return
            }
            if (forceRetry) {
                lastResolvedUid = null
            }
            refreshUserJob?.cancel()
            activeResolvingUid = fbUser.uid

            val userEmail = (fbUser.email ?: "").ifBlank { "cihan.ozel10@gmail.com" }
            var name = fbUser.displayName
            if (name.isNullOrBlank() || name == "Öğretmen") {
                name = userEmail.substringBefore("@")
                    .replace(".", " ")
                    .replace("_", " ")
                    .split(" ")
                    .filter { it.isNotBlank() }
                    .joinToString(" ") { it.replaceFirstChar { c -> c.uppercaseChar() } }
                    .ifBlank { "Cihan Özel" }
            }

            val initials = name.split(" ")
                .filter { it.isNotBlank() }
                .take(2)
                .map { it.first().uppercaseChar() }
                .joinToString("")
                .ifEmpty { "CÖ" }

            val photoUrl = fbUser.photoUrl?.toString()
            val shouldShowResolvingUi = _uiState.value.currentScreen == ScreenState.GOOGLE_SIGN_IN ||
                _uiState.value.currentScreen == ScreenState.ROLE_AND_KVKK
            _uiState.value = _uiState.value.copy(
                isAuthResolving = shouldShowResolvingUi,
                currentUser = AuthenticatedUser(
                    fullName = name,
                    email = userEmail,
                    provider = if (fbUser.providerData.any { it.providerId == "google.com" }) "Google Hesabı" else "E-posta",
                    avatarInitials = initials,
                    photoUrl = photoUrl
                )
            )

            // Yerel önbellekten yalnızca bu kullanıcıya (UID / e-posta) ait doğrulanmış oturum bilgisini ve yer imini oku
            val localPrefs = appContext?.getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
            val savedUidLocal = localPrefs?.getString("key_user_uid", "") ?: ""
            val savedEmailLocal = localPrefs?.getString("key_user_email", "") ?: ""
            val savedRoleLocal = localPrefs?.getString("key_saved_role", "") ?: ""
            val savedClassIdLocal = localPrefs?.getString("key_linked_classroom_id", "")?.takeIf {
                it.isNotBlank() && it != "default"
            }
            val savedLinkedIdsStrLocal = localPrefs?.getString("key_linked_student_ids", "") ?: ""
            val savedLinkedIdsLocal = if (savedLinkedIdsStrLocal.isNotBlank()) {
                savedLinkedIdsStrLocal.split(",").map { it.trim() }.filter { it.isNotBlank() }
            } else emptyList()
            val localSessionMatchesUser = AuthSessionRoutingHelper.doesSavedSessionMatchUser(
                savedUid = savedUidLocal,
                currentUid = fbUser.uid,
                savedEmail = savedEmailLocal,
                currentEmail = userEmail
            )
            val matchedBookmark = AuthSessionRoutingHelper.findBookmarkFromJson(
                existingJson = localPrefs?.getString("key_account_bookmarks_json", ""),
                uid = fbUser.uid,
                email = userEmail
            )
            val bookmarkClassRoom: ClassRoom? = matchedBookmark?.takeIf {
                it.classId.isNotBlank() && it.classId != "default"
            }?.let { bm ->
                ClassRoom(
                    id = bm.classId,
                    cityName = bm.cityName,
                    districtName = bm.districtName,
                    schoolName = bm.schoolName,
                    gradeLevel = bm.gradeLevel,
                    section = bm.section,
                    teacherName = bm.teacherName,
                    teacherEmail = bm.teacherEmail,
                    inviteCode = bm.inviteCode,
                    isOccupied = true
                )
            }
            val localCachedClassRoom: ClassRoom? = if (localSessionMatchesUser && savedClassIdLocal != null) {
                _uiState.value.activeClassRoom?.takeIf { it.id == savedClassIdLocal }
                    ?: localPrefs?.let { p ->
                        ClassRoom(
                            id = savedClassIdLocal,
                            cityName = p.getString("key_classroom_city", "") ?: "",
                            districtName = p.getString("key_classroom_district", "") ?: "",
                            schoolName = p.getString("key_classroom_school", "") ?: "",
                            gradeLevel = p.getInt("key_classroom_grade", 4),
                            section = p.getString("key_classroom_section", "A") ?: "A",
                            teacherName = p.getString("key_classroom_teacher_name", "") ?: "",
                            teacherEmail = p.getString("key_classroom_teacher_email", "") ?: "",
                            inviteCode = p.getString("key_classroom_invite_code", "") ?: "",
                            isOccupied = true
                        )
                    }
            } else {
                bookmarkClassRoom
            }
            val hasMatchingLocalTeacherClass = (
                localSessionMatchesUser &&
                    savedRoleLocal == UserRole.TEACHER.code &&
                    localCachedClassRoom != null
                ) || (
                matchedBookmark != null &&
                    matchedBookmark.roleCode == UserRole.TEACHER.code &&
                    bookmarkClassRoom != null
                )
            val hasMatchingLocalParentSession = (
                localSessionMatchesUser && (
                    savedRoleLocal == UserRole.PARENT.code ||
                        savedLinkedIdsLocal.isNotEmpty() ||
                        (_uiState.value.currentRole == UserRole.PARENT && _uiState.value.linkedParentStudentIds.isNotEmpty())
                    )
                ) || (
                matchedBookmark != null && matchedBookmark.roleCode == UserRole.PARENT.code
                )
            val combinedLocalLinkedIds = (
                (if (localSessionMatchesUser) savedLinkedIdsLocal else emptyList()) +
                    matchedBookmark?.linkedStudentIds.orEmpty() +
                    (if (localSessionMatchesUser) _uiState.value.linkedParentStudentIds else emptyList())
                ).map { it.trim() }.filter { it.isNotBlank() }.distinct()

            fun markSessionCloudVerifiedNow() {
                localPrefs?.edit()
                    ?.putString("key_session_cloud_verified_uid", fbUser.uid)
                    ?.putLong("key_session_cloud_verified_at", System.currentTimeMillis())
                    ?.apply()
            }

            fun enterTeacherDashboard(
                room: ClassRoom,
                preserveCurrentSubPage: Boolean = false,
                markCloudVerified: Boolean = false
            ) {
                lastResolvedUid = fbUser.uid
                if (markCloudVerified) markSessionCloudVerifiedNow()
                repository.stopSetupWizardObserving()
                repository.observeActiveClassroom(room.id)
                val nextSubPage = if (preserveCurrentSubPage && _uiState.value.currentScreen == ScreenState.TEACHER_DASHBOARD) {
                    _uiState.value.currentSubPage
                } else {
                    DashboardSubPage.ANA_SAYFA
                }
                _uiState.value = _uiState.value.copy(
                    activeClassRoom = room,
                    currentRole = UserRole.TEACHER,
                    isKvkkAccepted = true,
                    currentScreen = ScreenState.TEACHER_DASHBOARD,
                    currentSubPage = nextSubPage,
                    isAuthResolving = false
                )
                saveParentSessionState()
                repository.observeStudents(room.id)
                loadScheduleFromStorage(room.id)
                loadSeatingPlanFromStorage(room.id)
                loadCommunicationFromStorage(room.id)
                loadGroupMakerFromStorage(room.id)
                syncLivePresenceSocket()
                syncBackgroundWorkersAndPushToken(_uiState.value)
            }

            fun enterParentPortal(
                parentClass: ClassRoom,
                combinedLinkedStudentIds: List<String>,
                shouldHealRoleInCloud: Boolean,
                markCloudVerified: Boolean = false
            ) {
                val activeStudentId = if (_uiState.value.activeParentStudentId in combinedLinkedStudentIds) {
                    _uiState.value.activeParentStudentId
                } else {
                    combinedLinkedStudentIds.firstOrNull()
                }
                lastResolvedUid = fbUser.uid
                if (markCloudVerified) markSessionCloudVerifiedNow()
                repository.stopSetupWizardObserving()
                repository.observeActiveClassroom(parentClass.id)
                _uiState.value = _uiState.value.copy(
                    activeClassRoom = parentClass,
                    currentRole = UserRole.PARENT,
                    isKvkkAccepted = true,
                    currentScreen = ScreenState.PARENT_PORTAL,
                    linkedParentStudentIds = combinedLinkedStudentIds,
                    activeParentStudentId = activeStudentId,
                    isAuthResolving = false
                )
                repository.observeStudentsForParent(parentClass.id, combinedLinkedStudentIds)
                loadScheduleFromStorage(parentClass.id)
                loadSeatingPlanFromStorage(parentClass.id)
                loadGroupMakerFromStorage(parentClass.id)
                loadCommunicationFromStorage(parentClass.id)
                reloadNotificationPreferences(_uiState.value)
                refreshChatClearStateForCurrentViewer(parentClass.id, forceReload = false)
                saveParentSessionState()
                syncLivePresenceSocket()
                syncBackgroundWorkersAndPushToken(_uiState.value)

                viewModelScope.launch {
                    try {
                        if (shouldHealRoleInCloud) {
                            repository.updateUserRole(fbUser.uid, "PARENT")
                        }
                    } catch (_: Exception) {}
                }
            }

            // Yakın zamanda bulutta doğrulanmış yerel oturum varsa her soğuk başlangıçta
            // users/{uid} + classrooms/{id} tekrarını atlayarak anında paneli aç (canlı sınıf/öğrenci
            // dinleyicileri yine de güncel veriyi anında alır; 6 saatte bir veya hesap değişince bulut doğrulaması çalışır).
            val hasCompleteLocalTeacher = hasMatchingLocalTeacherClass && localCachedClassRoom != null
            val hasCompleteLocalParent = hasMatchingLocalParentSession &&
                localCachedClassRoom != null &&
                combinedLocalLinkedIds.isNotEmpty()
            val canFastPathVerifiedSession = AuthSessionRoutingHelper.shouldUseCachedVerifiedSession(
                forceRetry = forceRetry,
                localSessionMatchesUser = localSessionMatchesUser,
                hasCompleteLocalSession = hasCompleteLocalTeacher || hasCompleteLocalParent,
                verifiedUid = localPrefs?.getString("key_session_cloud_verified_uid", ""),
                currentUid = fbUser.uid,
                lastVerifiedAtMs = localPrefs?.getLong("key_session_cloud_verified_at", 0L) ?: 0L
            )
            if (canFastPathVerifiedSession && localCachedClassRoom != null) {
                activeResolvingUid = null
                if (hasCompleteLocalTeacher) {
                    enterTeacherDashboard(localCachedClassRoom, preserveCurrentSubPage = true, markCloudVerified = false)
                } else {
                    enterParentPortal(localCachedClassRoom, combinedLocalLinkedIds, shouldHealRoleInCloud = false, markCloudVerified = false)
                }
                return
            }

            fun handleTransientNetworkFailure() {
                if (Firebase.auth.currentUser?.uid != fbUser.uid || _uiState.value.isDeleting) return
                when {
                    hasMatchingLocalTeacherClass && localCachedClassRoom != null -> {
                        enterTeacherDashboard(localCachedClassRoom, preserveCurrentSubPage = true)
                    }
                    hasMatchingLocalParentSession && localCachedClassRoom != null -> {
                        enterParentPortal(localCachedClassRoom, combinedLocalLinkedIds, shouldHealRoleInCloud = false)
                    }
                    _uiState.value.currentScreen == ScreenState.TEACHER_DASHBOARD ||
                        _uiState.value.currentScreen == ScreenState.PARENT_PORTAL -> {
                        _uiState.value = _uiState.value.copy(isAuthResolving = false)
                    }
                    else -> {
                        // Mevcut rol doğrulanamadıysa kullanıcıyı ASLA rol seçim ekranına düşürme ve yeniden denemeyi kilitleme
                        lastResolvedUid = null
                        val userFacingMsg = if (com.example.util.FirestoreQuotaGuard.isForegroundCoolingDown()) {
                            com.example.util.FirestoreQuotaGuard.QUOTA_USER_MESSAGE
                        } else {
                            "Sunucu yanıtı gecikti, rolünüz doğrulanamadı. Bağlantınızı kontrol edip yeniden deneyebilirsiniz."
                        }
                        _uiState.value = _uiState.value.copy(
                            currentScreen = ScreenState.GOOGLE_SIGN_IN,
                            isAuthResolving = false,
                            snackbarMessage = userFacingMsg
                        )
                    }
                }
            }

            suspend fun executeSingleCloudResolutionAttempt(): Boolean {
                val completed = withTimeoutOrNull(18_000L) {
                    withTimeoutOrNull(2500L) {
                        try { fbUser.getIdToken(false).await() } catch (_: Exception) {}
                    }

                    val profile = repository.ensureUserProfile(fbUser.uid, name, userEmail)
                    if (Firebase.auth.currentUser?.uid != fbUser.uid || _uiState.value.isDeleting) return@withTimeoutOrNull true

                    // Eğer kullanıcı ilk kez kayıt oluyorsa veya hesabını sildikten sonra tekrar üye olduysa,
                    // eski hiçbir sınıf/veli bilgisini geri getirme; doğrudan Rol ve KVKK ekranından sıfır başlat!
                    if (profile.isFreshRegistration) {
                        val cleanedBookmarks = AuthSessionRoutingHelper.removeBookmarkFromJson(
                            existingJson = localPrefs?.getString("key_account_bookmarks_json", ""),
                            uid = fbUser.uid,
                            email = userEmail
                        )
                        localPrefs?.edit()
                            ?.remove("key_user_uid")
                            ?.remove("key_saved_role")
                            ?.remove("key_linked_classroom_id")
                            ?.remove("key_linked_student_ids")
                            ?.remove("key_active_parent_student_id")
                            ?.remove("key_session_cloud_verified_uid")
                            ?.remove("key_session_cloud_verified_at")
                            ?.putString("key_account_bookmarks_json", cleanedBookmarks)
                            ?.apply()
                        lastResolvedUid = fbUser.uid
                        _uiState.value = _uiState.value.copy(
                            activeClassRoom = null,
                            currentRole = UserRole.MEMBER,
                            isKvkkAccepted = false,
                            linkedParentStudentIds = emptyList(),
                            activeParentStudentId = null,
                            isAuthResolving = false,
                            currentScreen = ScreenState.ROLE_AND_KVKK
                        )
                        return@withTimeoutOrNull true
                    }

                    val isProfileTeacher = AuthSessionRoutingHelper.isTeacherRole(profile.role)
                    val isProfileParent = AuthSessionRoutingHelper.isParentRole(profile.role)
                    val assignedClassId = profile.assignedClassId
                        ?.takeIf { it.isNotBlank() && it != "default" }
                        ?: if (isProfileTeacher) localCachedClassRoom?.id?.takeIf { it.isNotBlank() && it != "default" } else null

                    // 1. Eğer profilde kesin assignedClassId varsa önce doğrudan o tek belgeyi (REST+SDK yarışıyla ~250ms) oku
                    var resolvedClass: ClassRoom? = null
                    if (!assignedClassId.isNullOrBlank()) {
                        resolvedClass = repository.fetchClassroomById(assignedClassId)
                    }
                    if (Firebase.auth.currentUser?.uid != fbUser.uid || _uiState.value.isDeleting) return@withTimeoutOrNull true

                    val preferredClassId = profile.linkedClassroomId?.takeIf { it.isNotBlank() && it != "default" }
                        ?: if (hasMatchingLocalParentSession) localCachedClassRoom?.id?.takeIf { it.isNotBlank() && it != "default" } else null
                    val preferredStudentIds = (profile.linkedStudentIds + combinedLocalLinkedIds)
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .distinct()

                    // 2. Doğrudan sınıf bulunamadıysa rol profiline göre yalnızca gerekli sorguları çalıştır.
                    // Kesin VELİ profilinde öğretmen sınıfı araması yapılmaz (her veli açılışında 2-4 gereksiz
                    // Firestore sorgusunu önler); yalnızca bağlı öğrenci bulunamazsa emniyet yedeği olarak bakılır.
                    var parentLinkedMatches: List<Pair<Student, ClassRoom>> = emptyList()
                    if (resolvedClass == null) {
                        val skipTeacherLookupUpfront = isProfileParent && !isProfileTeacher
                        val (teacherFound, parentFound) = coroutineScope {
                            val teacherDeferred = async {
                                if (skipTeacherLookupUpfront) {
                                    null
                                } else {
                                    repository.findTeacherClassroom(
                                        uid = fbUser.uid,
                                        teacherEmail = userEmail,
                                        allowEmailFallbackForDifferentUid = !profile.isFreshRegistration,
                                        allowFullCollectionScan = isProfileTeacher
                                    )
                                }
                            }
                            val parentDeferred = async {
                                if (isProfileTeacher && !hasMatchingLocalParentSession) {
                                    emptyList()
                                } else {
                                    repository.findStudentsLinkedToParent(
                                        userEmail = userEmail,
                                        preferredClassId = preferredClassId,
                                        preferredStudentIds = preferredStudentIds
                                    )
                                }
                            }
                            Pair(teacherDeferred.await(), parentDeferred.await())
                        }
                        resolvedClass = teacherFound
                        parentLinkedMatches = parentFound
                        if (skipTeacherLookupUpfront && resolvedClass == null && parentLinkedMatches.isEmpty()) {
                            resolvedClass = repository.findTeacherClassroom(
                                uid = fbUser.uid,
                                teacherEmail = userEmail,
                                allowEmailFallbackForDifferentUid = !profile.isFreshRegistration,
                                allowFullCollectionScan = false
                            )
                        }
                    }

                    if (Firebase.auth.currentUser?.uid != fbUser.uid || _uiState.value.isDeleting) return@withTimeoutOrNull true

                    val routeTarget = AuthSessionRoutingHelper.resolveAuthenticatedRoute(
                        isFreshRegistration = profile.isFreshRegistration,
                        profileLoadedFromCloud = profile.loadedFromCloud,
                        profileRole = profile.role,
                        hasResolvedTeacherClass = resolvedClass != null,
                        hasCloudLinkedParentStudents = parentLinkedMatches.isNotEmpty(),
                        hasMatchingLocalTeacherClass = hasMatchingLocalTeacherClass,
                        hasMatchingLocalParentSession = hasMatchingLocalParentSession
                    )

                    when (routeTarget) {
                        AuthSessionRoutingHelper.AuthenticatedRouteTarget.TEACHER_DASHBOARD -> {
                            val targetRoom = resolvedClass ?: localCachedClassRoom
                            if (targetRoom != null) {
                                enterTeacherDashboard(
                                    room = targetRoom,
                                    preserveCurrentSubPage = true,
                                    markCloudVerified = profile.loadedFromCloud || resolvedClass != null
                                )
                                true
                            } else {
                                false
                            }
                        }
                        AuthSessionRoutingHelper.AuthenticatedRouteTarget.PARENT_PORTAL -> {
                            val combinedLinkedStudentIds = if (parentLinkedMatches.isNotEmpty()) {
                                parentLinkedMatches.map { it.first.id }.distinct()
                            } else {
                                preferredStudentIds.filter { id ->
                                    val s = repository.students.value.find { it.id == id }
                                    s == null || s.isParentLinked
                                }
                            }
                            val parentClass = parentLinkedMatches.firstOrNull()?.second
                                ?: localCachedClassRoom
                                ?: _uiState.value.activeClassRoom
                                ?: repository.defaultSampleClass
                            enterParentPortal(
                                parentClass = parentClass,
                                combinedLinkedStudentIds = combinedLinkedStudentIds,
                                shouldHealRoleInCloud = !isProfileParent,
                                markCloudVerified = profile.loadedFromCloud || parentLinkedMatches.isNotEmpty()
                            )
                            true
                        }
                        AuthSessionRoutingHelper.AuthenticatedRouteTarget.TEACHER_SETUP -> {
                            lastResolvedUid = fbUser.uid
                            _uiState.value.selectedCity?.id?.let { cid ->
                                repository.startSetupWizardObserving(cid)
                            }
                            _uiState.value = _uiState.value.copy(
                                currentRole = UserRole.TEACHER,
                                isKvkkAccepted = true,
                                currentScreen = ScreenState.TEACHER_SETUP,
                                isAuthResolving = false
                            )
                            saveParentSessionState()
                            true
                        }
                        AuthSessionRoutingHelper.AuthenticatedRouteTarget.ROLE_AND_KVKK -> {
                            lastResolvedUid = fbUser.uid
                            _uiState.value = _uiState.value.copy(
                                currentRole = UserRole.MEMBER,
                                isKvkkAccepted = profile.kvkkAccepted,
                                isAuthResolving = false,
                                currentScreen = ScreenState.ROLE_AND_KVKK
                            )
                            true
                        }
                        AuthSessionRoutingHelper.AuthenticatedRouteTarget.RETRY_NETWORK_ERROR -> {
                            false
                        }
                    }
                }
                return completed == true
            }

            refreshUserJob = viewModelScope.launch {
                try {
                    var resolved = executeSingleCloudResolutionAttempt()
                    if (!resolved && Firebase.auth.currentUser?.uid == fbUser.uid && !_uiState.value.isDeleting) {
                        // Geçici ağ dalgalanmalarına karşı sessizce 1 kez daha otomatik dene
                        kotlinx.coroutines.delay(900L)
                        resolved = executeSingleCloudResolutionAttempt()
                    }
                    if (!resolved) {
                        handleTransientNetworkFailure()
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("BirizViewModel", "refreshCurrentUser error: ${e.message}", e)
                    handleTransientNetworkFailure()
                } finally {
                    if (activeResolvingUid == fbUser.uid) {
                        activeResolvingUid = null
                        if (_uiState.value.isAuthResolving) {
                            _uiState.value = _uiState.value.copy(isAuthResolving = false)
                        }
                    }
                }
            }
        } else {
            refreshUserJob?.cancel()
            refreshUserJob = null
            activeResolvingUid = null
            lastResolvedUid = null
            _uiState.value = _uiState.value.copy(
                currentScreen = ScreenState.GOOGLE_SIGN_IN,
                activeClassRoom = null,
                isAuthResolving = false,
                currentUser = AuthenticatedUser()
            )
        }
    }

    // Seçilen il ve ilçeye göre Firestore'daki kayıtlı okullar
    val matchingSchools: StateFlow<List<School>> = combine(
        repository.schools,
        _uiState
    ) { allSchools, state ->
        val city = state.selectedCity ?: return@combine emptyList<School>()
        val district = state.selectedDistrict ?: return@combine emptyList<School>()
        val query = state.uppercaseSchoolName.trim()

        allSchools.filter { sch ->
            (sch.cityId == city.id || sch.cityName.equals(city.name, ignoreCase = true)) &&
            sch.districtName.equals(district, ignoreCase = true) &&
            (query.isEmpty() || sch.name.contains(query, ignoreCase = true))
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // Seçilen il, ilçe, okul ve seviyeye göre şube doluluk durumları
    val branchStatuses: StateFlow<List<BranchStatus>> = combine(
        repository.registeredClasses,
        _uiState
    ) { _, state ->
        val city = state.selectedCity?.name ?: return@combine repository.allSections.map { BranchStatus(it, false) }
        val district = state.selectedDistrict ?: return@combine repository.allSections.map { BranchStatus(it, false) }
        val school = state.selectedSchool?.name ?: state.uppercaseSchoolName
        val grade = state.selectedGradeLevel ?: return@combine repository.allSections.map { BranchStatus(it, false) }

        if (school.isBlank()) {
            return@combine repository.allSections.map { BranchStatus(it, false) }
        }

        repository.getBranchStatuses(city, district, school, grade)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = repository.allSections.map { BranchStatus(it, false) }
    )

    // --- KVKK ve Rol İşlemleri ---

    fun onKvkkCheckedChanged(accepted: Boolean) {
        _uiState.value = _uiState.value.copy(
            isKvkkAccepted = accepted
        )
        val uid = try { Firebase.auth.currentUser?.uid } catch (_: Throwable) { null }
        if (!uid.isNullOrBlank()) {
            viewModelScope.launch {
                repository.updateKvkkConsent(uid, accepted)
            }
        }
    }

    fun openKvkkDialog() {
        _uiState.value = _uiState.value.copy(isKvkkDialogVisible = true)
    }

    fun dismissKvkkDialog() {
        _uiState.value = _uiState.value.copy(isKvkkDialogVisible = false)
    }

    fun acceptKvkkFromDialog() {
        _uiState.value = _uiState.value.copy(
            isKvkkAccepted = true,
            isKvkkDialogVisible = false
        )
        val uid = try { Firebase.auth.currentUser?.uid } catch (_: Throwable) { null }
        if (!uid.isNullOrBlank()) {
            viewModelScope.launch {
                repository.updateKvkkConsent(uid, true)
            }
        }
    }

    fun selectTeacherRole() {
        if (!_uiState.value.isKvkkAccepted) {
            _uiState.value = _uiState.value.copy(
                snackbarMessage = "Öğretmen rolünü seçebilmek için önce KVKK Aydınlatma Metni ve Kullanım Şartlarını onaylamanız gerekmektedir."
            )
            return
        }
        val uid = try { Firebase.auth.currentUser?.uid } catch (_: Throwable) { null }
        val email = _uiState.value.currentUser.email
        if (uid != null) {
            viewModelScope.launch {
                repository.clearAccountDeletionTombstone(uid, email)
                repository.updateUserRole(uid, "TEACHER")
            }
        }
        if (_uiState.value.isTestMode && _uiState.value.activeClassRoom != null) {
            _uiState.value = _uiState.value.copy(
                currentRole = UserRole.TEACHER,
                currentScreen = ScreenState.TEACHER_DASHBOARD,
                currentSubPage = DashboardSubPage.ANA_SAYFA
            )
            refreshChatClearStateForCurrentViewer(forceReload = true)
            return
        }
        _uiState.value = _uiState.value.copy(
            currentRole = UserRole.TEACHER,
            currentScreen = ScreenState.TEACHER_SETUP
        )
        _uiState.value.selectedCity?.id?.let { cid ->
            repository.startSetupWizardObserving(cid)
        }
        refreshChatClearStateForCurrentViewer(forceReload = true)
    }

    fun onParentRoleAttempt() {
        if (!_uiState.value.isKvkkAccepted) {
            _uiState.value = _uiState.value.copy(
                snackbarMessage = "Veli rolünü seçebilmek için önce KVKK Aydınlatma Metni ve Kullanım Şartlarını onaylamanız gerekmektedir."
            )
            return
        }
        switchToParentRole()
    }

    fun switchToParentRole() {
        if (_uiState.value.currentScreen == ScreenState.ROLE_AND_KVKK && !_uiState.value.isKvkkAccepted) {
            _uiState.value = _uiState.value.copy(
                snackbarMessage = "Veli rolünü seçebilmek için önce KVKK Aydınlatma Metni ve Kullanım Şartlarını onaylamanız gerekmektedir."
            )
            return
        }
        repository.stopSetupWizardObserving()
        val uid = try { Firebase.auth.currentUser?.uid } catch (_: Throwable) { null }
        val email = _uiState.value.currentUser.email
        if (uid != null) {
            viewModelScope.launch {
                repository.clearAccountDeletionTombstone(uid, email)
                repository.updateUserRole(uid, "PARENT")
            }
        }
        val targetClass = _uiState.value.activeClassRoom ?: repository.defaultSampleClass
        previousChatReactions = null
        previousChatReactionsScopeKey = null
        _uiState.value = _uiState.value.copy(
            activeClassRoom = targetClass,
            currentRole = UserRole.PARENT,
            isKvkkAccepted = true,
            currentScreen = ScreenState.PARENT_PORTAL,
            snackbarMessage = "BİRİZ Veli Modülüne Geçiş Yapıldı 👨‍👩‍👧‍👦"
        )
        repository.observeActiveClassroom(targetClass.id)
        repository.observeStudentsForParent(targetClass.id, _uiState.value.linkedParentStudentIds)
        loadScheduleFromStorage(targetClass.id)
        loadSeatingPlanFromStorage(targetClass.id)
        loadGroupMakerFromStorage(targetClass.id)
        loadCommunicationFromStorage(targetClass.id)
        reloadNotificationPreferences(_uiState.value)
        appContext?.let { ctx ->
            seedLocalActivitySnapshotsIfNeeded(ctx, targetClass.id, forceAllLocal = !hasCloudTournaments && !hasCloudBooks)
        }
        evaluateActivityNotifications(targetClass.id, forceReloadViewerNotifications = true)
        refreshChatClearStateForCurrentViewer(targetClass.id, forceReload = true)
        saveParentSessionState()
        syncBackgroundWorkersAndPushToken(_uiState.value)
    }

    fun switchToTeacherRole() {
        if (_uiState.value.linkedParentStudentIds.isNotEmpty()) {
            repository.syncLinkedStudentsWithParent(
                _uiState.value.linkedParentStudentIds,
                _uiState.value.currentUser.email.ifBlank { "veli@biriz.app" },
                _uiState.value.currentUser.fullName.ifBlank { "Öğrenci Velisi" }
            )
        }
        previousChatReactions = null
        previousChatReactionsScopeKey = null
        val activeTeacherClass = _uiState.value.activeClassRoom
        if (activeTeacherClass != null) {
            _uiState.value = _uiState.value.copy(
                currentRole = UserRole.TEACHER,
                currentScreen = ScreenState.TEACHER_DASHBOARD,
                snackbarMessage = "Sınıf Öğretmeni Moduna Geçildi 👨‍🏫"
            )
            repository.observeStudents(activeTeacherClass.id)
            loadCommunicationFromStorage()
        } else {
            _uiState.value = _uiState.value.copy(
                currentRole = UserRole.TEACHER,
                currentScreen = ScreenState.ROLE_AND_KVKK,
                snackbarMessage = "Sınıf Öğretmeni Kurulum Modu"
            )
        }
        evaluateActivityNotifications(forceReloadViewerNotifications = true)
        refreshChatClearStateForCurrentViewer(forceReload = true)
        saveParentSessionState()
        syncBackgroundWorkersAndPushToken(_uiState.value)
    }

    fun linkStudentByParentCode(codeInput: String) {
        val sanitizedInput = com.example.util.TurkishTextHelper.normalizeVeliKatilimKodu(codeInput)
        if (sanitizedInput.isBlank()) {
            _uiState.value = _uiState.value.copy(
                snackbarMessage = "⚠️ Lütfen 8 haneli veli katılım kodunu giriniz."
            )
            return
        }

        viewModelScope.launch {
            val user = _uiState.value.currentUser
            val result = repository.findAndLinkStudentByCode(
                sanitizedCode = sanitizedInput,
                currentUserEmail = user.email.ifBlank { "veli@biriz.app" },
                currentUserFullName = user.fullName.ifBlank { "Öğrenci Velisi" }
            )

            if (result != null) {
                val (matchedStudent, matchedClass) = result
                val currentList = _uiState.value.linkedParentStudentIds.toMutableList()
                if (!currentList.contains(matchedStudent.id)) {
                    currentList.add(matchedStudent.id)
                }

                val activeClass = matchedClass ?: _uiState.value.activeClassRoom ?: repository.defaultSampleClass
                previousChatReactions = null
                previousChatReactionsScopeKey = null
                // ÖNCE veli rolünü ve bağlı öğrenci listesini state'e yaz ki tüm dinleyiciler fail-closed doğru kapsamla başlasın
                _uiState.value = _uiState.value.copy(
                    activeClassRoom = activeClass,
                    linkedParentStudentIds = currentList,
                    activeParentStudentId = matchedStudent.id,
                    currentRole = UserRole.PARENT,
                    isKvkkAccepted = true,
                    currentScreen = ScreenState.PARENT_PORTAL,
                    snackbarMessage = "🎉 ${matchedStudent.fullName} (${activeClass.gradeLevel}/${activeClass.section} - Öğr: ${activeClass.teacherName}) Veli Hesabınıza Başarıyla Bağlandı!"
                )

                repository.stopSetupWizardObserving()
                repository.observeActiveClassroom(activeClass.id)
                repository.observeStudentsForParent(activeClass.id, currentList)
                loadScheduleFromStorage(activeClass.id)
                loadSeatingPlanFromStorage(activeClass.id)
                loadGroupMakerFromStorage(activeClass.id)
                loadCommunicationFromStorage(activeClass.id)

                val uid = Firebase.auth.currentUser?.uid
                if (uid != null) {
                    repository.updateUserRole(uid, "PARENT")
                    repository.saveParentLinkMetadataOnUserDoc(uid, activeClass.id, currentList)
                }

                reloadNotificationPreferences(_uiState.value)
                evaluateActivityNotifications(activeClass.id, forceReloadViewerNotifications = true)
                refreshChatClearStateForCurrentViewer(activeClass.id, forceReload = false)
                saveParentSessionState()
                syncLivePresenceSocket()
                syncBackgroundWorkersAndPushToken(_uiState.value)
            } else {
                _uiState.value = _uiState.value.copy(
                    snackbarMessage = "❌ Girilen '$sanitizedInput' kodu ile eşleşen öğrenci bulunamadı. Lütfen 8 haneli katılım kodunu kontrol ediniz."
                )
            }
        }
    }

    fun selectActiveParentStudent(studentId: String) {
        _uiState.value = _uiState.value.copy(
            activeParentStudentId = studentId
        )
        val registeredClass = repository.registeredClasses.value.firstOrNull { cls ->
            cls.id == _uiState.value.activeClassRoom?.id
        }
        val targetClass = registeredClass ?: _uiState.value.activeClassRoom ?: repository.defaultSampleClass
        if (_uiState.value.activeClassRoom?.id != targetClass.id) {
            _uiState.value = _uiState.value.copy(activeClassRoom = targetClass)
        }
        if (loadedNotifiedClassId != targetClass.id || communicationMessagesListener == null) {
            repository.observeActiveClassroom(targetClass.id)
            repository.observeStudentsForParent(targetClass.id, _uiState.value.linkedParentStudentIds)
            loadScheduleFromStorage(targetClass.id)
            loadSeatingPlanFromStorage(targetClass.id)
            loadCommunicationFromStorage(targetClass.id)
        }
        if (isParentCommunicationTabActive && isParentChatSubTabActive && isAppInForeground) {
            markChatMessagesAsRead(studentId, viewerIsTeacher = false)
        }
        saveParentSessionState()
    }

    fun unlinkStudentFromParent(studentId: String) {
        val currentList = _uiState.value.linkedParentStudentIds.toMutableList()
        currentList.remove(studentId)

        val nextActiveStudentId = if (_uiState.value.activeParentStudentId == studentId) {
            currentList.firstOrNull()
        } else {
            _uiState.value.activeParentStudentId
        }

        val studentName = repository.students.value.firstOrNull { it.id == studentId }?.fullName ?: "Öğrenci"
        previousChatReactions = null
        previousChatReactionsScopeKey = null

        val nextStateBase = _uiState.value.copy(
            linkedParentStudentIds = currentList,
            activeParentStudentId = nextActiveStudentId,
            snackbarMessage = "🗑️ $studentName veli profilinizden başarıyla kaldırıldı."
        )
        val sanitizedNotifs = NotificationLifecycleHelper.sanitizeNotificationsForViewer(
            notifications = nextStateBase.notifications,
            viewerIsTeacher = false,
            viewerIsParent = true,
            linkedParentStudentIds = currentList,
            currentUserEmail = nextStateBase.currentUser.email,
            messagesById = rawChatMessages.associateBy { it.id }
        )
        val removedNotifs = nextStateBase.notifications.filterNot { old -> sanitizedNotifs.any { it.id == old.id } }
        val filteredChats = filterMessagesForCurrentViewer(rawChatMessages, nextStateBase, chatClearTimestamps)

        _uiState.value = nextStateBase.copy(
            chatMessages = filteredChats,
            notifications = sanitizedNotifs
        )

        appContext?.let { ctx ->
            val activeClassId = resolveActiveClassId()
            if (removedNotifs.isNotEmpty()) {
                CommunicationPersistenceHelper.saveNotifications(ctx, activeClassId, sanitizedNotifs, currentViewerKey(nextStateBase))
                SystemActivityNotificationHelper.cancelNotifications(ctx, removedNotifs.map { it.id })
            }
            ChatNotificationHelper.cancelMessageNotification(ctx, studentId)
        }

        saveParentSessionState()

        viewModelScope.launch {
            val classId = _uiState.value.activeClassRoom?.id
            repository.unlinkParentFromStudent(
                classroomId = classId,
                studentId = studentId,
                parentEmail = _uiState.value.currentUser.email
            )
            val uid = try { Firebase.auth.currentUser?.uid } catch (_: Throwable) { null }
            if (!uid.isNullOrBlank()) {
                repository.saveParentLinkMetadataOnUserDoc(uid, classId, currentList)
            }
        }
    }

    // --- Öğretmen Form Adımları ---

    fun onCitySelected(city: City) {
        repository.startSetupWizardObserving(city.id)
        _uiState.value = _uiState.value.copy(
            selectedCity = city,
            selectedDistrict = null,
            rawSchoolInput = "",
            uppercaseSchoolName = "",
            selectedSchool = null,
            selectedGradeLevel = null,
            selectedSection = null,
            conflictError = null,
            occupiedClassRoom = null
        )
    }

    fun onDistrictSelected(district: String) {
        _uiState.value = _uiState.value.copy(
            selectedDistrict = district,
            rawSchoolInput = "",
            uppercaseSchoolName = "",
            selectedSchool = null,
            selectedGradeLevel = null,
            selectedSection = null,
            conflictError = null,
            occupiedClassRoom = null
        )
    }

    fun onSchoolInputChanged(input: String) {
        val uppercase = TurkishTextHelper.toTurkishUpperCase(input)
        _uiState.value = _uiState.value.copy(
            rawSchoolInput = uppercase,
            uppercaseSchoolName = uppercase,
            selectedSchool = null,
            selectedGradeLevel = null,
            selectedSection = null,
            conflictError = null,
            occupiedClassRoom = null
        )
    }

    fun onSchoolSelected(school: School) {
        _uiState.value = _uiState.value.copy(
            selectedSchool = school,
            rawSchoolInput = school.name,
            uppercaseSchoolName = school.name,
            selectedGradeLevel = null,
            selectedSection = null,
            conflictError = null,
            occupiedClassRoom = null
        )
    }

    fun onGradeLevelSelected(level: Int) {
        _uiState.value = _uiState.value.copy(
            selectedGradeLevel = level,
            selectedSection = null,
            conflictError = null,
            occupiedClassRoom = null
        )
    }

    fun onSectionSelected(section: String) {
        val state = _uiState.value
        val city = state.selectedCity?.name ?: return
        val district = state.selectedDistrict ?: return
        val school = state.selectedSchool?.name ?: state.uppercaseSchoolName
        val grade = state.selectedGradeLevel ?: return

        val conflict = repository.checkConflict(city, district, school, grade, section)
        _uiState.value = state.copy(
            selectedSection = section,
            conflictError = if (conflict != null) {
                "Bu şubenin sınıf öğretmeni zaten kayıtlıdır (${conflict.teacherName}). Her sınıfın yalnız bir yönetici öğretmeni olabilir."
            } else null,
            occupiedClassRoom = conflict
        )
    }

    fun clearSnackbar() {
        _uiState.value = _uiState.value.copy(snackbarMessage = null)
    }

    // --- Kayıt ve Tamamlama (Firebase Firestore Entegre) ---

    fun submitTeacherRegistration() {
        val state = _uiState.value
        val city = state.selectedCity
        val district = state.selectedDistrict
        val school = state.selectedSchool?.name ?: state.uppercaseSchoolName
        val grade = state.selectedGradeLevel
        val section = state.selectedSection
        val teacherName = state.currentUser.fullName
        val teacherEmail = state.currentUser.email

        if (city == null || district.isNullOrBlank()) {
            _uiState.value = state.copy(snackbarMessage = "Lütfen İl ve İlçe seçiniz.")
            return
        }
        if (school.isBlank()) {
            _uiState.value = state.copy(snackbarMessage = "Lütfen Okul Adını giriniz veya listeden seçiniz.")
            return
        }
        if (grade == null) {
            _uiState.value = state.copy(snackbarMessage = "Lütfen Sınıf Seviyesini (1-4) seçiniz.")
            return
        }
        if (section.isNullOrBlank()) {
            _uiState.value = state.copy(snackbarMessage = "Lütfen bir Şube seçiniz.")
            return
        }

        val conflict = repository.checkConflict(city.name, district, school, grade, section)
        if (conflict != null) {
            _uiState.value = state.copy(
                conflictError = "Bu şubenin sınıf öğretmeni zaten kayıtlıdır (${conflict.teacherName}). Her sınıfın yalnız bir yönetici öğretmeni olabilir.",
                occupiedClassRoom = conflict,
                snackbarMessage = "Seçilen şube dolu olduğu için kayıt yapılamaz."
            )
            return
        }

        viewModelScope.launch {
            try {
                if (state.selectedSchool == null) {
                    repository.addSchool(city.id, district, school)
                }

                val createdClass = repository.registerClass(
                    city = city,
                    districtName = district,
                    schoolName = school,
                    gradeLevel = grade,
                    section = section,
                    teacherName = teacherName,
                    teacherEmail = teacherEmail
                )

                repository.observeStudents(createdClass.id)
                val currentUid = try { Firebase.auth.currentUser?.uid } catch (_: Throwable) { null } ?: ""
                if (currentUid.isNotBlank()) {
                    repository.clearAccountDeletionTombstone(currentUid, teacherEmail)
                }

                _uiState.value = _uiState.value.copy(
                    activeClassRoom = createdClass,
                    currentRole = UserRole.TEACHER,
                    currentScreen = ScreenState.SETUP_SUCCESS,
                    currentSubPage = DashboardSubPage.ANA_SAYFA,
                    conflictError = null,
                    occupiedClassRoom = null
                )
                saveParentSessionState()
                syncBackgroundWorkersAndPushToken(_uiState.value)
                loadScheduleFromStorage(createdClass.id)
                loadSeatingPlanFromStorage(createdClass.id)
                loadCommunicationFromStorage(createdClass.id)
                loadGroupMakerFromStorage(createdClass.id)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    conflictError = e.message,
                    snackbarMessage = e.message ?: "Kayıt sırasında hata oluştu"
                )
            }
        }
    }

    fun navigateToTeacherDashboard() {
        repository.stopSetupWizardObserving()
        val classId = resolveActiveClassId()
        if (classId != "default") {
            repository.observeActiveClassroom(classId)
            repository.observeStudents(classId)
            loadScheduleFromStorage(classId)
            loadSeatingPlanFromStorage(classId)
            loadCommunicationFromStorage(classId)
            loadGroupMakerFromStorage(classId)
        } else {
            loadScheduleFromStorage("default")
            loadSeatingPlanFromStorage("default")
            loadGroupMakerFromStorage("default")
        }
        _uiState.value = _uiState.value.copy(
            currentRole = UserRole.TEACHER,
            currentScreen = ScreenState.TEACHER_DASHBOARD,
            currentSubPage = DashboardSubPage.ANA_SAYFA
        )
        saveParentSessionState()
    }

    fun selectSubPage(subPage: DashboardSubPage) {
        val activeClassId = resolveActiveClassId()
        val isEnteringSchedule = subPage == DashboardSubPage.DERS_PROGRAMI &&
            _uiState.value.currentSubPage != DashboardSubPage.DERS_PROGRAMI
        if (subPage == DashboardSubPage.ANA_SAYFA || subPage == DashboardSubPage.DERS_PROGRAMI) {
            loadScheduleFromStorage(
                classId = activeClassId,
                resetDayToToday = isEnteringSchedule,
                attachCloudListener = false
            )
        }
        if (subPage == DashboardSubPage.OTURMA_PLANI) {
            loadSeatingPlanFromStorage(activeClassId, attachCloudListener = false)
        }
        if (subPage == DashboardSubPage.GRUP_OLUSTURMA) {
            loadGroupMakerFromStorage(activeClassId, attachCloudListener = false)
        }
        if (subPage == DashboardSubPage.ANA_SAYFA || subPage == DashboardSubPage.ILETISIM_DUYURULAR || subPage == DashboardSubPage.ILETISIM_MESAJLAR) {
            if (loadedNotifiedClassId != activeClassId || communicationMessagesListener == null) {
                loadCommunicationFromStorage(activeClassId)
            }
        }

        val nextActiveChatStudentId = if (subPage == DashboardSubPage.ILETISIM_MESAJLAR) {
            _uiState.value.activeChatStudentId
        } else {
            null
        }

        if (subPage == DashboardSubPage.ANA_SAYFA ||
            subPage == DashboardSubPage.SINIF_LISTESI ||
            subPage == DashboardSubPage.PROFIL_AYARLARI ||
            subPage.category == "ASİSTAN"
        ) {
            _uiState.value = _uiState.value.copy(
                currentSubPage = subPage,
                activeChatStudentId = nextActiveChatStudentId
            )
            if (subPage == DashboardSubPage.ANA_SAYFA || subPage == DashboardSubPage.SINIF_LISTESI) {
                triggerSmartBoardSync(subPage = subPage)
            }
            return
        }

        // Kilit Kuralı: En az 1 öğrenci eklenmeden diğer 11 alt sayfaya geçilemez
        val count = repository.students.value.size
        if (count == 0) {
            _uiState.value = _uiState.value.copy(
                snackbarMessage = "Diğer modülleri kullanabilmek için lütfen önce Sınıf Listenizi oluşturun."
            )
            return
        }

        if (subPage == DashboardSubPage.OTURMA_PLANI) {
            ensureSeatingPlanInitialized()
        }
        if (subPage == DashboardSubPage.GRUP_OLUSTURMA) {
            ensureGroupMakerInitialized()
        }

        _uiState.value = _uiState.value.copy(
            currentSubPage = subPage,
            activeChatStudentId = nextActiveChatStudentId
        )

        if (subPage == DashboardSubPage.ILETISIM_DUYURULAR && _uiState.value.currentRole == UserRole.TEACHER) {
            markTeacherAnnouncementNotificationsAsRead()
        }

        // Akıllı Tahta Canlı Yansıtma Senkronizasyonu
        triggerSmartBoardSync(subPage = subPage)
    }

    private fun markTeacherAnnouncementNotificationsAsRead() {
        val state = _uiState.value
        if (state.currentRole != UserRole.TEACHER) return
        val unreadAnnouncementNotifs = state.notifications.filter {
            !it.isRead && it.type == NotificationType.ANNOUNCEMENT
        }
        if (unreadAnnouncementNotifs.isEmpty()) return

        val classId = resolveActiveClassId()
        val viewerKey = currentViewerKey(state)
        val viewerDocKey = ChatVisibilityHelper.viewerDocumentKey(true, state.currentUser.email)
        val idsToClear = unreadAnnouncementNotifs.map { it.id }.toSet()
        val updatedNotifs = state.notifications.filterNot { it.id in idsToClear }

        var nextReadSync = notificationReadSyncState
        val extraSeenKeys = mutableSetOf<String>()
        idsToClear.forEach { notifId ->
            nextReadSync = NotificationLifecycleHelper.recordSingleNotificationRead(
                state = nextReadSync,
                notificationId = notifId
            )
            if (notifId.startsWith("notif_")) {
                val stripped = notifId.removePrefix("notif_")
                if (stripped.isNotBlank()) extraSeenKeys.add(stripped)
            }
        }
        notificationReadSyncState = nextReadSync
        if (extraSeenKeys.isNotEmpty()) {
            seenActivityEventKeys = seenActivityEventKeys + extraSeenKeys
        }

        _uiState.value = state.copy(notifications = updatedNotifs)
        appContext?.let { ctx ->
            SystemActivityNotificationHelper.cancelNotifications(ctx, idsToClear.toList())
            CommunicationPersistenceHelper.saveNotifications(ctx, classId, updatedNotifs, viewerKey)
            CommunicationPersistenceHelper.saveActivityNotificationState(
                context = ctx,
                classId = classId,
                viewerKey = viewerKey,
                baselineMs = maxOf(activityBaselineTimestampMs, NotificationLifecycleHelper.effectiveBaselineMs(notificationReadSyncState)),
                seenKeys = seenActivityEventKeys
            )
            CommunicationPersistenceHelper.updateNotificationReadSyncStateInFirestore(
                context = ctx,
                classId = classId,
                viewerDocKey = viewerDocKey,
                state = notificationReadSyncState
            )
        }
    }

    // --- AKILLI TAHTA KUMANDASI VE CANLI YANSITMA METODLARI ---

    fun triggerSmartBoardSync(
        subPage: DashboardSubPage = _uiState.value.currentSubPage,
        day: String = _uiState.value.activeScheduleDay,
        isMirrorActive: Boolean = _uiState.value.isLiveBoardMirrorActive,
        seatingPlan: SeatingPlanState? = _uiState.value.seatingPlanState,
        groupMaker: GroupMakerState? = _uiState.value.groupMakerState,
        scheduleCfg: ScheduleConfig = _uiState.value.scheduleConfig
    ) {
        val activeCode = _uiState.value.connectedBoardSessionCode ?: return
        val ctx = appContext ?: return
        val activeClass = _uiState.value.activeClassRoom ?: return

        SmartBoardHelper.updateLiveBoardState(
            context = ctx,
            classId = activeClass.id,
            sessionCode = activeCode,
            isLiveMirrorActive = isMirrorActive,
            currentSubPage = subPage.name,
            currentSubPageTitle = subPage.title,
            activeDay = day,
            students = repository.students.value,
            schedule = _uiState.value.scheduleLessons,
            scheduleConfig = scheduleCfg,
            seatingPlanState = seatingPlan,
            groupMakerState = groupMaker
        )
    }

    fun openSmartBoardDialog() {
        val ctx = appContext
        val classId = _uiState.value.activeClassRoom?.id.orEmpty()
        val savedNote = if (ctx != null && classId.isNotBlank()) {
            SmartBoardHelper.getSavedDailyNote(ctx, classId)
        } else {
            SmartBoardHelper.SmartBoardDailyNote(
                label = _uiState.value.smartBoardDailyNoteLabel,
                text = _uiState.value.smartBoardDailyNote
            )
        }
        _uiState.value = _uiState.value.copy(
            isSmartBoardDialogOpen = true,
            smartBoardMessage = null,
            smartBoardDailyNote = savedNote.text,
            smartBoardDailyNoteLabel = savedNote.label
        )
    }

    fun saveSmartBoardDailyNote(label: String, text: String) {
        val ctx = appContext ?: return
        val classId = _uiState.value.activeClassRoom?.id?.takeIf { it.isNotBlank() } ?: "default"
        val saved = SmartBoardHelper.saveDailyNote(ctx, classId, label, text)
        val isConnected = !_uiState.value.connectedBoardSessionCode.isNullOrBlank()
        val feedback = if (saved.text.isBlank()) {
            if (isConnected) "Günün notu tahtadan kaldırıldı." else "Günün notu temizlendi."
        } else {
            if (isConnected) "✅ Günün notu akıllı tahtaya sabitlendi." else "✅ Günün notu kaydedildi. Tahta bağlandığında otomatik görünecek."
        }
        _uiState.value = _uiState.value.copy(
            smartBoardDailyNote = saved.text,
            smartBoardDailyNoteLabel = saved.label,
            smartBoardMessage = feedback,
            snackbarMessage = feedback
        )
        triggerSmartBoardSync()
    }

    fun clearSmartBoardDailyNote() {
        val ctx = appContext ?: return
        val classId = _uiState.value.activeClassRoom?.id?.takeIf { it.isNotBlank() } ?: "default"
        val cleared = SmartBoardHelper.clearDailyNote(ctx, classId)
        val isConnected = !_uiState.value.connectedBoardSessionCode.isNullOrBlank()
        val feedback = if (isConnected) "Günün notu tahtadan kaldırıldı." else "Günün notu temizlendi."
        _uiState.value = _uiState.value.copy(
            smartBoardDailyNote = cleared.text,
            smartBoardDailyNoteLabel = cleared.label,
            smartBoardMessage = feedback,
            snackbarMessage = feedback
        )
        triggerSmartBoardSync()
    }

    fun dismissSmartBoardDialog() {
        _uiState.value = _uiState.value.copy(isSmartBoardDialogOpen = false, smartBoardMessage = null)
    }

    fun connectSmartBoard(sessionCode: String) {
        val ctx = appContext ?: return
        val activeClass = _uiState.value.activeClassRoom ?: run {
            _uiState.value = _uiState.value.copy(
                smartBoardMessage = "Önce aktif bir sınıf seçin."
            )
            return
        }
        if (_uiState.value.isConnectingBoard) return

        val teacherUid = Firebase.auth.currentUser?.uid ?: "preview_teacher"
        val teacherName = _uiState.value.currentUser.fullName
        val cleanCode = SmartBoardHelper.normalizeCode(sessionCode)

        if (cleanCode.length < 4) {
            _uiState.value = _uiState.value.copy(
                smartBoardMessage = "Eşleştirme kodu en az 4 karakter olmalıdır."
            )
            return
        }

        val prevCode = _uiState.value.connectedBoardSessionCode
        if (!prevCode.isNullOrBlank() && prevCode != cleanCode) {
            SmartBoardScreenCastService.stopCast(
                context = ctx,
                classId = activeClass.id,
                sessionCode = prevCode,
                skipFirestoreStop = true
            )
            SmartBoardHelper.disconnectSession(ctx, prevCode, activeClass.id)
        }

        _uiState.value = _uiState.value.copy(
            isConnectingBoard = true,
            smartBoardMessage = null
        )

        val stateSnapshot = _uiState.value
        val studentsSnapshot = repository.students.value

        viewModelScope.launch {
            val result = try {
                SmartBoardHelper.connectSession(
                    context = ctx,
                    sessionCode = cleanCode,
                    classId = activeClass.id,
                    teacherUid = teacherUid,
                    teacherName = teacherName,
                    schoolName = activeClass.schoolName,
                    grade = activeClass.gradeLevel,
                    branch = activeClass.section,
                    currentSubPage = stateSnapshot.currentSubPage.name,
                    currentSubPageTitle = stateSnapshot.currentSubPage.title,
                    activeDay = stateSnapshot.activeScheduleDay,
                    students = studentsSnapshot,
                    schedule = stateSnapshot.scheduleLessons,
                    scheduleConfig = stateSnapshot.scheduleConfig,
                    seatingPlanState = stateSnapshot.seatingPlanState,
                    groupMakerState = stateSnapshot.groupMakerState
                )
            } catch (e: Exception) {
                Result.failure(e)
            }

            result.fold(
                onSuccess = {
                    _uiState.value = _uiState.value.copy(
                        connectedBoardSessionCode = cleanCode,
                        isLiveBoardMirrorActive = true,
                        isConnectingBoard = false,
                        isSmartBoardDialogOpen = false,
                        activeSmartBoardPoll = null,
                        smartBoardPollVotedCount = 0,
                        smartBoardPollTotalCount = 0,
                        smartBoardMessage = null,
                        snackbarMessage = "Akıllı Tahta Bağlandı: $cleanCode 🖥️"
                    )
                    // Akıllı Tahta bağlandığında yıldız ve okuma akışlarını canlı senkronize et
                    loadCommunicationFromStorage(activeClass.id)
                },
                onFailure = { err ->
                    Log.w("BirizViewModel", "Smart board connect failed: ${err.message}")
                    _uiState.value = _uiState.value.copy(
                        connectedBoardSessionCode = null,
                        isLiveBoardMirrorActive = false,
                        isConnectingBoard = false,
                        smartBoardMessage = "⚠️ ${err.message ?: "Tahtaya bağlanılamadı. İnternet bağlantınızı kontrol edip tekrar deneyin."}"
                    )
                }
            )
        }
    }

    fun toggleLiveBoardMirror(active: Boolean) {
        val ctx = appContext ?: return
        val code = _uiState.value.connectedBoardSessionCode
        _uiState.value = _uiState.value.copy(
            isLiveBoardMirrorActive = active,
            snackbarMessage = if (active) "Canlı Yansıtma Açık 🟢" else "Gizlilik Modu Aktif (Yayın Duraklatıldı) 🔒"
        )
        SmartBoardHelper.saveConnectionState(ctx, code, active)
        triggerSmartBoardSync(isMirrorActive = active)
    }

    fun disconnectSmartBoard() {
        val ctx = appContext ?: return
        val activeClass = _uiState.value.activeClassRoom
        val classId = activeClass?.id ?: ""
        val code = _uiState.value.connectedBoardSessionCode ?: SmartBoardHelper.getSavedSessionCode(ctx)
        SmartBoardScreenCastService.stopCast(
            context = ctx,
            classId = classId,
            sessionCode = code,
            skipFirestoreStop = true
        )
        SmartBoardHelper.disconnectSession(ctx, code, classId)
        _uiState.value = _uiState.value.copy(
            connectedBoardSessionCode = null,
            isLiveBoardMirrorActive = false,
            isSmartBoardDialogOpen = false,
            smartBoardMessage = null,
            activeBoardCastTitle = null,
            activeBoardCastType = null,
            isBroadcastingToBoard = false,
            boardCastProgress = 0f,
            isScreenMirrorPaused = false,
            screenMirrorPauseReason = null,
            screenMirrorPackageName = null,
            activeSmartBoardPoll = null,
            smartBoardPollVotedCount = 0,
            smartBoardPollTotalCount = 0,
            snackbarMessage = "Akıllı Tahta Bağlantısı Kesildi 🔌"
        )
    }

    fun startSmartBoardPoll(
        title: String,
        category: String,
        options: List<SmartBoardHelper.SmartBoardPollOption>,
        showVoterNames: Boolean
    ) {
        val ctx = appContext ?: return
        val code = _uiState.value.connectedBoardSessionCode
        val activeClass = _uiState.value.activeClassRoom
        if (code.isNullOrBlank() || activeClass == null) {
            _uiState.value = _uiState.value.copy(
                smartBoardMessage = "Önce Akıllı Tahta bağlantısı kurun."
            )
            return
        }
        val cleanTitle = title.trim()
        val cleanOptions = options
            .map { it.copy(label = it.label.trim()) }
            .filter { it.label.isNotBlank() }
        if (cleanTitle.isBlank() || cleanOptions.size < 2) {
            _uiState.value = _uiState.value.copy(
                smartBoardMessage = "Lütfen oylama başlığı ve en az 2 seçenek girin."
            )
            return
        }

        // Eğer aktif ekran/dosya paylaşımı varsa önce durdur ki tahta doğrudan oylamayı göstersin
        if (!_uiState.value.activeBoardCastTitle.isNullOrBlank()) {
            SmartBoardScreenCastService.stopCast(ctx, activeClass.id, code, skipFirestoreStop = true)
            SmartBoardHelper.stopBoardCast(ctx, activeClass.id, code)
        }

        val now = System.currentTimeMillis()
        val poll = SmartBoardHelper.SmartBoardPollState(
            pollId = "poll_${now}_${java.util.UUID.randomUUID().toString().replace("-", "").take(6)}",
            title = cleanTitle,
            category = category,
            options = cleanOptions,
            phase = "VOTING",
            showVoterNames = showVoterNames,
            resetNonce = 0L,
            createdAt = now
        )
        SmartBoardHelper.saveConnectionState(ctx, code, true)
        SmartBoardHelper.publishBoardPoll(ctx, activeClass.id, poll)
        val studentCount = repository.students.value.size
        _uiState.value = _uiState.value.copy(
            isLiveBoardMirrorActive = true,
            activeBoardCastTitle = null,
            activeBoardCastType = null,
            isScreenMirrorPaused = false,
            screenMirrorPauseReason = null,
            screenMirrorPackageName = null,
            activeSmartBoardPoll = poll,
            smartBoardPollVotedCount = 0,
            smartBoardPollTotalCount = studentCount,
            smartBoardMessage = null,
            snackbarMessage = "🗳️ Sınıf oylaması akıllı tahtada başlatıldı!"
        )
    }

    fun setSmartBoardPollPhase(phase: String) {
        val ctx = appContext ?: return
        val activeClass = _uiState.value.activeClassRoom ?: return
        val currentPoll = _uiState.value.activeSmartBoardPoll ?: return
        val normalized = if (phase.equals("RESULTS", ignoreCase = true)) "RESULTS" else "VOTING"
        val updated = currentPoll.copy(phase = normalized)
        SmartBoardHelper.publishBoardPoll(ctx, activeClass.id, updated)
        _uiState.value = _uiState.value.copy(
            activeSmartBoardPoll = updated,
            snackbarMessage = if (normalized == "RESULTS") "🏆 Oylama sonuçları tahtada açıldı!" else "🗳️ Oylama ekranına dönüldü."
        )
    }

    fun setSmartBoardPollShowVoterNames(showNames: Boolean) {
        val ctx = appContext ?: return
        val activeClass = _uiState.value.activeClassRoom ?: return
        val currentPoll = _uiState.value.activeSmartBoardPoll ?: return
        val updated = currentPoll.copy(showVoterNames = showNames)
        SmartBoardHelper.publishBoardPoll(ctx, activeClass.id, updated)
        _uiState.value = _uiState.value.copy(
            activeSmartBoardPoll = updated
        )
    }

    fun resetSmartBoardPollVotes() {
        val ctx = appContext ?: return
        val activeClass = _uiState.value.activeClassRoom ?: return
        val currentPoll = _uiState.value.activeSmartBoardPoll ?: return
        val updated = currentPoll.copy(
            phase = "VOTING",
            resetNonce = currentPoll.resetNonce + 1L,
            votesByStudent = emptyMap(),
            runoffOptions = null
        )
        SmartBoardHelper.publishBoardPoll(ctx, activeClass.id, updated)
        _uiState.value = _uiState.value.copy(
            activeSmartBoardPoll = updated,
            smartBoardPollVotedCount = 0,
            snackbarMessage = "🔄 Tüm oylar sıfırlandı, yeniden oylama hazır."
        )
    }

    fun closeSmartBoardPoll() {
        val ctx = appContext ?: return
        val activeClass = _uiState.value.activeClassRoom
        val state = _uiState.value
        SmartBoardHelper.stopBoardPoll(
            context = ctx,
            classId = activeClass?.id ?: "default",
            returnSubPage = state.currentSubPage.name,
            returnSubPageTitle = state.currentSubPage.title
        )
        _uiState.value = state.copy(
            activeSmartBoardPoll = null,
            smartBoardPollVotedCount = 0,
            smartBoardPollTotalCount = 0,
            smartBoardMessage = null,
            snackbarMessage = "🗳️ Oylama kapatıldı ve bellekten silindi."
        )
    }

    fun castFileToSmartBoard(uri: Uri) {
        val ctx = appContext ?: return
        val code = _uiState.value.connectedBoardSessionCode
        val activeClass = _uiState.value.activeClassRoom
        if (code.isNullOrBlank() || activeClass == null) {
            _uiState.value = _uiState.value.copy(
                smartBoardMessage = "Önce Akıllı Tahta bağlantısı kurun."
            )
            return
        }
        _uiState.value = _uiState.value.copy(
            isBroadcastingToBoard = true,
            boardCastProgress = 0.05f,
            smartBoardMessage = null
        )
        viewModelScope.launch(Dispatchers.IO) {
            val result = SmartBoardHelper.castFileToBoard(
                context = ctx,
                classId = activeClass.id,
                sessionCode = code,
                uri = uri,
                onProgress = { prog ->
                    _uiState.value = _uiState.value.copy(boardCastProgress = prog)
                }
            )
            result.fold(
                onSuccess = { name ->
                    _uiState.value = _uiState.value.copy(
                        isBroadcastingToBoard = false,
                        boardCastProgress = 1f,
                        isLiveBoardMirrorActive = true,
                        activeBoardCastTitle = name,
                        activeBoardCastType = "FILE",
                        smartBoardMessage = "✅ Tahtada yayınlandı: $name",
                        snackbarMessage = "📡 Dosya tahtada yayınlandı: $name"
                    )
                    SmartBoardHelper.saveConnectionState(ctx, code, true)
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        isBroadcastingToBoard = false,
                        boardCastProgress = 0f,
                        smartBoardMessage = err.message ?: "Dosya tahtaya gönderilemedi."
                    )
                }
            )
        }
    }

    fun castUrlToSmartBoard(url: String, title: String = "", isProgram: Boolean = false) {
        val ctx = appContext ?: return
        val code = _uiState.value.connectedBoardSessionCode
        val activeClass = _uiState.value.activeClassRoom
        if (code.isNullOrBlank() || activeClass == null) {
            _uiState.value = _uiState.value.copy(
                smartBoardMessage = "Önce Akıllı Tahta bağlantısı kurun."
            )
            return
        }
        val castType = if (isProgram) "PROGRAM" else "URL"
        _uiState.value = _uiState.value.copy(
            isBroadcastingToBoard = true,
            boardCastProgress = 0.5f,
            smartBoardMessage = null
        )
        viewModelScope.launch(Dispatchers.IO) {
            val result = SmartBoardHelper.castUrlOrProgramToBoard(
                context = ctx,
                classId = activeClass.id,
                sessionCode = code,
                type = castType,
                rawUrl = url,
                title = title
            )
            result.fold(
                onSuccess = { resolvedTitle ->
                    _uiState.value = _uiState.value.copy(
                        isBroadcastingToBoard = false,
                        boardCastProgress = 1f,
                        isLiveBoardMirrorActive = true,
                        activeBoardCastTitle = resolvedTitle,
                        activeBoardCastType = castType,
                        smartBoardMessage = "✅ Tahtada yayınlandı: $resolvedTitle",
                        snackbarMessage = "📡 Tahtada açıldı: $resolvedTitle"
                    )
                    SmartBoardHelper.saveConnectionState(ctx, code, true)
                },
                onFailure = { err ->
                    _uiState.value = _uiState.value.copy(
                        isBroadcastingToBoard = false,
                        boardCastProgress = 0f,
                        smartBoardMessage = err.message ?: "Yayın başlatılamadı."
                    )
                }
            )
        }
    }

    fun startAppScreenMirror(
        packageName: String,
        appName: String,
        resultCode: Int,
        resultData: Intent
    ) {
        val ctx = appContext ?: return
        val code = _uiState.value.connectedBoardSessionCode
        val activeClass = _uiState.value.activeClassRoom
        if (code.isNullOrBlank() || activeClass == null) {
            _uiState.value = _uiState.value.copy(
                smartBoardMessage = "Önce Akıllı Tahta bağlantısı kurun."
            )
            return
        }
        val cleanCode = SmartBoardHelper.normalizeCode(code)
        val serviceIntent = Intent(ctx, SmartBoardScreenCastService::class.java).apply {
            action = SmartBoardScreenCastService.ACTION_START
            putExtra(SmartBoardScreenCastService.EXTRA_RESULT_CODE, resultCode)
            putExtra(SmartBoardScreenCastService.EXTRA_RESULT_DATA, resultData)
            putExtra(SmartBoardScreenCastService.EXTRA_SESSION_CODE, cleanCode)
            putExtra(SmartBoardScreenCastService.EXTRA_CLASS_ID, activeClass.id)
            putExtra(SmartBoardScreenCastService.EXTRA_TARGET_PACKAGE, packageName)
            putExtra(SmartBoardScreenCastService.EXTRA_TARGET_APP_NAME, appName)
        }
        ContextCompat.startForegroundService(ctx, serviceIntent)
        SmartBoardHelper.saveConnectionState(ctx, cleanCode, true)
        _uiState.value = _uiState.value.copy(
            isLiveBoardMirrorActive = true,
            isSmartBoardDialogOpen = false,
            activeBoardCastTitle = appName,
            activeBoardCastType = "SCREEN_MIRROR",
            screenMirrorPackageName = packageName,
            isScreenMirrorPaused = false,
            screenMirrorPauseReason = null,
            smartBoardMessage = null,
            snackbarMessage = "📡 $appName açılıyor ve Tahta 'Paylaşım' sayfasına yansıtılıyor..."
        )
    }

    fun stopSmartBoardCast() {
        val ctx = appContext ?: return
        val code = _uiState.value.connectedBoardSessionCode
        val activeClass = _uiState.value.activeClassRoom
        if (activeClass != null) {
            SmartBoardScreenCastService.stopCast(ctx, activeClass.id, code)
        } else {
            SmartBoardHelper.stopBoardCast(ctx, "default", code)
        }
        _uiState.value = _uiState.value.copy(
            activeBoardCastTitle = null,
            activeBoardCastType = null,
            isBroadcastingToBoard = false,
            boardCastProgress = 0f,
            isScreenMirrorPaused = false,
            screenMirrorPauseReason = null,
            screenMirrorPackageName = null,
            smartBoardMessage = null,
            snackbarMessage = "⏹️ Paylaşım durduruldu, tahta BİRİZ menülerine döndü."
        )
    }

    fun openAddStudentDialog() {
        _uiState.value = _uiState.value.copy(isAddStudentDialogOpen = true)
    }

    fun dismissAddStudentDialog() {
        _uiState.value = _uiState.value.copy(isAddStudentDialogOpen = false)
    }

    fun addStudent(studentNo: Int, fullName: String, gender: String) {
        val classRoom = _uiState.value.activeClassRoom ?: return
        if (studentNo <= 0) {
            _uiState.value = _uiState.value.copy(snackbarMessage = "Lütfen geçerli bir okul numarası giriniz.")
            return
        }
        if (fullName.trim().length < 2) {
            _uiState.value = _uiState.value.copy(snackbarMessage = "Öğrenci adı soyadı en az 2 karakter olmalıdır.")
            return
        }

        viewModelScope.launch {
            try {
                repository.addStudent(classRoom.id, studentNo, fullName, gender)
                _uiState.value = _uiState.value.copy(
                    isAddStudentDialogOpen = false,
                    snackbarMessage = "${TurkishTextHelper.toTurkishUpperCase(fullName)} başarıyla sınıfa eklendi."
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    snackbarMessage = e.message ?: "Öğrenci ekleme başarısız oldu"
                )
            }
        }
    }

    fun editStudent(studentId: String, newStudentNo: Int, newFullName: String, newGender: String) {
        val classRoom = _uiState.value.activeClassRoom ?: return
        if (newStudentNo <= 0) {
            _uiState.value = _uiState.value.copy(snackbarMessage = "Lütfen geçerli bir okul numarası giriniz.")
            return
        }
        if (newFullName.trim().length < 2) {
            _uiState.value = _uiState.value.copy(snackbarMessage = "Öğrenci adı soyadı en az 2 karakter olmalıdır.")
            return
        }

        viewModelScope.launch {
            try {
                repository.editStudent(classRoom.id, studentId, newStudentNo, newFullName, newGender)
                _uiState.value = _uiState.value.copy(
                    snackbarMessage = "${TurkishTextHelper.toTurkishUpperCase(newFullName)} bilgileri güncellendi."
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    snackbarMessage = e.message ?: "Öğrenci güncelleme başarısız oldu"
                )
            }
        }
    }

    fun importStudents(studentsToAdd: List<Triple<Int, String, String>>, onComplete: (Int) -> Unit = {}) {
        val classRoom = _uiState.value.activeClassRoom ?: return
        if (studentsToAdd.isEmpty()) {
            _uiState.value = _uiState.value.copy(snackbarMessage = "Yüklenecek geçerli öğrenci verisi bulunamadı.")
            return
        }

        viewModelScope.launch {
            try {
                val added = repository.addStudentsBatch(classRoom.id, studentsToAdd)
                _uiState.value = _uiState.value.copy(
                    snackbarMessage = "$added öğrenci başarıyla sınıfa aktarıldı ve veli kodları üretildi."
                )
                onComplete(added)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    snackbarMessage = e.message ?: "Toplu yükleme sırasında hata oluştu"
                )
            }
        }
    }

    fun deleteStudent(student: com.example.data.model.Student) {
        val classRoom = _uiState.value.activeClassRoom ?: return
        viewModelScope.launch {
            try {
                repository.deleteStudent(classRoom.id, student.id)
                _uiState.value = _uiState.value.copy(
                    snackbarMessage = "${student.fullName} sınıftan silindi."
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    snackbarMessage = e.message ?: "Öğrenci silinemedi"
                )
            }
        }
    }

    fun updateStudentParent(
        studentId: String,
        parentName: String?,
        parentEmail: String?,
        parentLinkedAt: String? = null,
        parentLastLoginAt: String? = null
    ) {
        val classRoom = _uiState.value.activeClassRoom ?: return
        viewModelScope.launch {
            try {
                repository.updateStudentParentInfo(
                    classroomId = classRoom.id,
                    studentId = studentId,
                    parentName = parentName,
                    parentEmail = parentEmail,
                    parentLinkedAt = parentLinkedAt,
                    parentLastLoginAt = parentLastLoginAt
                )
                _uiState.value = _uiState.value.copy(
                    snackbarMessage = if (parentName != null) "Veli bağlantısı güncellendi: $parentName" else "Veli bağlantısı kaldırıldı."
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    snackbarMessage = "Veli bilgisi güncellenemedi: ${e.message}"
                )
            }
        }
    }

    fun updateStudentParentPhone(
        studentId: String,
        targetParentEmail: String? = null,
        rawPhone: String,
        relationship: String? = null
    ) {
        val classRoom = _uiState.value.activeClassRoom ?: return
        viewModelScope.launch {
            val result = repository.updateStudentParentPhone(
                classroomId = classRoom.id,
                studentId = studentId,
                targetParentEmail = targetParentEmail,
                rawPhone = rawPhone,
                relationship = relationship
            )
            result.onSuccess { savedPhone ->
                _uiState.value = _uiState.value.copy(
                    snackbarMessage = if (savedPhone.isBlank()) {
                        "Veli telefon numarası kaldırıldı."
                    } else {
                        "Veli telefonu kaydedildi: $savedPhone"
                    }
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    snackbarMessage = err.message ?: "Telefon numarası kaydedilemedi."
                )
            }
        }
    }

    fun updateOwnParentPhone(
        rawPhone: String,
        relationship: String? = null
    ) {
        val state = _uiState.value
        val classRoom = state.activeClassRoom ?: return
        val email = state.currentUser.email.trim()
        if (email.isBlank()) return
        val linkedIds = repository.students.value
            .filter { student ->
                student.allLinkedParents.any { it.email.equals(email, ignoreCase = true) } ||
                    student.parentEmail.equals(email, ignoreCase = true)
            }
            .map { it.id }
            .ifEmpty {
                listOfNotNull(state.activeParentStudentId)
            }

        viewModelScope.launch {
            val result = repository.updateOwnParentPhoneAcrossStudents(
                classroomId = classRoom.id,
                studentIds = linkedIds,
                parentEmail = email,
                rawPhone = rawPhone,
                relationship = relationship
            )
            result.onSuccess { savedPhone ->
                _uiState.value = _uiState.value.copy(
                    snackbarMessage = if (savedPhone.isBlank()) {
                        "Telefon numaranız profilden kaldırıldı."
                    } else {
                        "İletişim numaranız kaydedildi: $savedPhone"
                    }
                )
            }.onFailure { err ->
                _uiState.value = _uiState.value.copy(
                    snackbarMessage = err.message ?: "Telefon numarası kaydedilemedi."
                )
            }
        }
    }

    // --- Esnek Ders Programı İşlemleri ---

    fun updateScheduleConfig(newConfig: ScheduleConfig) {
        val configured = newConfig.copy(isConfigured = true)
        val classId = resolveActiveClassId()
        appContext?.let { ctx ->
            SchedulePersistenceHelper.saveScheduleConfig(ctx, classId, configured)
            SchedulePersistenceHelper.uploadScheduleToFirestore(ctx, classId, configured, _uiState.value.scheduleLessons)
        }
        _uiState.value = _uiState.value.copy(
            scheduleConfig = configured,
            isScheduleSettingsStepActive = false,
            snackbarMessage = "Ders programı zaman çizelgesi ve teneffüs ayarları güncellendi."
        )
        triggerSmartBoardSync()
    }

    fun updateScheduleLesson(lesson: ScheduleLesson) {
        val upperSubjectName = TurkishTextHelper.toTurkishUpperCase(lesson.subjectName.trim()).ifEmpty { "DERS" }
        val normalizedLesson = lesson.copy(
            subjectName = upperSubjectName,
            colorTheme = lesson.colorTheme
        )

        val currentLessons = _uiState.value.scheduleLessons.toMutableList()
        val index = currentLessons.indexOfFirst {
            it.dayOfWeek == normalizedLesson.dayOfWeek && it.lessonIndex == normalizedLesson.lessonIndex
        }

        if (index >= 0) {
            currentLessons[index] = normalizedLesson
        } else {
            currentLessons.add(normalizedLesson)
        }

        // Kullanıcı İsteği: İsmi aynı olan tüm derslerin rengi birbiriyle eşitlenir.
        // Büyük/küçük harf karmaşasını önlemek için tamamı büyük harf olarak eşleştirilir ve güncellenir.
        for (i in 0 until currentLessons.size) {
            val item = currentLessons[i]
            val itemUpperName = TurkishTextHelper.toTurkishUpperCase(item.subjectName.trim())
            if (itemUpperName == upperSubjectName) {
                currentLessons[i] = item.copy(
                    subjectName = upperSubjectName,
                    colorTheme = normalizedLesson.colorTheme
                )
            }
        }

        val classId = resolveActiveClassId()
        appContext?.let { ctx ->
            SchedulePersistenceHelper.saveScheduleLessons(ctx, classId, currentLessons)
            SchedulePersistenceHelper.uploadScheduleToFirestore(ctx, classId, _uiState.value.scheduleConfig, currentLessons)
        }

        _uiState.value = _uiState.value.copy(
            scheduleLessons = currentLessons,
            snackbarMessage = "${normalizedLesson.lessonIndex}. Ders ($upperSubjectName) ve aynı adlı tüm derslerin rengi eşitlendi."
        )
        triggerSmartBoardSync()
    }

    fun setScheduleSettingsStepActive(active: Boolean) {
        _uiState.value = _uiState.value.copy(isScheduleSettingsStepActive = active)
    }

    fun setActiveScheduleDay(day: String) {
        val classId = resolveActiveClassId()
        appContext?.let { ctx ->
            SchedulePersistenceHelper.saveActiveDay(ctx, classId, day)
        }
        _uiState.value = _uiState.value.copy(activeScheduleDay = day)

        // Akıllı Tahta Canlı Gün Güncellemesi
        triggerSmartBoardSync(day = day)
    }

    // --- AKILLI SINIF OTURMA PLANI METODLARI ---

    private fun persistActiveSeatingPlan(state: SeatingPlanState) {
        val classId = resolveActiveClassId()
        appContext?.let { ctx ->
            SeatingPlanPersistenceHelper.saveActivePlan(ctx, classId, state)
        }
        triggerSmartBoardSync(seatingPlan = state)
    }

    fun updateSeatingConfig(newConfig: SeatingConfig) {
        val currentPlan = _uiState.value.seatingPlanState
        val validSeatIds = SeatingPlanHelper.generateAllSeatIdsFrontToBack(newConfig).toSet()
        val filteredAssignments = currentPlan.assignments.filterKeys { validSeatIds.contains(it) }

        val updated = currentPlan.copy(
            config = newConfig,
            assignments = filteredAssignments
        )
        val classId = resolveActiveClassId()
        appContext?.let { ctx ->
            SeatingPlanPersistenceHelper.saveSeatingConfig(ctx, classId, newConfig)
        }
        persistActiveSeatingPlan(updated)
        _uiState.value = _uiState.value.copy(
            seatingPlanState = updated,
            isSeatingConfigOpen = false,
            snackbarMessage = "Sınıf sıra düzeni (${newConfig.groupCount} grup, ${newConfig.totalSeats} koltuk) güncellendi."
        )
    }

    fun setSeatingConfigDialogOpen(isOpen: Boolean) {
        _uiState.value = _uiState.value.copy(isSeatingConfigOpen = isOpen)
    }

    fun autoAssignSeating(mode: SeatingPlacementMode) {
        if (mode == SeatingPlacementMode.MANUAL || mode == SeatingPlacementMode.PLANNED) {
            return
        }
        val currentStudents = repository.students.value
        val updatedPlan = SeatingPlanHelper.autoAssignSeats(
            students = currentStudents,
            currentState = _uiState.value.seatingPlanState,
            mode = mode
        )
        val planName = "${mode.title} (${SeatingPlanPersistenceHelper.generateDefaultPlanName()})"
        val namedPlan = updatedPlan.copy(activePlanName = planName)
        persistActiveSeatingPlan(namedPlan)

        // Otomatik dağıtılan planı arşive kaydet
        val classId = _uiState.value.activeClassRoom?.id ?: "default"
        appContext?.let { ctx ->
            SeatingPlanPersistenceHelper.saveArchivedPlan(
                ctx,
                classId,
                ArchivedSeatingPlan(name = planName, planState = namedPlan)
            )
        }

        _uiState.value = _uiState.value.copy(
            seatingPlanState = namedPlan,
            snackbarMessage = "Oturma planı '${mode.title}' kuralına göre akıllıca dağıtıldı ve arşivlendi."
        )
    }

    fun applyPlannedSeating(newState: SeatingPlanState) {
        persistActiveSeatingPlan(newState)
        val classId = _uiState.value.activeClassRoom?.id ?: "default"
        appContext?.let { ctx ->
            SeatingPlanPersistenceHelper.saveArchivedPlan(
                ctx,
                classId,
                ArchivedSeatingPlan(name = newState.activePlanName, planState = newState)
            )
        }
        _uiState.value = _uiState.value.copy(
            seatingPlanState = newState,
            snackbarMessage = "'${newState.activePlanName}' başarıyla oluşturuldu ve arşive kaydedildi."
        )
    }

    fun applyArchivedPlan(archivedPlan: ArchivedSeatingPlan) {
        val newState = archivedPlan.planState.copy(activePlanName = archivedPlan.name)
        persistActiveSeatingPlan(newState)
        _uiState.value = _uiState.value.copy(
            seatingPlanState = newState,
            snackbarMessage = "'${archivedPlan.name}' başarıyla uygulandı."
        )
    }

    fun assignStudentToSeat(seatId: String, studentId: String?) {
        val currentStudents = repository.students.value
        val currentPlan = SeatingPlanHelper.reconcileAndSanitizePlan(_uiState.value.seatingPlanState, currentStudents)
        val newAssignments = SeatingPlanHelper.assignStudent(currentPlan.assignments, seatId, studentId)
        val updated = currentPlan.copy(assignments = newAssignments)
        persistActiveSeatingPlan(updated)
        val placedStudent = if (!studentId.isNullOrBlank()) currentStudents.firstOrNull { it.id == studentId } else null
        val coord = SeatingPlanHelper.parseSeatId(seatId)
        val seatLabel = if (coord != null) "${coord.groupIndex + 1}. Grup ${coord.rowIndex + 1}. Sıra ${coord.seatIndex + 1}. Koltuk" else "koltuk"
        _uiState.value = _uiState.value.copy(
            seatingPlanState = updated,
            snackbarMessage = if (placedStudent != null) {
                "✅ ${placedStudent.fullName} → $seatLabel konumuna yerleştirildi."
            } else {
                "🪑 $seatLabel boşaltıldı."
            }
        )
    }

    fun swapSeats(seatId1: String, seatId2: String) {
        val currentStudents = repository.students.value
        val currentPlan = SeatingPlanHelper.reconcileAndSanitizePlan(_uiState.value.seatingPlanState, currentStudents)
        val newAssignments = SeatingPlanHelper.swapSeats(currentPlan.assignments, seatId1, seatId2)
        val updated = currentPlan.copy(assignments = newAssignments)
        persistActiveSeatingPlan(updated)
        _uiState.value = _uiState.value.copy(
            seatingPlanState = updated,
            snackbarMessage = "Koltuklar başarıyla takas edildi."
        )
    }

    fun togglePinStudent(studentId: String) {
        val currentPlan = _uiState.value.seatingPlanState
        val newPinned = if (currentPlan.pinnedStudents.contains(studentId)) {
            currentPlan.pinnedStudents - studentId
        } else {
            currentPlan.pinnedStudents + studentId
        }
        val student = repository.students.value.firstOrNull { it.id == studentId }
        val isNowPinned = newPinned.contains(studentId)
        val updated = currentPlan.copy(pinnedStudents = newPinned)
        persistActiveSeatingPlan(updated)
        _uiState.value = _uiState.value.copy(
            seatingPlanState = updated,
            snackbarMessage = if (isNowPinned) "${student?.fullName ?: "Öğrenci"} bu sıraya sabitlendi (🔒 Kilitli)."
            else "${student?.fullName ?: "Öğrenci"} sırası serbest bırakıldı."
        )
    }

    fun togglePriorityStudent(studentId: String) {
        val currentPlan = _uiState.value.seatingPlanState
        val isNowPriority = repository.toggleStudentPriority(studentId)
        val newPriority = if (isNowPriority) {
            currentPlan.priorityStudents + studentId
        } else {
            currentPlan.priorityStudents - studentId
        }
        val student = repository.students.value.firstOrNull { it.id == studentId }
        val updated = currentPlan.copy(priorityStudents = newPriority)
        persistActiveSeatingPlan(updated)
        _uiState.value = _uiState.value.copy(
            seatingPlanState = updated,
            snackbarMessage = if (isNowPriority) "${student?.fullName ?: "Öğrenci"} ön sıra önceliğine (👓) alındı."
            else "${student?.fullName ?: "Öğrenci"} öncelik listesinden çıkarıldı."
        )
    }

    fun clearSeatingPlan(clearFixed: Boolean = false) {
        val currentStudents = repository.students.value
        val currentPlan = SeatingPlanHelper.reconcileAndSanitizePlan(_uiState.value.seatingPlanState, currentStudents)
        val newAssignments = if (clearFixed) {
            emptyMap()
        } else {
            currentPlan.assignments.filter { (_, studentId) ->
                currentPlan.pinnedStudents.contains(studentId)
            }
        }
        val newPinned = if (clearFixed) emptySet() else currentPlan.pinnedStudents
        val updated = currentPlan.copy(
            assignments = newAssignments,
            pinnedStudents = newPinned,
            activePlanName = "Elle Yerleştirme Planı"
        )
        persistActiveSeatingPlan(updated)
        _uiState.value = _uiState.value.copy(
            seatingPlanState = updated,
            snackbarMessage = if (clearFixed) "Tüm koltuklar boşaltıldı. Boş koltuklara dokunarak öğrencileri elle yerleştirebilirsiniz."
            else "Sabitlenenler hariç tüm koltuklar boşaltıldı. Boş koltuklara dokunarak elle yerleştirebilirsiniz."
        )
    }

    fun ensureSeatingPlanInitialized() {
        val currentStudents = repository.students.value
        val currentPlan = SeatingPlanHelper.reconcileAndSanitizePlan(_uiState.value.seatingPlanState, currentStudents)
        if (currentPlan != _uiState.value.seatingPlanState) {
            _uiState.value = _uiState.value.copy(seatingPlanState = currentPlan)
        }
        val classId = resolveActiveClassId()
        val rawSaved = appContext?.let { SeatingPlanPersistenceHelper.loadActivePlan(it, classId) }
        val saved = rawSaved?.let { SeatingPlanHelper.reconcileAndSanitizePlan(it, currentStudents) }
        val savedConfig = appContext?.let { SeatingPlanPersistenceHelper.loadSeatingConfig(it, classId) }
        val effectiveConfig = saved?.config ?: savedConfig ?: currentPlan.config

        if (saved != null) {
            if (currentPlan.assignments.isEmpty() && currentStudents.isNotEmpty()) {
                val wasExplicitlyClearedForManual = saved.activePlanName.contains("Elle", ignoreCase = true) ||
                    currentPlan.activePlanName.contains("Elle", ignoreCase = true)
                if (saved.assignments.isNotEmpty() || wasExplicitlyClearedForManual) {
                    _uiState.value = _uiState.value.copy(seatingPlanState = saved)
                } else {
                    val initial = SeatingPlanHelper.generateInitialAssignments(currentStudents, effectiveConfig)
                    val initialPlan = saved.copy(
                        config = effectiveConfig,
                        assignments = initial,
                        activePlanName = "1. Başlangıç Planı"
                    )
                    persistActiveSeatingPlan(initialPlan)
                    _uiState.value = _uiState.value.copy(seatingPlanState = initialPlan)
                }
            }
        } else if (currentPlan.assignments.isEmpty() && currentStudents.isNotEmpty()) {
            val initial = SeatingPlanHelper.generateInitialAssignments(currentStudents, effectiveConfig)
            val initialPlan = currentPlan.copy(
                config = effectiveConfig,
                assignments = initial,
                activePlanName = "1. Başlangıç Planı"
            )
            _uiState.value = _uiState.value.copy(seatingPlanState = initialPlan)
            val ctx = appContext
            if (ctx != null && classId != "default") {
                SeatingPlanPersistenceHelper.syncActivePlanFromFirestore(ctx, classId) { cloudState ->
                    val reconciledCloud = SeatingPlanHelper.reconcileAndSanitizePlan(cloudState, repository.students.value)
                    if (reconciledCloud.assignments.isNotEmpty()) {
                        _uiState.value = _uiState.value.copy(seatingPlanState = reconciledCloud)
                    } else {
                        persistActiveSeatingPlan(initialPlan)
                    }
                }
            } else {
                persistActiveSeatingPlan(initialPlan)
            }
        }
    }

    // --- AKILLI GRUP OLUŞTURUCU METOTLARI ---

    fun openGroupWizard() {
        _uiState.value = _uiState.value.copy(
            groupMakerState = _uiState.value.groupMakerState.copy(isWizardOpen = true)
        )
    }

    fun closeGroupWizard() {
        _uiState.value = _uiState.value.copy(
            groupMakerState = _uiState.value.groupMakerState.copy(isWizardOpen = false)
        )
    }

    fun saveGroupConfig(config: GroupDistributionConfig) {
        val newState = _uiState.value.groupMakerState.copy(config = config)
        _uiState.value = _uiState.value.copy(groupMakerState = newState)
        persistGroupMakerState(newState)
    }

    fun distributeGroups(config: GroupDistributionConfig? = null) {
        val activeConfig = config ?: _uiState.value.groupMakerState.config
        val currentStudents = repository.students.value
        val (newGroups, unassigned) = GroupMakerHelper.distributeStudents(
            allStudents = currentStudents,
            config = activeConfig,
            existingGroups = _uiState.value.groupMakerState.groups
        )
        val newState = _uiState.value.groupMakerState.copy(
            groups = newGroups,
            unassignedStudentIds = unassigned,
            config = activeConfig,
            isWizardOpen = false
        )
        _uiState.value = _uiState.value.copy(
            groupMakerState = newState,
            snackbarMessage = "${newGroups.size} adet çalışma grubu başarıyla oluşturuldu! 🎉"
        )
        persistGroupMakerState(newState)
    }

    fun reshuffleGroups() {
        val current = _uiState.value.groupMakerState
        val currentStudents = repository.students.value
        val reshuffled = GroupMakerHelper.reshuffleStudents(
            allStudents = currentStudents,
            currentGroups = current.groups,
            balanceGender = current.config.balanceGender
        )
        val newState = current.copy(groups = reshuffled)
        _uiState.value = _uiState.value.copy(
            groupMakerState = newState,
            snackbarMessage = "Öğrenciler mevcut gruplar arasında yeniden karıştırıldı 🎲"
        )
        persistGroupMakerState(newState)
    }

    fun distributeUnassignedGroups() {
        val current = _uiState.value.groupMakerState
        val currentStudents = repository.students.value
        val (updatedGroups, newUnassigned) = GroupMakerHelper.distributeUnassigned(
            unassignedIds = current.unassignedStudentIds,
            allStudents = currentStudents,
            currentGroups = current.groups,
            balanceGender = current.config.balanceGender
        )
        val newState = current.copy(
            groups = updatedGroups,
            unassignedStudentIds = newUnassigned
        )
        _uiState.value = _uiState.value.copy(
            groupMakerState = newState,
            snackbarMessage = "Kalan öğrenciler mevcut gruplara dengeli olarak dağıtıldı ✨"
        )
        persistGroupMakerState(newState)
    }

    fun pickRandomLeadersForAllGroups() {
        val current = _uiState.value.groupMakerState
        val updated = GroupMakerHelper.pickRandomLeadersForAll(current.groups)
        val newState = current.copy(groups = updated)
        _uiState.value = _uiState.value.copy(
            groupMakerState = newState,
            snackbarMessage = "Tüm gruplar için rastgele birer lider seçildi 👑"
        )
        persistGroupMakerState(newState)
    }

    fun pickRandomLeaderForSingleGroup(groupId: String) {
        val current = _uiState.value.groupMakerState
        val updated = current.groups.map { group ->
            if (group.id == groupId) GroupMakerHelper.pickRandomLeaderForGroup(group) else group
        }
        val target = updated.firstOrNull { it.id == groupId }
        val leader = repository.students.value.firstOrNull { it.id == target?.leaderStudentId }
        val newState = current.copy(groups = updated)
        _uiState.value = _uiState.value.copy(
            groupMakerState = newState,
            snackbarMessage = if (leader != null) "${target?.name} lideri olarak ${leader.fullName} seçildi 👑" else "Lider seçilemedi."
        )
        persistGroupMakerState(newState)
    }

    fun toggleStudentLeader(groupId: String, studentId: String) {
        val current = _uiState.value.groupMakerState
        val student = repository.students.value.firstOrNull { it.id == studentId }
        val updated = current.groups.map { group ->
            if (group.id == groupId) {
                val newLeader = if (group.leaderStudentId == studentId) null else studentId
                group.copy(leaderStudentId = newLeader)
            } else group
        }
        val isNowLeader = updated.firstOrNull { it.id == groupId }?.leaderStudentId == studentId
        val newState = current.copy(groups = updated)
        _uiState.value = _uiState.value.copy(
            groupMakerState = newState,
            snackbarMessage = if (isNowLeader) "${student?.fullName ?: "Öğrenci"} grup lideri yapıldı 👑"
            else "${student?.fullName ?: "Öğrenci"} liderlik unvanı kaldırıldı."
        )
        persistGroupMakerState(newState)
    }

    fun renameGroup(groupId: String, newName: String) {
        val current = _uiState.value.groupMakerState
        val updated = current.groups.map { group ->
            if (group.id == groupId) group.copy(name = newName) else group
        }
        val newState = current.copy(groups = updated)
        _uiState.value = _uiState.value.copy(
            groupMakerState = newState,
            snackbarMessage = "Grup adı güncellendi: $newName ✏️"
        )
        persistGroupMakerState(newState)
    }

    fun changeGroupColorTheme(groupId: String, theme: GroupColorTheme) {
        val current = _uiState.value.groupMakerState
        val updated = current.groups.map { group ->
            if (group.id == groupId) group.copy(colorTheme = theme) else group
        }
        val newState = current.copy(groups = updated)
        _uiState.value = _uiState.value.copy(
            groupMakerState = newState,
            snackbarMessage = "Grup teması değiştirildi: ${theme.title} 🎨"
        )
        persistGroupMakerState(newState)
    }

    fun addNewGroup() {
        val current = _uiState.value.groupMakerState
        val colorThemes = GroupColorTheme.values()
        val nextIdx = current.groups.size
        val presetName = GroupMakerHelper.FUN_GROUP_NAMES.getOrNull(nextIdx) ?: "${nextIdx + 1}. Grup"
        val newGroup = GroupTeam(
            id = java.util.UUID.randomUUID().toString(),
            name = presetName,
            colorTheme = colorThemes[nextIdx % colorThemes.size],
            studentIds = emptyList()
        )
        val newState = current.copy(groups = current.groups + newGroup)
        _uiState.value = _uiState.value.copy(
            groupMakerState = newState,
            snackbarMessage = "Yeni boş grup eklendi: $presetName ➕"
        )
        persistGroupMakerState(newState)
    }

    fun deleteGroup(groupId: String) {
        val current = _uiState.value.groupMakerState
        val groupToDelete = current.groups.firstOrNull { it.id == groupId }
        val (updatedGroups, newUnassigned) = GroupMakerHelper.deleteGroup(
            groups = current.groups,
            unassigned = current.unassignedStudentIds,
            groupId = groupId
        )
        val newState = current.copy(
            groups = updatedGroups,
            unassignedStudentIds = newUnassigned
        )
        _uiState.value = _uiState.value.copy(
            groupMakerState = newState,
            snackbarMessage = "${groupToDelete?.name ?: "Grup"} silindi. Öğrenciler Atanmamışlar Havuzuna aktarıldı 🗑️"
        )
        persistGroupMakerState(newState)
    }

    fun openSwapModal(studentId: String) {
        _uiState.value = _uiState.value.copy(
            groupMakerState = _uiState.value.groupMakerState.copy(activeSwapStudentId = studentId)
        )
    }

    fun closeSwapModal() {
        _uiState.value = _uiState.value.copy(
            groupMakerState = _uiState.value.groupMakerState.copy(activeSwapStudentId = null)
        )
    }

    fun swapStudents(studentAId: String, studentBId: String) {
        val current = _uiState.value.groupMakerState
        val updated = GroupMakerHelper.swapStudents(current.groups, studentAId, studentBId)
        val studentA = repository.students.value.firstOrNull { it.id == studentAId }
        val studentB = repository.students.value.firstOrNull { it.id == studentBId }
        val newState = current.copy(groups = updated, activeSwapStudentId = null)
        _uiState.value = _uiState.value.copy(
            groupMakerState = newState,
            snackbarMessage = "${studentA?.fullName ?: "Öğrenci 1"} ve ${studentB?.fullName ?: "Öğrenci 2"} karşılıklı takas edildi ⇄"
        )
        persistGroupMakerState(newState)
    }

    fun moveStudentToGroup(studentId: String, targetGroupId: String) {
        val current = _uiState.value.groupMakerState
        val (updatedGroups, newUnassigned) = GroupMakerHelper.moveStudentToGroup(
            groups = current.groups,
            unassigned = current.unassignedStudentIds,
            studentId = studentId,
            targetGroupId = targetGroupId
        )
        val student = repository.students.value.firstOrNull { it.id == studentId }
        val targetGroup = updatedGroups.firstOrNull { it.id == targetGroupId }
        val newState = current.copy(
            groups = updatedGroups,
            unassignedStudentIds = newUnassigned,
            activeSwapStudentId = null
        )
        _uiState.value = _uiState.value.copy(
            groupMakerState = newState,
            snackbarMessage = "${student?.fullName ?: "Öğrenci"} -> ${targetGroup?.name ?: "Yeni Grup"} grubuna taşındı ➡️"
        )
        persistGroupMakerState(newState)
    }

    fun removeStudentFromGroup(studentId: String) {
        val current = _uiState.value.groupMakerState
        val (updatedGroups, newUnassigned) = GroupMakerHelper.removeStudentFromGroup(
            groups = current.groups,
            unassigned = current.unassignedStudentIds,
            studentId = studentId
        )
        val student = repository.students.value.firstOrNull { it.id == studentId }
        val newState = current.copy(
            groups = updatedGroups,
            unassignedStudentIds = newUnassigned,
            activeSwapStudentId = null
        )
        _uiState.value = _uiState.value.copy(
            groupMakerState = newState,
            snackbarMessage = "${student?.fullName ?: "Öğrenci"} gruptan çıkarıldı ve Atanmamışlar Havuzuna alındı 📦"
        )
        persistGroupMakerState(newState)
    }

    fun togglePresenterMode() {
        val current = _uiState.value.groupMakerState
        val newMode = !current.isPresenterMode
        val newState = current.copy(isPresenterMode = newMode)
        _uiState.value = _uiState.value.copy(
            groupMakerState = newState,
            snackbarMessage = if (newMode) "Akıllı Tahta / Sunum Modu Açıldı 📺" else "Sunum Modundan Çıkıldı ↩️"
        )
        persistGroupMakerState(newState)
    }

    fun resetGroups() {
        val current = _uiState.value.groupMakerState
        val clearedState = current.copy(
            groups = emptyList(),
            unassignedStudentIds = emptyList(),
            isWizardOpen = false,
            activeSwapStudentId = null,
            isPresenterMode = false
        )
        _uiState.value = _uiState.value.copy(
            groupMakerState = clearedState,
            snackbarMessage = "Tüm gruplar sıfırlandı. Grup ekranı boş bırakıldı 🧹"
        )
        persistGroupMakerState(clearedState)
    }

    fun ensureGroupMakerInitialized() {
        val classId = _uiState.value.activeClassRoom?.id ?: "default"
        if (appContext != null) {
            val saved = GroupMakerPersistenceHelper.loadState(appContext, classId)
            if (saved != null) {
                _uiState.value = _uiState.value.copy(groupMakerState = saved)
            }
        }
    }

    fun deleteTeacherRoleAndClassroom() {
        val classRoom = _uiState.value.activeClassRoom ?: return
        val classId = classRoom.id
        clearAllListenersAndSessionCaches()
        disconnectSmartBoard()
        _uiState.value = _uiState.value.copy(
            isDeleting = true,
            deletingStatusMessage = "Öğretmen rolünüz ve tüm sınıf verileriniz veritabanından siliniyor..."
        )
        viewModelScope.launch {
            try {
                repository.deleteTeacherRoleAndClassroom(classId, appContext)
                appContext?.let { ctx ->
                    com.example.util.AppDataWipeHelper.wipeAllLocalAppData(ctx)
                }
                _uiState.value = _uiState.value.copy(
                    activeClassRoom = null,
                    currentRole = UserRole.MEMBER,
                    isKvkkAccepted = false,
                    currentScreen = ScreenState.ROLE_AND_KVKK,
                    currentSubPage = DashboardSubPage.SINIF_LISTESI,
                    isDeleting = false,
                    selectedCity = null,
                    selectedDistrict = null,
                    rawSchoolInput = "",
                    uppercaseSchoolName = "",
                    selectedSchool = null,
                    selectedGradeLevel = null,
                    selectedSection = null,
                    announcements = emptyList(),
                    chatMessages = emptyList(),
                    notifications = emptyList(),
                    snackbarMessage = "Öğretmen rolünüz ve sınıf verileriniz veritabanından kalıcı olarak silindi. Rol Seçimine dönüldü."
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isDeleting = false,
                    snackbarMessage = e.message ?: "Silme sırasında hata oluştu"
                )
            }
        }
    }

    fun deleteParentRole() {
        val uid = Firebase.auth.currentUser?.uid ?: ""
        val email = _uiState.value.currentUser.email
        clearAllListenersAndSessionCaches()
        _uiState.value = _uiState.value.copy(
            currentRole = UserRole.MEMBER,
            isKvkkAccepted = false,
            currentScreen = ScreenState.ROLE_AND_KVKK,
            linkedParentStudentIds = emptyList(),
            activeParentStudentId = null,
            activeClassRoom = null,
            announcements = emptyList(),
            chatMessages = emptyList(),
            notifications = emptyList(),
            snackbarMessage = "Veli rolünüz ve bağlı tüm öğrenciler başarıyla silindi. Rol Seçimine dönüldü."
        )
        appContext?.let { ctx ->
            val prefs = ctx.getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
            val updatedBookmarks = AuthSessionRoutingHelper.removeBookmarkFromJson(
                existingJson = prefs.getString("key_account_bookmarks_json", ""),
                uid = uid,
                email = email
            )
            prefs.edit()
                .remove("key_saved_role")
                .remove("key_linked_classroom_id")
                .remove("key_linked_student_ids")
                .remove("key_active_parent_student_id")
                .putString("key_account_bookmarks_json", updatedBookmarks)
                .apply()
        }
        viewModelScope.launch {
            repository.deleteParentRoleAndUnlinkAll(email, uid)
        }
    }

    fun deleteEntireAccount(context: android.content.Context? = null) {
        if (_uiState.value.isDeleting) return
        val prevState = _uiState.value
        val prevClassId = resolveActiveClassId()
        val prevBoardCode = prevState.connectedBoardSessionCode
        val cleanupCtx = context ?: appContext

        // 1. Önce isDeleting kilidini aç ve tüm dinleyicileri durdur
        _uiState.value = prevState.copy(
            isDeleting = true,
            deletingStatusMessage = "Hesabınız, bulut kayıtları ve tüm cihaz izleriniz kalıcı olarak siliniyor..."
        )

        refreshUserJob?.cancel()
        refreshUserJob = null
        activeResolvingUid = null
        lastResolvedUid = null
        PresenceSocketManager.disconnect()
        clearAllListenersAndSessionCaches()
        repository.stopAllListenersForAccountDeletion()
        disconnectSmartBoard()

        viewModelScope.launch {
            try {
                repository.deleteEntireAccount(
                    context = cleanupCtx,
                    currentRole = prevState.currentRole,
                    activeClassId = prevClassId,
                    activeBoardSessionCode = prevBoardCode
                )
                clearAllListenersAndSessionCaches()
                repository.clearSessionCaches()
                if (cleanupCtx != null) {
                    com.example.auth.GoogleAuthHelper.launchClearCredentialState(viewModelScope, cleanupCtx)
                }
                try {
                    Firebase.auth.signOut()
                } catch (_: Exception) {}

                _uiState.value = BirizUiState(
                    currentScreen = ScreenState.GOOGLE_SIGN_IN,
                    isDarkTheme = prevState.isDarkTheme,
                    availableUpdateInfo = prevState.availableUpdateInfo,
                    isUpdateBannerDismissed = prevState.isUpdateBannerDismissed,
                    snackbarMessage = "Hesabınız, bulut kayıtlarınız ve tüm cihaz izleriniz kalıcı olarak silindi."
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isDeleting = false,
                    snackbarMessage = e.message ?: "Hesap silinirken hata oluştu."
                )
                if (Firebase.auth.currentUser != null) {
                    lastResolvedUid = null
                    refreshCurrentUser()
                }
            }
        }
    }

    fun resetToRoleSelection() {
        if (_uiState.value.isDeleting) return
        repository.stopSetupWizardObserving()
        PresenceSocketManager.disconnect()
        _uiState.value = _uiState.value.copy(
            currentScreen = ScreenState.ROLE_AND_KVKK,
            selectedSection = null,
            conflictError = null,
            occupiedClassRoom = null
        )
    }

    fun testAnotherClass() {
        _uiState.value.selectedCity?.id?.let { cid ->
            repository.startSetupWizardObserving(cid)
        }
        _uiState.value = _uiState.value.copy(
            currentScreen = ScreenState.TEACHER_SETUP,
            selectedSection = null,
            conflictError = null,
            occupiedClassRoom = null
        )
    }

    fun toggleTheme() {
        val newTheme = !_uiState.value.isDarkTheme
        _uiState.value = _uiState.value.copy(
            isDarkTheme = newTheme,
            snackbarMessage = if (newTheme) "Koyu Tema Aktif Edildi 🌙" else "Açık Tema Aktif Edildi ☀️"
        )
        appContext?.let { ctx ->
            val prefs = ctx.getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE)
            prefs.edit().putBoolean("key_is_dark_theme", newTheme).apply()
        }
    }

    fun signOut(context: android.content.Context? = null) {
        val prevState = _uiState.value
        val prevClassId = resolveActiveClassId()

        refreshUserJob?.cancel()
        refreshUserJob = null
        activeResolvingUid = null
        lastResolvedUid = null
        PresenceSocketManager.disconnect()
        clearAllListenersAndSessionCaches()
        repository.clearSessionCaches()
        disconnectSmartBoard()

        if (prevState.currentRole == UserRole.PARENT && prevState.linkedParentStudentIds.isNotEmpty()) {
            repository.markParentOfflineFireAndForget(
                classroomId = prevClassId,
                studentIds = prevState.linkedParentStudentIds,
                parentEmail = prevState.currentUser.email.ifBlank { "veli@biriz.app" }
            )
        } else if (prevState.currentRole == UserRole.TEACHER && prevState.activeClassRoom != null) {
            repository.markTeacherOfflineFireAndForget(prevState.activeClassRoom.id)
        }

        Firebase.auth.signOut()

        val cleanupCtx = context ?: appContext
        cleanupCtx?.let { ctx ->
            ctx.getSharedPreferences("biriz_app_settings", Context.MODE_PRIVATE).edit()
                .remove("key_user_uid")
                .remove("key_saved_role")
                .remove("key_linked_classroom_id")
                .remove("key_linked_student_ids")
                .remove("key_active_parent_student_id")
                .remove("key_user_email")
                .remove("key_user_name")
                .remove("key_session_cloud_verified_uid")
                .remove("key_session_cloud_verified_at")
                .apply()
            BackgroundNotificationSyncHelper.cancelAllBackgroundSync(ctx)
            com.example.auth.GoogleAuthHelper.launchClearCredentialState(viewModelScope, ctx)
        }

        _uiState.value = BirizUiState(
            currentScreen = ScreenState.GOOGLE_SIGN_IN,
            isDarkTheme = prevState.isDarkTheme,
            availableUpdateInfo = prevState.availableUpdateInfo,
            isUpdateBannerDismissed = prevState.isUpdateBannerDismissed
        )
    }

    fun executeAcademicYearTransition(
        plan: com.example.util.AcademicYearTransitionHelper.TransitionPlan,
        onFinished: (Boolean, String) -> Unit
    ) {
        val ctx = appContext
        val currentRoom = _uiState.value.activeClassRoom
        if (ctx == null || currentRoom == null) {
            onFinished(false, "Aktif sınıf bulunamadı.")
            return
        }
        viewModelScope.launch {
            val result = com.example.util.AcademicYearTransitionHelper.executeTransition(
                context = ctx,
                classRoom = currentRoom,
                plan = plan
            )
            if (result.success) {
                _uiState.value = _uiState.value.copy(
                    activeClassRoom = result.updatedClassRoom,
                    announcements = if (plan.resetAnnouncements) emptyList() else _uiState.value.announcements
                )
            }
            onFinished(result.success, result.message)
        }
    }

    override fun onCleared() {
        super.onCleared()
        SmartBoardHelper.setBoardPollEventListener(null)
        scheduleListenerRegistration?.remove()
        clearActivityListeners()
        seatingPlanListenerRegistration?.remove()
        groupMakerListenerRegistration?.remove()
    }
}

class BirizViewModelFactory(
    private val repository: ClassRegistryRepository,
    private val context: Context? = null
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BirizViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return BirizViewModel(repository, context?.applicationContext) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
